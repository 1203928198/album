package com.example.ht.service;

import com.example.ht.dto.DeliveryCompanyDTO;
import com.example.ht.dto.TraceWaybillDTO;
import com.example.ht.dto.WaybillInfoDTO;

import java.util.List;

/**
 * 微信物流服务接口
 *
 * 调用方：
 * - WxLogisticsController: 提供HTTP接口给前端（小程序、管理后台）
 * - OrderServiceImpl: 发货时自动上报微信
 * - LogisticsStatusSyncTask: 定时同步物流状态
 *
 * @author Claude
 * @since 2026-02-10
 */
public interface WxLogisticsService {

    /**
     * 获取运力公司列表（从数据库查询）
     * 只返回 status=1 的记录，按 sort_order 排序
     *
     * @return 运力公司列表
     */
    List<DeliveryCompanyDTO> getDeliveryList();

    /**
     * 从微信同步运力公司列表到数据库（Postman调用）
     *
     * @return 同步的记录数
     */
    int syncDeliveryListFromWx();

    /**
     * 传运单到微信（发货后调用）
     * 调用微信API: trace_waybill
     *
     * @param dto 传运单请求参数
     * @return waybill_token，失败返回null
     */
    String traceWaybill(TraceWaybillDTO dto);

    /**
     * 查询运单状态
     * 调用微信API: query_trace
     *
     * @param waybillToken 运单token
     * @return 物流信息，失败返回null
     */
    WaybillInfoDTO queryTrace(String waybillToken);
}
