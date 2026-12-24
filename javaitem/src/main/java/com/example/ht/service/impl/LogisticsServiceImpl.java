package com.example.ht.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.example.ht.config.Kuaidi100Config;
import com.example.ht.dto.Kuaidi100PickupRequest;
import com.example.ht.dto.Kuaidi100QueryDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderPackageMapper;
import com.example.ht.service.LogisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 物流服务实现
 *
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class LogisticsServiceImpl implements LogisticsService {

    private final Kuaidi100Config kuaidi100Config;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderPackageMapper orderPackageMapper;

    @Override
    public Kuaidi100QueryDTO queryLogistics(String orderNo) {
        try {
            // 查询订单信息
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 查询包裹信息
            List<com.example.ht.entity.OrderPackage> packages = orderPackageMapper.selectByOrderNo(orderNo);
            if (packages == null || packages.isEmpty()) {
                // 如果没有包裹信息，尝试使用订单表的物流信息
                String company = order.getLogisticsCompany();
                String trackingNo = order.getTrackingNo();
                
                if (StrUtil.isBlank(company) || StrUtil.isBlank(trackingNo)) {
                    throw new BusinessException(400, "暂无物流信息");
                }
                
                return queryLogisticsByCompanyAndNo(company, trackingNo);
            }

            // 使用第一个包裹的物流信息
            com.example.ht.entity.OrderPackage firstPackage = packages.get(0);
            String company = firstPackage.getLogisticsCompany();
            String trackingNo = firstPackage.getTrackingNo();

            if (StrUtil.isBlank(company) || StrUtil.isBlank(trackingNo)) {
                throw new BusinessException(400, "暂无物流信息");
            }

            return queryLogisticsByCompanyAndNo(company, trackingNo);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("查询物流信息失败", e);
            throw new BusinessException(500, "查询物流信息失败: " + e.getMessage());
        }
    }

    @Override
    public Kuaidi100QueryDTO queryLogisticsByCompanyAndNo(String company, String trackingNo) {
        if (StrUtil.isBlank(kuaidi100Config.getKey()) || StrUtil.isBlank(kuaidi100Config.getCustomer())) {
            Kuaidi100QueryDTO empty = new Kuaidi100QueryDTO();
            empty.setCom(company);
            empty.setNu(trackingNo);
            empty.setStatus("200");
            empty.setReturnCode("200");
            empty.setMessage("快递100查询未配置，仅返回单号");
            empty.setResult(true);
            empty.setData(java.util.Collections.emptyList());
            return empty;
        }
        try {
            // 构建查询参数
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("com", convertCompanyCode(company));
            paramMap.put("num", trackingNo);

            String param = JSONUtil.toJsonStr(paramMap);

            // 生成签名
            String sign = DigestUtil.md5Hex(param + kuaidi100Config.getKey() + kuaidi100Config.getCustomer()).toUpperCase();

            // 构建请求参数
            Map<String, Object> requestParams = new HashMap<>();
            requestParams.put("customer", kuaidi100Config.getCustomer());
            requestParams.put("sign", sign);
            requestParams.put("param", param);

            log.info("查询快递100物流信息，参数: {}", requestParams);

            // 发送请求,暂时写死不调用
           String response = HttpUtil.post(kuaidi100Config.getApiUrl(), requestParams);
//            String response="{\"message\":\"ok\",\"nu\":\"76753042586549\",\"ischeck\":\"0\",\"condition\":\"00\",\"com\":\"zhongtong\",\"status\":\"200\",\"state\":\"0\",\"data\":[{\"time\":\"2025-10-21 17:53:34\",\"ftime\":\"2025-10-21 17:53:34\",\"context\":\"【玉林市】 快件已发往 岑溪转运中心（如遇物流问题无需找商家/平台，拨打专属电话0775-5705901为您解决，或关注“中通快递”官方微信公众号获取实时物流信息）\"},{\"time\":\"2025-10-21 13:33:40\",\"ftime\":\"2025-10-21 13:33:40\",\"context\":\"【玉林市】 快件已由玉林容县杨飞（17878328205）揽收（如遇物流问题无需找商家/平台，拨打专属电话0775-5705901为您解决，或关注“中通快递”官方微信公众号获取实时物流信息）\"}]}";
            log.info("快递100响应: {}", response);

            // 解析响应
            Kuaidi100QueryDTO result = JSON.parseObject(response, Kuaidi100QueryDTO.class);

            // 检查响应
            if (result.getResult() != null && !result.getResult()) {
                throw new BusinessException(400, result.getMessage());
            }

            if (!"200".equals(result.getStatus()) && !"200".equals(result.getReturnCode())) {
                throw new BusinessException(400, result.getMessage() != null ? result.getMessage() : "查询物流信息失败");
            }

            return result;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用快递100接口失败", e);
            throw new BusinessException(500, "查询物流信息失败: " + e.getMessage());
        }
    }

    @Override
    public Map<String, Object> createPickupOrder(Kuaidi100PickupRequest request) {
        return submitBorderOrder(request, "pickup");
    }

    @Override
    public Map<String, Object> createReturnPickup(Kuaidi100PickupRequest request) {
        if (request != null) {
            request.setScene("return");
        }
        return submitBorderOrder(request, "return");
    }

    /**
     * 快递100 上门取件（borderapi）。需配置 kuaidi100.key + secret。
     */
    private Map<String, Object> submitBorderOrder(Kuaidi100PickupRequest request, String scene) {
        if (request == null) {
            throw new BusinessException(400, "取件参数不能为空");
        }
        if (StrUtil.isBlank(kuaidi100Config.getKey()) || StrUtil.isBlank(kuaidi100Config.getSecret())) {
            throw new BusinessException(400, "快递100取件未配置（请配置 kuaidi100.key / kuaidi100.secret）");
        }
        if (StrUtil.isBlank(request.getSendName()) || StrUtil.isBlank(request.getSendMobile())
                || StrUtil.isBlank(request.getSendAddress()) || StrUtil.isBlank(request.getRecName())
                || StrUtil.isBlank(request.getRecMobile()) || StrUtil.isBlank(request.getRecAddress())) {
            throw new BusinessException(400, "寄件/收件人姓名、手机、地址不能为空");
        }
        try {
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("kuaidicom", convertCompanyCode(StrUtil.blankToDefault(request.getCompany(), "")));
            paramMap.put("sendManName", request.getSendName());
            paramMap.put("sendManMobile", request.getSendMobile());
            paramMap.put("sendManPrintAddr", buildFullAddress(
                    request.getSendProvince(), request.getSendCity(), request.getSendArea(), request.getSendAddress()));
            paramMap.put("recManName", request.getRecName());
            paramMap.put("recManMobile", request.getRecMobile());
            paramMap.put("recManPrintAddr", buildFullAddress(
                    request.getRecProvince(), request.getRecCity(), request.getRecArea(), request.getRecAddress()));
            paramMap.put("cargo", StrUtil.blankToDefault(request.getCargo(), "商品"));
            if (StrUtil.isNotBlank(request.getPickupTime())) {
                paramMap.put("pickupStartTime", request.getPickupTime());
            }
            if (StrUtil.isNotBlank(request.getRemark())) {
                paramMap.put("remark", request.getRemark());
            }
            if (StrUtil.isNotBlank(request.getOrderNo())) {
                paramMap.put("orderId", request.getOrderNo());
            }
            // 退货取件场景标记，便于快递100侧区分业务
            paramMap.put("tempId", "return".equals(scene) ? "return_pickup" : "pickup");

            String param = JSONUtil.toJsonStr(paramMap);
            String t = String.valueOf(System.currentTimeMillis());
            String sign = DigestUtil.md5Hex(param + t + kuaidi100Config.getKey() + kuaidi100Config.getSecret()).toUpperCase();

            Map<String, Object> form = new HashMap<>();
            form.put("method", "bOrder");
            form.put("key", kuaidi100Config.getKey());
            form.put("sign", sign);
            form.put("t", t);
            form.put("param", param);
            if (StrUtil.isNotBlank(kuaidi100Config.getUserid())) {
                form.put("userid", kuaidi100Config.getUserid());
            }

            String url = StrUtil.blankToDefault(kuaidi100Config.getOrderApiUrl(),
                    "https://poll.kuaidi100.com/order/borderapi.do");
            log.info("快递100上门取件 scene={} param={}", scene, param);
            String response = HttpUtil.post(url, form);
            log.info("快递100上门取件响应: {}", response);

            JSONObject json = JSON.parseObject(response);
            if (json == null) {
                throw new BusinessException(500, "快递100取件无响应");
            }
            Boolean result = json.getBoolean("result");
            if (Boolean.FALSE.equals(result) || (json.getString("returnCode") != null
                    && !"200".equals(json.getString("returnCode")) && !"200".equals(json.getString("status")))) {
                String msg = json.getString("message");
                throw new BusinessException(400, StrUtil.blankToDefault(msg, "上门取件下单失败"));
            }
            Map<String, Object> out = new HashMap<>();
            out.put("raw", json);
            out.put("scene", scene);
            if (json.get("data") != null) {
                out.put("data", json.get("data"));
            }
            return out;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("快递100上门取件失败", e);
            throw new BusinessException(500, "上门取件失败: " + e.getMessage());
        }
    }

    private String buildFullAddress(String province, String city, String area, String address) {
        StringBuilder sb = new StringBuilder();
        if (StrUtil.isNotBlank(province)) sb.append(province);
        if (StrUtil.isNotBlank(city)) sb.append(city);
        if (StrUtil.isNotBlank(area)) sb.append(area);
        if (StrUtil.isNotBlank(address)) sb.append(address);
        return sb.toString();
    }

    /**
     * 转换快递公司编码为快递100的编码
     */
    private String convertCompanyCode(String company) {
        if (StrUtil.isBlank(company)) {
            return company;
        }

        // 常见快递公司编码映射
        Map<String, String> codeMap = new HashMap<>();
        codeMap.put("顺丰速运", "shunfeng");
        codeMap.put("顺丰", "shunfeng");
        codeMap.put("SF", "shunfeng");
        codeMap.put("中通快递", "zhongtong");
        codeMap.put("中通", "zhongtong");
        codeMap.put("ZTO", "zhongtong");
        codeMap.put("圆通速递", "yuantong");
        codeMap.put("圆通", "yuantong");
        codeMap.put("YTO", "yuantong");
        codeMap.put("申通快递", "shentong");
        codeMap.put("申通", "shentong");
        codeMap.put("STO", "shentong");
        codeMap.put("韵达快递", "yunda");
        codeMap.put("韵达", "yunda");
        codeMap.put("YUNDA", "yunda");
        codeMap.put("极兔速递", "jitu");
        codeMap.put("极兔", "jitu");
        codeMap.put("JT", "jitu");
        codeMap.put("百世快递", "baishi");
        codeMap.put("百世", "baishi");
        codeMap.put("EMS", "ems");
        codeMap.put("邮政快递", "ems");

        return codeMap.getOrDefault(company, company.toLowerCase());
    }
}




