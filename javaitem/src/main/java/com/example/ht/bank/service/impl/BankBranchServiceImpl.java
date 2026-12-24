package com.example.ht.bank.service.impl;

import com.example.ht.bank.entity.BankBranch;
import com.example.ht.bank.mapper.BankBranchMapper;
import com.example.ht.bank.service.BankBranchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 银行支行联行号服务实现类
 */
@Service
public class BankBranchServiceImpl implements BankBranchService {

    @Autowired
    private BankBranchMapper bankBranchMapper;

    @Override
    public List<BankBranch> search(String keyword, Integer limit) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>();
        }

        String trimmedKeyword = keyword.trim();
        int searchLimit = (limit != null && limit > 0) ? limit : 20;

        // 判断是否为纯数字（联行号搜索）
        if (trimmedKeyword.matches("^\\d+$")) {
            // 按联行号前缀匹配
            return bankBranchMapper.selectByBranchCodePrefix(trimmedKeyword, searchLimit);
        } else {
            // 按支行名称模糊匹配
            return bankBranchMapper.selectByBranchNameLike(trimmedKeyword, searchLimit);
        }
    }

    @Override
    public BankBranch getByBranchCode(String branchCode) {
        if (branchCode == null || branchCode.trim().isEmpty()) {
            return null;
        }
        return bankBranchMapper.selectByBranchCode(branchCode.trim());
    }
}
