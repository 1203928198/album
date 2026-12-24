package com.example.ht.membership.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

@Data
public class AdminCardSecretDTO {
    @TableId(type = IdType.AUTO)
    private Integer id;

    @TableField("card_account")
    private String cardAccount;
    @TableField("is_activated")
    private Integer isActivated;
    /** 卡密密码（明码存储，注意实际业务需评估安全性） */
    @TableField("card_password")
    private String cardPassword;
    private String packageName;

    @TableField("card_type")
    private Integer cardType;

    /** 激活人用户ID */
    private Long activatedUserId;

    /** 激活人昵称 */
    private String activatedNickname;

    /** 激活人头像 */
    private String activatedAvatar;

}
