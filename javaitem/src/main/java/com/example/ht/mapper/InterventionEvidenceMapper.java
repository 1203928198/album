package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.InterventionEvidence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 介入补充证据Mapper
 *
 * @author ysg
 * @date 2026-02-08
 */
@Mapper
public interface InterventionEvidenceMapper extends BaseMapper<InterventionEvidence> {

    /**
     * 根据介入编号查询所有证据
     *
     * @param interventionNo 介入编号
     * @return 证据列表
     */
    @Select("SELECT * FROM intervention_evidence WHERE intervention_no = #{interventionNo} ORDER BY create_time ASC")
    List<InterventionEvidence> selectByInterventionNo(@Param("interventionNo") String interventionNo);

    /**
     * 根据订单号查询所有证据
     *
     * @param orderNo 订单号
     * @return 证据列表
     */
    @Select("SELECT * FROM intervention_evidence WHERE order_no = #{orderNo} ORDER BY create_time ASC")
    List<InterventionEvidence> selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 统计某介入的证据数量
     *
     * @param interventionNo 介入编号
     * @return 证据数量
     */
    @Select("SELECT COUNT(*) FROM intervention_evidence WHERE intervention_no = #{interventionNo}")
    int countByInterventionNo(@Param("interventionNo") String interventionNo);
}
