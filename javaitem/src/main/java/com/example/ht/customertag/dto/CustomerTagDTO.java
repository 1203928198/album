package com.example.ht.customertag.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户标签DTO
 */
@Data
@Schema(description = "客户标签DTO")
public class CustomerTagDTO {
    
    @Schema(description = "标签ID")
    private Long id;
    
    @NotBlank(message = "标签名称不能为空")
    @Schema(description = "标签名称", required = true)
    private String name;
    
    @Schema(description = "标签描述")
    private String description;
    
    @Schema(description = "客户ID列表")
    private List<Long> customerIds;
    
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
    
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}



