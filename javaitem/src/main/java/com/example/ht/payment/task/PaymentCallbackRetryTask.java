package com.example.ht.payment.task;

import com.example.ht.payment.entity.PaymentCallback;
import com.example.ht.payment.service.PayService;
import com.example.ht.payment.service.PaymentCallbackIdempotentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 支付回调失败重试任务
 * 每分钟重试最多50条失败回调
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentCallbackRetryTask {

    private final PaymentCallbackIdempotentService idempotentService;
    private final PayService payService;
    private final ObjectMapper objectMapper;

    private final com.example.ht.payment.config.PaymentRetryProperties retryProperties;

    /**
     * 每分钟执行一次，重试失败回调
     */
    @Scheduled(cron = "0 0/1 * * * ?")
    public void retryFailedCallbacks() {
        try {
            List<PaymentCallback> failedList = idempotentService.listFailedCallbacks(retryProperties.getBatchLimit());
            int success = 0;
            for (PaymentCallback cb : failedList) {
                try {
                    Map<String, Object> data = objectMapper.readValue(cb.getCallbackData(), Map.class);
                    if (data == null) data = new HashMap<>();
                    data.put("_retry", true);
                    String result;
                    switch (cb.getCallbackType()) {
                        case "PAY_SUCCESS":
                            result = payService.handlePaymentCallback(cb.getChannel(), data);
                            break;
                        case "PAY_FAIL":
                            result = payService.handlePaymentFailure(cb.getChannel(), data);
                            break;
                        case "REFUND_SUCCESS":
                            result = payService.handleRefundCallback(cb.getChannel(), data);
                            break;
                        default:
                            log.warn("未知回调类型，跳过重试: {}", cb.getCallbackType());
                            result = "SKIP";
                    }
                    if ("SUCCESS".equalsIgnoreCase(result)) {
                        success++;
                        idempotentService.updateCallbackResult(cb.getId(), cb.getVerifyResult(), 1, "重试成功");
                    } else if (!"SKIP".equals(result)) {
                        idempotentService.updateCallbackResult(cb.getId(), cb.getVerifyResult(), 2, "重试失败: " + result);
                    }
                } catch (Exception ex) {
                    log.error("回调重试单条处理异常: id={}", cb.getId(), ex);
                    idempotentService.updateCallbackResult(cb.getId(), cb.getVerifyResult(), 2, "异常: " + ex.getMessage());
                }
            }
            log.info("回调失败重试任务执行完成，总数：{}，成功数量：{}", failedList.size(), success);
        } catch (Exception e) {
            log.error("回调失败重试任务执行异常", e);
        }
    }
}

