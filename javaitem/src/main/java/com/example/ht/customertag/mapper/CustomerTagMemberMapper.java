package com.example.ht.customertag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.customertag.entity.CustomerTagMember;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 客户标签成员Mapper接口
 */
@Mapper
public interface CustomerTagMemberMapper extends BaseMapper<CustomerTagMember> {
    
    /**
     * 根据标签ID查询客户ID列表
     */
    @Select("SELECT customer_id FROM customer_tag_member WHERE tag_id = #{tagId} AND deleted = 0")
    List<Long> selectCustomerIdsByTagId(@Param("tagId") Long tagId);

    @Select({
            "<script>",
            "SELECT DISTINCT customer_id ",
            "FROM customer_tag_member ",
            "WHERE deleted = 0 ",
            "  AND tag_id IN ",
            "  <foreach collection='tagIds' item='id' open='(' separator=',' close=')'>",
            "    #{id}",
            "  </foreach>",
            "</script>"
    })
    List<Long> selectDistinctCustomerIdsByTagIds(@Param("tagIds") List<Long> tagIds);

    @Select({
            "<script>",
            "SELECT COUNT(1) ",
            "FROM customer_tag_member ",
            "WHERE deleted = 0 ",
            "  AND customer_id = #{customerId} ",
            "  AND tag_id IN ",
            "  <foreach collection='tagIds' item='id' open='(' separator=',' close=')'>",
            "    #{id}",
            "  </foreach>",
            "</script>"
    })
    int countCustomerInTags(@Param("customerId") Long customerId, @Param("tagIds") List<Long> tagIds);
    
    @Select("SELECT tag_id FROM customer_tag_member WHERE customer_id = #{customerId} AND deleted = 0")
    List<Long> selectTagIdsByCustomerId(@Param("customerId") Long customerId);

    /**
     * 根据标签ID逻辑删除所有成员
     */
    @Update("UPDATE customer_tag_member SET deleted = 1 WHERE tag_id = #{tagId}")
    int deleteByTagId(@Param("tagId") Long tagId);
    
    /**
     * 根据标签ID物理删除所有成员（用于更新时避免唯一索引冲突）
     */
    @Delete("DELETE FROM customer_tag_member WHERE tag_id = #{tagId}")
    int physicalDeleteByTagId(@Param("tagId") Long tagId);
}

