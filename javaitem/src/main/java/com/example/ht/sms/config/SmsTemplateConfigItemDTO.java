package com.example.ht.sms.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Schema(description = "短信模板配置项")
public class SmsTemplateConfigItemDTO {

    @Schema(description = "模板业务编码，例如 BIND_PHONE")
    private String code;

    @Schema(description = "模板名称")
    private String name;

    @Schema(description = "模板 ID")
    private String templateId;

    @Schema(description = "模板说明")
    private String description;
}
