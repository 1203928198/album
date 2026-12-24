package com.example.ht.user;

import com.example.ht.exception.BusinessException;
import com.example.ht.sms.config.SmsProperties;
import com.example.ht.sms.entity.VerificationCode;
import com.example.ht.sms.mapper.VerificationCodeMapper;
import com.example.ht.sms.service.SmsService;
import com.example.ht.user.dto.PasswordResetRequest;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.*;
import com.example.ht.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PasswordRecoveryTest {
    UserMapper users; VerificationCodeMapper codes; SmsService sms; SmsProperties settings; StringRedisTemplate redis; ValueOperations<String,String> values;
    PasswordResetService service; PasswordResetRequest request; VerificationCode code; BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    @BeforeEach @SuppressWarnings("unchecked") void setup() {
        users=mock(UserMapper.class);codes=mock(VerificationCodeMapper.class);sms=mock(SmsService.class);settings=mock(SmsProperties.class);redis=mock(StringRedisTemplate.class);values=mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);when(values.increment(anyString())).thenReturn(1L);when(settings.getEnabled()).thenReturn(true);
        service=new PasswordResetService(users,codes,sms,settings,encoder,redis);
        request=new PasswordResetRequest();request.setPhone("13800000001");request.setCode("123456");request.setNewPassword("new-secret-12");
        User user=new User();user.setId(7L);user.setStatus(1);when(users.selectByPhoneForUpdate(request.getPhone())).thenReturn(user);
        code=new VerificationCode();code.setId(4L);code.setCode("123456");code.setStatus(0);code.setExpireTime(LocalDateTime.now().plusMinutes(5));when(codes.selectLatestResetCodeForUpdate(request.getPhone())).thenReturn(code);
        when(codes.consumeResetCode(4L)).thenReturn(1);when(users.resetPasswordAndRevokeSessions(eq(7L),anyString())).thenReturn(1);
    }
    @Test void resetConsumesDedicatedCodeHashesPasswordAndRevokesSessionsTogether() {
        assertEquals(7L,service.reset(request));
        org.mockito.ArgumentCaptor<String> encoded=org.mockito.ArgumentCaptor.forClass(String.class);verify(users).resetPasswordAndRevokeSessions(eq(7L),encoded.capture());
        assertNotEquals(request.getNewPassword(),encoded.getValue());assertTrue(encoder.matches(request.getNewPassword(),encoded.getValue()));verify(codes).consumeResetCode(4L);verify(sms,never()).verifyCode(anyString(),anyString(),anyString());
    }
    @Test void wrongCodeCannotWritePasswordOrConsumeCode() {
        request.setCode("999999");assertThrows(BusinessException.class,()->service.reset(request));verify(users,never()).resetPasswordAndRevokeSessions(anyLong(),anyString());verify(codes,never()).consumeResetCode(anyLong());
    }
    @Test void usedAndExpiredCodesCannotBeReplayedOrFallBackToOlderCodes() {
        code.setStatus(1);assertThrows(BusinessException.class,()->service.reset(request));code.setStatus(0);code.setExpireTime(LocalDateTime.now().minusMinutes(1));assertThrows(BusinessException.class,()->service.reset(request));verify(users,never()).resetPasswordAndRevokeSessions(anyLong(),anyString());
    }
    @Test void concurrentConsumptionFailureCannotChangePassword() {
        when(codes.consumeResetCode(4L)).thenReturn(0);assertThrows(BusinessException.class,()->service.reset(request));verify(users,never()).resetPasswordAndRevokeSessions(anyLong(),anyString());
    }
    @Test void recoveryDoesNotAcceptLoginBypassStringsAndLimitsGuessing() {
        request.setCode("GRACE");assertThrows(BusinessException.class,()->service.reset(request));request.setCode("123456");when(values.increment(anyString())).thenReturn(6L);assertThrows(BusinessException.class,()->service.reset(request));verify(users,never()).selectByPhoneForUpdate(anyString());
    }
    @Test void disabledSmsNeverSendsMockRecoveryCodes() {
        when(settings.getEnabled()).thenReturn(false);assertThrows(BusinessException.class,()->service.sendCode(request.getPhone(),"127.0.0.1"));verifyNoInteractions(sms);
    }
    @Test void unregisteredPhoneHasTheSameSuccessfulSendResponseWithoutCreatingAnAccount() {
        assertDoesNotThrow(()->service.sendCode(request.getPhone(),"127.0.0.1"));verifyNoInteractions(sms);verify(users,never()).insert(any(User.class));
    }
    @Test void sendUsesRecoverySceneAndExistingPasswordTemplate() {
        when(users.selectByPhone(request.getPhone())).thenReturn(new User());when(sms.sendVerifyCode(request.getPhone(),"RESET_PWD")).thenReturn(true);
        service.sendCode(request.getPhone(),"127.0.0.1");verify(sms).sendVerifyCode(request.getPhone(),"RESET_PWD");
        SmsProperties props=mock(SmsProperties.class,CALLS_REAL_METHODS);when(props.getTemplateCodePwd()).thenReturn("configured-password-template");assertEquals("configured-password-template",props.getTemplateCodeByType("RESET_PWD"));
    }
    @Test @SuppressWarnings("unchecked") void resetVersionInvalidatesOldTokensAndNewLoginWorksWithoutAffectingAdminTokens() {
        JwtUtil jwt=new JwtUtil();ReflectionTestUtils.setField(jwt,"secret","feedback-batch-one-test-signing-secret-64-characters-long-for-hs256");ReflectionTestUtils.setField(jwt,"expiration",3600000L);
        UserSessionVersionService versions=mock(UserSessionVersionService.class);ObjectProvider<UserSessionVersionService> provider=mock(ObjectProvider.class);when(provider.getIfAvailable()).thenReturn(versions);ReflectionTestUtils.setField(jwt,"sessionVersionProvider",provider);
        AtomicLong version=new AtomicLong(0);when(versions.currentVersion("7")).thenAnswer(call->version.get());
        String old=jwt.generateToken(null,"7");assertTrue(jwt.validateToken(old));version.incrementAndGet();assertFalse(jwt.validateToken(old));assertFalse(jwt.validateTokenWithDetails(old).isValid());assertThrows(IllegalArgumentException.class,()->jwt.getUserIdFromToken(old));
        String fresh=jwt.generateToken(null,"7");assertTrue(jwt.validateToken(fresh));assertEquals("7",jwt.getUserIdFromToken(fresh));
        String admin=jwt.generateAdminToken("admin","7");version.incrementAndGet();assertTrue(jwt.validateToken(admin));
    }
}
