package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单平台介入实体
 *
 * 【重要】字段命名规则:
 * - 使用驼峰命名，MyBatis-Plus会自动转换为下划线
 * - 不需要显式添加@TableField注解（除非字段名不符合驼峰规则）
 *
 * @author ysg
 * @date 2025-11-30
 * @modified 2026-02-08 修复字段映射问题
 */
@Data
@TableName("order_intervention")
public class OrderIntervention {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 介入编号 (对应数据库 intervention_no)
     */
    private String interventionNo;

    /**
     * 订单ID (对应数据库 order_id)
     */
    private Long orderId;

    /**
     * 订单号 (对应数据库 order_no)
     */
    private String orderNo;

    /**
     * 申请人ID (对应数据库 applicant_id)
     */
    private Long applicantId;

    /**
     * 申请人类型: 1-买家, 2-卖家 (对应数据库 applicant_type)
     */
    private Integer applicantType;

    /**
     * 介入原因类型 (对应数据库 intervention_type)
     * 【修改】原字段名 reasonType，现改为 interventionType
     */
    private String interventionType;

    /**
     * 介入原因描述 (对应数据库 reason)
     * 【修改】原字段名 reasonDesc，现改为 reason
     */
    private String reason;

    /**
     * 证据图片（JSON数组）(对应数据库 evidence_images)
     */
    private String evidenceImages;

    /**
     * 证据说明 (对应数据库 evidence_desc)
     */
    private String evidenceDesc;

    /**
     * 状态: 0-待受理, 1-受理中, 2-判决中, 3-已判决 (对应数据库 status)
     */
    private Integer status;

    /**
     * 处理管理员ID (对应数据库 operator_id)
     * 【修改】原字段名 handlerAdminId，现改为 operatorId
     */
    private Long operatorId;

    /**
     * 操作人姓名 (对应数据库 operator_name)
     * 【新增】原实体缺少此字段
     */
    private String operatorName;

    /**
     * 处理结果/判决说明 (对应数据库 result)
     * 【修改】原字段名 judgmentDesc，现改为 result
     */
    private String result;

    /**
     * 判决结果: 1-支持买家, 2-支持卖家, 3-各退一步 (对应数据库 judgment_result)
     */
    private Integer judgmentResult;

    /**
     * 退款金额/补偿金额（部分退款时记录实际退款金额）(对应数据库 compensation_amount)
     */
    private BigDecimal compensationAmount;

    /**
     * 判决时间 (对应数据库 judgment_time)
     */
    private LocalDateTime judgmentTime;

    /**
     * 受理时间 (对应数据库 accept_time)
     */
    private LocalDateTime acceptTime;

    /**
     * 创建时间 (对应数据库 create_time)
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间 (对应数据库 update_time)
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
