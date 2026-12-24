package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.RefundEventLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 退款事件日志 Mapper
 */
@Mapper
public interface RefundEventLogMapper extends BaseMapper<RefundEventLog> {

    /**
     * 根据退款单号查询事件日志（按时间正序）
     */
    @Select("SELECT * FROM refund_event_log WHERE refund_no = #{refundNo} ORDER BY create_time ASC, id ASC")
    List<RefundEventLog> selectByRefundNo(@Param("refundNo") String refundNo);
}
