package com.example.ht.shopstat.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.util.AdminPermissionUtil;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AdminShopStatControllerTest {

    @Test
    void rebuildAllChecksAdminPermissionBeforeRebuilding() {
        ShopStatService shopStatService = mock(ShopStatService.class);
        AdminPermissionUtil adminPermissionUtil = mock(AdminPermissionUtil.class);
        AdminShopStatController controller =
                new AdminShopStatController(shopStatService, adminPermissionUtil);

        Result<Map<String, Object>> result = controller.rebuildAll();

        verify(adminPermissionUtil).checkAdminPermission("店铺统计全量重建");
        verify(shopStatService).rebuildAll();
        assertTrue(result.getSuccess());
        assertEquals(200, result.getCode());
    }

    @Test
    void rebuildAllDoesNotRunWithoutAdminPermission() {
        ShopStatService shopStatService = mock(ShopStatService.class);
        AdminPermissionUtil adminPermissionUtil = mock(AdminPermissionUtil.class);
        doThrow(new BusinessException(403, "权限不足，需要管理员权限"))
                .when(adminPermissionUtil)
                .checkAdminPermission("店铺统计全量重建");
        AdminShopStatController controller =
                new AdminShopStatController(shopStatService, adminPermissionUtil);

        assertThrows(BusinessException.class, controller::rebuildAll);
        verify(shopStatService, never()).rebuildAll();
    }
}
