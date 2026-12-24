package com.example.ht.newdata.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 管理员密码短信重置请求（需求 4：重置登录密码 / 操作密码）。
 *
 * <p>同一份请求体服务两个接口：</p>
 * <ul>
 *   <li>{@code POST /administrator/password/reset-code}：只用 adminId + passwordType，向目标管理员
 *       绑定的手机号发送验证码；</li>
 *   <li>{@code POST /administrator/password/reset}：额外带 smsCode + newPassword 完成重置。</li>
 * </ul>
 *
 * <p>把"重置哪种密码"做成显式参数，而不是拆两个接口：登录密码与操作密码的重置流程
 * （发码 → 校验 → 改密 → 踢下线）完全一致，只有落库字段不同。</p>
 *
 * @author ht
 * @since 2026-10-20
 */
@Data
public class AdminPasswordResetDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标管理员ID（admin_user.id）。本人重置也需显式传自己的ID，后端会与登录态比对。 */
    @NotNull(message = "管理员ID不能为空")
    private Integer adminId;

    /**
     * 密码类型：
     * <ul>
     *   <li>{@code LOGIN} —— 登录密码（admin_user.password）</li>
     *   <li>{@code OPERATION} —— 操作密码/操作码（admin_user.operation_password）</li>
     * </ul>
     */
    @NotBlank(message = "密码类型不能为空")
    private String passwordType;

    /** 短信验证码（重置时必填） */
    private String smsCode;

    /** 新密码（重置时必填；登录密码与操作密码都要求 6~64 位） */
    private String newPassword;
}
