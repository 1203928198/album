package com.example.ht.push.controller;


import com.example.ht.push.service.NewProductSubscriptionService;
import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/push/subscription")
@RequiredArgsConstructor
@Tag(name = "上新订阅通知")
public class NewProductSubscriptionController {

    private final NewProductSubscriptionService subscriptionService;

    @Value("${wechat.message.template.new-product:}")
    private String newProductTemplateId;

    @PostMapping("/subscribe/{shopUserId}")
    @Operation(summary = "订阅店铺上新通知")
    public Result<?> subscribe(@PathVariable Long shopUserId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = subscriptionService.subscribe(userId, shopUserId);
        return success ? Result.success("订阅成功") : Result.error(500, "订阅失败");
    }

    @PostMapping("/unsubscribe/{shopUserId}")
    @Operation(summary = "取消订阅")
    public Result<?> unsubscribe(@PathVariable Long shopUserId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = subscriptionService.unsubscribe(userId, shopUserId);
        return success ? Result.success("取消成功") : Result.error(500, "取消失败");
    }

    @GetMapping(value = { "/status", "/status/{shopUserId}" })
    @Operation(summary = "查询订阅状态（支持 ?shopUserId= 或 /status/{shopUserId}）")
    public Result<?> getStatus(
            @PathVariable(required = false) Long shopUserId,
            @RequestParam(name = "shopUserId", required = false) Long shopUserIdParam) {
        Long sid = shopUserId != null ? shopUserId : shopUserIdParam;
        if (sid == null) {
            return Result.error(400, "缺少 shopUserId");
        }
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean subscribed = subscriptionService.isSubscribed(userId, sid);
        Map<String, Object> data = new HashMap<>();
        data.put("subscribed", subscribed);
        return Result.success(data);
    }

    @GetMapping("/count/{shopUserId}")
    @Operation(summary = "获取订阅者数量")
    public Result<?> getCount(@PathVariable Long shopUserId) {
        int count = subscriptionService.getSubscriberCount(shopUserId);
        Map<String, Object> data = new HashMap<>();
        data.put("count", count);
        return Result.success(data);
    }

    @GetMapping("/template-id")
    @Operation(summary = "获取上新通知模板ID")
    public Result<?> getTemplateId() {
        Map<String, Object> data = new HashMap<>();
        data.put("templateId", newProductTemplateId);
        return Result.success(data);
    }

    @PostMapping("/add-count/{shopUserId}")
    @Operation(summary = "增加订阅次数")
    public Result<?> addCount(@PathVariable Long shopUserId, @RequestParam(defaultValue = "1") int count) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        subscriptionService.addSubscribeCount(userId, shopUserId, count);
        return Result.success("订阅次数已增加");
    }

    @GetMapping("/subscribers")
    @Operation(summary = "获取订阅者列表")
    public Result<?> getSubscribers() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        List<Map<String, Object>> list = subscriptionService.getSubscriberList(userId);
        return Result.success(list);
    }
}
