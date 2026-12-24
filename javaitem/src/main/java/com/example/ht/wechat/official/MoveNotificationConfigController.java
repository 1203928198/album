package com.example.ht.wechat.official;
import com.example.ht.common.Result;
import com.example.ht.wechat.mini.MoveMiniNotificationConfig;
import com.example.ht.wechat.mini.MoveMiniNotificationConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/admin/move-notification-config")
@RequiredArgsConstructor
public class MoveNotificationConfigController {
 private final MoveMiniNotificationConfigService service;
 @GetMapping public Result<MoveMiniNotificationConfig> get(){return Result.success(service.get());}
 @PutMapping public Result<Void> save(@RequestBody MoveMiniNotificationConfig config){service.save(config);return Result.success();}
}
