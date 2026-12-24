package com.example.ht.bank.service;

import com.example.ht.bank.entity.BankBranch;

import java.util.List;

/**
 * 银行支行联行号服务接口
 */
public interface BankBranchService {

    /**
     * 搜索联行号
     * @param keyword 关键词（支行名称或联行号）
     * @param limit 返回条数限制
     * @return 匹配的联行号列表
     */
    List<BankBranch> search(String keyword, Integer limit);

    /**
     * 根据联行号查询
     * @param branchCode 联行号
     * @return 联行号信息
     */
    BankBranch getByBranchCode(String branchCode);
}
