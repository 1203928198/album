package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.WalletAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 钱包账户数据访问层接口
 */
@Mapper
public interface WalletAccountMapper extends BaseMapper<WalletAccount> {
    
    /**
     * 根据用户ID和账户类型查询账户
     */
    @Select("SELECT * FROM wallet_account WHERE user_id = #{userId} AND account_type = #{accountType}")
    WalletAccount findByUserIdAndType(@Param("userId") Long userId, @Param("accountType") Integer accountType);
    
    /**
     * 更新账户余额（使用分为单位）
     * @param amount 金额（元），会在SQL中转换为分
     */
    @Update("UPDATE wallet_account SET " +
            "balance_cent = balance_cent + (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType}")
    int updateBalance(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);
    
    /**
     * 更新待结算金额（使用分为单位）
     * @param amount 金额（元），会在SQL中转换为分
     */
    @Update("UPDATE wallet_account SET " +
            "pending_amount_cent = pending_amount_cent + (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType}")
    int updatePendingAmount(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);
    
    /**
     * 冻结账户金额（使用分为单位）
     * @param amount 金额（元），会在SQL中转换为分
     */
    @Update("UPDATE wallet_account SET " +
            "balance_cent = balance_cent - (#{amount} * 100), " +
            "frozen_amount_cent = frozen_amount_cent + (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType} AND balance_cent >= (#{amount} * 100)")
    int freezeAmount(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);
    
    /**
     * 解冻账户金额（使用分为单位）
     * @param amount 金额（元），会在SQL中转换为分
     */
    @Update("UPDATE wallet_account SET " +
            "frozen_amount_cent = frozen_amount_cent - (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType} AND frozen_amount_cent >= (#{amount} * 100)")
    int unfreezeAmount(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);

    /**
     * 扣减冻结金额（提现成功时使用）
     * 直接从冻结金额中扣除，不退回余额
     * @param amount 金额（元）
     */
    @Update("UPDATE wallet_account SET " +
            "frozen_amount_cent = frozen_amount_cent - (#{amount} * 100), " +
            "total_withdraw_cent = total_withdraw_cent + (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType} AND frozen_amount_cent >= (#{amount} * 100)")
    int deductFrozenAmount(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);

    /**
     * 解冻金额并退回余额（提现失败时使用）
     * 从冻结金额扣除，同时加回到可用余额
     * @param amount 金额（元）
     */
    @Update("UPDATE wallet_account SET " +
            "frozen_amount_cent = frozen_amount_cent - (#{amount} * 100), " +
            "balance_cent = balance_cent + (#{amount} * 100), " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND account_type = #{accountType} AND frozen_amount_cent >= (#{amount} * 100)")
    int unfreezeBalance(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("amount") BigDecimal amount);
}
