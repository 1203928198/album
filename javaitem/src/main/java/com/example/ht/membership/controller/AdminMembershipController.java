package com.example.ht.membership.controller;

import com.example.ht.common.Result;
import com.example.ht.membership.dto.MembershipCardDTO;
import com.example.ht.membership.service.MembershipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 管理员会员管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/admin/membership")
@RequiredArgsConstructor
@Tag(name = "AdminMembership", description = "管理员会员管理")
@Validated
public class AdminMembershipController {

    private final MembershipService membershipService;
    
    /**
     * 生成卡密
     */
    @PostMapping("/cards/generate")
    @Operation(summary = "生成卡密", description = "管理员为指定套餐批量生成卡密")
    public Result<List<MembershipCardDTO>> generateCards(@Valid @RequestBody CardGenerateRequest request) {
        
        log.info("生成卡密，套餐ID: {}, 数量: {}", request.getPackageId(), request.getQuantity());
        
        List<MembershipCardDTO> cards = membershipService.generateCards(
            request.getPackageId(), request.getQuantity(), request.getAgentId());
        
        return Result.success(cards);
    }
    
    /**
     * 卡密生成请求DTO
     */
    @lombok.Data
    public static class CardGenerateRequest {
        
        @NotNull(message = "套餐ID不能为空")
        private Long packageId;  // admin_package.id
        
        @NotNull(message = "生成数量不能为空")
        @Min(value = 1, message = "生成数量至少为1")
        @Max(value = 1000, message = "生成数量最多为1000")
        private Integer quantity;
        
        private Long agentId;  // 可选：代理商ID
    }
}

