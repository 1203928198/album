package com.example.ht.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * DiceBear 头像工具类
 * <p>
 * 先走线上 API，后续自建 Docker 服务只需改配置 dicebear.base-url
 *
 * @author yezhouyuan
 * @since 2026-08-04
 */
@Component
public class DiceBearUtil {

    @Value("${dicebear.base-url:https://api.dicebear.com}")
    private String baseUrl;

    /**
     * 生成头像 URL
     *
     * @param seed  随机种子（通常是 userId、username 等）
     * @param style 头像风格
     */
    public String avatarUrl(String seed, AvStyle style) {
        try {
            // 小程序/App头像使用PNG，避免原生image对远程SVG支持不一致。
            return baseUrl.replaceAll("/+$", "") + "/10.x/" + style.getValue() + "/png?size=128&seed="
                    + URLEncoder.encode(seed, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    /** 用户默认头像 */
    public String userAvatar(Long userId) {
        return avatarUrl("user_" + userId, AvStyle.AVATAAARS);
    }

    /** 用户默认头像（使用昵称或 openid） */
    public String userAvatar(String nickname) {
        return avatarUrl(nickname, AvStyle.AVATAAARS);
    }

    /** 店铺头像 */
    public String shopAvatar(String shopName) {
        return avatarUrl(shopName, AvStyle.LORELEI);
    }

    /** 匿名/默认头像 */
    public String defaultAvatar() {
        return avatarUrl("guest", AvStyle.BOTTTS);
    }

    public enum AvStyle {
        INITIALS("initials"),       // 首字母
        LORELEI("lorelei"),         // 卡通
        BOTTTS("bottts"),           // 机器人
        ADVENTURER("adventurer"),   // 冒险者
        PIXEL_ART("pixel-art"),     // 像素
        IDENTICON("identicon"),     // 几何
        FUN_EMOJI("fun-emoji"),     // emoji
        MICAH("micah"),             // 水彩
        AVATAAARS("avataaars"),     // Avataaars
        BIG_SMILE("big-smile");     // 微笑

        private final String value;
        AvStyle(String value) { this.value = value; }
        public String getValue() { return value; }
    }
}
