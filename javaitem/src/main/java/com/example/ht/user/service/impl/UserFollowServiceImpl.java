package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.service.EventPublisherService;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.dto.SimpleFollowerDTO;
import com.example.ht.user.entity.UserFollow;
import com.example.ht.user.entity.UserOnlineStatus;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.service.UserFollowService;
import com.example.ht.user.service.UserOnlineStatusService;
import com.example.ht.user.util.UserAvatarResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户关注服务实现
 * 关注流程步骤:
 * 1. 检查现有关注关系
 * 2. 创建或更新关注记录
 * 3. 更新互相关注状态
 * 4. 发布关注事件（如果对方在线）
 */
@Service
@RequiredArgsConstructor
public class UserFollowServiceImpl extends ServiceImpl<UserFollowMapper, UserFollow> implements UserFollowService {

    private final UserFollowMapper userFollowMapper;
    private final UserOnlineStatusService userOnlineStatusService;
    private final EventPublisherService eventPublisherService;
    private final ShopStatService shopStatService;
    private final UserAvatarResolver userAvatarResolver;

    @Override
    @Transactional
    @CacheEvict(value = "userStatistics", key = "#followerId")
    public boolean followUser(Long followerId, Long followingId, String remark) {
        // 步骤0: 验证不能关注自己
        if (followerId.equals(followingId)) {
            throw new IllegalArgumentException("不能关注自己");
        }

        // 步骤1: 检查现有关注关系
        UserFollow existingFollow = getFollowRelation(followerId, followingId);

        if (existingFollow != null) {
            if (existingFollow.getStatus() == 1) {
                return true; // 已经是关注状态
            }
            // 重新关注
            return reFollowUser(existingFollow, remark);
        }

        // 步骤2: 创建新的关注关系
        return createNewFollow(followerId, followingId, remark);
    }

    @Override
    @Transactional
    @CacheEvict(value = "userStatistics", key = "#followerId")

    public boolean unfollowUser(Long followerId, Long followingId) {
        // 步骤1: 查找关注关系
        UserFollow userFollow = getFollowRelation(followerId, followingId);
        if (userFollow == null || userFollow.getStatus() == 0) {
            return true;
        }

        // 步骤2: 更新状态为取消关注
        userFollow.setStatus(0);
        userFollow.setUpdateTime(LocalDateTime.now());
        boolean success = updateById(userFollow);

        if (success) {
            // 步骤3: 更新互相关注状态
            updateMutualStatus(followerId, followingId);
            shopStatService.queueShopStatViewSyncByUserId(followingId);

            // 步骤4: 发布取消关注事件
            eventPublisherService.publishFollowEvent(followerId, followingId, "unfollow", "用户取消关注");
        }

        return success;
    }

    @Override
    public List<FollowUserDTO> getFollowerUsersWithOnlineStatus(Long userId, int offset, int limit, String searchWords) {
        // 步骤1: 查询粉丝用户列表
        List<FollowUserDTO> followerUsers = userFollowMapper.selectFollowerUsersWithInfo(userId, offset, limit, searchWords);
        // 步骤2: 丰富在线状态信息（粉丝列表）
        return enrichOnlineStatusForFollowers(followerUsers);
    }

    @Override
    public List<FollowUserDTO> getMutualFriendsWithOnlineStatus(Long userId) {
        // 步骤1: 查询互相关注好友
        List<FollowUserDTO> mutualFriends = userFollowMapper.selectMutualFriendsWithInfo(userId);
        // 步骤2: 丰富在线状态信息（互关好友都是已关注状态）
        return enrichOnlineStatus(mutualFriends);
    }

    @Override
    public Integer getFollowingCount(Long userId) {
        // 查询关注数量
        QueryWrapper<UserFollow> wrapper = new QueryWrapper<>();
        wrapper.eq("follower_id", userId).eq("status", 1);
        return Math.toIntExact(count(wrapper));
    }

    @Override
    public Integer getFollowerCount(Long userId) {
        // 查询粉丝数量
        QueryWrapper<UserFollow> wrapper = new QueryWrapper<>();
        wrapper.eq("following_id", userId).eq("status", 1);
        return Math.toIntExact(count(wrapper));
    }

    @Override
    public boolean isFollowing(Long followerId, Long followingId) {
        // 检查关注关系
        QueryWrapper<UserFollow> wrapper = new QueryWrapper<>();
        wrapper.eq("follower_id", followerId)
                .eq("following_id", followingId)
                .eq("status", 1);
        return count(wrapper) > 0;
    }

    @Override
    public void updateMutualStatus(Long userId1, Long userId2) {
        // 步骤1: 检查双向关注状态
        boolean user1FollowsUser2 = isFollowing(userId1, userId2);
        boolean user2FollowsUser1 = isFollowing(userId2, userId1);

        // 步骤2: 更新userId1对userId2的互关状态
        if (user1FollowsUser2) {
            UserFollow follow1 = getFollowRelation(userId1, userId2);
            if (follow1 != null) {
                follow1.setIsMutual(user2FollowsUser1 ? 1 : 0);
                updateById(follow1);
            }
        }

        // 步骤3: 更新userId2对userId1的互关状态
        if (user2FollowsUser1) {
            UserFollow follow2 = getFollowRelation(userId2, userId1);
            if (follow2 != null) {
                follow2.setIsMutual(user1FollowsUser2 ? 1 : 0);
                updateById(follow2);
            }
        }
    }

    // ============ 私有方法 ============

    private UserFollow getFollowRelation(Long followerId, Long followingId) {
        QueryWrapper<UserFollow> wrapper = new QueryWrapper<>();
        wrapper.eq("follower_id", followerId).eq("following_id", followingId);
        return getOne(wrapper);
    }

    private boolean reFollowUser(UserFollow existingFollow, String remark) {
        existingFollow.setStatus(1);
        existingFollow.setRemark(remark);
        existingFollow.setFollowTime(LocalDateTime.now());
        existingFollow.setUpdateTime(LocalDateTime.now());

        boolean success = updateById(existingFollow);
        if (success) {
            updateMutualStatus(existingFollow.getFollowerId(), existingFollow.getFollowingId());
            shopStatService.queueShopStatViewSyncByUserId(existingFollow.getFollowingId());
            publishFollowEventIfOnline(existingFollow.getFollowerId(), existingFollow.getFollowingId(), "follow", remark);
        }
        return success;
    }

    private boolean createNewFollow(Long followerId, Long followingId, String remark) {
        UserFollow userFollow = new UserFollow();
        userFollow.setFollowerId(followerId);
        userFollow.setFollowingId(followingId);
        userFollow.setRemark(remark);
        userFollow.setFollowTime(LocalDateTime.now());
        userFollow.setIsMutual(0);
        userFollow.setStatus(1);
        userFollow.setCreateTime(LocalDateTime.now());
        userFollow.setUpdateTime(LocalDateTime.now());

        boolean success = save(userFollow);
        if (success) {
            updateMutualStatus(followerId, followingId);
            shopStatService.queueShopStatViewSyncByUserId(followingId);
            publishFollowEventIfOnline(followerId, followingId, "follow", remark);
        }
        return success;
    }

    private void publishFollowEventIfOnline(Long followerId, Long followingId, String action, String remark) {
//        if (userOnlineStatusService.isUserOnline(followingId)) {
            eventPublisherService.publishFollowEvent(followerId, followingId, action, remark);
//        }
    }

    private List<FollowUserDTO> enrichOnlineStatus(List<FollowUserDTO> users) {
        if (users == null || users.isEmpty()) {
            return users;
        }
        enrichFollowAvatars(users);

        // 批量获取在线状态
        List<Long> userIds = users.stream()
                .map(FollowUserDTO::getId)
                .collect(Collectors.toList());

        Map<Long, Boolean> onlineStatusMap = userOnlineStatusService.getBatchOnlineStatus(userIds);

        return users.stream().map(user -> {
            // 设置在线状态
            boolean isOnline = onlineStatusMap.getOrDefault(user.getId(), false);
            user.setIsOnline(isOnline ? 1 : 0);

            // 获取最新会话信息
            List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(user.getId());
            if (!sessions.isEmpty()) {
                UserOnlineStatus latestSession = sessions.stream()
                        .max((s1, s2) -> s2.getLastActiveTime().compareTo(s1.getLastActiveTime()))
                        .orElse(sessions.get(0));
                user.setLastActiveTime(latestSession.getLastActiveTime());
                user.setOnlineStatus(latestSession.getOnlineStatus());
            } else {
                user.setLastActiveTime(null);
                user.setOnlineStatus(0);
            }

            // 设置关注状态（因为这是关注列表，所以都是已关注）
            user.setIsFollowing(true);

            return user;
        }).collect(Collectors.toList());
    }




    @Override
    public List<FollowUserDTO> getOnlineFollowingUsers(Long userId, int offset, int limit) {
        // 步骤1: 查询所有关注用户
        List<FollowUserDTO> followingUsers = userFollowMapper.selectFollowingUsersWithInfo(userId, offset, limit, "");

        // 步骤2: 丰富在线状态并过滤出在线用户
        return enrichAndFilterOnlineUsers(followingUsers);
    }
    @Override
    public Integer getOnlineFollowingCount(Long userId) {
        // 先获取所有关注用户
        List<FollowUserDTO> allFollowing = userFollowMapper.selectFollowingUsersWithInfo(userId, 0, Integer.MAX_VALUE, "");

        // 批量检查在线状态
        List<Long> followingIds = allFollowing.stream()
                .map(FollowUserDTO::getId)
                .collect(Collectors.toList());

        Map<Long, Boolean> onlineStatusMap = userOnlineStatusService.getBatchOnlineStatus(followingIds);

        // 统计在线用户数量
        return (int) allFollowing.stream()
                .filter(user -> onlineStatusMap.getOrDefault(user.getId(), false))
                .count();
    }
    @Override
    public List<FollowUserDTO> getFollowingUsersWithOnlineStatus(Long userId, int offset, int limit, String searchWords) {
        // 步骤1: 查询关注用户列表
        List<FollowUserDTO> followingUsers = userFollowMapper.selectFollowingUsersWithInfo(userId, offset, limit, searchWords);
        // 步骤2: 丰富在线状态信息（不过滤）
        return enrichOnlineStatus(followingUsers);
    }

    // 新增：过滤出在线用户
    private List<FollowUserDTO> enrichAndFilterOnlineUsers(List<FollowUserDTO> users) {
        if (users == null || users.isEmpty()) {
            return Collections.emptyList();
        }
        enrichFollowAvatars(users);

        // 批量获取在线状态
        List<Long> userIds = users.stream()
                .map(FollowUserDTO::getId)
                .collect(Collectors.toList());

        Map<Long, Boolean> onlineStatusMap = userOnlineStatusService.getBatchOnlineStatus(userIds);

        return users.stream()
                .map(user -> {
                    // 设置在线状态
                    boolean isOnline = onlineStatusMap.getOrDefault(user.getId(), false);
                    user.setIsOnline(isOnline ? 1 : 0);

                    // 只在用户在线时获取详细会话信息
                    if (isOnline) {
                        List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(user.getId());
                        if (!sessions.isEmpty()) {
                            UserOnlineStatus latestSession = sessions.stream()
                                    .max((s1, s2) -> s2.getLastActiveTime().compareTo(s1.getLastActiveTime()))
                                    .orElse(sessions.get(0));
                            user.setLastActiveTime(latestSession.getLastActiveTime());
                            user.setOnlineStatus(latestSession.getOnlineStatus());
                        }
                    }

                    // 设置关注状态（因为这是关注列表，所以都是已关注）
                    user.setIsFollowing(true);

                    return user;
                })
                .filter(user -> user.getIsOnline() == 1) // 只保留在线用户
                .collect(Collectors.toList());
    }

    /**
     * 为粉丝列表丰富在线状态（粉丝列表的isFollowing根据互关状态判断）
     */
    private List<FollowUserDTO> enrichOnlineStatusForFollowers(List<FollowUserDTO> users) {
        if (users == null || users.isEmpty()) {
            return users;
        }
        enrichFollowAvatars(users);

        // 批量获取在线状态
        List<Long> userIds = users.stream()
                .map(FollowUserDTO::getId)
                .collect(Collectors.toList());

        Map<Long, Boolean> onlineStatusMap = userOnlineStatusService.getBatchOnlineStatus(userIds);

        return users.stream().map(user -> {
            // 设置在线状态
            boolean isOnline = onlineStatusMap.getOrDefault(user.getId(), false);
            user.setIsOnline(isOnline ? 1 : 0);

            // 获取最新会话信息
            List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(user.getId());
            if (!sessions.isEmpty()) {
                UserOnlineStatus latestSession = sessions.stream()
                        .max((s1, s2) -> s2.getLastActiveTime().compareTo(s1.getLastActiveTime()))
                        .orElse(sessions.get(0));
                user.setLastActiveTime(latestSession.getLastActiveTime());
                user.setOnlineStatus(latestSession.getOnlineStatus());
            } else {
                user.setLastActiveTime(null);
                user.setOnlineStatus(0);
            }

            // 粉丝列表的isFollowing：如果是互关（isMutual=1），则我也关注了对方
            user.setIsFollowing(user.getIsMutual() != null && user.getIsMutual() == 1);

            return user;
        }).collect(Collectors.toList());
    }

    @Override
    public List<SimpleFollowerDTO> getAllSimpleFollowers(Long userId) {
        // 使用Mapper查询所有粉丝
        List<SimpleFollowerDTO> list = userFollowMapper.selectAllSimpleFollowers(userId);
        if (list == null || list.isEmpty()) {
            return list;
        }
        java.util.Set<Long> docIds = list.stream()
                .map(SimpleFollowerDTO::getAvatarDocId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> urlMap = userAvatarResolver.resolveDocUrlsByIds(docIds);
        for (SimpleFollowerDTO dto : list) {
            if (dto == null) {
                continue;
            }
            dto.setAvatarUrl(userAvatarResolver.pick(dto.getAvatarUrl(), null, dto.getAvatarDocId(), urlMap));
        }
        return list;
    }

    private void enrichFollowAvatars(List<FollowUserDTO> users) {
        java.util.Set<Long> docIds = users.stream()
                .map(FollowUserDTO::getAvatarDocId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> urlMap = userAvatarResolver.resolveDocUrlsByIds(docIds);
        for (FollowUserDTO user : users) {
            if (user == null) {
                continue;
            }
            user.setAvatarUrl(userAvatarResolver.pick(user.getAvatarUrl(), user.getAvatarName(), user.getAvatarDocId(), urlMap));
        }
    }

}
