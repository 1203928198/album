package com.example.ht.mapper;


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.BankCard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 银行卡数据访问层接口
 */
@Mapper
public interface BankCardMapper extends BaseMapper<BankCard> {
    
    /**
     * 根据用户ID查询银行卡列表
     */
    @Select("SELECT * FROM user_bank_card WHERE user_id = #{userId} AND status = 1 ORDER BY is_default DESC, create_time DESC")
    List<BankCard> findByUserId(@Param("userId") Long userId);
    
    /**
     * 查询用户默认银行卡
     */
    @Select("SELECT * FROM user_bank_card WHERE user_id = #{userId} AND is_default = 1 AND status = 1 LIMIT 1")
    BankCard findDefaultByUserId(@Param("userId") Long userId);
    
    /**
     * 设置默认银行卡
     */
    @Update("UPDATE user_bank_card SET is_default = 0 WHERE user_id = #{userId}")
    int clearDefaultByUserId(@Param("userId") Long userId);
    
    /**
     * 设置指定银行卡为默认
     */
    @Update("UPDATE user_bank_card SET is_default = 1 WHERE id = #{cardId} AND user_id = #{userId}")
    int setDefault(@Param("cardId") Long cardId, @Param("userId") Long userId);
    
    /**
     * 检查银行卡是否存在（根据卡号）
     */
    @Select("SELECT COUNT(*) FROM user_bank_card WHERE card_number = #{cardNumber} AND status = 1")
    int countByCardNumber(@Param("cardNumber") String cardNumber);
    
    /**
     * 检查用户银行卡是否存在（排除指定卡）
     */
    @Select("SELECT COUNT(*) FROM user_bank_card WHERE user_id = #{userId} AND card_number = #{cardNumber} AND id != #{excludeId} AND status = 1")
    int countByUserIdAndCardNumberExclude(@Param("userId") Long userId, @Param("cardNumber") String cardNumber, @Param("excludeId") Long excludeId);
    
    /**
     * 获取用户银行卡数量
     */
    @Select("SELECT COUNT(*) FROM user_bank_card WHERE user_id = #{userId} AND status = 1")
    int countByUserId(@Param("userId") Long userId);
    
    /**
     * 检查银行卡是否属于指定用户
     */
    @Select("SELECT COUNT(*) FROM user_bank_card WHERE id = #{cardId} AND user_id = #{userId} AND status = 1")
    int checkCardOwnership(@Param("cardId") Long cardId, @Param("userId") Long userId);
    
    /**
     * 禁用银行卡
     */
    @Update("UPDATE user_bank_card SET status = 0, is_default = 0 WHERE id = #{cardId} AND user_id = #{userId}")
    int disableCard(@Param("cardId") Long cardId, @Param("userId") Long userId);
}
