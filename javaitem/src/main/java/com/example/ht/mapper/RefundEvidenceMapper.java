package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.RefundEvidence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 退款凭证记录 Mapper
 */
@Mapper
public interface RefundEvidenceMapper extends BaseMapper<RefundEvidence> {

    /**
     * 根据退款单号查询所有凭证记录（按时间正序）
     */
    @Select("SELECT * FROM refund_evidence WHERE refund_no = #{refundNo} ORDER BY create_time ASC")
    List<RefundEvidence> selectByRefundNo(@Param("refundNo") String refundNo);
}
