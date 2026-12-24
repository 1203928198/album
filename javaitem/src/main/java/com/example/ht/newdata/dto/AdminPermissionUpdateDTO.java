package com.example.ht.newdata.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 更新子管理员权限集合的请求体
 *
 * @author ht
 */
@Data
public class AdminPermissionUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 目标管理员ID（admin_user.id），只能为子管理员
     */
    @NotNull(message = "管理员ID不能为空")
    private Integer adminId;

    /**
     * 权限编码集合。仅允许传入 {@link AdminPermissionItemVO#getCode()} 中的编码；
     * 传空集合表示该子管理员不拥有任何细分权限。
     */
    private List<String> permissionCodes = new ArrayList<>();
}
