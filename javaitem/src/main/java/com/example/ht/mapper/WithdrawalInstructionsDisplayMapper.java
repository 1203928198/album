package com.example.ht.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface WithdrawalInstructionsDisplayMapper {
    @Select("SELECT COUNT(*) FROM withdrawal_instructions_display WHERE user_id = #{userId} AND account_type = #{accountType}")
    int countShown(@Param("userId") Long userId, @Param("accountType") int accountType);

    @Insert("INSERT INTO withdrawal_instructions_display (user_id, account_type, frequency, shown_at) "
            + "VALUES (#{userId}, #{accountType}, #{frequency}, CURRENT_TIMESTAMP) "
            + "ON DUPLICATE KEY UPDATE frequency = VALUES(frequency), shown_at = VALUES(shown_at)")
    int markShown(@Param("userId") Long userId, @Param("accountType") int accountType, @Param("frequency") String frequency);

    @Delete("DELETE FROM withdrawal_instructions_display WHERE user_id = #{userId} AND frequency = 'LOGIN'")
    int clearLoginShown(@Param("userId") Long userId);

    @Delete("DELETE FROM withdrawal_instructions_display WHERE account_type = #{accountType}")
    int clearType(@Param("accountType") int accountType);
}
