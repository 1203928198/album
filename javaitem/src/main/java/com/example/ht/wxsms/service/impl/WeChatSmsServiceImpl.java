package com.example.ht.wxsms.service.impl;

import com.example.ht.wxsms.config.WeChatSmsProperties;
import com.example.ht.wxsms.service.WeChatSmsService;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import com.tencentcloudapi.sms.v20210111.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeChatSmsServiceImpl implements WeChatSmsService {

    private final WeChatSmsProperties properties;
    private final StringRedisTemplate redisTemplate;

    // Redis Key前缀
    private static final String REDIS_CODE_KEY = "sms:wechat:code:";
    private static final String REDIS_RATE_LIMIT_KEY = "sms:wechat:rate:";

    @Override
    public boolean sendVerifyCode(String phone, String codeType) {
        try {
            log.info("微信短信发送验证码: phone={}, type={}", phone, codeType);

            // 1. 检查频率限制
            if (!checkRateLimit(phone, codeType)) {
                log.warn("频率限制: phone={}", phone);
                return false;
            }

            // 2. 检查是否启用
            if (!properties.isEnabled()) {
                log.warn("微信短信服务未启用");
                return false;
            }

            // 3. 生成验证码
            String code;
            if (properties.isTestMode()) {
                // 测试模式：使用固定验证码
                code = properties.getTestCode();
                log.info("测试模式: 使用固定验证码 {}", code);
            } else {
                // 生产模式：生成随机验证码
                code = generateCode();
            }

            // 4. 保存到Redis（5分钟有效期）
            String redisKey = REDIS_CODE_KEY + phone + ":" + codeType;
            redisTemplate.opsForValue().set(
                    redisKey,
                    code,
                    properties.getCodeExpireMinutes(),
                    TimeUnit.MINUTES
            );

            log.info("验证码已保存到Redis: phone={}, code={}, expire={}分钟",
                    phone, code, properties.getCodeExpireMinutes());

            // 5. 记录发送频率
            recordRateLimit(phone, codeType);

            // 6. 发送短信（测试模式下仅记录日志）
            if (properties.isTestMode()) {
                log.info("[测试模式] 短信已模拟发送到 {}: {}", phone, code);
                return true;
            } else {
                return sendTencentSms(phone, code, codeType);
            }

        } catch (Exception e) {
            log.error("微信短信发送失败", e);
            return false;
        }
    }

    @Override
    public boolean verifyCode(String phone, String code, String codeType) {
        try {
            log.info("验证验证码: phone={}, code={}, type={}", phone, code, codeType);

            // 从Redis获取验证码
            String redisKey = REDIS_CODE_KEY + phone + ":" + codeType;
            String storedCode = redisTemplate.opsForValue().get(redisKey);

            if (storedCode == null) {
                log.warn("验证码不存在或已过期");
                return false;
            }

            // 验证码比对
            if (storedCode.equalsIgnoreCase(code)) {
                // 验证成功，不删除验证码（允许重复使用直到过期）
                log.info("验证码验证成功: phone={}", phone);
                return true;
            }

            log.warn("验证码不匹配: phone={}, 输入={}, 存储={}", phone, code, storedCode);
            return false;

        } catch (Exception e) {
            log.error("验证码验证失败", e);
            return false;
        }
    }

    // ============ 私有方法 ============

    /**
     * 发送腾讯云短信（正式环境使用）
     */
    // 修改Service中的发送短信方法
    private boolean sendTencentSms(String phone, String code, String codeType) {
        try {
            // 检查必要参数
            if (!validateConfig()) {
                log.error("短信配置不完整，无法发送");
                return false;
            }

            // 1. 初始化凭证和客户端
            Credential cred = new Credential(
                    properties.getSecretId(),
                    properties.getSecretKey()
            );

            // 2. 实例化一个http选项
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint(properties.getEndpoint());

            // 3. 实例化一个client选项
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);

            // 4. 实例化要请求产品的client对象
            SmsClient client = new SmsClient(cred, properties.getRegion(), clientProfile);

            // 5. 实例化一个请求对象
            SendSmsRequest req = new SendSmsRequest();

            // 6. 设置参数
            // 手机号格式：+86手机号
            String[] phoneNumberSet = {"+86" + phone};
            req.setPhoneNumberSet(phoneNumberSet);

            // SDK AppID
            req.setSmsSdkAppId(properties.getSdkAppId());

            // 短信签名
            req.setSignName(properties.getSignName());

            // 短信模板ID
            req.setTemplateId(resolveTemplateId(codeType));

            // 当前验证码模板均为单占位符模板，仅传验证码
            String[] templateParamSet = { code };
            req.setTemplateParamSet(templateParamSet);

            // 7. 发送短信
            SendSmsResponse resp = client.SendSms(req);

            // 8. 处理响应（根据最新SDK文档修正）
            com.tencentcloudapi.sms.v20210111.models.SendStatus[] sendStatusSet = resp.getSendStatusSet();
            if (sendStatusSet != null && sendStatusSet.length > 0) {
                String resultCode = sendStatusSet[0].getCode();
                if ("Ok".equalsIgnoreCase(resultCode)) {
                    log.info("微信短信发送成功: phone={}, SeriaNo={}",
                            phone, sendStatusSet[0].getSerialNo());
                    return true;
                } else {
                    log.error("微信短信发送失败: code={}, message={}",
                            resultCode, sendStatusSet[0].getMessage());
                    return false;
                }
            } else {
                log.error("短信发送响应异常: 无发送状态返回");
                return false;
            }

        } catch (TencentCloudSDKException e) {
            log.error("腾讯云短信SDK异常: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("发送短信异常", e);
            return false;
        }
    }

    /**
     * 检查短信配置是否完整
     */
    private boolean validateConfig() {
        if (properties.getSecretId() == null || properties.getSecretId().trim().isEmpty()) {
            log.error("SecretId未配置");
            return false;
        }
        if (properties.getSecretKey() == null || properties.getSecretKey().trim().isEmpty()) {
            log.error("SecretKey未配置");
            return false;
        }
        if (properties.getSdkAppId() == null || properties.getSdkAppId().trim().isEmpty()) {
            log.error("SDK AppID未配置");
            return false;
        }
        if (properties.getSignName() == null || properties.getSignName().trim().isEmpty()) {
            log.error("签名未配置");
            return false;
        }
        return true;
    }

    private String resolveTemplateId(String codeType) {
        if ("LOGIN".equals(codeType)) {
            return properties.getTemplateCodeLogin();
        }
        if ("CHANGE_PHONE".equals(codeType)) {
            return properties.getTemplateCodePhone();
        }
        if ("BIND_PHONE".equals(codeType)) {
            return properties.getTemplateCodeBindPhone();
        }
        if ("CHANGE_USERNAME".equals(codeType)) {
            return properties.getTemplateCodeAccount();
        }
        if ("CHANGE_PASSWORD".equals(codeType)) {
            return properties.getTemplateCodePwd();
        }
        return properties.getTemplateId();
    }

    /**
     * 生成验证码
     */
    private String generateCode() {
        Random random = new Random();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < properties.getCodeLength(); i++) {
            code.append(random.nextInt(10));
        }
        return code.toString();
    }

    /**
     * 检查频率限制
     */
    private boolean checkRateLimit(String phone, String codeType) {
        try {
            String minuteKey = REDIS_RATE_LIMIT_KEY + phone + ":" + codeType + ":minute";
            String hourKey = REDIS_RATE_LIMIT_KEY + phone + ":" + codeType + ":hour";
            String dayKey = REDIS_RATE_LIMIT_KEY + phone + ":" + codeType + ":day";

            // 检查每分钟限制
            Long minuteCount = redisTemplate.opsForValue().increment(minuteKey, 1);
            if (minuteCount != null && minuteCount == 1) {
                redisTemplate.expire(minuteKey, 1, TimeUnit.MINUTES);
            }
            if (minuteCount > properties.getRateLimitPerMinute()) {
                log.warn("超过每分钟频率限制: phone={}, count={}", phone, minuteCount);
                return false;
            }

            // 检查每小时限制
            Long hourCount = redisTemplate.opsForValue().increment(hourKey, 1);
            if (hourCount != null && hourCount == 1) {
                redisTemplate.expire(hourKey, 1, TimeUnit.HOURS);
            }
            if (hourCount > properties.getRateLimitPerHour()) {
                log.warn("超过每小时频率限制: phone={}, count={}", phone, hourCount);
                return false;
            }

            // 检查每天限制
            Long dayCount = redisTemplate.opsForValue().increment(dayKey, 1);
            if (dayCount != null && dayCount == 1) {
                redisTemplate.expire(dayKey, 1, TimeUnit.DAYS);
            }
            if (dayCount > properties.getRateLimitPerDay()) {
                log.warn("超过每天频率限制: phone={}, count={}", phone, dayCount);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("检查频率限制失败", e);
            return true; // 出错时放行
        }
    }

    /**
     * 记录发送频率
     */
    private void recordRateLimit(String phone, String codeType) {
        // 在checkRateLimit中已经记录，这里无需额外操作
    }

    @Override
    public boolean sendNotification(String phone, Map<String, String> templateParams, String templateType) {
        // 暂时不需要此功能
        return false;
    }

    @Override
    public boolean checkRateLimit(String phone) {
        // 兼容旧方法
        return checkRateLimit(phone, "default");
    }
}
