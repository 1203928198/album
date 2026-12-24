package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单状态变更日志实体
 *
 * @author ysg
 * @date 2025-11-30
 */
@Data
@TableName("order_state_log")
public class OrderStateLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 订单ID
     */
    @TableField("order_id")
    private Long orderId;

    /**
     * 订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 原状态
     */
    @TableField("from_status")
    private Integer fromStatus;

    /**
     * 目标状态
     */
    @TableField("to_status")
    private Integer toStatus;

    /**
     * 操作人ID
     */
    @TableField("operator_id")
    private Long operatorId;

    /**
     * 操作人类型: 1-买家, 2-卖家, 3-系统, 4-管理员
     */
    @TableField("operator_type")
    private Integer operatorType;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
