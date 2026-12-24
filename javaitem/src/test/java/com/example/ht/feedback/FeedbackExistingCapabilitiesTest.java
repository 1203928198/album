package com.example.ht.feedback;

import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.security.AdminOnlineSessionService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserRegistrationService;
import com.example.ht.user.service.impl.WxAuthServiceImpl;
import com.example.ht.util.DiceBearUtil;
import com.example.ht.util.JwtUtil;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackExistingCapabilitiesTest {
    @Test void actualPhoneRegistrationAssignsStableAvatarAndPreservesIdentity() {
        UserMapper mapper=mock(UserMapper.class);UserRegistrationService registration=mock(UserRegistrationService.class);
        DiceBearUtil avatars=new DiceBearUtil();ReflectionTestUtils.setField(avatars,"baseUrl","https://avatar.example.test");
        when(registration.createOrFind(any(User.class))).thenAnswer(call->{User user=call.getArgument(0);user.setId(91L);return user;});
        WxAuthServiceImpl auth=new WxAuthServiceImpl(null,null,null,mapper,registration,new BCryptPasswordEncoder(),null,null,avatars);
        User user=ReflectionTestUtils.invokeMethod(auth,"registerNewUserByPhone","13800000001");
        assertEquals("13800000001",user.getPhone());assertEquals("用户_0001",user.getNickname());assertEquals(avatars.userAvatar("13800000001"),user.getAvatarUrl());assertTrue(user.getAvatarUrl().startsWith("https://avatar.example.test/10.x/"));assertTrue(user.getAvatarUrl().contains("/png?size=128&seed="));assertNotNull(user.getPassword());verify(registration).createOrFind(user);
    }
    @Test @SuppressWarnings("unchecked") void adminDurationChangesNewTokensOnlyAndDoesNotChangeRegularUserDuration() {
        SystemConfigService config=mock(SystemConfigService.class);ObjectProvider<SystemConfigService> provider=mock(ObjectProvider.class);when(provider.getIfAvailable()).thenReturn(config);
        JwtUtil jwt=new JwtUtil();String secret="feedback-existing-capabilities-test-signing-secret";
        ReflectionTestUtils.setField(jwt,"secret",secret);ReflectionTestUtils.setField(jwt,"expiration",3600000L);ReflectionTestUtils.setField(jwt,"adminExpiration",86400000L);ReflectionTestUtils.setField(jwt,"systemConfigServiceProvider",provider);
        when(config.getConfigValueByKey(JwtUtil.ADMIN_LOGIN_EXPIRE_CONFIG_KEY)).thenReturn("600000");String old=jwt.generateAdminToken("7","7");
        when(config.getConfigValueByKey(JwtUtil.ADMIN_LOGIN_EXPIRE_CONFIG_KEY)).thenReturn("1200000");String next=jwt.generateAdminToken("7","7");
        assertEquals(600000,tokenDuration(old,secret));assertEquals(1200000,tokenDuration(next,secret));assertEquals(600000,tokenDuration(old,secret));assertEquals(3600000,tokenDuration(jwt.generateToken("wx7","7"),secret));
        when(config.getConfigValueByKey(JwtUtil.ADMIN_LOGIN_EXPIRE_CONFIG_KEY)).thenReturn("0");assertEquals(JwtUtil.DEFAULT_ADMIN_LOGIN_EXPIRE_MS,jwt.resolveAdminLoginExpireMs());
        when(config.getConfigValueByKey(JwtUtil.ADMIN_LOGIN_EXPIRE_CONFIG_KEY)).thenReturn("bad");assertEquals(86400000,jwt.resolveAdminLoginExpireMs());
    }
    private long tokenDuration(String token,String secret) {io.jsonwebtoken.Claims claims=Jwts.parser().setSigningKey(secret).parseClaimsJws(token).getBody();return claims.getExpiration().getTime()-claims.getIssuedAt().getTime();}
    @Test @SuppressWarnings("unchecked") void onlineViewAggregatesDevicesAndKickRevokesOnlyTheSelectedOtherSession() {
        JdbcTemplate db=mock(JdbcTemplate.class);AdminOnlineSessionService service=new AdminOnlineSessionService(db);
        Map<String,Object> a=new LinkedHashMap<>();a.put("id",1L);a.put("adminId",7);a.put("userName","admin7");a.put("ipAddress","test-device-1");
        Map<String,Object> b=new LinkedHashMap<>(a);b.put("id",2L);b.put("ipAddress","test-device-2");when(db.queryForList(anyString())).thenReturn(Arrays.asList(a,b));
        List<Map<String,Object>> people=service.listOnlineSessions();assertEquals(1,people.size());assertEquals(2,people.get(0).get("sessionCount"));assertEquals(2,((List<?>)people.get(0).get("sessions")).size());
        String mine="current-token", other="other-device-token";String hash=ReflectionTestUtils.invokeMethod(service,"hash",other);
        Map<String,Object> row=new HashMap<>();row.put("token_hash",hash);row.put("admin_id",7);when(db.queryForList(anyString(),eq(2L))).thenReturn(Collections.singletonList(row));when(db.update(anyString(),eq(2L))).thenReturn(1);
        assertTrue(service.kick(2L,7L,mine));assertTrue(service.isRevoked(other));assertFalse(service.isRevoked(mine));
        row.put("token_hash",ReflectionTestUtils.invokeMethod(service,"hash",mine));assertThrows(BusinessException.class,()->service.kick(2L,7L,mine));
    }
}
