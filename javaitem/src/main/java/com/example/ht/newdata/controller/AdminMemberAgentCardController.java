package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.service.AdminMemberAgentCardService;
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
@RequestMapping("/admin/member-agent-card")
@RequiredArgsConstructor
@Tag(name = "AdminMemberAgentCard", description = "会员-代理商卡密关联管理接口")
@Validated
public class AdminMemberAgentCardController {

    private final AdminMemberAgentCardService memberAgentCardService;

    @GetMapping("/list")
    @Operation(summary = "分页查询会员-代理商卡密关联列表")
    public Result<PageResult<AdminMemberAgentCard>> getMemberAgentCardList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("查询会员-代理商卡密关联列表，页码：{}，每页数量：{}", page, pageSize);
        PageResult<AdminMemberAgentCard> result = memberAgentCardService.getMemberAgentCardList(page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询会员-代理商卡密关联详情")
    public Result<AdminMemberAgentCard> getMemberAgentCardDetail(@PathVariable @NotNull Integer id) {
        log.info("查询会员-代理商卡密关联详情，ID：{}", id);
        AdminMemberAgentCard memberAgentCard = memberAgentCardService.getById(id);
        if (memberAgentCard == null) {
            return Result.error(404, "会员-代理商卡密关联不存在");
        }
        return Result.success(memberAgentCard);
    }

    @GetMapping("/by-member/{memberId}")
    @Operation(summary = "根据会员ID查询关联列表")
    public Result<List<AdminMemberAgentCard>> getByMemberId(@PathVariable @NotNull Integer memberId) {
        log.info("根据会员ID查询关联列表，会员ID：{}", memberId);
        List<AdminMemberAgentCard> list = memberAgentCardService.getByMemberId(memberId);
        return Result.success(list);
    }

    @GetMapping("/by-agent/{agentId}")
    @Operation(summary = "根据代理商ID查询关联列表")
    public Result<List<AdminMemberAgentCard>> getByAgentId(@PathVariable @NotNull Integer agentId) {
        log.info("根据代理商ID查询关联列表，代理商ID：{}", agentId);
        List<AdminMemberAgentCard> list = memberAgentCardService.getByAgentId(agentId);
        return Result.success(list);
    }

    @PostMapping
    @Operation(summary = "添加会员-代理商卡密关联")
    public Result<Boolean> addMemberAgentCard(@RequestBody AdminMemberAgentCard memberAgentCard) {
        log.info("添加会员-代理商卡密关联，会员ID：{}，代理商ID：{}", memberAgentCard.getMemberId(), memberAgentCard.getAgentId());
        boolean success = memberAgentCardService.addMemberAgentCard(memberAgentCard);
        return success ? Result.success(true) : Result.error(500, "添加失败");
    }

    @PutMapping("/card-count/{id}")
    @Operation(summary = "更新卡密数量")
    public Result<Boolean> updateCardCount(
            @PathVariable @NotNull Integer id,
            @RequestParam @NotNull Integer cardCount) {
        log.info("更新卡密数量，记录ID：{}，卡密数量：{}", id, cardCount);
        boolean success = memberAgentCardService.updateCardCount(id, cardCount);
        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除会员-代理商卡密关联")
    public Result<Boolean> deleteMemberAgentCard(@PathVariable @NotNull Integer id) {
        log.info("删除会员-代理商卡密关联，ID：{}", id);
        boolean success = memberAgentCardService.removeById(id);
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }
}