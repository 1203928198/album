package com.example.ht.push.controller;

import com.example.ht.common.Result;
import com.example.ht.push.config.JiguangPushConfig;
import com.example.ht.push.config.JiguangPushConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/jiguang-push-config")
@RequiredArgsConstructor
public class AdminJiguangPushConfigController {

    private final JiguangPushConfigService service;

    @GetMapping
    public Result<JiguangPushConfig> get() {
        return Result.success(service.getForAdmin());
    }

    @PutMapping
    public Result<Void> save(@RequestBody JiguangPushConfig config) {
        service.save(config);
        return Result.success();
    }
}
