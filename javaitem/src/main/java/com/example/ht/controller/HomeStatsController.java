package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@Tag(name = "Home", description = "首页统计（买家/卖家）")
@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
public class HomeStatsController {

    @GetMapping("/home")
    @Operation(summary = "首页统计卡片数据")
    public Result<Map<String, Object>> home(@RequestParam(defaultValue = "buy") String mode) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        String m = ("sell".equalsIgnoreCase(mode)) ? "sell" : "buy";
        Map<String, Object> data = new HashMap<>();
        if ("sell".equals(m)) {
            data.put("newProducts7d", 0);
            data.put("ordersPaid7d", 0);
            data.put("refunding7d", 0);
            data.put("walletBalance", 0);
        } else {
            data.put("recentOrderCount7d", 0);
            data.put("favoriteCount", 0);
            data.put("couponAvailable", 0);
            data.put("unreadMessage", 0);
        }
        return Result.success(data);
    }
}




