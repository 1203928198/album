package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.feed.entity.DynamicLike;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 动态点赞 Mapper 接口
 * 
 * @author ht
 * @since 2025-01-16
 */
@Mapper
public interface DynamicLikeMapper extends BaseMapper<DynamicLike> {

    @Select({
            "<script>",
            "SELECT dynamic_id FROM dynamic_like WHERE user_id = #{userId}",
            "AND dynamic_id IN",
            "<foreach collection='dynamicIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "</script>"
    })
    List<Long> selectLikedDynamicIds(@Param("userId") Long userId,
                                      @Param("dynamicIds") List<Long> dynamicIds);

    /**
     * 检查用户是否已点赞
     * 
     * @param dynamicId 动态ID
     * @param userId 用户ID
     * @return 点赞记录数
     */
    @Select("SELECT COUNT(*) FROM dynamic_like WHERE dynamic_id = #{dynamicId} AND user_id = #{userId}")
    int checkUserLiked(@Param("dynamicId") Long dynamicId, @Param("userId") Long userId);

    /**
     * 删除用户点赞记录
     * 
     * @param dynamicId 动态ID
     * @param userId 用户ID
     * @return 影响行数
     */
    @Delete("DELETE FROM dynamic_like WHERE dynamic_id = #{dynamicId} AND user_id = #{userId}")
    int deleteByDynamicIdAndUserId(@Param("dynamicId") Long dynamicId, @Param("userId") Long userId);
}





