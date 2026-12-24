package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.ProductAudit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 商品审核Mapper接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface ProductAuditMapper extends BaseMapper<ProductAudit> {

    /**
     * 根据商品ID查询最新审核记录
     * 
     * @param productId 商品ID
     * @return 审核记录
     */
    @Select("SELECT * FROM product_audit WHERE product_id = #{productId} AND deleted = 0 ORDER BY create_time DESC LIMIT 1")
    ProductAudit selectLatestByProductId(@Param("productId") Long productId);

    /**
     * 根据商品ID查询所有审核记录
     * 
     * @param productId 商品ID
     * @return 审核记录列表
     */
    @Select("SELECT * FROM product_audit WHERE product_id = #{productId} AND deleted = 0 ORDER BY create_time DESC")
    List<ProductAudit> selectByProductId(@Param("productId") Long productId);

    /**
     * 查询待审核的记录
     * 
     * @return 待审核记录列表
     */
    @Select("SELECT * FROM product_audit WHERE audit_status = 0 AND deleted = 0 ORDER BY create_time ASC")
    List<ProductAudit> selectPendingAudits();

    /**
     * 统计各状态审核数量
     * 
     * @return 统计结果
     */
    @Select("SELECT audit_status, COUNT(*) as count FROM product_audit WHERE deleted = 0 GROUP BY audit_status")
    List<Map<String, Object>> selectAuditStatistics();

    /**
     * 统计违规类型分布
     * 
     * @return 违规类型统计
     */
    @Select("SELECT violation_type, COUNT(*) as count FROM product_audit WHERE audit_status = 2 AND violation_type IS NOT NULL AND deleted = 0 GROUP BY violation_type")
    List<Map<String, Object>> selectViolationStatistics();

    /**
     * 查询审核人员工作量统计
     * 
     * @return 审核人员统计
     */
    @Select("SELECT auditor_id, COUNT(*) as audit_count FROM product_audit WHERE auditor_id IS NOT NULL AND deleted = 0 GROUP BY auditor_id ORDER BY audit_count DESC")
    List<Map<String, Object>> selectAuditorStatistics();
}