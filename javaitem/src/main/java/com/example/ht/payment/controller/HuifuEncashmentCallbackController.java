package com.example.ht.payment.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WithdrawRecordMapper;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.payment.security.HuifuCallbackSecurityService;
import com.example.ht.util.MerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLDecoder;
import java.time.LocalDateTime;

import javax.servlet.http.HttpServletRequest;

/**
 * 汇付取现回调Controller
 * 接收汇付取现（encashment）的异步回调通知
 *
 * 汇付异步回调报文格式为 application/x-www-form-urlencoded:
 * resp_code=10000&resp_desc=处理成功&sign=xxx&resp_data={JSON字符串}
 *
 * resp_data 包含:
 * - sub_resp_code: 业务返回码 (00000000=成功)
 * - sub_resp_desc: 业务返回描述
 * - req_seq_id: 请求流水号（提现单号）
 * - trans_status: 交易状态 S=成功 F=失败 P=处理中
 * - acct_status: 账务状态 S=成功 F=失败 P=处理中 B=回账成功
 * - channel_status: 通道状态 S=成功 F=失败 P=处理中
 * - fee_amt: 手续费
 * - cash_amt: 取现金额
 * - trans_type: 交易类型 ENCHASHMENT=取现
 *
 * @author BlackJack
 * @date 2026-02-01
 */
@Slf4j
@RestController
@RequestMapping("/payment/notify/huifu")
@RequiredArgsConstructor
public class HuifuEncashmentCallbackController {

    private final WithdrawRecordMapper withdrawRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final HuifuCallbackSecurityService huifuCallbackSecurityService;

    /**
     * 汇付取现回调
     *
     * @param respCode    网关返回码 (固定10000)
     * @param respDesc    网关返回信息
     * @param sign        签名
     * @param respDataStr resp_data JSON字符串
     * @return 响应汇付: "success" 或 "fail"
     */
    @PostMapping("/encashment")
    @Transactional(rollbackFor = Exception.class)
    public String huifuEncashmentNotify(
            @RequestParam(value = "resp_code", required = false) String respCode,
            @RequestParam(value = "resp_desc", required = false) String respDesc,
            @RequestParam(value = "sign", required = false) String sign,
            @RequestParam(value = "resp_data", required = false) String respDataStr,
            HttpServletRequest request) {

        log.info("【汇付取现回调】========== 开始处理 ==========");
        log.info("【汇付取现回调】resp_code={}, resp_desc={}", respCode, respDesc);

        try {
            if (!huifuCallbackSecurityService.isAllowedSource(request)) {
                log.error("Huifu encashment callback source is not allowed: {}", request.getRemoteAddr());
                return "fail";
            }

            // 1. 验证必要参数
            if (StrUtil.isBlank(sign) || StrUtil.isBlank(respDataStr)) {
                log.error("【汇付取现回调】签名或resp_data为空");
                return "fail";
            }

            // 2. URL解码 resp_data（如果需要）
            String decodedRespData = respDataStr;
            if (respDataStr.contains("%")) {
                decodedRespData = URLDecoder.decode(respDataStr, "UTF-8");
            }

            // 3. 签名验证
            boolean verifyResult = MerUtil.verify(decodedRespData, sign);
            if (!verifyResult) {
                log.warn("【汇付取现回调】签名验证失败，尝试使用原始数据验签");
                verifyResult = MerUtil.verify(respDataStr, sign);
                if (!verifyResult) {
                    log.error("【汇付取现回调】签名验证最终失败");
                    // 验签失败立即终止，禁止更新提现或余额数据
                    return "fail";
                }
            }
            log.info("【汇付取现回调】签名验证完成");// 4. 解析业务数据
            JSONObject respData = JSONObject.parseObject(decodedRespData);
            if (respData == null) {
                log.error("【汇付取现回调】解析resp_data失败");
                return "fail";
            }

            if (!huifuCallbackSecurityService.markFirstOccurrence("encashment", decodedRespData)) {
                log.warn("Duplicate authenticated Huifu encashment callback ignored");
                return "success";
            }

            // 5. 提取关键字段
            String subRespCode = respData.getString("sub_resp_code");
            String subRespDesc = respData.getString("sub_resp_desc");
            String reqSeqId = respData.getString("req_seq_id");         // 提现单号
            String reqDate = respData.getString("req_date");
            String hfSeqId = respData.getString("hf_seq_id");           // 汇付全局流水号
            String transStatus = respData.getString("trans_status");    // 交易状态
            String acctStatus = respData.getString("acct_status");      // 账务状态
            String channelStatus = respData.getString("channel_status");// 通道状态
            String feeAmt = respData.getString("fee_amt");              // 手续费
            String cashAmt = respData.getString("cash_amt");            // 取现金额
            String huifuId = respData.getString("huifu_id");            // 取现方ID
            String acctId = respData.getString("acct_id");              // 账户号
            String transType = respData.getString("trans_type");        // 交易类型
            String msgType = respData.getString("msg_type");            // 消息类型 01=通道 02=账务

            log.info("【汇付取现回调】提现单号={}, 交易状态={}, 账务状态={}, 通道状态={}, 金额={}, 手续费={}, 消息类型={}",
                    reqSeqId, transStatus, acctStatus, channelStatus, cashAmt, feeAmt, msgType);

            // 6. 验证提现单号
            if (StrUtil.isBlank(reqSeqId)) {
                log.error("【汇付取现回调】提现单号为空");
                return "fail";
            }

            // 7. 查询提现记录
            WithdrawRecord withdrawRecord = withdrawRecordMapper.selectByWithdrawNo(reqSeqId);
            if (withdrawRecord == null) {
                log.error("【汇付取现回调】提现记录不存在: withdrawNo={}", reqSeqId);
                return "fail";
            }
            log.info("【汇付取现回调】找到提现记录, userId={}, status={}", withdrawRecord.getUserId(), withdrawRecord.getStatus());

            // 8. 幂等检查 - 如果已经是终态，直接返回成功
            if (withdrawRecord.getStatus() == WithdrawRecord.STATUS_COMPLETED ||
                    withdrawRecord.getStatus() == WithdrawRecord.STATUS_REJECTED) {
                log.info("【汇付取现回调】提现记录已处理，跳过: withdrawNo={}, status={}", reqSeqId, withdrawRecord.getStatus());
                return "success";
            }

            // 9. 根据交易状态处理
            if ("S".equals(transStatus)) {
                // 取现成功
                log.info("【汇付取现回调】取现成功，更新状态");
                return handleEncashmentSuccess(withdrawRecord, hfSeqId, feeAmt, cashAmt);
            } else if ("F".equals(transStatus)) {
                // 取现失败
                log.warn("【汇付取现回调】取现失败: subRespCode={}, subRespDesc={}", subRespCode, subRespDesc);
                return handleEncashmentFailure(withdrawRecord, subRespCode, subRespDesc);
            } else if ("P".equals(transStatus)) {
                // 处理中，更新状态为打款中
                log.info("【汇付取现回调】取现处理中，等待下次回调: withdrawNo={}", reqSeqId);
                updateWithdrawStatus(withdrawRecord, WithdrawRecord.STATUS_TRANSFERRING, "汇付处理中");
                return "success";
            } else {
                log.warn("【汇付取现回调】未知交易状态: {}", transStatus);
                return "success";
            }

        } catch (Exception e) {
            log.error("【汇付取现回调】处理异常: {}", e.getMessage(), e);
            return "fail";
        }
    }

    /**
     * 处理取现成功
     */
    private String handleEncashmentSuccess(WithdrawRecord withdrawRecord, String hfSeqId,
                                           String feeAmt, String cashAmt) {
        String withdrawNo = withdrawRecord.getWithdrawNo();

        // 1. 更新提现记录状态为已完成
        withdrawRecord.setStatus(WithdrawRecord.STATUS_COMPLETED);
        withdrawRecord.setThirdPartyOrderNo(hfSeqId);
        withdrawRecord.setCompleteTime(LocalDateTime.now());
        withdrawRecord.setUpdateTime(LocalDateTime.now());
        withdrawRecord.setRemark("汇付取现成功");
        withdrawRecordMapper.updateById(withdrawRecord);

        // 2. 同步更新交易记录状态
        updateTransactionRecordStatus(withdrawRecord, WithdrawRecord.STATUS_COMPLETED);

        // 3. 扣减冻结金额（提现申请时已冻结）
        // 注意：余额已在申请时冻结，这里只需要把冻结金额清零
        walletAccountMapper.deductFrozenAmount(withdrawRecord.getUserId(),
                withdrawRecord.getAccountType(), withdrawRecord.getAmountYuan());

        log.info("【汇付取现回调】========== 取现成功处理完成: withdrawNo={}, hfSeqId={} ==========",
                withdrawNo, hfSeqId);
        return "success";
    }

    /**
     * 处理取现失败
     */
    private String handleEncashmentFailure(WithdrawRecord withdrawRecord, String respCode, String respDesc) {
        String withdrawNo = withdrawRecord.getWithdrawNo();

        // 1. 更新提现记录状态为失败
        withdrawRecord.setStatus(WithdrawRecord.STATUS_REJECTED);
        withdrawRecord.setAuditTime(LocalDateTime.now());
        withdrawRecord.setUpdateTime(LocalDateTime.now());
        withdrawRecord.setFailReason("汇付取现失败: " + respCode + "|" + respDesc);
        withdrawRecordMapper.updateById(withdrawRecord);

        // 2. 同步更新交易记录状态
        updateTransactionRecordStatus(withdrawRecord, WithdrawRecord.STATUS_REJECTED);

        // 3. 解冻金额，退回余额
        walletAccountMapper.unfreezeBalance(withdrawRecord.getUserId(),
                withdrawRecord.getAccountType(), withdrawRecord.getAmountYuan());

        log.info("【汇付取现回调】========== 取现失败处理完成: withdrawNo={}, 已退回余额 ==========", withdrawNo);
        return "success";
    }

    /**
     * 更新提现状态
     */
    private void updateWithdrawStatus(WithdrawRecord withdrawRecord, int status, String remark) {
        withdrawRecord.setStatus(status);
        withdrawRecord.setUpdateTime(LocalDateTime.now());
        if (StrUtil.isNotBlank(remark)) {
            withdrawRecord.setRemark(remark);
        }
        withdrawRecordMapper.updateById(withdrawRecord);
        updateTransactionRecordStatus(withdrawRecord, status);
    }

    /**
     * 同步更新交易记录状态
     * 保持小程序和管理后台状态一致
     */
    private void updateTransactionRecordStatus(WithdrawRecord withdrawRecord, int status) {
        String withdrawNo = withdrawRecord.getWithdrawNo();
        try {
            TransactionRecord transactionRecord = transactionRecordMapper.selectOne(
                    new LambdaQueryWrapper<TransactionRecord>()
                            .eq(TransactionRecord::getRelatedId, withdrawRecord.getId())
                            .eq(TransactionRecord::getUserId, withdrawRecord.getUserId())
                            .eq(TransactionRecord::getAccountType, withdrawRecord.getAccountType())
                            .eq(TransactionRecord::getTransactionType, 2)
                            .eq(TransactionRecord::getBusinessType, 4));
            if (transactionRecord == null) {
                transactionRecord = transactionRecordMapper.findByOrderNo(withdrawNo);
            }
            if (transactionRecord != null) {
                transactionRecord.setStatus(status);
                transactionRecord.setUpdateTime(LocalDateTime.now());
                transactionRecordMapper.updateById(transactionRecord);
                log.info("【汇付取现回调】同步更新交易记录状态: withdrawNo={}, status={}", withdrawNo, status);
            } else {
                log.warn("【汇付取现回调】未找到对应的交易记录: withdrawNo={}", withdrawNo);
            }
        } catch (Exception e) {
            log.error("【汇付取现回调】更新交易记录状态失败: withdrawNo={}, error={}", withdrawNo, e.getMessage());
        }
    }
}
