package com.example.ht.push.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.user.service.WeChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信虚拟发货公共服务
 * 异步调用微信 upload_shipping_info 接口完成虚拟商品发货上报。
 * 内置延迟+重试机制，解决支付回调后微信订单管理系统未及时同步导致的
 * errcode=10060001（支付单不存在）问题。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeChatShippingService {

    private final WeChatService weChatService;

    /**
     * 异步执行虚拟发货上报（延迟 + 重试）
     * 延迟5秒后首次尝试，失败则最多重试3次（间隔递增：10s、30s、60s）。
     *
     * @param userId        用户ID（仅用于日志）
     * @param transactionId 微信支付交易号
     * @param itemDesc      商品描述（最长120字符）
     * @param openid        用户openid
     */
    @Async("taskExecutor")
    public void uploadVirtualShipping(Long userId, String transactionId, String itemDesc, String openid) {
        if (StrUtil.isBlank(transactionId) || StrUtil.isBlank(openid)) {
            log.warn("虚拟发货参数不完整，跳过: userId={}, hasTransactionId={}, hasOpenid={}",
                    userId, StrUtil.isNotBlank(transactionId), StrUtil.isNotBlank(openid));
            return;
        }

        int[] delaySeconds = {5, 10, 30, 60};
        for (int attempt = 0; attempt < delaySeconds.length; attempt++) {
            try {
                Thread.sleep(delaySeconds[attempt] * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("虚拟发货延迟等待被中断: userId={}, transactionId={}", userId, transactionId);
                return;
            }

            try {
                String accessToken = weChatService.getAccessToken();
                if (StrUtil.isBlank(accessToken)) {
                    log.error("虚拟发货获取access_token失败，第{}次尝试: userId={}", attempt + 1, userId);
                    continue;
                }

                String url = "https://api.weixin.qq.com/wxa/sec/order/upload_shipping_info?access_token=" + accessToken;

                Map<String, Object> orderKey = new HashMap<>();
                orderKey.put("order_number_type", 2);
                orderKey.put("transaction_id", transactionId);

                Map<String, Object> shippingItem = new HashMap<>();
                shippingItem.put("item_desc", itemDesc);

                List<Map<String, Object>> shippingList = new ArrayList<>();
                shippingList.add(shippingItem);

                Map<String, Object> payer = new HashMap<>();
                payer.put("openid", openid);

                String uploadTime = OffsetDateTime.now(ZoneId.of("Asia/Shanghai"))
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX"));

                Map<String, Object> request = new HashMap<>();
                request.put("order_key", orderKey);
                request.put("delivery_mode", 1);
                request.put("logistics_type", 3);
                request.put("shipping_list", shippingList);
                request.put("upload_time", uploadTime);
                request.put("payer", payer);

                String requestJson = JSONUtil.toJsonStr(request);
                log.info("虚拟发货请求参数(第{}次): userId={}, transactionId={}, openid={}, accessToken={}..., url={}, body={}",
                        attempt + 1, userId, transactionId, openid,
                        accessToken.length() > 10 ? accessToken.substring(0, 10) : accessToken,
                        url, requestJson);

                String response = HttpUtil.post(url, requestJson);
                log.info("虚拟发货响应结果(第{}次): userId={}, transactionId={}, response={}",
                        attempt + 1, userId, transactionId, response);

                JSONObject result = JSONUtil.parseObj(response);
                int errcode = result.getInt("errcode", -1);
                if (errcode == 0) {
                    log.info("虚拟发货成功: userId={}, transactionId={}", userId, transactionId);
                    return;
                }

                // 非10060001错误码不再重试（如参数错误等）
                if (errcode != 10060001) {
                    log.warn("虚拟发货失败（不可重试）: errcode={}, errmsg={}", errcode, result.getStr("errmsg"));
                    return;
                }

                log.info("虚拟发货支付单未同步，将进行第{}次重试: transactionId={}", attempt + 2, transactionId);
            } catch (Exception e) {
                log.error("虚拟发货异常(第{}次): userId={}, transactionId={}", attempt + 1, userId, transactionId, e);
            }
        }
        log.error("虚拟发货最终失败（已重试{}次）: userId={}, transactionId={}", delaySeconds.length, userId, transactionId);
    }
}
