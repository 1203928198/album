package com.example.ht.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminPathPermissionInterceptorTest {
    @Test
    void mapsAllAdminAreasToBackendPermissionCodes() {
        assertEquals(PermissionService.PERM_DASHBOARD_OVERVIEW,
                AdminPathPermissionInterceptor.permissionFor("/admin/statistics/dashboard"));
        assertEquals(PermissionService.PERM_USER_LIST,
                AdminPathPermissionInterceptor.permissionFor("/admin/user/list"));
        assertEquals(PermissionService.PERM_IMAGE_SEARCH_STATS,
                AdminPathPermissionInterceptor.permissionFor("/admin/image-search-services/sync"));
        assertEquals(PermissionService.PERM_ORDER_LIST,
                AdminPathPermissionInterceptor.permissionFor("/admin/order/list"));
        assertEquals(PermissionService.PERM_FINANCE_PAYMENT_INFO,
                AdminPathPermissionInterceptor.permissionFor("/admin/payment-info/list"));
        assertEquals(PermissionService.PERM_ADMIN_ACCOUNTS,
                AdminPathPermissionInterceptor.permissionFor("/administrator/list"));
        assertEquals(PermissionService.PERM_SYSTEM_SETTINGS,
                AdminPathPermissionInterceptor.permissionFor("/admin/system-config/list"));
    }
}
