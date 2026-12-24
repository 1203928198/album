package com.example.ht.wechat.official;

import lombok.Data;
import javax.validation.constraints.*;
import java.util.Map;

@Data
public class OfficialTemplateMessage {
    @NotNull @Positive
    private Long userId;
    @NotBlank
    private String templateId;
    @NotEmpty
    private Map<String, Map<String, String>> data;
    private String url;
    private Map<String,String> miniprogram;
}
