package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 极光一键登录请求DTO
 *
 * @author System
 * @date 2025-01-26
 */
@Data
@Schema(description = "极光一键登录请求")
public class JiguangLoginDTO {

    @NotBlank(message = "loginToken不能为空")
    @Schema(description = "极光返回的loginToken", required = true, example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
    private String loginToken;

    @Schema(description = "设备信息", example = "iPhone 13 Pro")
    private String device;

    @Schema(description = "设备系统版本", example = "iOS 15.0")
    private String deviceInfo;

    @Schema(description = "IP地址", example = "192.168.1.100")
    private String ipAddress;
}
