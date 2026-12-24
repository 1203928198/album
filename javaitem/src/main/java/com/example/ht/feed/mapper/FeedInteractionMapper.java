package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.ht.feed.dto.FeedInteractionDTO;
import com.example.ht.feed.entity.FeedInteraction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 动态互动 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface FeedInteractionMapper extends BaseMapper<FeedInteraction> {

    /**
     * 查询动态的互动列表
     * 
     * @param page 分页对象
     * @param feedId 动态ID
     * @param interactionType 互动类型
     * @return 互动列表
     */
    IPage<FeedInteractionDTO> selectInteractionList(
            @Param("page") IPage<FeedInteractionDTO> page,
            @Param("feedId") Long feedId,
            @Param("interactionType") Integer interactionType
    );

    /**
     * 查询用户对动态的互动记录
     * 
     * @param feedId 动态ID
     * @param userId 用户ID
     * @param interactionType 互动类型
     * @return 互动记录
     */
    @Select("SELECT * FROM feed_interaction " +
            "WHERE feed_id = #{feedId} AND user_id = #{userId} AND interaction_type = #{interactionType}")
    FeedInteraction selectUserInteraction(
            @Param("feedId") Long feedId,
            @Param("userId") Long userId,
            @Param("interactionType") Integer interactionType
    );

    /**
     * 统计动态的某种互动数量
     * 
     * @param feedId 动态ID
     * @param interactionType 互动类型
     * @return 互动数量
     */
    @Select("SELECT COUNT(*) FROM feed_interaction " +
            "WHERE feed_id = #{feedId} AND interaction_type = #{interactionType}")
    Integer countInteractionByType(
            @Param("feedId") Long feedId,
            @Param("interactionType") Integer interactionType
    );
}