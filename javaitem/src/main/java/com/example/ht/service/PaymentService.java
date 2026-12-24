package com.example.ht.service;

import com.example.ht.dto.PayRequestDTO;
import com.example.ht.dto.PayResponseDTO;

public interface PaymentService {
    PayResponseDTO pay(Long userId, PayRequestDTO request);
    String notify(String channel, String payload, String sign);
}

