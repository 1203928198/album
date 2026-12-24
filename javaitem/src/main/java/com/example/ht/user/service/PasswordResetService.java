package com.example.ht.user.service;

import com.example.ht.exception.BusinessException;
import com.example.ht.sms.config.SmsProperties;
import com.example.ht.sms.entity.VerificationCode;
import com.example.ht.sms.mapper.VerificationCodeMapper;
import com.example.ht.sms.service.SmsService;
import com.example.ht.user.dto.PasswordResetRequest;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {
    private final UserMapper users;
    private final VerificationCodeMapper codes;
    private final SmsService sms;
    private final SmsProperties smsProperties;
    private final PasswordEncoder encoder;
    private final StringRedisTemplate redis;

    public void sendCode(String phone, String address) {
        if (phone == null || !phone.matches("^1[3-9][0-9]{9}$")) throw new BusinessException(400, "请输入正确的手机号");
        limit("reset:send:ip:" + address, 20, 3600);
        if (!Boolean.TRUE.equals(smsProperties.getEnabled())) throw new BusinessException(503, "短信服务暂不可用，请稍后重试");
        // Keep the same response for unregistered numbers.
        if (users.selectByPhone(phone) == null) return;
        if (!sms.sendVerifyCode(phone, VerificationCode.TYPE_RESET_PWD)) throw new BusinessException(503, "短信发送失败，请稍后重试");
    }

    @Transactional(rollbackFor = Exception.class)
    public Long reset(PasswordResetRequest request) {
        String phone = request.getPhone(), code = request.getCode(), password = request.getNewPassword();
        if (phone == null || !phone.matches("^1[3-9][0-9]{9}$") || code == null || !code.matches("^[0-9]{6}$")
                || password == null || password.length() < 6 || password.length() > 20)
            throw new BusinessException(400, "手机号、验证码或新密码格式不正确");
        limit("reset:attempt:" + phone, 5, 600);
        User user = users.selectByPhoneForUpdate(phone);
        VerificationCode latest = codes.selectLatestResetCodeForUpdate(phone);
        if (user == null || isAdministrativeAccount(user) || !Integer.valueOf(1).equals(user.getStatus()) || latest == null
                || !VerificationCode.STATUS_UNUSED.equals(latest.getStatus())
                || latest.getExpireTime() == null || !latest.getExpireTime().isAfter(LocalDateTime.now())
                || latest.getCode() == null || !MessageDigest.isEqual(latest.getCode().getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8)))
            throw new BusinessException(400, "验证码错误、已使用或已过期");
        if (codes.consumeResetCode(latest.getId()) != 1) throw new BusinessException(409, "验证码已使用，请重新获取");
        if (users.resetPasswordAndRevokeSessions(user.getId(), encoder.encode(password)) != 1)
            throw new BusinessException(409, "账号状态已变化，请重试");
        Runnable clear = () -> {
            try { redis.delete("sms:code:" + phone + ":" + VerificationCode.TYPE_RESET_PWD); redis.delete("reset:attempt:" + phone); }
            catch (RuntimeException ignored) { log.warn("密码已重置，验证码缓存清理暂未完成"); }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { clear.run(); }
            });
        } else clear.run();
        return user.getId();
    }

    private void limit(String key, int maximum, int seconds) {
        Long count = redis.opsForValue().increment(key);
        if (count == null) throw new BusinessException(503, "服务繁忙，请稍后重试");
        if (count == 1L) redis.expire(key, seconds, TimeUnit.SECONDS);
        if (count > maximum) throw new BusinessException(429, "操作过于频繁，请稍后重试");
    }

    private boolean isAdministrativeAccount(User user) {
        String name = user.getUsername();
        return name != null && java.util.Arrays.asList("admin","root","administrator").contains(name.trim().toLowerCase(java.util.Locale.ROOT));
    }
}
