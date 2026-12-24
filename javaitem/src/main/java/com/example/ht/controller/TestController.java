package com.example.ht.controller;

import cn.hutool.core.util.NumberUtil;
import com.example.ht.common.Result;
import com.example.ht.enums.PayStatus;
import com.example.ht.user.entity.User;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
// 【新增·改法调整】不再调用已有 SmsService（它会写 verification_code / Redis / sms_log），
// 改为读取短信配置后由本类直连腾讯云 SDK 下发，做到不写任何库表。
import com.example.ht.sms.config.SmsProperties;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import com.tencentcloudapi.sms.v20210111.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20210111.models.SendStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
// 【新增】生成随机合规手机号用密码学安全随机数；结果明细用有序 Map / List 承载
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/test")
@RequiredArgsConstructor
public class TestController {
    @javax.annotation.Resource
    private com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;


    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final PaymentOrderMapper paymentOrderMapper;
    // 【新增·改法调整】短信配置属性：直连腾讯云时从这里读密钥 / SDK AppId / 签名 / 模板 / endpoint / region。
    // 该 Bean 的 getter 会自动读 system_config(group=14) 的真实值并解密敏感项。
    private final SmsProperties smsProperties;

    // 【新增】随机手机号生成器。使用 SecureRandom 而非 Random，避免随机号可预测；
    // 作为静态常量复用以减少重复实例化开销（线程安全）。
    private static final SecureRandom MOCK_PHONE_RANDOM = new SecureRandom();

    @GetMapping("/hello")
    public Result<String> hello() {
        return Result.success("Hello, 微信登录系统启动成功！");
    }
    
    @GetMapping("/health")
    public Result<String> health() {
        return Result.success("系统运行正常1111");
    }

//    @GetMapping("/restart")
//    public Result<String> restart() {
//        return Result.success("系统已重启1111");
//    }

    /**
     * 系统健康检查接口（无需认证）
     * 用于负载均衡器、监控系统的探活检测
     */
    @GetMapping("/ping")
    public Result<Map<String, Object>> ping() {
        Map<String, Object> data = new HashMap<>();
        data.put("status", "ok");
        data.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        data.put("service", "ht-backend");
        data.put("version", "1.0.0");
        return Result.success(data);
    }

    /**
     * 测试登录接口（无需认证）
     * 用于前端联调和演示
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> testLogin(@RequestBody Map<String, String> request) {
        String username = request.get("username");
        String password = request.get("password");

        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            return Result.error(400, "用户名和密码不能为空");
        }

        try {
            User user = userService.findByUsername(username);
            if (user == null) {
                return Result.error(401, "用户不存在");
            }

            if (!passwordEncoder.matches(password, user.getPassword())) {
                return Result.error(401, "密码错误");
            }

            // 生成 JWT token
            String token = jwtUtil.generateToken("pwd", String.valueOf(user.getId()));
            withdrawalInstructionsService.clearLoginShown(user.getId());

            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            data.put("userId", user.getId());
            data.put("username", user.getUsername());
            data.put("nickname", user.getNickname());
            data.put("phone", user.getPhone());
            data.put("isVip", user.getIsVip());

            return Result.success(data);
        } catch (Exception e) {
            return Result.error(500, "登录失败：" + e.getMessage());
        }
    }

    /**
     * 模拟支付成功接口（测试用）
     * 直接将指定支付订单标记为支付成功
     */
    @PostMapping("/mock-payment-success")
    public Result<Map<String, Object>> mockPaymentSuccess(@RequestBody Map<String, String> request) {
        String payOrderNo = request.get("payOrderNo");

        if (!StringUtils.hasText(payOrderNo)) {
            return Result.error(400, "支付订单号不能为空");
        }

        try {
            PaymentOrder paymentOrder = paymentOrderMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PaymentOrder>()
                    .eq(PaymentOrder::getPayOrderNo, payOrderNo)
            );

            if (paymentOrder == null) {
                return Result.error(404, "支付订单不存在");
            }

            if (NumberUtil.equals(paymentOrder.getPayStatus(), PayStatus.PAY_SUCCESS.getCode())) {
                return Result.error(400, "订单已支付成功");
            }

            // 模拟支付成功
            paymentOrder.setPayStatus(PayStatus.PAY_SUCCESS.getCode()); // 支付成功
            paymentOrder.setPayTime(java.time.LocalDateTime.now());
            paymentOrder.setThirdPayNo("MOCK_" + System.currentTimeMillis());
            paymentOrder.setUpdateTime(java.time.LocalDateTime.now());

            paymentOrderMapper.updateById(paymentOrder);

            Map<String, Object> data = new HashMap<>();
            data.put("payOrderNo", payOrderNo);
            data.put("status", "success");
            data.put("mockPayTime", paymentOrder.getPayTime());
            data.put("thirdPayNo", paymentOrder.getThirdPayNo());

            return Result.success(data);
        } catch (Exception e) {
            return Result.error(500, "模拟支付失败：" + e.getMessage());
        }
    }

    /**
     * 【新增】批量模拟发送「登录验证码」短信（直连腾讯云，不落任何库表）。
     *
     * <p>原来 TestController 只有健康检查、测试登录、模拟支付成功等零散联调接口，
     * 缺少一个能按指定数量压测/演练短信发送链路的入口；本方法用于补齐该能力。</p>
     *
     * <p>改成什么（按后续需求调整）：按入参 count 生成对应数量的「格式合法、随机」的
     * 大陆 11 位手机号，逐个调用本类私有方法
     * {@link #sendLoginSmsDirect(String, String)} <b>直连腾讯云 SDK</b> 下发登录验证码。</p>
     *
     * <p>为什么不再调用已有 {@code SmsService.sendVerifyCode}：该链路会写
     * {@code verification_code} 表、Redis，并写 {@code sms_log} 日志表；需求明确要求
     * 「不写日志表、不插入 verification_code」，因此改为从 {@code SmsProperties} 读取
     * 配置、自行组装 {@code SendSmsRequest} 直连腾讯云，做到：
     * <ul>
     *   <li>不写 {@code sms_log}、不写 {@code verification_code}、不写 Redis；</li>
     *   <li>不经过 {@code SmsServiceImpl}，不检查业务限流、不开事务；</li>
     *   <li>仍使用与线上一致的密钥 / SDK AppId / 签名 / 登录模板 / endpoint / region，
     *       真实下发、真实计费。</li>
     * </ul>
     * </p>
     *
     * <p>预期行为：count 个号码各自独立发送，单个号码失败不中断整批；
     * 返回本次请求的数量、成功数、失败数与逐条明细。</p>
     *
     * <p>重要约束与副作用（务必知情）：
     * <ul>
     *   <li>本类未加 {@code @Profile} 或功能开关，且 {@code /test/**} 在
     *       {@code SimpleSecurityConfig} 中为 permitAll —— 生产环境同样可匿名调用；</li>
     *   <li>当前 {@code sms_enabled=true}，本方法会真实调用腾讯云下发短信并产生真实费用，
     *       count 不设上限，一次请求可产生任意条计费；</li>
     *   <li>随机号落在真实号段，可能命中真实用户手机造成骚扰，并可能触发腾讯云风控；</li>
     *   <li>每次发送新建 {@code SmsClient}，大批量会集中请求腾讯云、开销较大；</li>
     *   <li>验证码仅在内存中生成并直接下发，不做持久化，压测号码无人校验，符合预期。</li>
     * </ul>
     * </p>
     *
     * @param request 请求体，仅需字段 {@code count}（正整数，表示要模拟的手机号个数）；
     *                仅校验 &gt; 0，不设上限
     * @return Result，data 含 {@code count} / {@code successCount} / {@code failCount} /
     *         {@code details}（每个元素含 phone、success，失败时附 error）
     */
    @PostMapping("/sms/mock-batch-login-code")
    public Result<Map<String, Object>> mockBatchLoginCode(@RequestBody Map<String, Object> request) {
        // —— 参数解析：只要求 count 为正整数，不限制上限（按需求明确「不要限制数量」）——
        int count;
        try {
            Object rawCount = request == null ? null : request.get("count");
            if (rawCount == null) {
                return Result.error(400, "count 不能为空");
            }
            // 兼容 JSON 数字被解析成 Integer/Long/Double，以及字符串数字两种入参
            if (rawCount instanceof Number) {
                count = ((Number) rawCount).intValue();
            } else {
                count = Integer.parseInt(String.valueOf(rawCount).trim());
            }
        } catch (NumberFormatException e) {
            return Result.error(400, "count 必须是正整数");
        }
        if (count <= 0) {
            return Result.error(400, "count 必须是正整数");
        }

        List<Map<String, Object>> details = new ArrayList<>(count);
        int successCount = 0;
        int failCount = 0;

        for (int i = 0; i < count; i++) {
            // 生成随机合规手机号：首位固定 1，第二位 3-9，其余 9 位 0-9，共 11 位。
            // 该格式满足 ^1[3-9]\d{9}$，会被腾讯云按「合法号码」受理
            // （因此真发模式下会计费、可能下发到真实用户）。
            String phone = generateMockPhone();

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("phone", phone);
            try {
                // 验证码仅在内存中生成（长度取 smsProperties.getCodeLength()，默认 6 位），
                // 不写库、不写 Redis；随后直连腾讯云下发登录模板短信。
                String code = generateCode();
                boolean ok = sendLoginSmsDirect(phone, code);
                item.put("code", code);
                item.put("success", ok);
                if (ok) {
                    successCount++;
                } else {
                    failCount++;
                }
            } catch (Exception e) {
                // 单个号码异常（如腾讯云 SDK 异常、配置缺失）只记录、不中断整批，
                // 保证 count 个号码都被尝试到
                item.put("success", false);
                item.put("error", e.getMessage());
                failCount++;
            }
            details.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", count);
        data.put("successCount", successCount);
        data.put("failCount", failCount);
        data.put("details", details);
        return Result.success(data);
    }

    /**
     * 【新增】在内存中生成纯数字验证码。
     *
     * <p>为什么单独写：原 {@code SmsServiceImpl.generateCode()} 是私有方法，且调用它
     * 等于回到会写库/写日志的既有链路；本接口要求「不写 verification_code、不写 sms_log」，
     * 因此这里只按 {@code smsProperties.getCodeLength()}（默认 6 位）生成一个内存字符串，
     * 生成后直接作为模板参数下发，不做任何持久化。</p>
     *
     * @return 指定位数的纯数字验证码字符串
     */
    private String generateCode() {
        int length = smsProperties.getCodeLength() == null ? 6 : smsProperties.getCodeLength();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append((char) ('0' + MOCK_PHONE_RANDOM.nextInt(10)));
        }
        return sb.toString();
    }

    /**
     * 【新增】直连腾讯云 SDK 下发一条「登录验证码」短信（不写任何库表 / 缓存）。
     *
     * <p>原来若走 {@code SmsService.sendVerifyCode}，会依次写 {@code verification_code}、
     * Redis、{@code sms_log}，并做业务限流；本方法按需求「不调用已有短信服务」重新实现，
     * 组装逻辑与 {@code com.example.ht.sms.provider.TencentSmsProvider#send} 保持一致，
     * 但只负责「下发」这一步：
     * <ol>
     *   <li>从 {@link SmsProperties} 读真实 SecretId/SecretKey、SDK AppId、签名、
     *       登录模板 ID、endpoint、region；</li>
     *   <li>每次新建 {@link SmsClient}，确保使用最新配置；</li>
     *   <li>手机号补 {@code +86} 前缀，验证码作为唯一模板参数；</li>
     *   <li>调用 {@code SendSms}，以 {@code SendStatusSet[0].Code == "Ok"} 判成功。</li>
     * </ol>
     * </p>
     *
     * <p>重要约束与副作用：
     * <ul>
     *   <li>真实调用腾讯云 SendSms、真实计费；格式合法的号码一律会被受理。</li>
     *   <li>不写 {@code sms_log}、不写 {@code verification_code}、不写 Redis、
     *       不检查 {@code sms_rate_limit_*} 限流、不开事务；</li>
     *   <li>配置缺失时由本方法抛出含明确信息的 {@link IllegalStateException}；
     *       SDK 异常向上抛出，由批量方法逐条捕获，不影响其它号码。</li>
     * </ul>
     * </p>
     *
     * @param phone 11 位大陆手机号（不带 +86 前缀，方法内自动补）
     * @param code  本次要下发的验证码（作为登录模板唯一参数）
     * @return true=腾讯云返回 Ok（受理成功）；false=返回了非 Ok 的错误码
     */
    private boolean sendLoginSmsDirect(String phone, String code) {
        // —— 取配置：getter 内部会读 system_config(group=14) 并解密敏感项 ——
        String secretId = smsProperties.getAccessKeyId();
        String secretKey = smsProperties.getAccessKeySecret();
        String sdkAppId = smsProperties.getSdkAppId();
        String signName = smsProperties.getSignName();
        String templateId = smsProperties.getTemplateCodeByType("LOGIN");
        String endpoint = smsProperties.getEndpoint();
        String region = smsProperties.getRegion();

        // 关键参数缺失直接失败，避免把空值发给腾讯云后得到难以排查的模糊错误
        if (secretId == null || secretId.isEmpty() || secretKey == null || secretKey.isEmpty()) {
            throw new IllegalStateException("腾讯云短信 SecretId/SecretKey 未配置");
        }
        if (sdkAppId == null || sdkAppId.isEmpty()) {
            throw new IllegalStateException("腾讯云短信 SDK AppId 未配置");
        }
        if (templateId == null || templateId.trim().isEmpty()) {
            throw new IllegalStateException("未配置登录验证码短信模板: LOGIN");
        }

        // 客户端初始化单独 try-catch：与 TencentSmsProvider#createClient 一致，
        // new SmsClient(...) 可能抛出非 TencentCloudSDKException 的受检/运行时异常，
        // 统一转成 IllegalStateException 由批量方法逐条记录，避免编译期受检异常问题。
        SmsClient client;
        try {
            Credential cred = new Credential(secretId, secretKey);
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint(endpoint);
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);
            // 每次发送新建客户端，确保后台改了密钥/endpoint 后立即生效
            client = new SmsClient(cred, region, clientProfile);
        } catch (Exception e) {
            throw new IllegalStateException("腾讯云短信客户端初始化失败: " + e.getMessage(), e);
        }

        try {
            SendSmsRequest req = new SendSmsRequest();
            req.setSmsSdkAppId(sdkAppId);
            req.setSignName(signName);
            req.setTemplateId(templateId);
            // 腾讯云要求带国家码：已有 +86 则原样，否则补 +86
            req.setPhoneNumberSet(new String[]{"+86" + phone});
            // 登录模板为单占位符模板，仅传验证码，顺序与模板占位符一致
            req.setTemplateParamSet(new String[]{code});

            SendSmsResponse resp = client.SendSms(req);
            if (resp == null || resp.getSendStatusSet() == null || resp.getSendStatusSet().length == 0) {
                return false;
            }
            SendStatus status = resp.getSendStatusSet()[0];
            // 与 TencentSmsProvider 相同：Code == "Ok"（忽略大小写）才算受理成功
            return "Ok".equalsIgnoreCase(status.getCode());
        } catch (TencentCloudSDKException e) {
            // SDK 异常向上抛，由批量方法逐条记录 error；这里不吞异常，便于明细里看到原因
            throw new IllegalStateException("腾讯云短信 SDK 异常: " + e.getErrorCode() + " - " + e.getMessage(), e);
        }
    }

    /**
     * 【新增】生成一个「格式合法、随机」的大陆手机号，供批量模拟发送使用。
     *
     * <p>规则：第 1 位固定为 {@code 1}；第 2 位取 3~9（覆盖常见运营商号段）；
     * 第 3~11 位各取 0~9。使用 {@link SecureRandom} 保证不可预测，避免生成结果可枚举。</p>
     *
     * @return 11 位数字字符串，形如 1[3-9]xxxxxxxxx
     */
    private String generateMockPhone() {
        StringBuilder sb = new StringBuilder(11);
        sb.append('1');
        // 第二位：3~9 共 7 种
        sb.append((char) ('3' + MOCK_PHONE_RANDOM.nextInt(7)));
        // 后 9 位：0~9
        for (int i = 0; i < 9; i++) {
            sb.append((char) ('0' + MOCK_PHONE_RANDOM.nextInt(10)));
        }
        return sb.toString();
    }
}
