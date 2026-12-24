package com.example.ht.commission.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.commission.entity.CommissionAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 佣金账户Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface CommissionAccountMapper extends BaseMapper<CommissionAccount> {

    /**
     * 增加可用余额（使用乐观锁）
     */
    @Update("UPDATE commission_account SET " +
            "available_balance = available_balance + #{amount}, " +
            "total_commission = total_commission + #{amount}, " +
            "version = version + 1 " +
            "WHERE user_id = #{userId} AND version = #{version}")
    int increaseBalance(@Param("userId") Long userId, 
                       @Param("amount") BigDecimal amount, 
                       @Param("version") Integer version);

    /**
     * 冻结余额（提现时）
     */
    @Update("UPDATE commission_account SET " +
            "available_balance = available_balance - #{amount}, " +
            "frozen_balance = frozen_balance + #{amount}, " +
            "version = version + 1 " +
            "WHERE user_id = #{userId} AND available_balance >= #{amount} AND version = #{version}")
    int freezeBalance(@Param("userId") Long userId, 
                     @Param("amount") BigDecimal amount, 
                     @Param("version") Integer version);

    /**
     * 提现完成（扣减冻结余额）
     */
    @Update("UPDATE commission_account SET " +
            "frozen_balance = frozen_balance - #{amount}, " +
            "withdrawn_amount = withdrawn_amount + #{amount}, " +
            "version = version + 1 " +
            "WHERE user_id = #{userId} AND frozen_balance >= #{amount} AND version = #{version}")
    int completeWithdraw(@Param("userId") Long userId, 
                        @Param("amount") BigDecimal amount, 
                        @Param("version") Integer version);

    /**
     * 取消冻结（提现失败时）
     */
    @Update("UPDATE commission_account SET " +
            "available_balance = available_balance + #{amount}, " +
            "frozen_balance = frozen_balance - #{amount}, " +
            "version = version + 1 " +
            "WHERE user_id = #{userId} AND frozen_balance >= #{amount} AND version = #{version}")
    int unfreezeBalance(@Param("userId") Long userId, 
                       @Param("amount") BigDecimal amount, 
                       @Param("version") Integer version);

    /**
     * 扣减可用余额（佣金回收时）
     */
    @Update("UPDATE commission_account SET " +
            "available_balance = available_balance - #{amount}, " +
            "total_commission = total_commission - #{amount}, " +
            "version = version + 1 " +
            "WHERE user_id = #{userId} AND version = #{version}")
    int decreaseBalance(@Param("userId") Long userId, 
                       @Param("amount") BigDecimal amount, 
                       @Param("version") Integer version);

    /**
     * 批量查询账户信息
     */
    @org.apache.ibatis.annotations.Select("<script>" +
            "SELECT * FROM commission_account WHERE user_id IN " +
            "<foreach collection='userIds' item='userId' open='(' separator=',' close=')'>" +
            "#{userId}" +
            "</foreach>" +
            "</script>")
    java.util.List<com.example.ht.commission.entity.CommissionAccount> selectByUserIds(@Param("userIds") java.util.List<Long> userIds);

    /**
     * 批量插入账户信息
     */
    @org.apache.ibatis.annotations.Insert("<script>" +
            "INSERT INTO commission_account (user_id, total_commission, available_balance, frozen_balance, withdrawn_amount, version) VALUES " +
            "<foreach collection='accounts' item='account' separator=','>" +
            "(#{account.userId}, #{account.totalCommission}, #{account.availableBalance}, #{account.frozenBalance}, #{account.withdrawnAmount}, #{account.version})" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("accounts") java.util.List<com.example.ht.commission.entity.CommissionAccount> accounts);

    /**
     * 批量更新账户余额（乐观锁）
     */
    @Update("<script>" +
            "<foreach collection='updates' item='update' separator=';'>" +
            "UPDATE commission_account SET " +
            "available_balance = available_balance + #{update.amount}, " +
            "total_commission = total_commission + #{update.amount}, " +
            "version = version + 1, " +
            "update_time = NOW() " +
            "WHERE user_id = #{update.userId} AND version = #{update.version}" +
            "</foreach>" +
            "</script>")
    int batchIncreaseBalance(@Param("updates") java.util.List<com.example.ht.commission.dto.AccountBalanceUpdateDTO> updates);

    /**
     * 单用户批量更新账户余额（优化版本）
     */
    @Update("UPDATE commission_account SET " +
            "available_balance = available_balance + #{amount}, " +
            "total_commission = total_commission + #{amount}, " +
            "version = version + 1, " +
            "update_time = NOW() " +
            "WHERE user_id = #{userId} AND version = #{version}")
    int increaseBalanceOptimized(@Param("userId") Long userId,
                                @Param("amount") BigDecimal amount,
                                @Param("version") Integer version);

    /**
     * 根据用户ID查询佣金账户
     */
    @org.apache.ibatis.annotations.Select("SELECT * FROM commission_account WHERE user_id = #{userId}")
    CommissionAccount selectByUserId(@Param("userId") Long userId);
}

