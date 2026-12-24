package com.example.ht.util;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.CircleCaptcha;
import cn.hutool.core.lang.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 验证码工具类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Component
public class CaptchaGenerator {

    private static final String CAPTCHA_PREFIX = "captcha:";
    private static final int CAPTCHA_EXPIRE_TIME = 5; // 5分钟过期

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 生成验证码
     *
     * @return 包含uuid和base64图片的Map
     */
    public Map<String, String> generateCaptcha() {
        try {
            // 生成圆圈干扰验证码，宽150，高40，验证码长度4，干扰线20条
            CircleCaptcha captcha = CaptchaUtil.createCircleCaptcha(150, 40, 4, 20);

            // 获取验证码文本
            String code = captcha.getCode();

            // 生成UUID作为key
            String uuid = UUID.randomUUID().toString(true);

            // 存储到Redis，5分钟过期
            String key = CAPTCHA_PREFIX + uuid;
            stringRedisTemplate.opsForValue().set(key, code.toLowerCase(), CAPTCHA_EXPIRE_TIME, TimeUnit.MINUTES);

            log.debug("生成验证码成功, uuid: {}, code: {}", uuid, code);

            // 返回结果
            Map<String, String> result = new HashMap<>();
            result.put("uuid", uuid);
            result.put("img", captcha.getImageBase64Data()); // 返回base64编码的图片

            return result;
        } catch (Exception e) {
            log.error("生成验证码失败", e);
            throw new RuntimeException("生成验证码失败: " + e.getMessage());
        }
    }

    /**
     * 验证验证码
     *
     * @param uuid 验证码唯一标识
     * @param code 用户输入的验证码
     * @return 验证是否通过
     */
    public boolean verifyCaptcha(String uuid, String code) {
        try {
            if (uuid == null || code == null) {
                log.warn("验证码验证失败：参数为空");
                return false;
            }

            String key = CAPTCHA_PREFIX + uuid;
            String storedCode = stringRedisTemplate.opsForValue().get(key);

            if (storedCode == null) {
                log.warn("验证码验证失败：验证码不存在或已过期, uuid: {}", uuid);
                return false;
            }

            // 验证通过后删除验证码（一次性使用）
            boolean isValid = storedCode.equalsIgnoreCase(code);
            if (isValid) {
                stringRedisTemplate.delete(key);
                log.debug("验证码验证成功, uuid: {}", uuid);
            } else {
                log.warn("验证码验证失败：验证码不匹配, uuid: {}, expected: {}, actual: {}",
                        uuid, storedCode, code);
            }

            return isValid;
        } catch (Exception e) {
            log.error("验证验证码异常, uuid: {}, code: {}", uuid, code, e);
            return false;
        }
    }
}
