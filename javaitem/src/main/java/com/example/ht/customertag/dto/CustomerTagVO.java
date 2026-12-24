package com.example.ht.customertag.dto;

import com.example.ht.user.dto.FollowUserDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户标签返回VO
 */
@Data
@Schema(description = "客户标签返回VO")
public class CustomerTagVO {
    
    @Schema(description = "标签ID")
    private Long id;
    
    @Schema(description = "标签名称")
    private String name;
    
    @Schema(description = "标签描述")
    private String description;
    
    @Schema(description = "客户列表")
    private List<FollowUserDTO> children;
    
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
    
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}



