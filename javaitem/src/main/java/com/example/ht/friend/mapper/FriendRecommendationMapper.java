package com.example.ht.friend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.ht.friend.dto.UserRecommendDTO;
import com.example.ht.friend.entity.FriendRecommendation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 好友推荐 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface FriendRecommendationMapper extends BaseMapper<FriendRecommendation> {

    /**
     * 分页查询用户推荐列表
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @return 推荐列表
     */
    IPage<UserRecommendDTO> selectRecommendationList(
            @Param("page") IPage<UserRecommendDTO> page,
            @Param("userId") Long userId
    );

    /**
     * 生成基于共同好友的推荐
     * 
     * @param userId 用户ID
     * @param limit 推荐数量限制
     * @return 影响行数
     */
    int generateMutualFriendsRecommendations(@Param("userId") Long userId, @Param("limit") Integer limit);

    /**
     * 清理过期的推荐数据
     * 
     * @param days 保留天数
     * @return 影响行数
     */
    int cleanExpiredRecommendations(@Param("days") Integer days);
}