package com.example.ht.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.payment.entity.PaymentKycRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PaymentKycRecordMapper extends BaseMapper<PaymentKycRecord> {

    @Select("SELECT * FROM payment_kyc_record WHERE user_id = #{userId} AND status = 1 AND expire_time > NOW() ORDER BY id DESC LIMIT 1")
    PaymentKycRecord findLatestPassed(@Param("userId") Long userId);
}

