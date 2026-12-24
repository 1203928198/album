package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退款事件日志
 * 记录退款流程中的所有操作事件，支持多轮拒绝/重申历史
 */
@Data
@TableName("refund_event_log")
public class RefundEventLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 退款单号 */
    @TableField("refund_no")
    private String refundNo;

    /** 事件类型: APPLY/MODIFY/REJECT/APPROVE/SUPPLEMENT/SELLER_EVIDENCE/RETURN_SHIP/PLATFORM_INTERVENE/REFUND_SUCCESS/REFUND_FAIL/CLOSE/CANCEL */
    @TableField("event_type")
    private String eventType;

    /** 操作角色: buyer/seller/platform/system */
    @TableField("event_role")
    private String eventRole;

    /** 事件描述 */
    @TableField("event_desc")
    private String eventDesc;

    /** 事件详情(JSON)，如凭证图片等 */
    @TableField("event_detail")
    private String eventDetail;

    /** 操作人ID */
    @TableField("operator_id")
    private Long operatorId;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
