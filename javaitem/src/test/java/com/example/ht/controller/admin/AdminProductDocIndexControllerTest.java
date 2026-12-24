package com.example.ht.controller.admin;

import com.example.ht.common.Result;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.security.PermissionService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AdminProductDocIndexControllerTest {

    @Test
    void rebuildAllIsDisabledBeforeServiceExecution() {
        ProductDocIndexService service = mock(ProductDocIndexService.class);
        PermissionService permissionService = mock(PermissionService.class);
        AdminProductDocIndexController controller = new AdminProductDocIndexController(
                service,
                mock(ProductMapper.class),
                permissionService
        );

        Result<Void> result = controller.rebuildAll();

        assertFalse(result.getSuccess());
        assertEquals(410, result.getCode());
        verify(permissionService).requireAdmin(null);
        verify(service, never()).rebuildAll();
    }
}
