package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.dto.DeliveryCompanyDTO;
import com.example.ht.dto.TraceWaybillDTO;
import com.example.ht.dto.WaybillInfoDTO;
import com.example.ht.entity.DeliveryCompany;
import com.example.ht.mapper.DeliveryCompanyMapper;
import com.example.ht.service.WxLogisticsService;
import com.example.ht.user.service.WeChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 微信物流服务实现
 *
 * - 快递公司列表从数据库查询（通过 Postman 同步）
 * - 复用 WeChatService.getAccessToken() 获取access_token
 *
 * @author Claude
 * @since 2026-02-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxLogisticsServiceImpl implements WxLogisticsService {

    private final WeChatService weChatService;
    private final DeliveryCompanyMapper deliveryCompanyMapper;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    private static final String WX_API_BASE = "https://api.weixin.qq.com";

    /**
     * 获取运力公司列表（从数据库查询）
     * 只返回 status=1 的记录，按 sort_order 升序排列
     */
    @Override
    public List<DeliveryCompanyDTO> getDeliveryList() {
        LambdaQueryWrapper<DeliveryCompany> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeliveryCompany::getStatus, 1)
               .orderByAsc(DeliveryCompany::getSortOrder)
               .orderByAsc(DeliveryCompany::getId);

        List<DeliveryCompany> list = deliveryCompanyMapper.selectList(wrapper);

        return list.stream()
            .map(dc -> new DeliveryCompanyDTO(dc.getDeliveryId(), dc.getDeliveryName()))
            .collect(Collectors.toList());
    }

    /**
     * 从微信同步运力公司列表到数据库
     * 用于 Postman 调用，只执行一次即可
     * 新增记录默认 status=1, sort_order=9999
     * 常用快递需要手动在数据库中调整 sort_order
     */
    @Override
    public int syncDeliveryListFromWx() {
        log.info("========== 开始从微信同步运力公司列表 ==========");

        try {
            String accessToken = weChatService.getAccessToken();
            if (accessToken == null) {
                log.error("获取access_token失败");
                return 0;
            }

            String url = WX_API_BASE + "/cgi-bin/express/delivery/open_msg/get_delivery_list?access_token=" + accessToken;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> request = new HttpEntity<>("{}", headers);

            ResponseEntity<byte[]> response = restTemplate.postForEntity(url, request, byte[].class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                // 使用UTF-8解码响应体，解决中文乱码
                String responseBody = new String(response.getBody(), java.nio.charset.StandardCharsets.UTF_8);
                JsonNode root = objectMapper.readTree(responseBody);
                int errcode = root.has("errcode") ? root.get("errcode").asInt() : 0;

                if (errcode == 0 && root.has("delivery_list")) {
                    JsonNode deliveryList = root.get("delivery_list");

                    int insertCount = 0;
                    int updateCount = 0;

                    // 常用快递公司，设置较小的 sort_order
                    Map<String, Integer> commonDeliverySort = new HashMap<>();
                    commonDeliverySort.put("SF", 1);    // 顺丰
                    commonDeliverySort.put("ZTO", 2);   // 中通
                    commonDeliverySort.put("YTO", 3);   // 圆通
                    commonDeliverySort.put("YD", 4);    // 韵达
                    commonDeliverySort.put("STO", 5);   // 申通
                    commonDeliverySort.put("JTSD", 6);  // 极兔
                    commonDeliverySort.put("JD", 7);    // 京东
                    commonDeliverySort.put("EMS", 8);   // EMS
                    commonDeliverySort.put("DBL", 9);   // 德邦

                    for (JsonNode node : deliveryList) {
                        String deliveryId = node.get("delivery_id").asText();
                        String deliveryName = node.get("delivery_name").asText();

                        // 检查是否已存在
                        LambdaQueryWrapper<DeliveryCompany> wrapper = new LambdaQueryWrapper<>();
                        wrapper.eq(DeliveryCompany::getDeliveryId, deliveryId);
                        DeliveryCompany existing = deliveryCompanyMapper.selectOne(wrapper);

                        if (existing == null) {
                            // 新增
                            DeliveryCompany dc = new DeliveryCompany();
                            dc.setDeliveryId(deliveryId);
                            dc.setDeliveryName(deliveryName);
                            dc.setStatus(1);
                            // 常用快递设置小的排序值，其他默认9999
                            dc.setSortOrder(commonDeliverySort.getOrDefault(deliveryId, 9999));
                            deliveryCompanyMapper.insert(dc);
                            insertCount++;
                        } else {
                            // 只更新名称（不覆盖手动设置的 sort_order 和 status）
                            if (!deliveryName.equals(existing.getDeliveryName())) {
                                existing.setDeliveryName(deliveryName);
                                deliveryCompanyMapper.updateById(existing);
                                updateCount++;
                            }
                        }
                    }

                    log.info("同步完成：新增 {} 条，更新 {} 条", insertCount, updateCount);
                    log.info("========== 运力公司同步完毕 ==========");
                    return insertCount + updateCount;
                } else {
                    log.error("获取运力列表失败: errcode={}, errmsg={}",
                        errcode, root.has("errmsg") ? root.get("errmsg").asText() : "");
                }
            }
        } catch (Exception e) {
            log.error("同步运力列表异常", e);
        }

        return 0;
    }

    @Override
    public String traceWaybill(TraceWaybillDTO dto) {
        try {
            String accessToken = weChatService.getAccessToken();
            if (accessToken == null) {
                log.error("传运单失败: 获取access_token失败");
                return null;
            }

            String url = WX_API_BASE + "/cgi-bin/express/delivery/open_msg/trace_waybill?access_token=" + accessToken;

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("openid", dto.getOpenid());
            requestBody.put("waybill_id", dto.getWaybillId());
            requestBody.put("delivery_id", dto.getDeliveryId());
            requestBody.put("receiver_phone", dto.getReceiverPhone());
            requestBody.put("trans_id", dto.getTransId());

            if (dto.getOrderDetailPath() != null) {
                requestBody.put("order_detail_path", dto.getOrderDetailPath());
            }
            if (dto.getSenderPhone() != null) {
                requestBody.put("sender_phone", dto.getSenderPhone());
            }

            // 商品信息
            if (dto.getGoodsInfo() != null && !dto.getGoodsInfo().isEmpty()) {
                Map<String, Object> goodsInfo = new HashMap<>();
                List<Map<String, String>> detailList = new ArrayList<>();
                for (TraceWaybillDTO.GoodsInfo goods : dto.getGoodsInfo()) {
                    Map<String, String> item = new HashMap<>();
                    item.put("goods_name", goods.getGoodsName());
                    item.put("goods_img_url", goods.getGoodsImgUrl());
                    detailList.add(item);
                }
                goodsInfo.put("detail_list", detailList);
                requestBody.put("goods_info", goodsInfo);
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                int errcode = root.has("errcode") ? root.get("errcode").asInt() : 0;

                if (errcode == 0 && root.has("waybill_token")) {
                    String waybillToken = root.get("waybill_token").asText();
                    log.info("传运单成功: orderNo={}, waybillToken={}", dto.getOrderNo(), waybillToken);
                    return waybillToken;
                } else {
                    log.error("传运单失败: orderNo={}, errcode={}, errmsg={}",
                        dto.getOrderNo(), errcode, root.has("errmsg") ? root.get("errmsg").asText() : "");
                }
            }
        } catch (Exception e) {
            log.error("传运单异常: orderNo={}", dto.getOrderNo(), e);
        }

        return null;
    }

    @Override
    public WaybillInfoDTO queryTrace(String waybillToken) {
        try {
            String accessToken = weChatService.getAccessToken();
            if (accessToken == null) {
                log.error("查询运单失败: 获取access_token失败");
                return null;
            }

            String url = WX_API_BASE + "/cgi-bin/express/delivery/open_msg/query_trace?access_token=" + accessToken;

            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("waybill_token", waybillToken);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                int errcode = root.has("errcode") ? root.get("errcode").asInt() : 0;

                if (errcode == 0 && root.has("waybill_info")) {
                    JsonNode waybillInfo = root.get("waybill_info");

                    WaybillInfoDTO dto = new WaybillInfoDTO();
                    dto.setStatus(waybillInfo.has("status") ? waybillInfo.get("status").asInt() : null);
                    dto.setWaybillId(waybillInfo.has("waybill_id") ? waybillInfo.get("waybill_id").asText() : null);

                    if (root.has("delivery_info")) {
                        JsonNode deliveryInfo = root.get("delivery_info");
                        dto.setDeliveryId(deliveryInfo.has("delivery_id") ? deliveryInfo.get("delivery_id").asText() : null);
                        dto.setDeliveryName(deliveryInfo.has("delivery_name") ? deliveryInfo.get("delivery_name").asText() : null);
                    }

                    log.debug("查询运单成功: waybillId={}, status={}", dto.getWaybillId(), dto.getStatus());
                    return dto;
                } else {
                    log.warn("查询运单失败: waybillToken={}, errcode={}", waybillToken, errcode);
                }
            }
        } catch (Exception e) {
            log.error("查询运单异常: waybillToken={}", waybillToken, e);
        }

        return null;
    }
}
