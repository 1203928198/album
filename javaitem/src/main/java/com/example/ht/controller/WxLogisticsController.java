package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.DeliveryCompanyDTO;
import com.example.ht.dto.WaybillInfoDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderPackage;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderPackageMapper;
import com.example.ht.service.WxLogisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 微信物流Controller
 *
 * 提供HTTP接口给前端（小程序、管理后台）
 *
 * @author Claude
 * @since 2026-02-10
 */
@Slf4j
@RestController
@RequestMapping("/wx/logistics")
@RequiredArgsConstructor
@Tag(name = "WxLogistics", description = "微信物流接口")
public class WxLogisticsController {

    private final WxLogisticsService wxLogisticsService;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderPackageMapper orderPackageMapper;

    /**
     * 获取运力公司列表（前端发货时选择）
     * 从数据库查询 status=1 的记录，按 sort_order 排序
     */
    @GetMapping("/delivery-list")
    @Operation(summary = "获取运力公司列表")
    public Result<List<DeliveryCompanyDTO>> getDeliveryList() {
        List<DeliveryCompanyDTO> list = wxLogisticsService.getDeliveryList();
        return Result.success(list);
    }

    /**
     * 从微信同步运力公司到数据库（Postman调用）
     * 只需执行一次，后续通过数据库管理
     *
     * Postman调用示例:
     * POST http://localhost:8080/wx/logistics/sync-delivery
     */
    @PostMapping("/sync-delivery")
    @Operation(summary = "从微信同步运力公司列表")
    public Result<Integer> syncDeliveryList() {
        int count = wxLogisticsService.syncDeliveryListFromWx();
        return Result.success(200, "同步完成，共处理 " + count + " 条记录", count);
    }

    /**
     * 获取订单的waybill_token（前端查看物流时调用）
     */
    @GetMapping("/waybill-token")
    @Operation(summary = "获取订单的waybill_token")
    public Result<String> getWaybillToken(@RequestParam String orderNo) {
        // 从数据库查询订单的waybill_token
        OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
        if (order == null) {
            return Result.error("订单不存在");
        }

        String waybillToken = order.getWaybillToken();
        if (!StringUtils.hasText(waybillToken)) {
            // 如果没有waybill_token，查询order_package
            List<OrderPackage> packages = orderPackageMapper.selectByOrderNo(orderNo);
            if (packages != null && !packages.isEmpty()) {
                waybillToken = packages.get(0).getWaybillToken();
            }
        }

        if (!StringUtils.hasText(waybillToken)) {
            return Result.error("物流信息未上报微信");
        }

        return Result.success(waybillToken);
    }

    /**
     * 查询物流状态（管理后台调用）
     */
    @GetMapping("/query")
    @Operation(summary = "查询物流状态")
    public Result<WaybillInfoDTO> queryLogistics(@RequestParam String orderNo) {
        // 获取waybill_token
        OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
        if (order == null) {
            return Result.error("订单不存在");
        }

        String waybillToken = order.getWaybillToken();
        if (!StringUtils.hasText(waybillToken)) {
            List<OrderPackage> packages = orderPackageMapper.selectByOrderNo(orderNo);
            if (packages != null && !packages.isEmpty()) {
                waybillToken = packages.get(0).getWaybillToken();
            }
        }

        if (!StringUtils.hasText(waybillToken)) {
            // 没有waybill_token，返回基础信息
            WaybillInfoDTO dto = new WaybillInfoDTO();
            dto.setWaybillId(order.getTrackingNo());
            dto.setDeliveryName(order.getLogisticsCompany());
            dto.setStatus(order.getLogisticsStatus());
            return Result.success(dto);
        }

        // 调用微信API查询
        WaybillInfoDTO result = wxLogisticsService.queryTrace(waybillToken);
        if (result == null) {
            // 查询失败，返回数据库中的基础信息
            WaybillInfoDTO dto = new WaybillInfoDTO();
            dto.setWaybillId(order.getTrackingNo());
            dto.setDeliveryName(order.getLogisticsCompany());
            dto.setStatus(order.getLogisticsStatus());
            return Result.success(dto);
        }

        return Result.success(result);
    }
}
