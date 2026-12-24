package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.Kuaidi100PickupRequest;
import com.example.ht.dto.Kuaidi100QueryDTO;
import com.example.ht.service.LogisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 物流查询Controller
 *
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/logistics")
@RequiredArgsConstructor
@Tag(name = "物流查询")
public class LogisticsController {

    private final LogisticsService logisticsService;

    /**
     * 根据订单号查询物流信息
     */
    @GetMapping("/query")
    @Operation(summary = "查询物流信息")
    public Result<Kuaidi100QueryDTO> queryLogistics(@RequestParam String orderNo) {
        try {
            Kuaidi100QueryDTO result = logisticsService.queryLogistics(orderNo);
            return Result.success(result);
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    /**
     * 根据快递公司和单号查询物流信息
     */
    @GetMapping("/query-by-no")
    @Operation(summary = "根据快递单号查询物流信息")
    public Result<Kuaidi100QueryDTO> queryLogisticsByNo(
            @RequestParam String company,
            @RequestParam String trackingNo) {
        try {
            Kuaidi100QueryDTO result = logisticsService.queryLogisticsByCompanyAndNo(company, trackingNo);
            return Result.success(result);
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/pickup")
    @Operation(summary = "上门取件（快递100）")
    public Result<Map<String, Object>> createPickup(@RequestBody Kuaidi100PickupRequest request) {
        try {
            return Result.success(logisticsService.createPickupOrder(request));
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/return-pickup")
    @Operation(summary = "退货取件（快递100）")
    public Result<Map<String, Object>> createReturnPickup(@RequestBody Kuaidi100PickupRequest request) {
        try {
            return Result.success(logisticsService.createReturnPickup(request));
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }
}




