package com.example.ht.user.controller;

import com.example.ht.common.ratelimit.RateLimit;
import com.example.ht.common.Result;
import com.example.ht.user.dto.PasswordResetRequest;
import com.example.ht.user.dto.PhoneSmsRequest;
import com.example.ht.user.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

@RestController
@RequestMapping("/user/auth/password-reset")
@RequiredArgsConstructor
public class PasswordResetController {
    private final PasswordResetService service;
    @PostMapping("/code")
    @RateLimit(permitsPerSecond = 1, burst = 3)
    public Result<Boolean> sendCode(@Valid @RequestBody PhoneSmsRequest request, HttpServletRequest http) {
        service.sendCode(request.getPhone(), http.getRemoteAddr());
        return Result.success(true);
    }
    @PostMapping
    @RateLimit(permitsPerSecond = 1, burst = 3)
    public Result<Long> reset(@Valid @RequestBody PasswordResetRequest request) {
        return Result.success(service.reset(request));
    }
}
