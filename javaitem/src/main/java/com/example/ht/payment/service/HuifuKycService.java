package com.example.ht.payment.service;

import com.example.ht.payment.dto.HuifuKycRequestDTO;
import com.example.ht.payment.dto.HuifuKycResponseDTO;

/**
 * 汇付KYC服务：封装与汇付的个人身份基本信息认证接口对接
 */
public interface HuifuKycService {
    /**
     * 调用汇付KYC接口
     */
    HuifuKycResponseDTO kyc(HuifuKycRequestDTO request);
}

