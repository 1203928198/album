package com.example.ht.security;

import com.example.ht.util.JwtUtil;
import com.example.ht.user.service.UserSessionVersionService;
import com.example.ht.websocket.AuthChannelInterceptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackSessionAndPublicAccessTest {
    @AfterEach void clear() {SecurityContextHolder.clearContext();}
    @Test @SuppressWarnings("unchecked") void publicRequestsUseVerifiedOptionalIdentityAndIgnoreInvalidTokens() throws Exception {
        ObjectProvider<JwtUtil> jwtProvider=mock(ObjectProvider.class);ObjectProvider<TokenBlacklistService> blacklistProvider=mock(ObjectProvider.class);JwtUtil jwt=mock(JwtUtil.class);when(jwtProvider.getIfAvailable()).thenReturn(jwt);
        when(jwt.validateToken("valid")).thenReturn(true);when(jwt.getUserIdFromToken("valid")).thenReturn("8");
        JwtAuthenticationFilter filter=new JwtAuthenticationFilter(jwtProvider,blacklistProvider);
        MockHttpServletRequest request=new MockHttpServletRequest("GET","/api/public/shop/test/products");request.addHeader("Authorization","Bearer valid");filter.doFilter(request,new MockHttpServletResponse(),new MockFilterChain());assertEquals(8L,SecurityUserUtil.currentUserIdOrNull());
        SecurityContextHolder.clearContext();request=new MockHttpServletRequest("GET","/api/public/shop/test/products");request.addHeader("Authorization","Bearer invalid");filter.doFilter(request,new MockHttpServletResponse(),new MockFilterChain());assertNull(SecurityUserUtil.currentUserIdOrNull());
    }
    @Test @SuppressWarnings("unchecked") void resetSessionVersionRejectsStompSendAndDeliveryForAnAlreadyConnectedSession() {
        JwtUtil jwt=new JwtUtil();ReflectionTestUtils.setField(jwt,"secret","feedback-session-test-signing-secret-64-characters-long-for-hs256");ReflectionTestUtils.setField(jwt,"expiration",3600000L);
        UserSessionVersionService versions=mock(UserSessionVersionService.class);ObjectProvider<UserSessionVersionService> provider=mock(ObjectProvider.class);when(provider.getIfAvailable()).thenReturn(versions);ReflectionTestUtils.setField(jwt,"sessionVersionProvider",provider);
        AtomicLong version=new AtomicLong(0);when(versions.currentVersion("7")).thenAnswer(call->version.get());String token=jwt.generateToken(null,"7");assertEquals(0,jwt.getUserSessionVersion(token));
        AuthChannelInterceptor interceptor=new AuthChannelInterceptor(jwt);StompHeaderAccessor connect=StompHeaderAccessor.create(StompCommand.CONNECT);connect.setSessionId("test-session");connect.setNativeHeader("Authorization","Bearer "+token);connect.setLeaveMutable(true);Message<byte[]> request=MessageBuilder.createMessage(new byte[0],connect.getMessageHeaders());assertNotNull(interceptor.preSend(request,null));
        Message<String> outbound=MessageBuilder.withPayload("private message").setHeader("simpSessionId","test-session").build();assertNotNull(interceptor.validateOutbound(outbound,null));version.incrementAndGet();assertNull(interceptor.validateOutbound(outbound,null));
        StompHeaderAccessor send=StompHeaderAccessor.create(StompCommand.SEND);send.setSessionId("test-session");send.setLeaveMutable(true);assertNull(interceptor.preSend(MessageBuilder.createMessage(new byte[0],send.getMessageHeaders()),null));
    }
}
