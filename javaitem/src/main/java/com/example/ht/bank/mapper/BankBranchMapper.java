package com.example.ht.bank.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.bank.entity.BankBranch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 银行支行联行号Mapper接口
 */
@Mapper
public interface BankBranchMapper extends BaseMapper<BankBranch> {

    /**
     * 按联行号精确查询
     */
    @Select("SELECT * FROM bank_branch WHERE branch_code = #{branchCode}")
    BankBranch selectByBranchCode(@Param("branchCode") String branchCode);

    /**
     * 按联行号前缀匹配查询
     */
    @Select("SELECT * FROM bank_branch WHERE branch_code LIKE CONCAT(#{keyword}, '%') ORDER BY branch_code LIMIT #{limit}")
    List<BankBranch> selectByBranchCodePrefix(@Param("keyword") String keyword, @Param("limit") Integer limit);

    /**
     * 按支行名称模糊查询
     */
    @Select("SELECT * FROM bank_branch WHERE branch_name LIKE CONCAT('%', #{keyword}, '%') ORDER BY branch_code LIMIT #{limit}")
    List<BankBranch> selectByBranchNameLike(@Param("keyword") String keyword, @Param("limit") Integer limit);

    /**
     * 按总行名称查询
     */
    @Select("SELECT * FROM bank_branch WHERE bank_name = #{bankName} ORDER BY branch_code LIMIT #{limit}")
    List<BankBranch> selectByBankName(@Param("bankName") String bankName, @Param("limit") Integer limit);
}
