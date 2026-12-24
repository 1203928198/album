package com.example.ht.shop.service.impl;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.common.ErrorCode;
import com.example.ht.config.WxConfig;
import com.example.ht.exception.BusinessException;
import com.example.ht.shop.service.WxQrCodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 微信小程序码生成服务实现类
 *
 * @author ht
 * @since 2024-12-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxQrCodeServiceImpl implements WxQrCodeService {

    private final WxConfig wxConfig;

    /**
     * Redis 客户端：用于小程序码结果的读穿缓存。
     *
     * <p>【2026-10-30 新增｜需求「优化发布商品大微信分享速度，做到秒级响应」】</p>
     * <p>背景：小程序端生成分享海报（朋友圈 / 海报分享）时，前端每次都会调
     * {@code GET /product/{productId}/qrcode}，而本服务此前没有任何缓存，
     * 每次都要实时请求微信 {@code wxa/getwxacodeunlimit}（实测 300~1500ms），
     * 是「大微信分享」慢的主要来源之一。</p>
     * <p>同一个「分享者 + 商品 + 落地页」的小程序码内容<b>恒定不变</b>（scene 里只有 userId 与 productId），
     * 因此可按 {@code 页面 + scene} 做读穿缓存，命中时直接返回，前端预取后点击即可秒出。</p>
     */
    private final StringRedisTemplate redisTemplate;

    @Value("${file.upload.path:./uploads}")
    private String uploadPath;

    /**
     * 小程序码缓存开关：默认开启。线上如需临时关掉（例如怀疑缓存导致码不更新），
     * 配置 {@code wechat.miniapp.qr-code-cache-enabled=false} 即可回到「每次实时请求微信」的老行为。
     */
    @Value("${wechat.miniapp.qr-code-cache-enabled:true}")
    private boolean qrCodeCacheEnabled;

    /**
     * 小程序码缓存存活时间（秒），默认 7 天。
     * 之所以给较长 TTL：码内容只与 scene/page 有关，商品改名改价、头像昵称变化都不需要换码；
     * 真有需要立即换码的场景（例如换小程序版本），清 Redis 前缀 {@code wx:qrcode:} 即可。
     */
    @Value("${wechat.miniapp.qr-code-cache-ttl-seconds:604800}")
    private long qrCodeCacheTtlSeconds;

    /**
     * 单条缓存值的最大 base64 长度（默认 256KB）。
     * 超过则跳过缓存：小程序码正常只有几十 KB，超过说明返回了异常内容，缓存它没有意义还占内存。
     */
    @Value("${wechat.miniapp.qr-code-cache-max-base64-length:262144}")
    private int qrCodeCacheMaxBase64Length;

    /** 小程序码缓存键前缀（清缓存时按此前缀删除） */
    private static final String QR_CODE_CACHE_PREFIX = "wx:qrcode:";

    /**
     * Short Link 缓存键前缀（清缓存时按此前缀删除，例如 {@code DEL wx:shortlink:*}）。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页…」·批量分享路径】
     * 与小程序码缓存分开前缀，便于单独清理：短链受微信侧配额/频率限制影响更大，
     * 出问题时可只清短链缓存，不影响已缓存的小程序码。</p>
     */
    private static final String SHORT_LINK_CACHE_PREFIX = "wx:shortlink:";

    /**
     * Short Link 缓存开关：默认开启。线上如怀疑"短链不更新"，置
     * {@code wechat.miniapp.short-link-cache-enabled=false} 即回到每次实时请求微信的老行为。
     */
    @Value("${wechat.miniapp.short-link-cache-enabled:true}")
    private boolean shortLinkCacheEnabled;

    /**
     * Short Link 缓存存活时间（秒），默认 7 天。
     *
     * <p>为什么是 7 天：微信 {@code genwxashortlink} 传 {@code is_permanent=false} 时短链有有效期
     * （微信侧 30 天），缓存 TTL 必须显著小于它，否则可能把"快过期的链"继续发给用户。
     * 7 天既远小于 30 天，又足以覆盖一轮批量分享/反复分享的命中需求。</p>
     */
    @Value("${wechat.miniapp.short-link-cache-ttl-seconds:604800}")
    private long shortLinkCacheTtlSeconds;

    // Access Token缓存（内存缓存）
    private static final Map<String, String> TOKEN_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> TOKEN_EXPIRE_TIME = new ConcurrentHashMap<>();
    private static final String TOKEN_CACHE_KEY = "wx_access_token";

    @Override
    public String generateShortLink(String pageUrl, String pageTitle) {
        // 【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」·批量分享路径】
        // 背景：批量分享按"逐商品短链"输出（一次最多 60 条），而微信 genwxashortlink 无缓存时
        // 单条约 200~800ms。改造前每次调用都会实时请求微信，60 条即使 4 并发也要十几秒，
        // 且微信侧对短链接口有频率限制，集中调用容易整批被限流。
        // 因此这里加一层 Redis 读穿缓存：同一「页面 + 标题」在 TTL 内直接复用同一条短链。
        // 副作用：同一商品多次分享会拿到同一条短链（对用户无感，微信短链本就稳定指向同一页面）；
        // 需要立即换链时清 Redis 前缀 wx:shortlink: 即可。
        String cacheKey = SHORT_LINK_CACHE_PREFIX + pageUrl + "|" + pageTitle;
        String cachedLink = readShortLinkCache(cacheKey);
        if (StrUtil.isNotBlank(cachedLink)) {
            log.debug("命中Short Link缓存，key: {}", cacheKey);
            return cachedLink;
        }

        String link = requestShortLinkFromWeixin(pageUrl, pageTitle);
        writeShortLinkCache(cacheKey, link);
        return link;
    }

    /**
     * 真正请求微信生成 Short Link（无缓存逻辑，保留改造前的全部行为）。
     *
     * <p>抽出来的目的：缓存命中路径不该触碰 access_token 与微信接口，
     * 便于 {@link #generateShortLink(String, String)} 明确区分"命中"与"实时生成"两条路径；
     * 异常口径保持原样（微信返回 errcode 或网络异常都抛 {@link BusinessException}）。</p>
     *
     * @param pageUrl   小程序页面路径（可带 query）
     * @param pageTitle 链接标题（会展示在微信聊天的链接卡片上）
     * @return 微信返回的短链字符串
     */
    private String requestShortLinkFromWeixin(String pageUrl, String pageTitle) {
        log.info("开始生成Short Link，pageUrl: {}, pageTitle: {}", pageUrl, pageTitle);
        try {
            String accessToken = getAccessToken();
            String url = "https://api.weixin.qq.com/wxa/genwxashortlink?access_token=" + accessToken;
            JSONObject params = new JSONObject();
            params.set("page_url", pageUrl);
            params.set("page_title", pageTitle);
            params.set("is_permanent", false);

            HttpResponse response = HttpRequest.post(url)
                    .body(params.toString())
                    .contentType("application/json")
                    .timeout(10000)
                    .execute();

            String body = response.body();
            JSONObject json = JSONUtil.parseObj(body);
            if (json.getInt("errcode", 0) != 0) {
                log.error("生成Short Link失败: {}", json);
                throw new BusinessException(ErrorCode.ERROR, "生成ShortLink失败: " + json.getStr("errmsg"));
            }
            return json.getStr("link");
        } catch (BusinessException e) {
            // 微信侧明确报错（配额/参数问题）：保留可读原因，交给上层转成接口错误
            throw e;
        } catch (Exception e) {
            log.error("生成Short Link异常", e);
            throw new BusinessException(ErrorCode.ERROR, "生成ShortLink异常: " + e.getMessage());
        }
    }

    /**
     * 读取 Short Link 缓存。
     *
     * @param cacheKey 缓存键
     * @return 命中返回短链；未命中、开关关闭或 Redis 异常时返回 null（降级为实时生成）
     */
    private String readShortLinkCache(String cacheKey) {
        if (!shortLinkCacheEnabled || redisTemplate == null) {
            return null;
        }
        try {
            return redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            // 缓存不可用不能影响出链：降级为实时请求微信
            log.warn("读取Short Link缓存失败，降级为实时生成，key: {}", cacheKey, e);
            return null;
        }
    }

    /**
     * 回写 Short Link 缓存（带 TTL）。
     *
     * <p>只缓存非空结果：微信返回空串/异常时写缓存会把问题固化一整个 TTL。</p>
     *
     * @param cacheKey 缓存键
     * @param link     短链
     */
    private void writeShortLinkCache(String cacheKey, String link) {
        if (!shortLinkCacheEnabled || redisTemplate == null || StrUtil.isBlank(link)) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(cacheKey, link, shortLinkCacheTtlSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            // 写缓存失败只影响下一次的速度，不影响本次结果
            log.warn("写入Short Link缓存失败，key: {}", cacheKey, e);
        }
    }

    @Override
    public String generateShopQrCode(Long shopId, Long userId, String page) {
        log.info("开始生成店铺小程序码，shopId: {}, userId: {}, page: {}", shopId, userId, page);

        try {
            byte[] qrCodeBytes = generateShopQrCodeBytes(userId, page);

            // 5. 保存图片到本地
            String imageUrl = saveQrCodeImage(qrCodeBytes, userId);

            log.info("店铺小程序码生成成功，imageUrl: {}", imageUrl);
            return imageUrl;

        } catch (Exception e) {
            log.error("生成店铺小程序码失败，shopId: {}, userId: {}", shopId, userId, e);
            throw new BusinessException(ErrorCode.ERROR, "生成小程序码失败: " + e.getMessage());
        }
    }

    @Override
    public byte[] generateShopQrCodeBytes(Long userId, String page) {
        String scene = "u" + userId;
        if (StrUtil.isBlank(page)) {
            page = "pages/index/index";
        }
        // 【2026-10-30 变更｜大微信分享秒级响应】改为走读穿缓存：scene 里只有分享者 ID，内容恒定，
        // 同一店主反复生成店铺码时直接命中缓存，不再请求微信接口。
        return callWxQrCodeApiCached(scene, page);
    }

    @Override
    public byte[] generateProductQrCodeBytes(String page, String scene) {
        if (StrUtil.isBlank(page)) {
            page = "pages/index/index";
        }
        // 【2026-10-30 变更｜大微信分享秒级响应】同上：商品码按「页面 + scene（分享者&商品）」缓存。
        return callWxQrCodeApiCached(scene, page);
    }

    /**
     * 带 Redis 读穿缓存的小程序码生成。
     *
     * <p>【2026-10-30 新增｜需求「优化发布商品大微信分享速度，做到秒级响应」】</p>
     * <p>执行顺序：<b>先查缓存 → 命中直接返回 → 未命中才取 access_token 并请求微信 → 回写缓存</b>。
     * 命中路径连 access_token 逻辑都不会碰，避免 token 过期时白白多一次网络往返。</p>
     *
     * <p>异常策略：缓存读写失败（Redis 抖动 / 未配置）只记 warn 并继续走微信实时生成，
     * 绝不因为缓存问题让用户拿不到小程序码——海报可以慢一点，但不能生成失败。</p>
     *
     * @param scene 场景值（商品码为 {@code userId=xx&id=yy}，店铺码为 {@code u{userId}}）
     * @param page  小程序落地页路径
     * @return 小程序码图片字节（PNG）
     */
    private byte[] callWxQrCodeApiCached(String scene, String page) {
        String cacheKey = QR_CODE_CACHE_PREFIX + page + ":" + scene;
        String cachedBase64 = readQrCodeCache(cacheKey);
        if (StrUtil.isNotBlank(cachedBase64)) {
            try {
                log.debug("命中小程序码缓存，key: {}", cacheKey);
                return Base64.getDecoder().decode(cachedBase64);
            } catch (IllegalArgumentException e) {
                // 缓存内容损坏：当作未命中，继续实时生成并覆盖缓存
                log.warn("小程序码缓存内容无法解码，改为实时生成，key: {}", cacheKey);
            }
        }

        long startAt = System.currentTimeMillis();
        byte[] bytes = callWxQrCodeApi(getAccessToken(), scene, page);
        log.info("实时生成小程序码完成，page: {}, scene: {}, 耗时: {}ms", page, scene,
                System.currentTimeMillis() - startAt);
        writeQrCodeCache(cacheKey, bytes);
        return bytes;
    }

    /**
     * 读取小程序码缓存（base64）。
     *
     * @param cacheKey 缓存键
     * @return 命中返回 base64 字符串；未命中、被关闭或 Redis 异常时返回 null
     */
    private String readQrCodeCache(String cacheKey) {
        if (!qrCodeCacheEnabled || redisTemplate == null) {
            return null;
        }
        try {
            return redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            // Redis 不可用不能影响出码：降级为实时生成
            log.warn("读取小程序码缓存失败，降级为实时生成，key: {}", cacheKey, e);
            return null;
        }
    }

    /**
     * 回写小程序码缓存（base64，带 TTL）。
     *
     * <p>只缓存非空且大小合理的结果：异常内容（错误页、超大图）写入缓存会让问题被固化一整个 TTL。</p>
     *
     * @param cacheKey 缓存键
     * @param bytes    小程序码图片字节
     */
    private void writeQrCodeCache(String cacheKey, byte[] bytes) {
        if (!qrCodeCacheEnabled || redisTemplate == null || bytes == null || bytes.length == 0) {
            return;
        }
        try {
            String base64 = Base64.getEncoder().encodeToString(bytes);
            if (qrCodeCacheMaxBase64Length > 0 && base64.length() > qrCodeCacheMaxBase64Length) {
                log.warn("小程序码内容过大（base64 {} 字符），跳过缓存，key: {}", base64.length(), cacheKey);
                return;
            }
            redisTemplate.opsForValue().set(cacheKey, base64, qrCodeCacheTtlSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            // 写缓存失败只影响下一次的速度，不影响本次结果
            log.warn("写入小程序码缓存失败，key: {}", cacheKey, e);
        }
    }

    @Override
    public String getAccessToken() {
        // 1. 检查缓存
        String cachedToken = TOKEN_CACHE.get(TOKEN_CACHE_KEY);
        Long cachedExpireTime = TOKEN_EXPIRE_TIME.get(TOKEN_CACHE_KEY);

        if (StrUtil.isNotBlank(cachedToken) && cachedExpireTime != null && System.currentTimeMillis() < cachedExpireTime) {
            log.debug("使用缓存的Access Token");
            return cachedToken;
        }

        // 2. 从微信服务器获取新Token
        log.info("从微信服务器获取新的Access Token");

        String url = "https://api.weixin.qq.com/cgi-bin/token";
        Map<String, Object> params = new HashMap<>();
        params.put("grant_type", "client_credential");
        params.put("appid", wxConfig.getAppid());
        params.put("secret", wxConfig.getAppSecret());

        try {
            HttpResponse response = HttpRequest.get(url)
                    .form(params)
                    .timeout(10000)
                    .execute();

            String body = response.body();
            JSONObject json = JSONUtil.parseObj(body);

            if (json.containsKey("errcode")) {
                Integer errcode = json.getInt("errcode");
                String errmsg = json.getStr("errmsg");
                log.error("获取Access Token失败，errcode: {}, errmsg: {}", errcode, errmsg);
                throw new BusinessException(ErrorCode.ERROR, "获取微信Access Token失败: " + errmsg);
            }

            String accessToken = json.getStr("access_token");
            Integer expiresIn = json.getInt("expires_in", 7200);

            // 3. 缓存Token（提前5分钟过期）
            long newExpireTime = System.currentTimeMillis() + (expiresIn - 300) * 1000L;
            TOKEN_CACHE.put(TOKEN_CACHE_KEY, accessToken);
            TOKEN_EXPIRE_TIME.put(TOKEN_CACHE_KEY, newExpireTime);

            log.info("Access Token获取成功，有效期: {}秒", expiresIn);
            return accessToken;

        } catch (Exception e) {
            log.error("获取Access Token异常", e);
            throw new BusinessException(ErrorCode.ERROR, "获取微信Access Token异常: " + e.getMessage());
        }
    }

    @Override
    public void clearAccessTokenCache() {
        TOKEN_CACHE.remove(TOKEN_CACHE_KEY);
        TOKEN_EXPIRE_TIME.remove(TOKEN_CACHE_KEY);
        log.info("Access Token缓存已清除");
    }

    /**
     * 调用微信API生成小程序码
     *
     * @param accessToken 微信Access Token
     * @param scene       场景值
     * @param page        页面路径
     * @return 小程序码图片字节数组
     */
    private byte[] callWxQrCodeApi(String accessToken, String scene, String page) {
        String url = "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + accessToken;

        // 构建请求参数
        JSONObject params = new JSONObject();
        params.set("scene", scene);
        params.set("page", page);
        params.set("width", 430);
        params.set("is_hyaline", true); // 透明底色
        params.set("auto_color", false); // 不自动配色
        params.set("line_color", JSONUtil.createObj().set("r", 0).set("g", 0).set("b", 0)); // 黑色线条

        log.debug("调用微信小程序码API，scene: {}, page: {}", scene, page);

        try {
            HttpResponse response = HttpRequest.post(url)
                    .body(params.toString())
                    .contentType("application/json")
                    .timeout(30000)
                    .execute();

            // 检查是否返回JSON错误
            String contentType = response.header("Content-Type");
            if (contentType != null && contentType.contains("application/json")) {
                String body = response.body();
                JSONObject json = JSONUtil.parseObj(body);
                Integer errcode = json.getInt("errcode");
                String errmsg = json.getStr("errmsg");
                log.error("微信小程序码API返回错误，errcode: {}, errmsg: {}", errcode, errmsg);
                throw new BusinessException(ErrorCode.ERROR, "生成小程序码失败: " + errmsg);
            }

            // 返回图片字节数组
            return response.bodyBytes();

        } catch (Exception e) {
            log.error("调用微信小程序码API异常", e);
            throw new BusinessException(ErrorCode.ERROR, "调用微信小程序码API异常: " + e.getMessage());
        }
    }

    private String saveQrCodeImage(byte[] imageBytes, Long userId) {
        try {
            LocalDateTime now = LocalDateTime.now();
            String year = now.format(DateTimeFormatter.ofPattern("yyyy"));
            String month = now.format(DateTimeFormatter.ofPattern("MM"));
            String day = now.format(DateTimeFormatter.ofPattern("dd"));

            String fileName = IdUtil.simpleUUID() + ".png";

            String relativeDir = "qrcode" + File.separator + "user" + File.separator + userId
                    + File.separator + year + File.separator + month + File.separator + day;

            String targetDir = uploadPath + File.separator + relativeDir;
            FileUtil.mkdir(targetDir);

            String filePath = targetDir + File.separator + fileName;
            FileUtil.writeBytes(imageBytes, filePath);

            String imageUrl = "/uploads/qrcode/user/" + userId + "/" + year + "/" + month + "/" + day + "/" + fileName;

            log.info("小程序码图片保存成功，filePath: {}, imageUrl: {}", filePath, imageUrl);
            return imageUrl;

        } catch (Exception e) {
            log.error("保存小程序码图片失败", e);
            throw new BusinessException(ErrorCode.ERROR, "保存小程序码图片失败: " + e.getMessage());
        }
    }
}
