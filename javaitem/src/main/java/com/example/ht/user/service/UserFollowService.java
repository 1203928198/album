package com.example.ht.user.service;

import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.dto.SimpleFollowerDTO;

import java.util.List;

/**
 * 用户关注服务接口
 * 功能：管理用户之间的关注关系
 */
public interface UserFollowService {


    /**
     * 关注用户 - 步骤:
     * 1. 检查是否已关注
     * 2. 创建或更新关注记录
     * 3. 更新互相关注状态
     * 4. 发布关注事件
     */
    boolean followUser(Long followerId, Long followingId, String remark);

    /**
     * 取消关注 - 步骤:
     * 1. 查找关注关系
     * 2. 更新状态为取消关注
     * 3. 更新互相关注状态
     * 4. 发布取消关注事件
     */
    boolean unfollowUser(Long followerId, Long followingId);


    /**
     * 获取粉丝列表（带在线状态）
     */
    List<FollowUserDTO> getFollowerUsersWithOnlineStatus(Long userId, int offset, int limit, String searchWords);

    /**
     * 获取互相关注好友列表
     */
    List<FollowUserDTO> getMutualFriendsWithOnlineStatus(Long userId);

    /**
     * 获取关注数量
     */
    Integer getFollowingCount(Long userId);

    /**
     * 获取粉丝数量
     */
    Integer getFollowerCount(Long userId);

    /**
     * 检查是否关注某用户
     */
    boolean isFollowing(Long followerId, Long followingId);

    /**
     * 更新互相关注状态
     */
    void updateMutualStatus(Long userId1, Long userId2);

    /**
     * 获取在线的关注好友列表（首页用）
     */
    List<FollowUserDTO> getOnlineFollowingUsers(Long userId, int offset, int limit);

    /**
     * 获取在线关注好友数量
     */
    Integer getOnlineFollowingCount(Long userId);

    /**
     * 获取所有关注好友列表（好友界面用，包含在线状态）
     */
    List<FollowUserDTO> getFollowingUsersWithOnlineStatus(Long userId, int offset, int limit, String searchWords);

    List<SimpleFollowerDTO> getAllSimpleFollowers(Long userId);
}