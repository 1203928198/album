package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户认证表实体（sys_user_auth）
 */
@Data
@TableName("sys_user_auth")
public class SysUserAuth {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    /** 认证类型：1-个人，2-企业 */
    private Integer authType;
    private String realName;
    private String idCard;
    private String companyName;
    private String businessLicense;
    /** 认证状态：0-待审核，1-已通过，2-已拒绝 */
    private Integer authStatus;
    private LocalDateTime authTime;
    private String rejectReason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

