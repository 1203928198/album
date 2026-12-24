package com.example.ht.shop.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import lombok.Data;

/**
 * 自有域名部署任务（下发给 Go 部署器的内部 DTO）。
 *
 * <p><b>注意</b>：这几个 Long 字段必须序列化成 JSON 数字。全局
 * {@code ApplicationConfig} 把 Long 统一序列化为字符串（防前端精度丢失），
 * 但部署器的 Go 结构体声明为 {@code int64}，收到字符串会报
 * {@code cannot unmarshal string into ... of type int64} 并永远领不到任务。
 * 改动前请先看 {@link LongToNumberSerializer} 的说明。</p>
 */
@Data
public class DomainDeployTaskDTO {

    @JsonSerialize(using = LongToNumberSerializer.class)
    private Long id;

    @JsonSerialize(using = LongToNumberSerializer.class)
    private Long shopId;

    private String action;
    private String domain;
    private String protocol;

    @JsonSerialize(using = LongToNumberSerializer.class)
    private Long certDocId;

    @JsonSerialize(using = LongToNumberSerializer.class)
    private Long privateKeyDocId;

    private String configVersion;
}
