package com.example.ht.order.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.MerchantBillCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.order.service.MerchantBillService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 商家开单（代客下单）
 */
@RestController
@RequestMapping("/order/merchant-bill")
@RequiredArgsConstructor
@Tag(name = "MerchantBill", description = "商家开单接口")
public class MerchantBillController {

    private final MerchantBillService merchantBillService;

    @PostMapping("/create")
    @Operation(summary = "商家开单创建订单")
    public Result<OrderCreateResponseDTO> create(@Valid @RequestBody MerchantBillCreateDTO dto) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(merchantBillService.create(sellerId, dto));
    }
}
