package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.feed.entity.DynamicComment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 动态评论 Mapper，仅提供时间线互动状态的批量读取。 */
@Mapper
public interface DynamicCommentMapper extends BaseMapper<DynamicComment> {

    @Select({
            "<script>",
            "SELECT dynamic_id FROM dynamic_comment WHERE user_id = #{userId}",
            "AND dynamic_id IN",
            "<foreach collection='dynamicIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "</script>"
    })
    List<Long> selectCommentedDynamicIds(@Param("userId") Long userId,
                                          @Param("dynamicIds") List<Long> dynamicIds);
}
