package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/admin/card-secret")
@RequiredArgsConstructor
@Tag(name = "AdminCardSecret", description = "卡密信息管理接口")
@Validated
public class AdminCardSecretController {

    private final AdminCardSecretService cardSecretService;

    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/list")
    @Operation(summary = "分页查询卡密列表")
    public Result<PageResult<AdminCardSecret>> getCardSecretList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer isActivated) {
        log.info("查询卡密列表，页码：{}，每页数量：{}，激活状态：{}", page, pageSize, isActivated);
        PageResult<AdminCardSecret> result = cardSecretService.getCardSecretList(page, pageSize, isActivated);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询卡密详情")
    public Result<AdminCardSecret> getCardSecretDetail(@PathVariable @NotNull Integer id) {
        log.info("查询卡密详情，ID：{}", id);
        AdminCardSecret cardSecret = cardSecretService.getById(id);
        if (cardSecret == null || cardSecret.getDeleted() == 1) {
            return Result.error(404, "卡密不存在或已删除");
        }
        return Result.success(cardSecret);
    }

    @GetMapping("/by-card-account/{cardAccount}")
    @Operation(summary = "根据卡密账户查询卡密信息")
    public Result<AdminCardSecret> getCardSecretByCardAccount(@PathVariable @NotNull String cardAccount) {
        log.info("根据卡密账户查询卡密信息，卡密账户：{}", cardAccount);
        AdminCardSecret cardSecret = cardSecretService.getCardSecretByCardAccount(cardAccount);
        if (cardSecret == null) {
            return Result.error(404, "未找到相关卡密");
        }
        return Result.success(cardSecret);
    }

    @GetMapping("/by-user-id/{userId}")
    @Operation(summary = "根据用户ID查询卡密列表")
    public Result<List<AdminCardSecret>> getCardSecretsByUserId(@PathVariable @NotNull Integer userId) {
        log.info("根据用户ID查询卡密列表，用户ID：{}", userId);
        List<AdminCardSecret> cardSecrets = cardSecretService.getCardSecretsByUserId(userId);
        return Result.success(cardSecrets);
    }

    @GetMapping("/by-activated-status/{isActivated}")
    @Operation(summary = "根据激活状态查询卡密列表")
    public Result<List<AdminCardSecret>> getCardSecretsByActivatedStatus(@PathVariable @NotNull Integer isActivated) {
        log.info("根据激活状态查询卡密列表，激活状态：{}", isActivated);
        List<AdminCardSecret> cardSecrets = cardSecretService.getCardSecretsByActivatedStatus(isActivated);
        return Result.success(cardSecrets);
    }

    @PostMapping("/add")
    @Operation(summary = "添加卡密")
    public Result<Boolean> addCardSecret(@RequestBody @NotNull AdminCardSecret cardSecret) {
        log.info("添加卡密：{}", cardSecret);
        boolean result = cardSecretService.addCardSecret(cardSecret);
        if (!result) {
            return Result.error(500, "添加失败，卡密账户可能已存在");
        }
        return Result.success(true);
    }

    @PostMapping("/batch-add")
    @Operation(summary = "批量添加卡密")
    public Result<Boolean> batchAddCardSecrets(@RequestBody @NotNull List<AdminCardSecret> cardSecrets) {
        log.info("批量添加卡密，数量：{}", cardSecrets.size());
        boolean result = cardSecretService.batchAddCardSecrets(cardSecrets);
        if (!result) {
            return Result.error(500, "批量添加失败，可能存在重复的卡密账户");
        }
        return Result.success(true);
    }

    @PostMapping("/activate")
    @Operation(summary = "激活卡密")
    public Result<Boolean> activateCardSecret(
            @RequestParam @NotNull String cardAccount,
            @RequestParam @NotNull Long userId) {
        log.info("激活卡密，卡密账户：{}，用户ID：{}", cardAccount, userId);
        boolean result = cardSecretService.activateCardSecret(cardAccount, userId);
        if (!result) {
            return Result.error(500, "激活失败，卡密不存在、已删除或已激活");
        }
        return Result.success(true);
    }

    @PostMapping("/delete/{id}")
    @Operation(summary = "删除卡密")
    public Result<Boolean> deleteCardSecret(@PathVariable @NotNull Integer id) {
        log.info("删除卡密，ID：{}", id);
        boolean result = cardSecretService.removeById(id);
        if (!result) {
            return Result.error(500, "删除失败");
        }
        return Result.success(true);
    }
    
    @GetMapping("/by-agent-id")
    @Operation(summary = "根据代理商套餐ID查询卡密列表（分页）")
    public Result<PageResult<AdminCardSecret>> getCardSecretsByAgentId(
            @RequestParam Long agentId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer isActivated) {
        log.info("根据代理商套餐ID查询卡密列表，代理商套餐ID：{}，页码：{}，激活状态：{}", agentId, page, isActivated);
        PageResult<AdminCardSecret> result = cardSecretService.getCardSecretsByAgentId(agentId, page, pageSize, isActivated);
        return Result.success(result);
    }
    
    @GetMapping("/by-member-id")
    @Operation(summary = "根据会员套餐ID查询卡密列表（分页）")
    public Result<PageResult<AdminCardSecret>> getCardSecretsByMemberId(
            @RequestParam Long memberId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer isActivated) {
        log.info("根据会员套餐ID查询卡密列表，会员套餐ID：{}，页码：{}，激活状态：{}", memberId, page, isActivated);
        PageResult<AdminCardSecret> result = cardSecretService.getCardSecretsByMemberId(memberId, page, pageSize, isActivated);
        return Result.success(result);
    }
    
    @GetMapping("/export")
    @Operation(summary = "导出卡密列表（CSV格式）")
    public void exportCardSecrets(
            @RequestParam(required = false) Long agentId,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer isActivated,
            javax.servlet.http.HttpServletResponse response) throws java.io.IOException {
        adminPermissionUtil.checkAdminPermission("卡密导出", PermissionService.PERM_DATA_EXPORT);
        log.info("导出卡密列表，代理商套餐ID：{}，会员套餐ID：{}，用户ID：{}，激活状态：{}", 
            agentId, memberId, userId, isActivated);
        
        // 设置响应头
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=card_secrets_" + 
            System.currentTimeMillis() + ".csv");
        
        // 查询卡密列表
        List<AdminCardSecret> cardSecrets = cardSecretService.getCardSecretsForExport(
            agentId, memberId, userId, isActivated);
        
        // 写入CSV
        java.io.PrintWriter writer = response.getWriter();
        writer.println("ID,卡号,密码,会员套餐ID,代理商套餐ID,用户ID,激活状态,创建时间");
        
        for (AdminCardSecret card : cardSecrets) {
            writer.println(String.format("%d,%s,%s,%d,%d,%d,%d,%s",
                card.getId(),
                card.getCardAccount(),
                card.getCardPassword(),
                card.getMemberId(),
                card.getAgentId(),
                card.getUserId() != null ? card.getUserId() : 0,
                card.getIsActivated(),
                card.getCreateTime()
            ));
        }
        
        writer.flush();
        log.info("导出卡密成功，共 {} 条", cardSecrets.size());
    }
    
    @GetMapping("/statistics")
    @Operation(summary = "卡密统计信息")
    public Result<java.util.Map<String, Object>> getCardSecretStatistics(
            @RequestParam(required = false) Long agentId,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long userId) {
        log.info("查询卡密统计信息，代理商套餐ID：{}，会员套餐ID：{}，用户ID：{}", agentId, memberId, userId);
        
        java.util.Map<String, Object> statistics = new java.util.HashMap<>();
        statistics.put("total", cardSecretService.countByCondition(agentId, memberId, userId, null));
        statistics.put("activated", cardSecretService.countByCondition(agentId, memberId, userId, 1));
        statistics.put("unactivated", cardSecretService.countByCondition(agentId, memberId, userId, 0));
        
        return Result.success(statistics);
    }
}