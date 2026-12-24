package com.example.ht.canal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Canal → ES 同步失败后进入死信队列的消息体。
 *
 * <p>记录目标操作（商品/分类 + 同步/删除）、主键以及已重试次数与最后错误，
 * 供 {@link CanalEsDeadLetterRetryTask} 定时轮询捞起重试。
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class CanalEsDeadLetterMessage {

    /** 目标操作 */
    private CanalEsOperation operation;

    /** 目标记录主键 */
    private Long id;

    /** 商品来源；旧死信无此字段时走通用队列。 */
    private Integer sourceType;

    /** 仅本机标记本次为死信重投，不改变历史消息协议。 */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private boolean retryDelivery;

    /** 已进入死信队列重试的次数（超过上限后永久丢弃） */
    private int retryCount;

    /** 最后一次失败时间戳（毫秒） */
    private long lastErrorTime;

    /** 最后一次失败原因（截断保存，避免消息过大） */
    private String lastError;

    /** 事件提交时间戳（毫秒，端到端延迟计算基准；死信重投保留原值，延迟包含死信等待时间） */
    private long submittedAt;
}
