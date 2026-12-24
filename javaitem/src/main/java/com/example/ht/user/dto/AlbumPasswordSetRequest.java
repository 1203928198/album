package com.example.ht.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 设置相册访问密码请求DTO
 *
 * @author ht
 * @since 2024-12-03
 */
@Data
public class AlbumPasswordSetRequest {

    /**
     * 相册访问密码（4-6位数字）
     */
    @NotBlank(message = "相册密码不能为空")
    @Pattern(regexp = "^\\d{4,6}$", message = "密码必须为4-6位数字")
    private String albumPassword;

    /**
     * 可见性设置：0=所有人可见，1=密码访问
     */
    private Integer albumVisibility;
}
