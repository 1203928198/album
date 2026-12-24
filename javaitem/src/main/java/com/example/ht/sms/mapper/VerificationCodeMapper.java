package com.example.ht.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.sms.entity.VerificationCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 验证码Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface VerificationCodeMapper extends BaseMapper<VerificationCode> {

    @Select("SELECT * FROM verification_code WHERE phone=#{phone} AND code_type='RESET_PWD' ORDER BY create_time DESC, id DESC LIMIT 1 FOR UPDATE")
    VerificationCode selectLatestResetCodeForUpdate(@Param("phone") String phone);

    @Update("UPDATE verification_code SET status=1, used_time=NOW() WHERE id=#{id} AND code_type='RESET_PWD' AND status=0 AND expire_time>NOW()")
    int consumeResetCode(@Param("id") Long id);

    /**
     * 查询有效的验证码
     */
    @Select("SELECT * FROM verification_code " +
            "WHERE phone = #{phone} AND code = #{code} AND code_type = #{codeType} " +
            "AND status = 0 AND expire_time > NOW() " +
            "ORDER BY create_time DESC LIMIT 1")
    VerificationCode selectValidCode(@Param("phone") String phone, 
                                     @Param("code") String code, 
                                     @Param("codeType") String codeType);

    /**
     * 标记为已使用
     */
    @Update("UPDATE verification_code SET status = 1, used_time = NOW() " +
            "WHERE phone = #{phone} AND code = #{code} AND code_type = #{codeType} AND status = 0")
    int markAsUsed(@Param("phone") String phone, 
                   @Param("code") String code, 
                   @Param("codeType") String codeType);
}

