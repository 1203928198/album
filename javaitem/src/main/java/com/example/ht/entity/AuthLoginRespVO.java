package com.example.ht.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * @ClassName: AuthLoginRespVO
 * @Description:
 * @Author: zhangzongwen
 * @Date: 2025/9/24
 * @Version: 1.0
 */
@Data
public class AuthLoginRespVO {
    private Integer id;
    private String userName;
    private String password;
    private String realName;
    private Integer gender;
    private String phone;
    private String email;
    private String avatar;
    private String lastLoginTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer status;

    // 添加token字段用于返回JWT令牌
    private String token;

    /**
     * 本次签发 token 的过期时间戳（毫秒，epoch 毫秒），取自 token 自身的 exp，二者恒等。
     *
     * <p>需求48：管理端「登录设置」只读展示「管理端登录时长（当前生效）」。
     * 前端既可按 {@code expireAt - Date.now()} 换算出当前生效时长（毫秒），
     * 也可直接解析 token 的 exp；二者数值一致。</p>
     *
     * <p>永久登录（{@code system_config.admin_login_expire_ms} 为 0 / -1 或未配置）时，
     * 这里是「当前时间 + 100 年」的时间戳，不代表 token 会立即过期。</p>
     */
    private Long expireAt;
}
