package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.dto.WechatWithdrawRequestDTO;
import com.example.ht.dto.WechatWithdrawResponseDTO;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.WalletAccount;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.mapper.WithdrawRecordMapper;
import com.example.ht.service.WechatWithdrawService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import com.example.ht.payment.config.PlatformPayConfig;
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
 * 微信零钱提现Service实现
 *
 * @author ht
 * @since 2025-12-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WechatWithdrawServiceImpl implements WechatWithdrawService {

    private final WalletAccountMapper walletAccountMapper;
    private final WithdrawRecordMapper withdrawRecordMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final UserMapper userMapper;
    private final RestTemplate restTemplate;
    private final PlatformPaymentConfigCache paymentConfigCache;

    @Value("${wechat.pay.withdraw-api-url:https://api.mch.weixin.qq.com/mmpaymkttransfers/promotion/transfers}")
    private String wechatWithdrawApiUrl;

    // 提现手续费率（默认0）
    private static final BigDecimal WITHDRAW_FEE_RATE = BigDecimal.ZERO;

    // 最小提现金额（0.1元）- 临时，需恢复为1.00
    private static final BigDecimal MIN_WITHDRAW_AMOUNT = new BigDecimal("0.10");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WechatWithdrawResponseDTO applyWechatWithdraw(Long userId, WechatWithdrawRequestDTO requestDTO) {
        log.info("用户 {} 申请微信零钱提现，金额: {}", userId, requestDTO.getAmount());

        // 1. 验证用户是否绑定微信
        if (!checkWechatBound(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "您还未绑定微信账号，请先绑定微信");
        }

        // 2. 验证提现金额
        if (requestDTO.getAmount().compareTo(MIN_WITHDRAW_AMOUNT) < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "提现金额不能小于" + MIN_WITHDRAW_AMOUNT + "元");
        }

        // 3. 查询钱包账户
        WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, requestDTO.getAccountType());
        if (account == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "钱包账户不存在");
        }

        // 4. 检查余额是否足够
        BigDecimal balance = BigDecimal.valueOf(account.getBalanceCent()).divide(new BigDecimal("100"));
        if (requestDTO.getAmount().compareTo(balance) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "余额不足，当前可提现金额: " + balance + "元");
        }

        // 5. 计算手续费和实际到账金额
        BigDecimal fee = requestDTO.getAmount().multiply(WITHDRAW_FEE_RATE);
        BigDecimal actualAmount = requestDTO.getAmount().subtract(fee);

        // 6. 创建提现记录
        WithdrawRecord withdrawRecord = new WithdrawRecord();
        withdrawRecord.setUserId(userId);
        withdrawRecord.setWithdrawNo("WD_" + System.currentTimeMillis() + "_" + userId);
        withdrawRecord.setAccountType(requestDTO.getAccountType());
        withdrawRecord.setAmountCent(requestDTO.getAmount().multiply(new BigDecimal("100")).longValue());
        withdrawRecord.setFeeCent(fee.multiply(new BigDecimal("100")).longValue());
        withdrawRecord.setActualAmountCent(actualAmount.multiply(new BigDecimal("100")).longValue());
        withdrawRecord.setWithdrawType(2); // 2=微信零钱
        withdrawRecord.setStatus(1); // 1=处理中
        withdrawRecord.setRemark(requestDTO.getRemark());
        withdrawRecord.setCreateTime(LocalDateTime.now());
        withdrawRecord.setUpdateTime(LocalDateTime.now());

        withdrawRecordMapper.insert(withdrawRecord);

        // 7. 扣减账户余额
        long deductAmountCent = requestDTO.getAmount().multiply(new BigDecimal("100")).longValue();
        int rows = walletAccountMapper.updateBalance(
                userId,
                requestDTO.getAccountType(),
                new BigDecimal(-deductAmountCent)
        );

        if (rows == 0) {
            throw new BusinessException(ErrorCode.ERROR, "扣减余额失败");
        }

        // 8. 创建交易记录
        TransactionRecord transactionRecord = new TransactionRecord();
        transactionRecord.setUserId(userId);
        transactionRecord.setAccountType(requestDTO.getAccountType());
        transactionRecord.setTransactionType(2); // 2=支出
        transactionRecord.setBusinessType(4); // 4=提现
        transactionRecord.setAmountCent(deductAmountCent);
        transactionRecord.setAfterBalanceCent(account.getBalanceCent() - deductAmountCent);
        transactionRecord.setOrderNo(withdrawRecord.getWithdrawNo());
        transactionRecord.setDescription("微信零钱提现");
        transactionRecord.setStatus(1); // 1=成功
        transactionRecord.setCreateTime(LocalDateTime.now());

        transactionRecordMapper.insert(transactionRecord);

        // 9. 调用微信企业付款API
        try {
            String wechatPaymentNo = callWechatEnterprisePayment(userId, withdrawRecord);

            // 更新提现记录
            withdrawRecord.setThirdPartyOrderNo(wechatPaymentNo);
            withdrawRecord.setStatus(2); // 2=成功
            withdrawRecord.setCompleteTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(withdrawRecord);

            log.info("微信零钱提现成功，提现单号: {}, 微信单号: {}", withdrawRecord.getWithdrawNo(), wechatPaymentNo);

        } catch (Exception e) {
            log.error("调用微信企业付款API失败", e);

            // 更新提现记录状态为失败
            withdrawRecord.setStatus(3); // 3=失败
            withdrawRecord.setFailReason(e.getMessage());
            withdrawRecordMapper.updateById(withdrawRecord);

            // 退回金额
            walletAccountMapper.updateBalance(userId, requestDTO.getAccountType(), new BigDecimal(deductAmountCent));

            throw new BusinessException(ErrorCode.ERROR, "提现失败: " + e.getMessage());
        }

        // 10. 构建响应
        WechatWithdrawResponseDTO response = new WechatWithdrawResponseDTO();
        response.setWithdrawNo(withdrawRecord.getWithdrawNo());
        response.setWithdrawId(withdrawRecord.getId());
        response.setWechatPaymentNo(withdrawRecord.getThirdPartyOrderNo());
        response.setAmount(requestDTO.getAmount());
        response.setFee(fee);
        response.setActualAmount(actualAmount);
        response.setStatus(withdrawRecord.getStatus());
        response.setStatusDesc(getStatusDesc(withdrawRecord.getStatus()));
        response.setApplyTime(withdrawRecord.getCreateTime());
        response.setCompleteTime(withdrawRecord.getCompleteTime());

        return response;
    }

    @Override
    public WechatWithdrawResponseDTO queryWithdrawStatus(String withdrawNo) {
        log.info("查询提现状态，提现单号: {}", withdrawNo);

        WithdrawRecord withdrawRecord = withdrawRecordMapper.selectOne(
                new LambdaQueryWrapper<WithdrawRecord>()
                        .eq(WithdrawRecord::getWithdrawNo, withdrawNo)
        );

        if (withdrawRecord == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "提现记录不存在");
        }

        WechatWithdrawResponseDTO response = new WechatWithdrawResponseDTO();
        response.setWithdrawNo(withdrawRecord.getWithdrawNo());
        response.setWechatPaymentNo(withdrawRecord.getThirdPartyOrderNo());
        response.setAmount(BigDecimal.valueOf(withdrawRecord.getAmountCent()).divide(new BigDecimal("100")));
        response.setFee(BigDecimal.valueOf(withdrawRecord.getFeeCent()).divide(new BigDecimal("100")));
        response.setActualAmount(BigDecimal.valueOf(withdrawRecord.getActualAmountCent()).divide(new BigDecimal("100")));
        response.setStatus(withdrawRecord.getStatus());
        response.setStatusDesc(getStatusDesc(withdrawRecord.getStatus()));
        response.setFailReason(withdrawRecord.getFailReason());
        response.setApplyTime(withdrawRecord.getCreateTime());
        response.setCompleteTime(withdrawRecord.getCompleteTime());

        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleWechatWithdrawCallback(String callbackData) {
        log.info("处理微信零钱提现回调: {}", callbackData);

        // TODO: 解析回调数据，验证签名
        // TODO: 更新提现记录状态
        // TODO: 如果失败，退回金额

        return true;
    }

    @Override
    public boolean checkWechatBound(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return false;
        }
        return user.getOpenid() != null && !user.getOpenid().isEmpty();
    }

    @Override
    public String getUserWechatOpenid(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getOpenid() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户未绑定微信");
        }
        return user.getOpenid();
    }

    /**
     * 调用微信企业付款API
     */
    private String callWechatEnterprisePayment(Long userId, WithdrawRecord withdrawRecord) {
        log.info("调用微信企业付款API，提现单号: {}", withdrawRecord.getWithdrawNo());

        // 获取用户openid
        String openid = getUserWechatOpenid(userId);

        // 构建请求参数
        PlatformPayConfig payConfig = paymentConfigCache.getConfig();
        Map<String, Object> params = new HashMap<>();
        params.put("mch_appid", payConfig.getAppId());
        params.put("mchid", payConfig.getMchId());
        params.put("nonce_str", generateNonceStr());
        params.put("partner_trade_no", withdrawRecord.getWithdrawNo());
        params.put("openid", openid);
        params.put("check_name", "NO_CHECK"); // 不校验真实姓名
        params.put("amount", withdrawRecord.getActualAmountCent()); // 金额（分）
        params.put("desc", "微信零钱提现");
        params.put("spbill_create_ip", "127.0.0.1");

        // 计算签名
        String sign = calculateSign(params, payConfig.getApiKey());
        params.put("sign", sign);

        // 发送请求
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_XML);

            HttpEntity<String> requestEntity = new HttpEntity<>(mapToXml(params), headers);
            ResponseEntity<String> responseEntity = restTemplate.postForEntity(
                    wechatWithdrawApiUrl,
                    requestEntity,
                    String.class
            );

            String responseBody = responseEntity.getBody();
            log.info("微信企业付款响应: {}", responseBody);

            // TODO: 解析XML响应
            // TODO: 验证响应签名
            // TODO: 返回微信付款单号

            // 简化处理，直接返回提现单号（实际应返回微信付款单号）
            return withdrawRecord.getWithdrawNo();

        } catch (Exception e) {
            log.error("调用微信企业付款API异常", e);
            throw new BusinessException(ErrorCode.ERROR, "调用微信支付接口失败");
        }
    }

    /**
     * 生成随机字符串
     */
    private String generateNonceStr() {
        return String.valueOf(System.currentTimeMillis());
    }

    /**
     * 计算签名
     * 微信支付签名算法：参数按key的ASCII码排序，拼接后加上API密钥，MD5加密转大写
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
     * Map转XML
     */
    private String mapToXml(Map<String, Object> params) {
        StringBuilder xml = new StringBuilder("<xml>");
        params.forEach((key, value) -> {
            xml.append("<").append(key).append(">");
            xml.append(value);
            xml.append("</").append(key).append(">");
        });
        xml.append("</xml>");
        return xml.toString();
    }

    /**
     * 获取状态描述
     */
    private String getStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "处理中";
            case 2: return "成功";
            case 3: return "失败";
            default: return "未知";
        }
    }
}
