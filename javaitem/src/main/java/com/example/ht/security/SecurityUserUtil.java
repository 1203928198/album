package com.example.ht.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUserUtil {
    public static final String ROLE_BACKOFFICE_ADMIN = "ROLE_BACKOFFICE_ADMIN";

    private SecurityUserUtil() {}

    public static Long currentUserIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return null;
        Object p = auth.getPrincipal();
        if (p instanceof Long) return (Long) p;
        try { return Long.parseLong(String.valueOf(p)); } catch (Exception e) { return null; }
    }

    public static boolean isBackofficeAdministrator() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities() == null) {
            return false;
        }
        for (GrantedAuthority authority : auth.getAuthorities()) {
            if (authority != null && ROLE_BACKOFFICE_ADMIN.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
