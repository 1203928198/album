package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminReply;
import com.example.ht.newdata.service.AdminReplyService;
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
@RequestMapping("/admin/reply")
@RequiredArgsConstructor
@Tag(name = "AdminReply", description = "自动回复管理接口")
@Validated
public class AdminReplyController {

    private final AdminReplyService replyService;

    @GetMapping("/list")
    @Operation(summary = "分页查询回复列表")
    public Result<PageResult<AdminReply>> getReplyList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("查询回复列表，页码：{}，每页数量：{}", page, pageSize);
        PageResult<AdminReply> result = replyService.getReplyList(page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/top")
    @Operation(summary = "获取置顶回复列表")
    public Result<List<AdminReply>> getTopReplies() {
        log.info("获取置顶回复列表");
        List<AdminReply> replies = replyService.getTopReplies();
        return Result.success(replies);
    }

    @GetMapping("/latest")
    @Operation(summary = "获取最新回复列表")
    public Result<List<AdminReply>> getLatestReplies(@RequestParam(defaultValue = "5") Integer limit) {
        log.info("获取最新回复列表，数量限制：{}", limit);
        List<AdminReply> replies = replyService.getLatestReplies(limit);
        return Result.success(replies);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询回复详情")
    public Result<AdminReply> getReplyDetail(@PathVariable @NotNull Integer id) {
        log.info("查询回复详情，ID：{}", id);
        AdminReply reply = replyService.getById(id);
        if (reply == null || reply.getDeleted() == 1) {
            return Result.error(404, "回复不存在或已删除");
        }
        return Result.success(reply);
    }

    @PostMapping("/add")
    @Operation(summary = "添加回复")
    public Result<Boolean> addReply(@RequestBody @NotNull AdminReply reply) {
        log.info("添加回复：{}", reply);
        boolean result = replyService.addReply(reply);
        if (!result) {
            return Result.error(500, "添加失败");
        }
        return Result.success(true);
    }

    @PutMapping("/update")
    @Operation(summary = "更新回复")
    public Result<Boolean> updateReply(@RequestBody @NotNull AdminReply reply) {
        log.info("更新回复：{}", reply);
        boolean result = replyService.updateReply(reply);
        if (!result) {
            return Result.error(500, "更新失败");
        }
        return Result.success(true);
    }

    @PostMapping("/set-top")
    @Operation(summary = "设置回复置顶状态")
    public Result<Boolean> setReplyTop(
            @RequestParam("id") Integer id,
            @RequestParam("isTop") Integer isTop) {
        log.info("设置回复置顶状态，ID：{}，是否置顶：{}", id, isTop);
        if (id == null || isTop == null) {
            return Result.error(400, "参数错误");
        }
        boolean result = replyService.setReplyTop(id, isTop);
        if (!result) {
            return Result.error(500, "设置失败");
        }
        return Result.success(true);
    }

    @DeleteMapping("/delete/{id}")
    @Operation(summary = "删除回复")
    public Result<Boolean> deleteReply(@PathVariable @NotNull Integer id) {
        log.info("删除回复，ID：{}", id);
        boolean result = replyService.removeById(id);
        if (!result) {
            return Result.error(500, "删除失败");
        }
        return Result.success(true);
    }
}