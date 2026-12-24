package com.example.ht.feature;

import com.example.ht.common.Result;
import com.example.ht.util.AdminPermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class FeatureEntryController {
    private final FeatureEntryService service;
    private final AdminPermissionUtil permission;
    @GetMapping("/public/feature-entries")
    public Result<Map<String,Boolean>> publicRead() { return Result.success(service.read()); }
    @GetMapping("/admin/feature-entries")
    public Result<Map<String,Boolean>> read() {
        permission.checkAdminPermission("查看功能入口开关", "system:settings");
        return Result.success(service.read());
    }
    @PutMapping("/admin/feature-entries")
    public Result<Map<String,Boolean>> save(@RequestBody Map<String,Boolean> values) {
        permission.checkAdminPermission("保存功能入口开关", "system:settings");
        return Result.success(service.save(values));
    }
}
