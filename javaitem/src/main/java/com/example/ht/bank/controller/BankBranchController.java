package com.example.ht.bank.controller;

import com.example.ht.bank.entity.BankBranch;
import com.example.ht.bank.service.BankBranchService;
import com.example.ht.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 银行支行联行号控制器
 */
@RestController
@RequestMapping("/bank/branch")
@CrossOrigin(origins = "*")
public class BankBranchController {

    @Autowired
    private BankBranchService bankBranchService;

    /**
     * 搜索联行号
     * @param keyword 关键词（支行名称或联行号）
     * @param limit 返回条数限制，默认20
     * @return 匹配的联行号列表
     */
    @GetMapping("/search")
    public Result<List<BankBranch>> search(
            @RequestParam String keyword,
            @RequestParam(required = false, defaultValue = "20") Integer limit) {
        try {
            List<BankBranch> result = bankBranchService.search(keyword, limit);
            return Result.success(result);
        } catch (Exception e) {
            return Result.error("搜索联行号失败: " + e.getMessage());
        }
    }

    /**
     * 根据联行号查询详情
     * @param branchCode 联行号
     * @return 联行号信息
     */
    @GetMapping("/{branchCode}")
    public Result<BankBranch> getByBranchCode(@PathVariable String branchCode) {
        try {
            BankBranch branch = bankBranchService.getByBranchCode(branchCode);
            if (branch != null) {
                return Result.success(branch);
            } else {
                return Result.error("未找到对应的联行号信息");
            }
        } catch (Exception e) {
            return Result.error("查询联行号失败: " + e.getMessage());
        }
    }
}
