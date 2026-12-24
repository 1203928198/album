package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.WithdrawalInstructionsConfigDTO;
import com.example.ht.service.WithdrawalInstructionsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@RestController
@RequestMapping("/admin/withdraw-instructions")
@RequiredArgsConstructor
public class AdminWithdrawalInstructionsController {
    private final WithdrawalInstructionsService instructionsService;

    @GetMapping("/config")
    public Result<WithdrawalInstructionsConfigDTO> getConfig() {
        return Result.success(instructionsService.getConfig());
    }

    @PutMapping("/config")
    public Result<Void> saveConfig(@Valid @RequestBody WithdrawalInstructionsConfigDTO config) {
        instructionsService.saveConfig(config);
        return Result.success();
    }
}
