package com.example.ht.feed.service;

import com.example.ht.common.PageResult;
import com.example.ht.feed.dto.DynamicCommentDTO;
import com.example.ht.feed.dto.DynamicPublishDTO;
import com.example.ht.feed.dto.DynamicQueryDTO;
import com.example.ht.feed.dto.UserDynamicDTO;

import java.util.Map;

/**
 * 动态服务接口
 * 
 * @author ht
 * @since 2025-08-29
 */
public interface DynamicService {

    /**
     * 发布动态
     * 
     * @param userId 用户ID
     * @param publishDTO 发布信息
     * @return 动态ID
     */
    Long publishDynamic(Long userId, DynamicPublishDTO publishDTO);

    /**
     * 删除动态
     * 
     * @param userId 用户ID
     * @param dynamicId 动态ID
     */
    void deleteDynamic(Long userId, Long dynamicId);

    /**
     * 获取用户时间线动态
     * 
     * @param userId 用户ID
     * @param queryDTO 查询条件
     * @return 动态列表
     */
    PageResult<UserDynamicDTO> getTimelineDynamic(Long userId, DynamicQueryDTO queryDTO);

    /**
     * 获取关注动态
     * 
     * @param userId 用户ID
     * @param queryDTO 查询条件
     * @return 关注动态列表
     */
    PageResult<UserDynamicDTO> getFollowingDynamic(Long userId, DynamicQueryDTO queryDTO);

    /**
     * 获取热门动态
     * 
     * @param userId 用户ID
     * @param queryDTO 查询条件
     * @return 热门动态列表
     */
    PageResult<UserDynamicDTO> getHotDynamic(Long userId, DynamicQueryDTO queryDTO);

    /**
     * 获取用户个人动态
     * 
     * @param userId 用户ID
     * @param viewerUserId 查看者用户ID
     * @param queryDTO 查询条件
     * @return 个人动态列表
     */
    PageResult<UserDynamicDTO> getUserDynamic(Long userId, Long viewerUserId, DynamicQueryDTO queryDTO);

    /**
     * 获取动态详情
     * 
     * @param dynamicId 动态ID
     * @param userId 当前用户ID
     * @return 动态详情
     */
    UserDynamicDTO getDynamicDetail(Long dynamicId, Long userId);

    /**
     * 点赞动态
     * 
     * @param userId 用户ID
     * @param dynamicId 动态ID
     * @return 是否成功
     */
    boolean likeDynamic(Long userId, Long dynamicId);

    /**
     * 取消点赞动态
     * 
     * @param userId 用户ID
     * @param dynamicId 动态ID
     * @return 是否成功
     */
    boolean unlikeDynamic(Long userId, Long dynamicId);

    /**
     * 评论动态
     * 
     * @param userId 用户ID
     * @param commentDTO 评论信息
     * @return 评论ID
     */
    Long commentDynamic(Long userId, DynamicCommentDTO commentDTO);

    /**
     * 删除评论
     * 
     * @param userId 用户ID
     * @param commentId 评论ID
     */
    void deleteComment(Long userId, Long commentId);

    /**
     * 获取动态评论列表
     * 
     * @param dynamicId 动态ID
     * @param queryDTO 查询条件
     * @return 评论列表
     */
    PageResult<DynamicCommentDTO> getDynamicComments(Long dynamicId, DynamicQueryDTO queryDTO);

    /**
     * 分享动态
     * 
     * @param userId 用户ID
     * @param dynamicId 动态ID
     * @param shareType 分享类型
     * @return 是否成功
     */
    boolean shareDynamic(Long userId, Long dynamicId, Integer shareType);

    /**
     * 统计用户动态数量
     * 
     * @param userId 用户ID
     * @param dynamicType 动态类型
     * @return 动态数量
     */
    Integer countUserDynamic(Long userId, Integer dynamicType);

    /**
     * 检查用户今日发布限制
     * 
     * @param userId 用户ID
     * @param dynamicType 动态类型
     * @return 是否超出限制
     */
    boolean checkDailyLimit(Long userId, Integer dynamicType);

    /**
     * 自动发布动态（系统触发）
     * 
     * @param userId 用户ID
     * @param dynamicType 动态类型
     * @param contentId 关联内容ID
     * @param content 动态内容
     * @return 动态ID
     */
    Long autoPublishDynamic(Long userId, Integer dynamicType, Long contentId, String content);

    /**
     * 获取今日动态
     * 
     * @param userId 用户ID
     * @param queryDTO 查询条件
     * @return 今日动态列表
     */
    PageResult<UserDynamicDTO> getTodayDynamic(Long userId, DynamicQueryDTO queryDTO);

    /**
     * 获取用户统计数据
     * 
     * @param targetUserId 目标用户ID
     * @param currentUserId 当前用户ID
     * @return 统计数据
     */
    Map<String, Object> getUserStats(Long targetUserId, Long currentUserId);
}
