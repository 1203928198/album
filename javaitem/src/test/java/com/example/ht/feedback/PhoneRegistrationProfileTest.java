package com.example.ht.feedback;

import com.example.ht.dto.WxLoginResponse;
import com.example.ht.service.WithdrawalInstructionsService;
import com.example.ht.sms.service.SmsService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserRegistrationService;
import com.example.ht.user.service.impl.WxAuthServiceImpl;
import com.example.ht.util.DiceBearUtil;
import com.example.ht.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PhoneRegistrationProfileTest {
    private final UserMapper users = mock(UserMapper.class);
    private final UserRegistrationService registration = mock(UserRegistrationService.class);
    private final SmsService sms = mock(SmsService.class);
    private final JwtUtil jwt = mock(JwtUtil.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final WithdrawalInstructionsService withdrawals = mock(WithdrawalInstructionsService.class);

    private WxAuthServiceImpl service() {
        DiceBearUtil avatars = new DiceBearUtil();
        ReflectionTestUtils.setField(avatars, "baseUrl", "https://avatar.example.test");
        when(sms.verifyCode("13800000001", "123456", "LOGIN")).thenReturn(true);
        when(passwords.encode(anyString())).thenReturn("encoded");
        when(jwt.generateToken(any(), eq("91"))).thenReturn("test-token");
        return new WxAuthServiceImpl(withdrawals, null, jwt, users, registration, passwords, sms, null, avatars);
    }

    private User existing() {
        User user = new User();
        user.setId(91L); user.setStatus(1); user.setPhone("13800000001");
        user.setNickname("Existing"); user.setAvatarUrl("https://images.example.test/existing.png");
        user.setOpenid("openid-existing"); user.setUnionid("unionid-existing");
        return user;
    }

    @Test void newlyInsertedAccountReturnsDefaultAvatarAndExactJsonFlag() throws Exception {
        WxAuthServiceImpl auth = service();
        when(registration.createOrFind(any())).thenAnswer(call -> {
            User proposed = call.getArgument(0); proposed.setId(91L); return proposed;
        });
        WxLoginResponse response = auth.phoneQuickLogin("13800000001", "123456");
        assertTrue(response.getIsNewUser());
        assertTrue(response.getUser().getAvatarUrl().startsWith("https://avatar.example.test/10.x/"));
        assertTrue(response.getUser().getAvatarUrl().contains("/png?size=128&seed="));
        assertTrue(new ObjectMapper().findAndRegisterModules().valueToTree(response).path("isNewUser").asBoolean());
        verify(users, times(1)).selectByPhone("13800000001");
    }

    @Test void existingAccountKeepsItsAvatarNicknameAndWechatBinding() {
        WxAuthServiceImpl auth = service(); User user = existing();
        when(users.selectByPhone(user.getPhone())).thenReturn(user);
        WxLoginResponse response = auth.phoneQuickLogin(user.getPhone(), "123456");
        assertFalse(response.getIsNewUser());
        assertEquals(user.getAvatarUrl(), response.getUser().getAvatarUrl());
        assertEquals(user.getNickname(), response.getUser().getNickname());
        assertEquals(user.getOpenid(), response.getUser().getOpenid());
        assertEquals(user.getUnionid(), response.getUser().getUnionid());
        verifyNoInteractions(registration, passwords);
        verify(users, times(1)).selectByPhone(user.getPhone());
    }

    @Test void concurrentRegistrationReusingAnExistingAccountIsNotNew() {
        WxAuthServiceImpl auth = service(); User user = existing();
        when(registration.createOrFind(any())).thenReturn(user);
        WxLoginResponse response = auth.phoneQuickLogin(user.getPhone(), "123456");
        assertFalse(response.getIsNewUser());
        assertEquals(user.getAvatarUrl(), response.getUser().getAvatarUrl());
        assertEquals(user.getNickname(), response.getUser().getNickname());
        verify(users, times(1)).selectByPhone(user.getPhone());
    }

    @Test void otherLoginResponsesDefaultToNotNew() throws Exception {
        WxLoginResponse response = new WxLoginResponse();
        assertFalse(response.getIsNewUser());
        assertFalse(new ObjectMapper().valueToTree(response).path("isNewUser").asBoolean(true));
    }
}
