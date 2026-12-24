package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.*;

/**
 * 管理后台用户信息编辑DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminUserEditDTO {

    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long id;

    /**
     * 昵称
     */
    @Size(min = 2, max = 20, message = "昵称长度必须在2-20字符之间")
    @Pattern(regexp = "^[\\u4e00-\\u9fa5a-zA-Z0-9_-]+$", message = "昵称只能包含中文、英文、数字、下划线和横线")
    private String nickname;

    /**
     * 邮箱
     */
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过100字符")
    private String email;

    /**
     * 手机号
     */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 性别：0-未知，1-男，2-女
     */
    @Min(value = 0, message = "性别值不正确")
    @Max(value = 2, message = "性别值不正确")
    private Integer gender;

    /**
     * 编辑原因
     */
    @Size(max = 200, message = "编辑原因不能超过200字符")
    private String reason;

    /**
     * 获取用户ID - 别名方法，为兼容旧代码
     */
    public Long getUserId() {
        return this.id;
    }

    /**
     * 设置用户ID - 别名方法，为兼容旧代码
     */
    public void setUserId(Long userId) {
        this.id = userId;
    }
}