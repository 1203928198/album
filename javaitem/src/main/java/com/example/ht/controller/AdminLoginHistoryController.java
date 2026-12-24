package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.security.AdminLoginHistoryService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/admin/login-history")
@RequiredArgsConstructor
public class AdminLoginHistoryController {
    private final AdminLoginHistoryService loginHistoryService;
    private final AdminPermissionUtil permissionUtil;

    @GetMapping
    public Result<Map<String, Object>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String ipAddress,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        permissionUtil.checkAdminPermission("查看管理员登录历史", PermissionService.PERM_ADMIN_LOGIN_HISTORY);
        return Result.success(loginHistoryService.page(keyword, ipAddress, startTime, endTime, page, pageSize));
    }
}
