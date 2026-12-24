package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 极光一键登录响应DTO
 *
 * @author System
 * @date 2025-01-26
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "极光一键登录响应")
public class JiguangLoginResponseDTO {

    @Schema(description = "JWT Token", example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
    private String token;

    @Schema(description = "用户信息")
    private UserInfoDTO user;

    @Schema(description = "是否新用户", example = "false")
    private Boolean isNewUser;

    /**
     * 用户信息DTO（内部类）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "用户信息")
    public static class UserInfoDTO {
        @Schema(description = "用户ID", example = "123456")
        private Long userId;

        @Schema(description = "手机号", example = "13800138000")
        private String phone;

        @Schema(description = "昵称", example = "用户_138****8000")
        private String nickname;

        @Schema(description = "头像URL", example = "https://example.com/avatar/default.png")
        private String avatarUrl;

        @Schema(description = "头像文件名", example = "default.png")
        private String avatarName;
    }
}
