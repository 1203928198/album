package com.example.ht.shop.dto;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;

/**
 * 把 Long 序列化成 JSON 数字（而不是字符串）。
 *
 * <p>背景：{@code ApplicationConfig} 全局注册了
 * {@code simpleModule.addSerializer(Long.class, ToStringSerializer.instance)}，
 * 目的是避免前端 JS 大整数精度丢失。但证书部署器（certificate-deployer，Go 实现）
 * 的 {@code deployTask} 结构体把 id/shopId/certDocId/privateKeyDocId 声明为 {@code int64}，
 * 收到字符串会直接报
 * {@code json: cannot unmarshal string into Go struct field deployTask.data.id of type int64}，
 * 导致部署器永远领不到任务（每 5 秒刷一次该错误）。</p>
 *
 * <p>因此对这套「机器对机器」的内部接口按字段覆盖为数字，全局配置保持不变。</p>
 */
public class LongToNumberSerializer extends JsonSerializer<Long> {

    @Override
    public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
        } else {
            gen.writeNumber(value.longValue());
        }
    }
}
