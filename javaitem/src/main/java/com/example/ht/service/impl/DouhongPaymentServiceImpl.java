package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.dto.DouhongRechargeRequestDTO;
import com.example.ht.dto.DouhongRechargeResponseDTO;
import com.example.ht.entity.RechargeRecord;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.WalletAccount;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.RechargeRecordMapper;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.service.DouhongPaymentService;
import com.example.ht.newdata.service.SystemConfigService;
import cn.hutool.crypto.SecureUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 斗洪支付充值Service实现
 *
 * @author ht
 * @since 2025-12-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DouhongPaymentServiceImpl implements DouhongPaymentService {

    private final RechargeRecordMapper rechargeRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final RestTemplate restTemplate;
    private final SystemConfigService systemConfigService;

    @Value("${douhong.pay.merchant-id:}")
    private String douhongMerchantId;

    @Value("${douhong.pay.api-key:}")
    private String douhongApiKey;

    @Value("${douhong.pay.api-url:https://api.douhongpay.com}")
    private String douhongApiUrl;

    // 账户类型：默认充值到自营账户
    private static final Integer ACCOUNT_TYPE_SELF = 1;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DouhongRechargeResponseDTO createRechargeOrder(Long userId, DouhongRechargeRequestDTO requestDTO) {
        log.info("用户 {} 创建斗洪支付充值订单，金额: {}", userId, requestDTO.getAmount());

        // 1. 创建充值记录
        RechargeRecord rechargeRecord = new RechargeRecord();
        rechargeRecord.setUserId(userId);
        rechargeRecord.setRechargeNo("RC_" + System.currentTimeMillis() + "_" + userId);
        rechargeRecord.setAmount(requestDTO.getAmount());
        rechargeRecord.setPayMethod(requestDTO.getPayMethod());
        rechargeRecord.setStatus(1); // 1=待支付
        rechargeRecord.setRemark(requestDTO.getRemark());
        rechargeRecord.setCreateTime(LocalDateTime.now());
        rechargeRecord.setUpdateTime(LocalDateTime.now());

        rechargeRecordMapper.insert(rechargeRecord);

        // 2. 调用斗洪支付API创建订单
        try {
            Map<String, Object> douhongOrder = callDouhongCreateOrder(userId, rechargeRecord, requestDTO);

            // 更新充值记录
            rechargeRecord.setThirdPartyOrderNo((String) douhongOrder.get("orderNo"));
            rechargeRecord.setStatus(2); // 2=支付中
            rechargeRecordMapper.updateById(rechargeRecord);

            // 3. 构建响应
            DouhongRechargeResponseDTO response = new DouhongRechargeResponseDTO();
            response.setRechargeNo(rechargeRecord.getRechargeNo());
            response.setDouhongOrderNo((String) douhongOrder.get("orderNo"));
            response.setAmount(requestDTO.getAmount());
            response.setPayMethod(requestDTO.getPayMethod());
            response.setPayParams((String) douhongOrder.get("payParams"));
            response.setQrCodeUrl((String) douhongOrder.get("qrCodeUrl"));
            response.setH5PayUrl((String) douhongOrder.get("h5PayUrl"));
            response.setStatus(2); // 2=支付中
            response.setStatusDesc("待支付");
            response.setCreateTime(rechargeRecord.getCreateTime());

            log.info("斗洪支付订单创建成功，充值单号: {}, 斗洪订单号: {}",
                    response.getRechargeNo(), response.getDouhongOrderNo());

            return response;

        } catch (Exception e) {
            log.error("调用斗洪支付API失败", e);

            // 更新充值记录状态为失败
            rechargeRecord.setStatus(4); // 4=失败
            rechargeRecordMapper.updateById(rechargeRecord);

            throw new BusinessException(ErrorCode.ERROR, "创建支付订单失败: " + e.getMessage());
        }
    }

    @Override
    public DouhongRechargeResponseDTO queryOrderStatus(String rechargeNo) {
        log.info("查询充值订单状态，充值单号: {}", rechargeNo);

        RechargeRecord rechargeRecord = rechargeRecordMapper.selectOne(
                new LambdaQueryWrapper<RechargeRecord>()
                        .eq(RechargeRecord::getRechargeNo, rechargeNo)
        );

        if (rechargeRecord == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "充值记录不存在");
        }

        // 如果状态不是成功，尝试查询斗洪订单状态
        if (rechargeRecord.getStatus() == 2) { // 支付中
            try {
                Map<String, Object> douhongStatus = queryDouhongOrderStatus(rechargeRecord.getThirdPartyOrderNo());
                Integer status = (Integer) douhongStatus.get("status");

                if (status == 3) { // 支付成功
                    // 处理支付成功回调
                    handlePaymentSuccess(rechargeRecord);
                }
            } catch (Exception e) {
                log.error("查询斗洪订单状态失败", e);
            }
        }

        DouhongRechargeResponseDTO response = new DouhongRechargeResponseDTO();
        response.setRechargeNo(rechargeRecord.getRechargeNo());
        response.setDouhongOrderNo(rechargeRecord.getThirdPartyOrderNo());
        response.setAmount(rechargeRecord.getAmount());
        response.setPayMethod(rechargeRecord.getPayMethod());
        response.setStatus(rechargeRecord.getStatus());
        response.setStatusDesc(getStatusDesc(rechargeRecord.getStatus()));
        response.setCreateTime(rechargeRecord.getCreateTime());
        response.setPayTime(rechargeRecord.getPayTime());

        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleDouhongCallback(String callbackData) {
        log.info("处理斗洪支付回调: {}", callbackData);

        try {
            // TODO: 解析回调数据
            // Map<String, Object> data = parseCallbackData(callbackData);

            // TODO: 验证签名
            // if (!verifySignature(data, signature)) {
            //     log.error("签名验证失败");
            //     return false;
            // }

            // TODO: 查询充值记录
            // String rechargeNo = (String) data.get("rechargeNo");
            // RechargeRecord rechargeRecord = rechargeRecordMapper.selectOne(...);

            // TODO: 处理支付成功
            // handlePaymentSuccess(rechargeRecord);

            return true;

        } catch (Exception e) {
            log.error("处理斗洪支付回调失败", e);
            return false;
        }
    }

    @Override
    public boolean verifySignature(String data, String signature) {
        // TODO: 实现斗洪签名验证算法
        log.info("验证斗洪签名");
        return true;
    }

    /**
     * 调用斗洪支付API创建订单
     */
    private Map<String, Object> callDouhongCreateOrder(Long userId, RechargeRecord rechargeRecord,
                                                       DouhongRechargeRequestDTO requestDTO) {
        log.info("调用斗洪支付API创建订单，充值单号: {}", rechargeRecord.getRechargeNo());

        // 构建请求参数
        Map<String, Object> params = new HashMap<>();
        params.put("merchantId", douhongMerchantId);
        params.put("outTradeNo", rechargeRecord.getRechargeNo());
        params.put("amount", rechargeRecord.getAmount().multiply(new BigDecimal("100")).longValue()); // 金额（分）
        params.put("payMethod", getPayMethodString(requestDTO.getPayMethod()));
        params.put("notifyUrl", systemConfigService.getApiBaseUrl() + "/wallet/douhong/callback");
        params.put("timestamp", System.currentTimeMillis());

        // 计算签名
        String sign = calculateSign(params, douhongApiKey);
        params.put("sign", sign);

        // 发送HTTP请求
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(params, headers);
            ResponseEntity<Map> responseEntity = restTemplate.postForEntity(
                    douhongApiUrl + "/api/pay/create",
                    requestEntity,
                    Map.class
            );

            Map<String, Object> responseBody = responseEntity.getBody();
            log.info("斗洪支付响应: {}", responseBody);

            if (responseBody == null || !"SUCCESS".equals(responseBody.get("code"))) {
                throw new BusinessException(ErrorCode.ERROR, "斗洪支付返回失败");
            }

            Map<String, Object> data = (Map<String, Object>) responseBody.get("data");

            // 构建返回数据
            Map<String, Object> result = new HashMap<>();
            result.put("orderNo", data.get("orderNo"));
            result.put("payParams", data.get("payParams"));
            result.put("qrCodeUrl", data.get("qrCodeUrl"));
            result.put("h5PayUrl", data.get("h5PayUrl"));

            return result;

        } catch (Exception e) {
            log.error("调用斗洪支付API异常", e);
            throw new BusinessException(ErrorCode.ERROR, "调用斗洪支付接口失败");
        }
    }

    /**
     * 查询斗洪订单状态
     */
    private Map<String, Object> queryDouhongOrderStatus(String douhongOrderNo) {
        log.info("查询斗洪订单状态，订单号: {}", douhongOrderNo);

        Map<String, Object> params = new HashMap<>();
        params.put("merchantId", douhongMerchantId);
        params.put("orderNo", douhongOrderNo);
        params.put("timestamp", System.currentTimeMillis());

        String sign = calculateSign(params, douhongApiKey);
        params.put("sign", sign);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(params, headers);
            ResponseEntity<Map> responseEntity = restTemplate.postForEntity(
                    douhongApiUrl + "/api/pay/query",
                    requestEntity,
                    Map.class
            );

            Map<String, Object> responseBody = responseEntity.getBody();
            log.info("斗洪订单状态查询响应: {}", responseBody);

            if (responseBody != null && "SUCCESS".equals(responseBody.get("code"))) {
                return (Map<String, Object>) responseBody.get("data");
            }

            throw new BusinessException(ErrorCode.ERROR, "查询订单状态失败");

        } catch (Exception e) {
            log.error("查询斗洪订单状态异常", e);
            throw new BusinessException(ErrorCode.ERROR, "查询订单状态失败");
        }
    }

    /**
     * 处理支付成功
     */
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(RechargeRecord rechargeRecord) {
        log.info("处理充值支付成功，充值单号: {}", rechargeRecord.getRechargeNo());

        // 1. 更新充值记录状态
        rechargeRecord.setStatus(3); // 3=成功
        rechargeRecord.setPayTime(LocalDateTime.now());
        rechargeRecord.setUpdateTime(LocalDateTime.now());
        rechargeRecordMapper.updateById(rechargeRecord);

        // 2. 增加钱包余额
        long amountCent = rechargeRecord.getAmount().multiply(new BigDecimal("100")).longValue();

        // 查询或创建钱包账户
        WalletAccount account = walletAccountMapper.findByUserIdAndType(rechargeRecord.getUserId(), ACCOUNT_TYPE_SELF);
        if (account == null) {
            account = new WalletAccount();
            account.setUserId(rechargeRecord.getUserId());
            account.setAccountType(ACCOUNT_TYPE_SELF);
            account.setBalanceCent(amountCent);
            account.setPendingAmountCent(0L);
            account.setFrozenAmountCent(0L);
            account.setTotalIncomeCent(amountCent);
            account.setTotalWithdrawCent(0L);
            account.setStatus(1);
            account.setCreateTime(LocalDateTime.now());
            account.setUpdateTime(LocalDateTime.now());
            walletAccountMapper.insert(account);
        } else {
            walletAccountMapper.updateBalance(rechargeRecord.getUserId(), ACCOUNT_TYPE_SELF, new BigDecimal(amountCent));
            account = walletAccountMapper.findByUserIdAndType(rechargeRecord.getUserId(), ACCOUNT_TYPE_SELF);
        }

        // 3. 创建交易记录
        TransactionRecord transactionRecord = new TransactionRecord();
        transactionRecord.setUserId(rechargeRecord.getUserId());
        transactionRecord.setAccountType(ACCOUNT_TYPE_SELF);
        transactionRecord.setTransactionType(1); // 1=收入
        transactionRecord.setBusinessType(3); // 3=充值
        transactionRecord.setAmountCent(amountCent);
        transactionRecord.setAfterBalanceCent(account.getBalanceCent());
        transactionRecord.setOrderNo(rechargeRecord.getRechargeNo());
        transactionRecord.setDescription("账户充值");
        transactionRecord.setStatus(1); // 1=成功
        transactionRecord.setCreateTime(LocalDateTime.now());

        transactionRecordMapper.insert(transactionRecord);

        log.info("充值处理完成，用户: {}, 金额: {}", rechargeRecord.getUserId(), rechargeRecord.getAmount());
    }

    /**
     * 计算签名
     * 签名算法：参数按key的ASCII码排序，拼接后加上API密钥，MD5加密转大写
     */
    private String calculateSign(Map<String, Object> params, String apiKey) {
        // 1. 参数按key的ASCII码排序
        List<String> keys = new ArrayList<>(params.keySet());
        Collections.sort(keys);

        // 2. 拼接参数字符串
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            Object value = params.get(key);
            // 跳过空值和sign本身
            if (value != null && !"".equals(value.toString()) && !"sign".equals(key)) {
                sb.append(key).append("=").append(value).append("&");
            }
        }

        // 3. 拼接API密钥
        sb.append("key=").append(apiKey);

        // 4. MD5加密并转大写
        return SecureUtil.md5(sb.toString()).toUpperCase();
    }

    /**
     * 获取支付方式字符串
     */
    private String getPayMethodString(Integer payMethod) {
        if (payMethod == null) return "WECHAT";
        switch (payMethod) {
            case 1: return "WECHAT";
            case 2: return "ALIPAY";
            default: return "WECHAT";
        }
    }

    /**
     * 获取状态描述
     */
    private String getStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "待支付";
            case 2: return "支付中";
            case 3: return "成功";
            case 4: return "失败";
            case 5: return "已取消";
            default: return "未知";
        }
    }
}
