package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("sys_user_pref")
public class SysUserPref {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String viewMode; // buy|sell
    private String categorySheetStyle; // style1|style2
    private String goodDetailStyle;  //  style1|style2
    private String previewStyle;  // waterfall | shoujihao | moments | list | three-grid-a/b | two-grid | two-fold | stall
    private Date updateTime;
}

