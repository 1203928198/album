package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.BatchTransferRuleDTO;
import com.example.ht.product.service.BatchTransferRuleService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/product/batch/rule")
@RequiredArgsConstructor
@Tag(name = "BatchTransferRule", description = "批量转存规则接口")
public class BatchTransferRuleController {

    private final BatchTransferRuleService batchTransferRuleService;
    private final JwtUtil jwtUtil;

    /**
     * 获取当前用户的批量转存规则
     */
    @GetMapping("/get")
    @Operation(summary = "获取当前用户的批量转存规则")
    public Result<BatchTransferRuleDTO> getUserBatchTransferRule(HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            BatchTransferRuleDTO rule = batchTransferRuleService.getUserBatchTransferRule(userId);

            return Result.success(200, "查询成功", rule);
        } catch (Exception e) {
            log.error("获取批量转存规则失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 保存或更新批量转存规则
     */
    @PostMapping("/save")
    @Operation(summary = "保存或更新批量转存规则")
    public Result<Map<String, Object>> saveOrUpdateBatchTransferRule(@RequestBody BatchTransferRuleDTO ruleDTO,
                                                                     HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            Long ruleId = batchTransferRuleService.saveOrUpdateBatchTransferRule(userId, ruleDTO);

            // 兼容 JDK 8 的方式
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("ruleId", ruleId);
            return Result.success(200, "保存成功", resultMap);
        } catch (Exception e) {
            log.error("保存批量转存规则失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 删除批量转存规则
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除批量转存规则")
    public Result<Boolean> deleteBatchTransferRule(HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            boolean success = batchTransferRuleService.deleteBatchTransferRule(userId);

            if (success) {
                return Result.success(200, "删除成功", true);
            } else {
                return Result.error(400, "删除失败");
            }
        } catch (Exception e) {
            log.error("删除批量转存规则失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}