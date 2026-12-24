package com.example.ht.security;

import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.service.AdminUserService;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminConsoleAuthenticationTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminTokenIsMarkedAndReceivesAdminAuthority() throws Exception {
        JwtUtil jwtUtil = jwtUtil();
        String token = jwtUtil.generateAdminToken("37", "37");

        assertTrue(jwtUtil.isAdminToken(token));

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                new FixedObjectProvider<>(jwtUtil), new FixedObjectProvider<TokenBlacklistService>(null));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/image-search-services");
        request.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertTrue(SecurityUserUtil.isBackofficeAdministrator());
        assertTrue(SecurityUserUtil.currentUserIdOrNull().equals(37L));
    }

    @Test
    void regularTokenCannotBecomeAdminEvenWhenIdsOverlap() {
        JwtUtil jwtUtil = jwtUtil();
        String token = jwtUtil.generateToken("37", "37");

        assertFalse(jwtUtil.isAdminToken(token));
    }

    @Test
    void permissionRequiresAdminTokenAndActiveAdminAccount() {
        AdministratorService administratorService = mock(AdministratorService.class);
        Administrator activeAdministrator = new Administrator();
        activeAdministrator.setId(37);
        activeAdministrator.setStatus(0);
        when(administratorService.getById(37L)).thenReturn(activeAdministrator);

        PermissionService permissionService = new PermissionService(
                mock(UserService.class), mock(AdminUserService.class), administratorService);

        UsernamePasswordAuthenticationToken adminAuthentication = new UsernamePasswordAuthenticationToken(
                "37", null,
                Collections.singletonList(new SimpleGrantedAuthority(SecurityUserUtil.ROLE_BACKOFFICE_ADMIN)));
        SecurityContextHolder.getContext().setAuthentication(adminAuthentication);
        assertTrue(permissionService.isAdmin(37L));
        assertTrue(permissionService.isAdmin(adminAuthentication));

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("37", null));
        assertFalse(permissionService.isAdmin(37L));

        activeAdministrator.setStatus(1);
        SecurityContextHolder.getContext().setAuthentication(adminAuthentication);
        assertFalse(permissionService.isAdmin(adminAuthentication));
    }

    private JwtUtil jwtUtil() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "admin-console-auth-test-secret");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 60_000L);
        ReflectionTestUtils.setField(jwtUtil, "adminExpiration", 60_000L);
        return jwtUtil;
    }

    private static final class FixedObjectProvider<T> implements org.springframework.beans.factory.ObjectProvider<T> {
        private final T value;

        private FixedObjectProvider(T value) {
            this.value = value;
        }

        @Override
        public T getObject(Object... args) {
            return value;
        }

        @Override
        public T getIfAvailable() {
            return value;
        }

        @Override
        public T getIfUnique() {
            return value;
        }

        @Override
        public T getObject() {
            return value;
        }
    }
}
