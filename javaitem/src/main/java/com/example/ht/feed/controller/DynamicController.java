package com.example.ht.feed.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.feed.dto.DynamicCommentDTO;
import com.example.ht.feed.dto.DynamicPublishDTO;
import com.example.ht.feed.dto.DynamicQueryDTO;
import com.example.ht.feed.dto.UserDynamicDTO;
import com.example.ht.feed.service.DynamicService;
import com.example.ht.security.service.WxContentSecurityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import java.util.Map;

/**
 * 动态管理接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Slf4j
@RestController
    @RequestMapping("/dynamic")
@RequiredArgsConstructor
@Tag(name = "动态管理", description = "用户动态发布、查看、互动等相关接口")
public class DynamicController {

    private final DynamicService dynamicService;
    private final WxContentSecurityService wxContentSecurityService;

    @Operation(summary = "发布动态", description = "用户发布新动态")
    @PostMapping("/publish")
    public Result<Long> publishDynamic(
            @Valid @RequestBody DynamicPublishDTO publishDTO,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 发布动态，类型: {}", userId, publishDTO.getDynamicType());

        // 内容安全检测（微信小程序审核要求）
        if (publishDTO.getContent() != null) {
            boolean ok = wxContentSecurityService.checkText(publishDTO.getContent(), null, 4);
            if (!ok) {
                return Result.error(400, "动态内容包含违规信息，请修改后重试");
            }
        }

        Long dynamicId = dynamicService.publishDynamic(userId, publishDTO);
        
        return Result.success(dynamicId);
    }

    @Operation(summary = "删除动态", description = "删除指定动态")
    @DeleteMapping("/{dynamicId}")
    public Result<Void> deleteDynamic(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 删除动态 {}", userId, dynamicId);
        
        dynamicService.deleteDynamic(userId, dynamicId);
        
        return Result.success();
    }

    @Operation(summary = "获取时间线动态", description = "获取用户时间线动态列表")
    @GetMapping("/timeline")
    public Result<PageResult<UserDynamicDTO>> getTimelineDynamic(
            @Parameter(description = "时间线类型：0-全部，1-关注，2-推荐") @RequestParam(defaultValue = "0") Integer timelineType,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "排序方式") @RequestParam(defaultValue = "time") String sortBy,
            @Parameter(description = "排序方向") @RequestParam(defaultValue = "desc") String sortOrder,
            @Parameter(description = "ES 游标；使用上一页返回的 nextPageToken，全部动态启用 ES 后建议使用此参数翻页")
            @RequestParam(required = false) String cursor,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setTimelineType(timelineType);
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        queryDTO.setSortBy(sortBy);
        queryDTO.setSortOrder(sortOrder);
        queryDTO.setCursor(cursor);
        
        PageResult<UserDynamicDTO> result = dynamicService.getTimelineDynamic(userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取关注动态", description = "获取关注用户的动态列表")
    @GetMapping("/following")
    public Result<PageResult<UserDynamicDTO>> getFollowingDynamic(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") Integer pageSize,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        
        PageResult<UserDynamicDTO> result = dynamicService.getFollowingDynamic(userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取热门动态", description = "获取热门动态列表")
    @GetMapping("/hot")
    public Result<PageResult<UserDynamicDTO>> getHotDynamic(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") Integer pageSize,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        
        PageResult<UserDynamicDTO> result = dynamicService.getHotDynamic(userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取用户动态", description = "获取指定用户的动态列表")
    @GetMapping("/user/{targetUserId}")
    public Result<PageResult<UserDynamicDTO>> getUserDynamic(
            @Parameter(description = "目标用户ID") @PathVariable @NotNull @Positive Long targetUserId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") Integer pageSize,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        
        PageResult<UserDynamicDTO> result = dynamicService.getUserDynamic(targetUserId, userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取动态详情", description = "获取指定动态的详细信息")
    @GetMapping("/{dynamicId}")
    public Result<UserDynamicDTO> getDynamicDetail(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        UserDynamicDTO result = dynamicService.getDynamicDetail(dynamicId, userId);
        
        return Result.success(result);
    }

    @Operation(summary = "点赞动态", description = "点赞指定动态")
    @PostMapping("/{dynamicId}/like")
    public Result<Boolean> likeDynamic(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        boolean result = dynamicService.likeDynamic(userId, dynamicId);
        
        return Result.success(result);
    }

    @Operation(summary = "取消点赞", description = "取消点赞指定动态")
    @DeleteMapping("/{dynamicId}/like")
    public Result<Boolean> unlikeDynamic(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        boolean result = dynamicService.unlikeDynamic(userId, dynamicId);
        
        return Result.success(result);
    }

    @Operation(summary = "评论动态", description = "对指定动态进行评论")
    @PostMapping("/{dynamicId}/comment")
    public Result<Long> commentDynamic(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            @Valid @RequestBody DynamicCommentDTO commentDTO,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        commentDTO.setDynamicId(dynamicId);
        commentDTO.setUserId(userId);

        // 内容安全检测（微信小程序审核要求）
        if (commentDTO.getContent() != null) {
            boolean ok = wxContentSecurityService.checkText(commentDTO.getContent(), null, 2);
            if (!ok) {
                return Result.error(400, "评论内容包含违规信息，请修改后重试");
            }
        }

        Long commentId = dynamicService.commentDynamic(userId, commentDTO);
        
        return Result.success(commentId);
    }

    @Operation(summary = "获取动态评论", description = "获取指定动态的评论列表")
    @GetMapping("/{dynamicId}/comments")
    public Result<PageResult<DynamicCommentDTO>> getDynamicComments(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") Integer pageSize) {
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        
        PageResult<DynamicCommentDTO> result = dynamicService.getDynamicComments(dynamicId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "分享动态", description = "分享指定动态")
    @PostMapping("/{dynamicId}/share")
    public Result<Boolean> shareDynamic(
            @Parameter(description = "动态ID") @PathVariable @NotNull @Positive Long dynamicId,
            @Parameter(description = "分享类型：1-微信，2-朋友圈，3-QQ，4-微博") @RequestParam Integer shareType,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        boolean result = dynamicService.shareDynamic(userId, dynamicId, shareType);
        
        return Result.success(result);
    }

    @Operation(summary = "获取今日动态", description = "获取今日发布的动态列表")
    @GetMapping("/today")
    public Result<PageResult<UserDynamicDTO>> getTodayDynamic(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") Integer pageSize,
            @Parameter(description = "排序方式") @RequestParam(defaultValue = "time") String sortBy,
            @Parameter(description = "排序方向") @RequestParam(defaultValue = "desc") String sortOrder,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        queryDTO.setSortBy(sortBy);
        queryDTO.setSortOrder(sortOrder);
        
        PageResult<UserDynamicDTO> result = dynamicService.getTodayDynamic(userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取我的动态", description = "获取当前用户发布的所有动态")
    @GetMapping("/mine")
    public Result<PageResult<UserDynamicDTO>> getMyDynamic(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") Integer pageSize,
            @Parameter(description = "排序方式") @RequestParam(defaultValue = "time") String sortBy,
            @Parameter(description = "排序方向") @RequestParam(defaultValue = "desc") String sortOrder,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        
        DynamicQueryDTO queryDTO = new DynamicQueryDTO();
        queryDTO.setPageNum(pageNum);
        queryDTO.setPageSize(pageSize);
        queryDTO.setSortBy(sortBy);
        queryDTO.setSortOrder(sortOrder);
        
        PageResult<UserDynamicDTO> result = dynamicService.getUserDynamic(userId, userId, queryDTO);
        
        return Result.success(result);
    }

    @Operation(summary = "获取用户统计数据", description = "获取用户的动态和商品统计数据")
    @GetMapping("/stats/{targetUserId}")
    public Result<Map<String, Object>> getUserStats(
            @Parameter(description = "目标用户ID") @PathVariable @NotNull @Positive Long targetUserId,
            Authentication authentication) {
        
        Long currentUserId = Long.valueOf(authentication.getName());
        
        Map<String, Object> stats = dynamicService.getUserStats(targetUserId, currentUserId);
        
        return Result.success(stats);
    }
}
