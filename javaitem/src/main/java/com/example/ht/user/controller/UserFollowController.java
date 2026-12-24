package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.dto.SimpleFollowerDTO;
import com.example.ht.user.service.UserFollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/user/follow")
@RequiredArgsConstructor
@Tag(name = "用户关注管理")
public class UserFollowController {

    private final UserFollowService userFollowService;

    @PostMapping("/{followingId}/yes")
    @Operation(summary = "关注用户")
    public Result<Boolean> followUser(@PathVariable Long followingId,
                                      @RequestParam(required = false) String remark) {
        // 步骤1: 获取当前用户ID
        Long followerId = SecurityUserUtil.currentUserIdOrNull();
        if (followerId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 执行关注操作
        boolean success = userFollowService.followUser(followerId, followingId, remark);
        return success ? Result.success(true) : Result.error(500, "关注失败");
    }

    @PostMapping("/{followingId}/no")
    @Operation(summary = "取消关注")
    public Result<Boolean> unfollowUser(@PathVariable Long followingId) {
        // 步骤1: 获取当前用户ID
        Long followerId = SecurityUserUtil.currentUserIdOrNull();
        if (followerId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 执行取消关注操作
        boolean success = userFollowService.unfollowUser(followerId, followingId);
        return success ? Result.success(true) : Result.error(500, "取消关注失败");
    }

    @GetMapping("/following")
    @Operation(summary = "获取我关注的用户列表")
    public Result<FollowListResponse> getFollowingUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String searchWords) {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 查询关注列表
        int offset = (page - 1) * size;
        List<FollowUserDTO> followingUsers = userFollowService.getFollowingUsersWithOnlineStatus(userId, offset, size, searchWords);
        Integer totalCount = userFollowService.getFollowingCount(userId);

        // 步骤3: 构建响应
        FollowListResponse response = new FollowListResponse();
        response.setList(followingUsers);
        response.setTotal(totalCount);
        response.setPage(page);
        response.setSize(size);
        response.setTotalPages((int) Math.ceil((double) totalCount / size));

        return Result.success(response);
    }

    @GetMapping("/following/online")
    @Operation(summary = "获取在线的关注好友列表（首页用）")
    public Result<FollowListResponse> getOnlineFollowingUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        int offset = (page - 1) * size;
        List<FollowUserDTO> onlineFollowingUsers = userFollowService.getOnlineFollowingUsers(userId, offset, size);
        Integer totalCount = userFollowService.getOnlineFollowingCount(userId);

        FollowListResponse response = new FollowListResponse();
        response.setList(onlineFollowingUsers);
        response.setTotal(totalCount);
        response.setPage(page);
        response.setSize(size);
        response.setTotalPages((int) Math.ceil((double) totalCount / size));

        return Result.success(response);
    }

    @GetMapping("/followers")
    @Operation(summary = "获取我的粉丝列表")
    public Result<FollowListResponse> getFollowerUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String searchWords) {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 查询粉丝列表
        int offset = (page - 1) * size;
        List<FollowUserDTO> followerUsers = userFollowService.getFollowerUsersWithOnlineStatus(userId, offset, size, searchWords);
        Integer totalCount = userFollowService.getFollowerCount(userId);

        // 步骤3: 构建响应
        FollowListResponse response = new FollowListResponse();
        response.setList(followerUsers);
        response.setTotal(totalCount);
        response.setPage(page);
        response.setSize(size);
        response.setTotalPages((int) Math.ceil((double) totalCount / size));

        return Result.success(response);
    }



    /**
     * 获取我所有的粉丝（简单信息）
     */
    @GetMapping("/followers/simple")
    @Operation(summary = "获取我所有的粉丝（简单信息）",
            description = "只返回粉丝的基本信息，不包含在线状态等额外信息")
    public Result<List<SimpleFollowerDTO>> getAllSimpleFollowers() {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 查询所有粉丝
        List<SimpleFollowerDTO> allFollowers = userFollowService.getAllSimpleFollowers(userId);

        // 步骤3: 返回结果
        return Result.success(allFollowers);
    }

    @GetMapping("/mutual")
    @Operation(summary = "获取互相关注的好友列表")
    public Result<List<FollowUserDTO>> getMutualFriends() {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 查询互相关注好友
        List<FollowUserDTO> mutualFriends = userFollowService.getMutualFriendsWithOnlineStatus(userId);
        return Result.success(mutualFriends);
    }

    @GetMapping("/count")
    @Operation(summary = "获取关注和粉丝数量")
    public Result<FollowCountDTO> getFollowCount() {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 查询关注和粉丝数量
        Integer followingCount = userFollowService.getFollowingCount(userId);
        Integer followerCount = userFollowService.getFollowerCount(userId);

        // 步骤3: 构建响应
        FollowCountDTO countDTO = new FollowCountDTO();
        countDTO.setFollowingCount(followingCount);
        countDTO.setFollowerCount(followerCount);

        return Result.success(countDTO);
    }

    @GetMapping("/check/{followingId}")
    @Operation(summary = "检查是否关注某用户")
    public Result<Boolean> checkFollowing(@PathVariable Long followingId) {
        // 步骤1: 获取当前用户ID
        Long followerId = SecurityUserUtil.currentUserIdOrNull();
        if (followerId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 检查关注状态
        boolean isFollowing = userFollowService.isFollowing(followerId, followingId);
        return Result.success(isFollowing);
    }


    // DTO类
    @Data
    public static class FollowCountDTO {
        private Integer followingCount;
        private Integer followerCount;
    }

    @Data
    public static class FollowListResponse {
        private List<FollowUserDTO> list;
        private Integer total;
        private Integer page;
        private Integer size;
        private Integer totalPages;
    }
}