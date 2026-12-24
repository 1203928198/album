package com.example.ht.monitor;

import com.example.ht.common.Result;
import com.example.ht.util.AdminPermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/admin/service-health")
@RequiredArgsConstructor
public class AdminServiceHealthController {
    private final AdminServiceHealthService service;
    private final AdminPermissionUtil permission;
    @GetMapping public Result<Map<String,Object>> check() {
        permission.checkAdminPermission("查看服务健康状态", "system:settings");
        return Result.success(service.check());
    }
}
