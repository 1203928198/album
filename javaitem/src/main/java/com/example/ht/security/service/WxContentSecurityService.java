package com.example.ht.security.service;


import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.service.WeChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 微信内容安全服务
 * 调用微信小程序内容安全接口（msg_sec_check）进行文本审核
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxContentSecurityService {

    private final WeChatService weChatService;

    private static final String MSG_SEC_CHECK_URL = "https://api.weixin.qq.com/wxa/msg_sec_check?access_token=%s";

    /**
     * 文本内容安全检测
     *
     * @param content 待检测文本
     * @param openid  用户openid（可为null）
     * @param scene   场景值：1-资料 2-评论 3-论坛 4-社交日志
     * @return true-安全 false-违规
     */
    public boolean checkText(String content, String openid, int scene) {
        if (content == null || content.trim().isEmpty()) {
            return true;
        }

        try {
            String accessToken = weChatService.getAccessToken();
            String url = String.format(MSG_SEC_CHECK_URL, accessToken);

            JSONObject body = new JSONObject();
            body.set("content", content);
            body.set("version", 2);
            body.set("scene", scene);
            if (openid != null) {
                body.set("openid", openid);
            }

            String response = HttpUtil.post(url, body.toString());
            JSONObject result = JSONUtil.parseObj(response);

            int errcode = result.getInt("errcode", -1);
            if (errcode != 0) {
                log.warn("[内容安全] 接口调用异常，errcode={}, errmsg={}", errcode, result.getStr("errmsg"));
                // 接口异常时放行，避免影响正常业务
                return true;
            }

            JSONObject detail = result.getJSONObject("result");
            if (detail != null) {
                String suggest = detail.getStr("suggest", "pass");
                if (!"pass".equals(suggest)) {
                    log.info("[内容安全] 文本违规，suggest={}, label={}", suggest, detail.getInt("label"));
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.error("[内容安全] 文本检测异常", e);
            // 异常时放行
            return true;
        }
    }

    /**
     * 商品内容安全检测（名称+描述）
     * 检测不通过时抛出 BusinessException
     *
     * @param name        商品名称
     * @param description 商品描述
     * @param openid      用户openid
     */
    public void checkProductContent(String name, String description, String openid) {
        if (name != null && !checkText(name, openid, 4)) {
            throw new BusinessException(400, "商品名称包含违规内容，请修改后重试");
        }
        if (description != null && !checkText(description, openid, 4)) {
            throw new BusinessException(400, "商品描述包含违规内容，请修改后重试");
        }
    }
}
