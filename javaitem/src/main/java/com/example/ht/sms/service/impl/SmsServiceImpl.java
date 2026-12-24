package com.example.ht.sms.service.impl;

import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.sms.config.SmsProperties;
import com.example.ht.sms.entity.SmsLog;
import com.example.ht.sms.entity.VerificationCode;
import com.example.ht.sms.mapper.SmsLogMapper;
import com.example.ht.sms.mapper.VerificationCodeMapper;
import com.example.ht.sms.provider.AliyunSmsProvider;
import com.example.ht.sms.provider.SmsProvider;
import com.example.ht.sms.provider.TencentSmsProvider;
import com.example.ht.sms.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * 短信服务实现
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsServiceImpl implements SmsService {

    private final SmsProperties smsProperties;
    private final SmsLogMapper smsLogMapper;
    private final VerificationCodeMapper verificationCodeMapper;
    private final StringRedisTemplate redisTemplate;

    private static final String REDIS_CODE_PREFIX = "sms:code:";
    private static final String REDIS_LIMIT_PREFIX = "sms:limit:";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendVerifyCode(String phone, String codeType) {
        log.info("发送验证码: phone={}, type={}", phone, codeType);

        // 检查是否启用短信服务
        if (!smsProperties.getEnabled()) {
            log.warn("短信服务未启用，使用Mock验证码");
            return sendMockVerifyCode(phone, codeType);
        }

        // 检查频率限制
        String rateLimitMessage = getRateLimitExceededMessage(phone, codeType);
        if (rateLimitMessage != null) {
            throw new BusinessException(ErrorCode.RATE_LIMIT_EXCEEDED, rateLimitMessage);
        }

        // 生成验证码
        String code = generateCode();
        
        // 保存到数据库
        VerificationCode verificationCode = new VerificationCode();
        verificationCode.setPhone(phone);
        verificationCode.setCode(code);
        verificationCode.setCodeType(codeType);
        verificationCode.setStatus(VerificationCode.STATUS_UNUSED);
        verificationCode.setExpireTime(LocalDateTime.now().plusSeconds(smsProperties.getCodeExpireSeconds()));
        verificationCodeMapper.insert(verificationCode);

        // 保存到Redis
        String redisKey = REDIS_CODE_PREFIX + phone + ":" + codeType;
        redisTemplate.opsForValue().set(redisKey, code, 
                smsProperties.getCodeExpireSeconds(), TimeUnit.SECONDS);

        // 发送短信
        Map<String, String> params = new HashMap<>();
        params.put("code", code);

        String templateId = smsProperties.getTemplateCodeByType(codeType);
        if (templateId == null || templateId.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "未配置短信模板: " + codeType);
        }

        boolean success = sendSms(phone, templateId, params);

        // 记录发送日志
        saveSmsLog(phone, "验证码：" + code, SmsLog.TYPE_VERIFY_CODE,
                templateId, params, success, null);

        return success;
    }

    @Override
    public boolean verifyCode(String phone, String code, String codeType) {
        log.info("验证验证码: phone={}, code={}, type={}", phone, code, codeType);

        // 从Redis验证
        String redisKey = REDIS_CODE_PREFIX + phone + ":" + codeType;
        String cachedCode = redisTemplate.opsForValue().get(redisKey);
        
        if (cachedCode != null && cachedCode.equals(code)) {
            // 验证成功，不删除验证码（允许重复使用直到过期）
            return true;
        }

        // 从数据库验证（Redis缓存失效的情况）
        VerificationCode dbCode = verificationCodeMapper.selectValidCode(phone, code, codeType);
        if (dbCode != null && dbCode.getExpireTime().isAfter(LocalDateTime.now())) {
            return true;
        }

        return false;
    }

    @Override
    public boolean sendOrderNotify(String phone, String orderNo, String productName) {
        log.info("发送订单通知: phone={}, orderNo={}", phone, orderNo);

        if (!smsProperties.getEnabled()) {
            log.info("短信服务未启用，跳过发送");
            return false;
        }

        Map<String, String> params = new HashMap<>();
        params.put("orderNo", orderNo);
        params.put("productName", productName);

        boolean success = sendSms(phone, smsProperties.getTemplateCodeOrder(), params);
        
        saveSmsLog(phone, "订单通知", SmsLog.TYPE_ORDER_NOTIFY, 
                smsProperties.getTemplateCodeOrder(), params, success, null);

        return success;
    }

    @Override
    public boolean sendVipExpireNotify(String phone, Integer expireDays) {
        log.info("发送会员到期提醒: phone={}, expireDays={}", phone, expireDays);

        if (!smsProperties.getEnabled()) {
            log.info("短信服务未启用，跳过发送");
            return false;
        }

        Map<String, String> params = new HashMap<>();
        params.put("days", String.valueOf(expireDays));

        boolean success = sendSms(phone, smsProperties.getTemplateCodeVipExpire(), params);
        
        saveSmsLog(phone, "会员到期提醒", SmsLog.TYPE_VIP_EXPIRE, 
                smsProperties.getTemplateCodeVipExpire(), params, success, null);

        return success;
    }

    @Override
    public boolean sendSms(String phone, String templateId, Map<String, String> params) {
        try {
            SmsProvider provider = getSmsProvider();
            return provider.send(phone, templateId, params);
        } catch (Exception e) {
            log.error("短信发送失败: phone={}, error={}", phone, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean checkRateLimit(String phone, String codeType) {
        return getRateLimitExceededMessage(phone, codeType) == null;
    }

    private String getRateLimitExceededMessage(String phone, String codeType) {
        long currentTime = System.currentTimeMillis();
        String normalizedType = normalizeCodeType(codeType);

        // 检查每分钟限制
        String minuteKey = REDIS_LIMIT_PREFIX + "minute:" + phone + ":" + normalizedType + ":" + (currentTime / 60000);
        Long minuteCount = redisTemplate.opsForValue().increment(minuteKey);
        redisTemplate.expire(minuteKey, 1, TimeUnit.MINUTES);

        if (minuteCount > smsProperties.getMaxSendPerMinute()) {
            log.warn("短信发送超过每分钟限制: phone={}, type={}, count={}", phone, normalizedType, minuteCount);
            return "请求过于频繁：当前操作每分钟最多发送 " + smsProperties.getMaxSendPerMinute() + " 次";
        }

        // 检查每小时限制
        String hourKey = REDIS_LIMIT_PREFIX + "hour:" + phone + ":" + normalizedType + ":" + (currentTime / 3600000);
        Long hourCount = redisTemplate.opsForValue().increment(hourKey);
        redisTemplate.expire(hourKey, 1, TimeUnit.HOURS);

        if (hourCount > smsProperties.getMaxSendPerHour()) {
            log.warn("短信发送超过每小时限制: phone={}, type={}, count={}", phone, normalizedType, hourCount);
            return "请求过于频繁：当前操作每小时最多发送 " + smsProperties.getMaxSendPerHour() + " 次";
        }

        // 检查每天限制
        String dayKey = REDIS_LIMIT_PREFIX + "day:" + phone + ":" + normalizedType + ":" + (currentTime / 86400000);
        Long dayCount = redisTemplate.opsForValue().increment(dayKey);
        redisTemplate.expire(dayKey, 1, TimeUnit.DAYS);

        if (dayCount > smsProperties.getMaxSendPerDay()) {
            log.warn("短信发送超过每天限制: phone={}, type={}, count={}", phone, normalizedType, dayCount);
            return "请求过于频繁：当前操作每天最多发送 " + smsProperties.getMaxSendPerDay() + " 次";
        }

        return null;
    }

    // ======== 私有方法 ========

    /**
     * 获取短信服务商
     */
    private SmsProvider getSmsProvider() {
        String provider = smsProperties.getProvider();
        
        if ("aliyun".equalsIgnoreCase(provider)) {
            return new AliyunSmsProvider(smsProperties);
        } else if ("tencent".equalsIgnoreCase(provider)) {
            return new TencentSmsProvider(smsProperties);
        } else {
            throw new BusinessException(ErrorCode.ERROR, "不支持的短信服务商: " + provider);
        }
    }

    /**
     * 生成验证码
     */
    private String generateCode() {
        int length = smsProperties.getCodeLength();
        Random random = new Random();
        StringBuilder code = new StringBuilder();
        
        for (int i = 0; i < length; i++) {
            code.append(random.nextInt(10));
        }
        
        return code.toString();
    }

    private String normalizeCodeType(String codeType) {
        if (codeType == null || codeType.trim().isEmpty()) {
            return "DEFAULT";
        }
        return codeType.trim().toUpperCase();
    }

    /**
     * 保存短信日志
     */
    private void saveSmsLog(String phone, String content, String smsType, 
                           String templateId, Map<String, String> params, 
                           boolean success, String errorMsg) {
        try {
            SmsLog log = new SmsLog();
            log.setPhone(phone);
            log.setContent(content);
            log.setSmsType(smsType);
            log.setTemplateId(templateId);
            log.setTemplateParams(params != null ? params.toString() : null);
            log.setSendStatus(success ? SmsLog.STATUS_SUCCESS : SmsLog.STATUS_FAILED);
            log.setErrorMsg(errorMsg);
            
            smsLogMapper.insert(log);
        } catch (Exception e) {
            log.error("保存短信日志失败", e);
        }
    }

    /**
     * 发送Mock验证码（开发环境）
     */
    private boolean sendMockVerifyCode(String phone, String codeType) {
        // 生成固定验证码：123456
        String code = "123456";
        
        // 保存到Redis
        String redisKey = REDIS_CODE_PREFIX + phone + ":" + codeType;
        redisTemplate.opsForValue().set(redisKey, code, 
                smsProperties.getCodeExpireSeconds(), TimeUnit.SECONDS);

        log.info("Mock验证码已生成: phone={}, code={}", phone, code);
        return true;
    }
}
