package com.example.ht.bank.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 银行支行联行号实体类
 */
@Data
@TableName("bank_branch")
public class BankBranch {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 联行号
     */
    private String branchCode;

    /**
     * 联行名称/支行名称
     */
    private String branchName;

    /**
     * 总行银行号
     */
    private String bankCode;

    /**
     * 总行银行名称
     */
    private String bankName;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
