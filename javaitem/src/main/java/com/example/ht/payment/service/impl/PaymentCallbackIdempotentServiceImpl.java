package com.example.ht.payment.service.impl;

import com.example.ht.payment.entity.PaymentCallback;
import com.example.ht.payment.mapper.PaymentCallbackMapper;
import com.example.ht.payment.service.PaymentCallbackIdempotentService;
import com.example.ht.payment.service.PayService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 支付回调幂等处理服务实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
@RequiredArgsConstructor
public class PaymentCallbackIdempotentServiceImpl implements PaymentCallbackIdempotentService {

    private final PaymentCallbackMapper callbackMapper;
    private final ObjectMapper objectMapper;
    private final com.example.ht.payment.config.PaymentRetryProperties retryProperties;
    private final com.example.ht.payment.retry.BackoffStrategyResolver backoffResolver;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long recordCallback(String payOrderNo, String callbackType, String channel,
                             Map<String, Object> callbackData, String signature,
                             String clientIp, String userAgent) {
        try {
            PaymentCallback callback = new PaymentCallback();
            callback.setPayOrderNo(payOrderNo);
            callback.setCallbackType(callbackType);
            callback.setChannel(channel);
            callback.setThirdPayNo((String) callbackData.get("thirdPayNo"));
            callback.setCallbackData(objectMapper.writeValueAsString(callbackData));
            callback.setSignature(signature);
            callback.setVerifyResult(0); // 未验证
            callback.setProcessResult(0); // 未处理
            callback.setClientIp(clientIp);
            callback.setUserAgent(userAgent);
            callback.setCreateTime(LocalDateTime.now());

            callbackMapper.insert(callback);

            log.info("记录支付回调: id={}, payOrderNo={}, type={}",
                    callback.getId(), payOrderNo, callbackType);

            return callback.getId();

        } catch (JsonProcessingException e) {
            log.error("序列化回调数据失败", e);
            throw new RuntimeException("记录回调数据失败: " + e.getMessage());
        }
    }

    @Override
    public boolean isDuplicateCallback(String payOrderNo, String callbackType, String thirdPayNo) {
        try {
            int count = callbackMapper.countSuccessCallback(payOrderNo, callbackType, thirdPayNo);
            boolean isDuplicate = count > 0;

            if (isDuplicate) {
                log.warn("检测到重复回调: payOrderNo={}, type={}, thirdPayNo={}",
                        payOrderNo, callbackType, thirdPayNo);
            }

            return isDuplicate;

        } catch (Exception e) {
            log.error("检查重复回调失败", e);
            // 发生异常时，为了安全起见，认为不是重复回调，继续处理
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCallbackResult(Long callbackId, Integer verifyResult,
                                   Integer processResult, String processMsg) {
        try {
            PaymentCallback callback = callbackMapper.selectById(callbackId);
            if (callback == null) {
                log.warn("回调记录不存在: {}", callbackId);
                return;
            }

            callback.setVerifyResult(verifyResult);
            callback.setProcessResult(processResult);
            callback.setProcessMsg(processMsg);

            // 若处理失败，累计重试计数与时间；达到阈值标记dead
            if (processResult != null && processResult == 2) {
                // 使用外部化配置的最大重试次数阈值
                int maxRetry = retryProperties.getMaxTimes();
                callbackMapper.incrementRetryOnFailure(callbackId, processMsg, maxRetry);
            } else {
                callbackMapper.updateById(callback);
            }

            log.info("更新回调处理结果: id={}, verifyResult={}, processResult={}",
                    callbackId, verifyResult, processResult);

        } catch (Exception e) {
            log.error("更新回调处理结果失败: {}", callbackId, e);
        }
    }

    @Override
    public PaymentCallback getLatestSuccessCallback(String payOrderNo) {
        try {
            return callbackMapper.selectLatestSuccessCallback(payOrderNo);
        } catch (Exception e) {
            log.error("获取最新成功回调失败: {}", payOrderNo, e);
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int retryFailedCallbacks(int limit) {
        try {
            List<PaymentCallback> failedCallbacks = callbackMapper.selectFailedCallbacks(limit);
            int retryCount = 0;

            for (PaymentCallback callback : failedCallbacks) {
                try {
                    log.info("重试失败回调: id={}, payOrderNo={}",
                            callback.getId(), callback.getPayOrderNo());

                    // TODO: 重新处理回调
                    // 这里需要根据回调类型重新调用相应的处理方法
                    // payService.handlePaymentCallback(callback.getChannel(), parseCallbackData(callback.getCallbackData()));

                    retryCount++;

                } catch (Exception e) {
                    log.error("重试回调处理失败: id={}", callback.getId(), e);
                }
            }

            log.info("回调重试完成: 总数={}, 成功={}", failedCallbacks.size(), retryCount);
            return retryCount;

        } catch (Exception e) {
            log.error("批量重试回调失败", e);
            return 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpiredCallbacks(int days) {
        try {
            log.info("开始清理{}天前的回调记录(包括已dead或已成功处理的记录)", days);
            int cleanupCount = callbackMapper.deleteExpiredCallbacks(days);
            log.info("回调记录清理完成: 清理数量={}", cleanupCount);
            return cleanupCount;

        } catch (Exception e) {
            log.error("清理过期回调记录失败", e);
            return 0;
        }
    }

    @Override
    public List<PaymentCallback> listFailedCallbacks(int limit) {
        try {
            int minBackoff = retryProperties.getMinBackoffMinutes();
            int maxBackoff = retryProperties.getMaxBackoffMinutes();
            String strategy = retryProperties.getStrategy();
            // 使用解析器统一决策（兼容测试环境backoffResolver为null场景）
            com.example.ht.payment.retry.BackoffStrategyResolver resolver =
                    (backoffResolver != null ? backoffResolver : new com.example.ht.payment.retry.BackoffStrategyResolver());
            com.example.ht.payment.retry.BackoffStrategy s = resolver.resolveOrDefault(strategy, "linear");
            if ("exponential".equalsIgnoreCase(s.name())) {
                return callbackMapper.selectFailedCallbacksDynamicExp(limit, minBackoff, maxBackoff);
            }
            return callbackMapper.selectFailedCallbacksDynamic(limit, minBackoff, maxBackoff);
        } catch (Exception e) {
            log.error("查询失败回调记录失败", e);
            return java.util.Collections.emptyList();
        }
    }

    @Override
    public com.example.ht.common.PageResult<PaymentCallback> pageAdmin(
            com.example.ht.payment.dto.AdminCallbackQueryDTO queryDTO) {
        try {
            int page = queryDTO.getPage() == null || queryDTO.getPage() < 1 ? 1 : queryDTO.getPage();
            int size = queryDTO.getSize() == null || queryDTO.getSize() < 1 ? 20 : queryDTO.getSize();
            long offset = (long) (page - 1) * size;
            long total = callbackMapper.countAdmin(queryDTO.getChannel(), queryDTO.getCallbackType(),
                    queryDTO.getProcessResult(), queryDTO.getDead(), queryDTO.getStartTime(), queryDTO.getEndTime());
            List<PaymentCallback> list = callbackMapper.pageAdmin(offset, size, queryDTO.getChannel(), queryDTO.getCallbackType(),
                    queryDTO.getProcessResult(), queryDTO.getDead(), queryDTO.getStartTime(), queryDTO.getEndTime());
            return new com.example.ht.common.PageResult<>(list, total, page, size);
        } catch (Exception e) {
            log.error("管理端分页查询回调记录失败", e);
            return new com.example.ht.common.PageResult<>(java.util.Collections.emptyList(), 0, 1, 20);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean retryOnce(Long callbackId) {
        try {
            PaymentCallback cb = callbackMapper.selectById(callbackId);
            if (cb == null) return false;
            // 仅对失败且未dead的执行一次重试标记（不在此直接调用业务处理，避免长事务）
            if (cb.getDead() != null && cb.getDead() == 1) return false;
            // 增加一次失败重试计数与时间，交给定时任务处理实际业务重试
            int maxRetry = retryProperties.getMaxTimes();
            callbackMapper.incrementRetryOnFailure(callbackId, "运维触发重试", maxRetry);
            return true;
        } catch (Exception e) {
            log.error("运维手动重试失败: id={}", callbackId, e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markDead(Long callbackId) {
        try {
            PaymentCallback cb = callbackMapper.selectById(callbackId);
            if (cb == null) return false;
            cb.setDead(1);
            cb.setProcessResult(2);
            cb.setProcessMsg("运维标记为dead");
            return callbackMapper.updateById(cb) > 0;
        } catch (Exception e) {
            log.error("运维标记dead失败: id={}", callbackId, e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean revive(Long callbackId) {
        try {
            PaymentCallback cb = callbackMapper.selectById(callbackId);
            if (cb == null) return false;
            cb.setDead(0);
            // 恢复为可重试，保持处理结果为失败，供任务扫描
            cb.setProcessResult(2);
            cb.setProcessMsg("运维恢复为可重试");
            return callbackMapper.updateById(cb) > 0;
        } catch (Exception e) {
            log.error("运维恢复为可重试失败: id={}", callbackId, e);
            return false;
        }
    }

    @Override
    public List<PaymentCallback> listDeadCallbacks(int limit) {
        try {
            return callbackMapper.selectDeadCallbacks(limit);
        } catch (Exception e) {
            log.error("查询死信回调记录失败", e);
            return java.util.Collections.emptyList();
        }
    }


    // ================== 私有方法 ==================

    /**
     * 解析回调数据
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseCallbackData(String callbackData) {
        try {
            return objectMapper.readValue(callbackData, Map.class);
        } catch (JsonProcessingException e) {
            log.error("解析回调数据失败", e);
            throw new RuntimeException("解析回调数据失败: " + e.getMessage());
        }
    }
}