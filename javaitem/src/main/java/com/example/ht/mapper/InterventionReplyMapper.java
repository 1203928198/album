package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.InterventionReply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 介入回复Mapper
 *
 * @author ysg
 * @date 2026-02-22
 */
@Mapper
public interface InterventionReplyMapper extends BaseMapper<InterventionReply> {

    /**
     * 根据介入编号查询所有回复
     *
     * @param interventionNo 介入编号
     * @return 回复列表
     */
    @Select("SELECT * FROM intervention_reply WHERE intervention_no = #{interventionNo} ORDER BY create_time ASC")
    List<InterventionReply> selectByInterventionNo(@Param("interventionNo") String interventionNo);
}
