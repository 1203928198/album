package com.example.ht.payment.controller;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.servlet.http.HttpServletRequest;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.mapper.PaymentRefundOrderMapper;
import com.example.ht.payment.security.HuifuCallbackSecurityService;
import com.example.ht.util.MerUtil;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 汇付天下支付回调Controller
 * 接收汇付聚合支付的异步回调通知
 *
 * 汇付异步回调报文格式为 application/x-www-form-urlencoded:
 * resp_code=00000000&resp_desc=交易成功&sign=xxx&resp_data={JSON字符串}
 *
 * @author Claude
 * @date 2026-01-29
 */
@Slf4j
@RestController
@RequestMapping("/payment/notify")
@RequiredArgsConstructor
public class HuifuCallbackController {

    private final PaymentSuccessDispatcher paymentSuccessDispatcher;
    private final PaymentOrderMapper paymentOrderMapper;
    private final PaymentRefundOrderMapper paymentRefundOrderMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final HuifuCallbackSecurityService huifuCallbackSecurityService;

    private static final DateTimeFormatter HUIFU_DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /**
     * 汇付支付回调
     * 注意：汇付回调使用 application/x-www-form-urlencoded 格式
     *
     * @param respCode 网关返回码
     * @param respDesc 网关返回信息
     * @param sign 签名
     * @param respDataStr resp_data JSON字符串
     * @return 响应汇付: "success" 或 "fail"
     */
    @PostMapping("/huifu")
    @Transactional(rollbackFor = Exception.class)
    public String huifuPayNotify(
            @RequestParam(value = "resp_code", required = false) String respCode,
            @RequestParam(value = "resp_desc", required = false) String respDesc,
            @RequestParam(value = "sign", required = false) String sign,
            @RequestParam(value = "resp_data", required = false) String respDataStr,
            HttpServletRequest request) {

        log.info("【汇付支付回调】========== 开始处理 ==========");
        log.info("【汇付支付回调】resp_code={}, resp_desc={}", respCode, respDesc);

        try {
            if (!huifuCallbackSecurityService.isAllowedSource(request)) {
                log.error("Huifu callback source is not allowed: {}", request.getRemoteAddr());
                return "fail";
            }

            // 1. 验证必要参数
            if (StrUtil.isBlank(sign) || StrUtil.isBlank(respDataStr)) {
                log.error("【汇付支付回调】签名或resp_data为空");
                return "fail";
            }

            // 2. URL解码 resp_data（如果需要）
            String decodedRespData = respDataStr;
            if (respDataStr.contains("%")) {
                decodedRespData = URLDecoder.decode(respDataStr, "UTF-8");
            }

            // 3. 签名验证（使用原始的resp_data进行验签，根据汇付文档要求）
            boolean verifyResult = MerUtil.verify(decodedRespData, sign);
            if (!verifyResult) {
                log.warn("【汇付支付回调】签名验证失败，尝试使用原始数据验签");
                // 尝试用原始数据验签
                verifyResult = MerUtil.verify(respDataStr, sign);
                if (!verifyResult) {
                    log.error("【汇付支付回调】签名验证最终失败");
                    // 验签失败立即终止，禁止更新订单或余额数据
                    return "fail";
                }
            }
            log.info("【汇付支付回调】签名验证完成");

            // 4. 解析业务数据
            JSONObject respData = JSONObject.parseObject(decodedRespData);
            if (respData == null) {
                log.error("【汇付支付回调】解析resp_data失败");
                return "fail";
            }

            if (!huifuCallbackSecurityService.markFirstOccurrence("payment", decodedRespData)) {
                log.warn("Duplicate authenticated Huifu payment callback ignored");
                return "success";
            }

            // 5. 提取关键字段
            String reqSeqId = respData.getString("req_seq_id");
            String transStat = respData.getString("trans_stat");
            String hfSeqId = respData.getString("hf_seq_id");
            String transAmt = respData.getString("trans_amt");
            String huifuId = respData.getString("huifu_id");
            String dataRespCode = respData.getString("resp_code");
            String dataRespDesc = respData.getString("resp_desc");
            Integer notifyType = respData.getInteger("notify_type");

            // 扩展字段
            String outTransId = respData.getString("out_trans_id");
            String partyOrderId = respData.getString("party_order_id");
            String payAmt = respData.getString("pay_amt");
            String settlementAmt = respData.getString("settlement_amt");
            String endTime = respData.getString("end_time");
            String feeAmount = respData.getString("fee_amount");
            String debitType = respData.getString("debit_type");
            String bankMessage = respData.getString("bank_message");
            String transType = respData.getString("trans_type");

            log.info("【汇付支付回调】订单号={}, 状态={}, 汇付流水号={}, 金额={}, 通知类型={}, 交易类型={}",
                reqSeqId, transStat, hfSeqId, transAmt, notifyType, transType);

            // 6. 验证必要字段
            if (StrUtil.isBlank(reqSeqId)) {
                log.error("【汇付支付回调】订单号为空");
                return "fail";
            }

            // 7. 查询支付订单
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(reqSeqId);
            if (paymentOrder == null) {
                log.error("【汇付支付回调】支付订单不存在: payOrderNo={}", reqSeqId);
                return "fail";
            }
            log.info("【汇付支付回调】找到支付订单, bizOrderNo={}, payStatus={}",
                paymentOrder.getBizOrderNo(), paymentOrder.getPayStatus());

            // 8. 商户号校验
            if (StrUtil.isNotBlank(huifuId) && StrUtil.isNotBlank(paymentOrder.getMerchantNo())
                    && !huifuId.equals(paymentOrder.getMerchantNo())) {
                log.error("【汇付支付回调】商户号不一致: 回调={}, 订单={}", huifuId, paymentOrder.getMerchantNo());
                return "fail";
            }

            // 9. 金额校验
            if (StrUtil.isNotBlank(transAmt) && paymentOrder.getPaymentAmount() != null) {
                BigDecimal callbackAmt = new BigDecimal(transAmt);
                if (callbackAmt.compareTo(paymentOrder.getPaymentAmount()) != 0) {
                    log.error("【汇付支付回调】金额不一致: 回调={}, 订单={}",
                        transAmt, paymentOrder.getPaymentAmount());
                    return "fail";
                }
            }

            // 支付成功后仍可能收到独立的账务通知，其中才包含实际手续费。
            if (paymentOrder.getPayStatus() == PaymentStatus.SUCCESS.getCode()
                    && notifyType != null && notifyType == 2) {
                updateAccountingFields(paymentOrder, feeAmount, settlementAmt);
                return "success";
            }

            // 10. 幂等检查 - 已成功的通道通知不重复分发业务
            if (paymentOrder.getPayStatus() == PaymentStatus.SUCCESS.getCode()) {
                log.info("【汇付支付回调】订单已处理，跳过: payOrderNo={}", reqSeqId);
                return "success";
            }

            // 11. 增加回调次数统计
            paymentOrderMapper.incrementCallbackCount(reqSeqId);

            // 12. 区分通知类型处理
            if (notifyType != null && notifyType == 2) {
                // 账务通知
                log.info("【汇付支付回调】收到账务通知, 订单号={}, transStat={}, feeAmount={}, settlementAmt={}",
                    reqSeqId, transStat, feeAmount, settlementAmt);

                // 如果订单还未成功且交易状态为S，说明之前的通道通知可能丢失，需要补偿处理
                if (paymentOrder.getPayStatus() != PaymentStatus.SUCCESS.getCode()
                        && "S".equals(transStat)) {
                    log.info("【汇付支付回调】账务通知补偿：订单未成功但交易状态为S，执行支付成功处理");
                    return handlePaymentSuccess(paymentOrder, hfSeqId, outTransId,
                        partyOrderId, payAmt, settlementAmt, endTime, feeAmount, debitType, transType);
                }

                // 已成功的订单，仅更新账务字段
                updateAccountingFields(paymentOrder, feeAmount, settlementAmt);
                return "success";
            }

            // 13. 处理交易状态（通道通知 notify_type=1 或无类型）
            if ("S".equals(transStat)) {
                log.info("【汇付支付回调】支付成功，开始处理");
                return handlePaymentSuccess(paymentOrder, hfSeqId, outTransId,
                    partyOrderId, payAmt, settlementAmt, endTime, feeAmount, debitType, transType);
            } else if ("F".equals(transStat)) {
                log.warn("【汇付支付回调】支付失败: respCode={}, respDesc={}, bankMessage={}",
                    dataRespCode, dataRespDesc, bankMessage);
                return handlePaymentFailure(paymentOrder, dataRespCode, dataRespDesc);
            } else if ("P".equals(transStat)) {
                log.info("【汇付支付回调】交易处理中，等待下次回调: payOrderNo={}", reqSeqId);
                return "success";
            } else {
                log.warn("【汇付支付回调】未知交易状态: {}", transStat);
                return "success";
            }

        } catch (Exception e) {
            log.error("【汇付支付回调】处理异常: {}", e.getMessage(), e);
            return "fail";
        }
    }

    /**
     * 处理支付成功
     */
    private String handlePaymentSuccess(PaymentOrder paymentOrder, String hfSeqId,
                                         String outTransId, String partyOrderId,
                                         String payAmt, String settlementAmt,
                                         String endTime, String feeAmount, String debitType,
                                         String transType) {
        String payOrderNo = paymentOrder.getPayOrderNo();

        // 1. 查询业务订单
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
        if (orderInfo == null) {
            log.error("【汇付支付回调】业务订单不存在: bizOrderNo={}", paymentOrder.getBizOrderNo());
            return "fail";
        }

        // 2. 更新支付订单状态
        int updateCount = paymentOrderMapper.updatePaySuccess(payOrderNo, hfSeqId);
        if (updateCount == 0) {
            log.warn("【汇付支付回调】更新支付订单状态失败，可能已被其他线程处理: payOrderNo={}", payOrderNo);
            paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder != null && paymentOrder.getPayStatus() == PaymentStatus.SUCCESS.getCode()) {
                return "success";
            }
            return "fail";
        }

        // 3. 保存回调扩展字段
        saveCallbackExtFields(paymentOrder, outTransId, partyOrderId,
            payAmt, settlementAmt, endTime, feeAmount, debitType, transType);

        // 4. 更新业务订单状态
        orderInfo.setOrderStatus(OrderStatus.PAYED.getCode());
        orderInfo.setPayStatus(1); // 已支付
        orderInfo.setPayTime(LocalDateTime.now());
        orderInfo.setPayOrderNo(payOrderNo); // 关联支付订单号，用于后续退款
        if (StrUtil.isNotBlank(outTransId)) {
            orderInfo.setTransactionId(outTransId); // 保存微信支付交易单号，用于发货信息上报
        }
        orderInfo.setUpdateTime(LocalDateTime.now());

        // 收款码订单 直接完成
        if (orderInfo.getOrderType() == OrderType.QR_PAYMENT.getCode()) {
            orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        }
        orderInfoMapper.updateById(orderInfo);

        // 5. 重新查询支付订单用于分发
        paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
        paymentOrder.setThirdPayNo(hfSeqId);
        paymentOrder.setPayStatus(PaymentStatus.SUCCESS.getCode());

        // 6. 分发支付成功回调
        log.info("【汇付支付回调】分发支付成功回调: payOrderNo={}, bizOrderNo={}, orderType={}",
            payOrderNo, paymentOrder.getBizOrderNo(), orderInfo.getOrderType());
        paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);

        log.info("【汇付支付回调】========== 处理成功: payOrderNo={}, thirdPayNo={} ==========",
            payOrderNo, hfSeqId);
        return "success";
    }

    /**
     * 处理支付失败
     */
    private String handlePaymentFailure(PaymentOrder paymentOrder, String respCode, String respDesc) {
        String payOrderNo = paymentOrder.getPayOrderNo();

        // 1. 更新支付订单状态为失败
        paymentOrder.setPayStatus(PaymentStatus.FAILED.getCode());
        paymentOrder.setRemark("汇付支付失败: " + respCode + "|" + respDesc);
        paymentOrder.setUpdateTime(LocalDateTime.now());
        paymentOrderMapper.updateById(paymentOrder);

        // 2. 查询并更新业务订单状态
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
        if (orderInfo != null) {
            orderInfo.setOrderStatus(OrderStatus.PAY_FAIL.getCode());
            orderInfo.setCancelReason("汇付支付失败: " + respCode + "|" + respDesc);
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(orderInfo);
        }

        log.info("【汇付支付回调】========== 支付失败处理完成: payOrderNo={} ==========", payOrderNo);
        return "success";
    }

    /**
     * 保存回调扩展字段到支付订单
     */
    private void saveCallbackExtFields(PaymentOrder paymentOrder, String outTransId,
                                        String partyOrderId, String payAmt,
                                        String settlementAmt, String endTime,
                                        String feeAmount, String debitType, String transType) {
        try {
            boolean needUpdate = false;

            if (StrUtil.isNotBlank(outTransId)) {
                paymentOrder.setChannelTradeNo(outTransId);
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(partyOrderId)) {
                paymentOrder.setPartyOrderId(partyOrderId);
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(payAmt)) {
                paymentOrder.setPayAmt(new BigDecimal(payAmt));
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(settlementAmt)) {
                paymentOrder.setSettlementAmt(new BigDecimal(settlementAmt));
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(endTime)) {
                paymentOrder.setPayTime(LocalDateTime.parse(endTime, HUIFU_DATETIME_FORMAT));
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(feeAmount)) {
                paymentOrder.setFeeAmount(new BigDecimal(feeAmount));
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(debitType)) {
                paymentOrder.setDebitType(debitType);
                needUpdate = true;
            }
            // 保存实际支付方式（从汇付trans_type转换）
            if (StrUtil.isNotBlank(transType)) {
                String payType = convertTransTypeToPayType(transType);
                if (payType != null) {
                    paymentOrder.setPayType(payType);
                    needUpdate = true;
                    log.info("【汇付支付回调】设置支付方式: transType={}, payType={}", transType, payType);
                }
            }

            if (needUpdate) {
                paymentOrder.setUpdateTime(LocalDateTime.now());
                paymentOrderMapper.updateById(paymentOrder);
            }
        } catch (Exception e) {
            log.warn("【汇付支付回调】保存扩展字段异常（不影响主流程）: {}", e.getMessage());
        }
    }

    /**
     * 更新账务相关字段（账务通知）
     */
    private void updateAccountingFields(PaymentOrder paymentOrder,
                                         String feeAmount, String settlementAmt) {
        try {
            boolean needUpdate = false;

            if (StrUtil.isNotBlank(feeAmount)) {
                paymentOrder.setFeeAmount(new BigDecimal(feeAmount));
                needUpdate = true;
            }
            if (StrUtil.isNotBlank(settlementAmt)) {
                paymentOrder.setSettlementAmt(new BigDecimal(settlementAmt));
                needUpdate = true;
            }

            if (needUpdate) {
                paymentOrder.setUpdateTime(LocalDateTime.now());
                paymentOrderMapper.updateById(paymentOrder);
            }
        } catch (Exception e) {
            log.warn("【汇付支付回调】更新账务字段异常: {}", e.getMessage());
        }
    }

    /**
     * 将汇付trans_type转换为统一的支付方式标识
     *
     * @param transType 汇付交易类型：T_MINIAPP, A_JSAPI等
     * @return 支付方式：WECHAT, ALIPAY, UNIONPAY, DCEP, DOUYIN
     */
    private String convertTransTypeToPayType(String transType) {
        if (StrUtil.isBlank(transType)) {
            return null;
        }
        // T_开头: 微信支付 (T_JSAPI, T_MINIAPP, T_H5, T_APP, T_NATIVE)
        if (transType.startsWith("T_")) {
            return "WECHAT";
        }
        // A_开头: 支付宝支付 (A_JSAPI, A_NATIVE)
        if (transType.startsWith("A_")) {
            return "ALIPAY";
        }
        // U_开头: 银联二维码 (U_NATIVE, U_JSAPI)
        if (transType.startsWith("U_")) {
            return "UNIONPAY";
        }
        // D_开头: 数字人民币 (D_NATIVE)
        if (transType.startsWith("D_")) {
            return "DCEP";
        }
        // Y_开头: 抖音支付 (Y_H5, Y_APP)
        if (transType.startsWith("Y_")) {
            return "DOUYIN";
        }
        return null;
    }

    /**
     * 汇付退款回调
     * 接收汇付扫码交易退款的异步回调通知
     *
     * @param respCode 网关返回码
     * @param respDesc 网关返回信息
     * @param sign 签名
     * @param respDataStr resp_data JSON字符串
     * @return 响应汇付: "success" 或 "fail"
     */
    @PostMapping("/huifu/refund")
    @Transactional(rollbackFor = Exception.class)
    public String huifuRefundNotify(
            @RequestParam(value = "resp_code", required = false) String respCode,
            @RequestParam(value = "resp_desc", required = false) String respDesc,
            @RequestParam(value = "sign", required = false) String sign,
            @RequestParam(value = "resp_data", required = false) String respDataStr,
            HttpServletRequest request) {

        log.info("【汇付退款回调】========== 开始处理 ==========");
        log.info("【汇付退款回调】resp_code={}, resp_desc={}", respCode, respDesc);

        try {
            if (!huifuCallbackSecurityService.isAllowedSource(request)) {
                log.error("Huifu callback source is not allowed: {}", request.getRemoteAddr());
                return "fail";
            }

            // 1. 验证必要参数
            if (StrUtil.isBlank(sign) || StrUtil.isBlank(respDataStr)) {
                log.error("【汇付退款回调】签名或resp_data为空");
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
                log.warn("【汇付退款回调】签名验证失败，尝试使用原始数据验签");
                verifyResult = MerUtil.verify(respDataStr, sign);
                if (!verifyResult) {
                    log.error("【汇付退款回调】签名验证最终失败");
                    // 验签失败立即终止，禁止更新退款或余额数据
                    return "fail";
                }
            }

            // 4. 解析业务数据
            JSONObject respData = JSONObject.parseObject(decodedRespData);
            if (respData == null) {
                log.error("【汇付退款回调】解析resp_data失败");
                return "fail";
            }

            if (!huifuCallbackSecurityService.markFirstOccurrence("refund", decodedRespData)) {
                log.warn("Duplicate authenticated Huifu refund callback ignored");
                return "success";
            }

            // 5. 提取关键字段
            String reqSeqId = respData.getString("req_seq_id");      // 退款请求流水号
            String transStat = respData.getString("trans_stat");     // 交易状态 P/S/F
            String hfSeqId = respData.getString("hf_seq_id");        // 退款全局流水号
            String ordAmt = respData.getString("ord_amt");           // 退款金额
            String actualRefAmt = respData.getString("actual_ref_amt"); // 实际退款金额
            String huifuId = respData.getString("huifu_id");         // 商户号
            String dataRespCode = respData.getString("resp_code");
            String dataRespDesc = respData.getString("resp_desc");
            String transDate = respData.getString("trans_date");     // 退款交易日期
            String transFinishTime = respData.getString("trans_finish_time"); // 退款完成时间
            String orgReqSeqId = respData.getString("org_req_seq_id"); // 原交易请求流水号
            String bankMessage = respData.getString("bank_message");

            log.info("【汇付退款回调】退款单号={}, 状态={}, 汇付流水号={}, 金额={}, 实际退款金额={}",
                reqSeqId, transStat, hfSeqId, ordAmt, actualRefAmt);

            // 6. 验证必要字段
            if (StrUtil.isBlank(reqSeqId)) {
                log.error("【汇付退款回调】退款单号为空");
                return "fail";
            }

            // 7. 查询退款订单（先查PaymentRefundOrder，找不到再查RefundOrder）
            com.example.ht.payment.entity.PaymentRefundOrder refundOrder =
                paymentRefundOrderMapper.selectByRefundNo(reqSeqId);

            // 如果PaymentRefundOrder找不到，尝试从RefundOrder处理（介入判决等场景）
            if (refundOrder == null) {
                log.info("【汇付退款回调】PaymentRefundOrder不存在，尝试从RefundOrder处理: refundNo={}", reqSeqId);
                RefundOrder refundOrderA = refundOrderMapper.selectByRefundNo(reqSeqId);
                if (refundOrderA != null) {
                    // 直接处理RefundOrder的退款回调
                    if ("S".equals(transStat)) {
                        return handleRefundOrderSuccess(refundOrderA, hfSeqId, actualRefAmt, transFinishTime);
                    } else if ("F".equals(transStat)) {
                        return handleRefundOrderFailure(refundOrderA, dataRespCode, dataRespDesc);
                    } else if ("P".equals(transStat)) {
                        log.info("【汇付退款回调】退款处理中，等待下次回调: refundNo={}", reqSeqId);
                        return "success";
                    }
                }
                log.error("【汇付退款回调】退款订单不存在: refundNo={}", reqSeqId);
                return "fail";
            }
            log.info("【汇付退款回调】找到退款订单, payOrderNo={}, refundStatus={}",
                refundOrder.getPayOrderNo(), refundOrder.getRefundStatus());

            // 8. 幂等检查 - 如果退款已成功，直接返回
            if (refundOrder.getRefundStatus() == 3) { // 3=退款成功
                log.info("【汇付退款回调】退款已处理，跳过: refundNo={}", reqSeqId);
                return "success";
            }

            // 9. 处理退款状态
            if ("S".equals(transStat)) {
                log.info("【汇付退款回调】退款成功，开始处理");
                return handleRefundSuccess(refundOrder, hfSeqId, actualRefAmt, transFinishTime);
            } else if ("F".equals(transStat)) {
                log.warn("【汇付退款回调】退款失败: respCode={}, respDesc={}, bankMessage={}",
                    dataRespCode, dataRespDesc, bankMessage);
                return handleRefundFailure(refundOrder, dataRespCode, dataRespDesc);
            } else if ("P".equals(transStat)) {
                log.info("【汇付退款回调】退款处理中，等待下次回调: refundNo={}", reqSeqId);
                return "success";
            } else {
                log.warn("【汇付退款回调】未知交易状态: {}", transStat);
                return "success";
            }

        } catch (Exception e) {
            log.error("【汇付退款回调】处理异常: {}", e.getMessage(), e);
            return "fail";
        }
    }

    /**
     * 处理退款成功
     */
    private String handleRefundSuccess(com.example.ht.payment.entity.PaymentRefundOrder refundOrder,
                                        String hfSeqId, String actualRefAmt, String transFinishTime) {
        String refundNo = refundOrder.getRefundNo();

        try {
            // 1. 更新退款订单状态（PaymentRefundOrder - 兼容旧系统）
            refundOrder.setRefundStatus(3); // 退款成功
            refundOrder.setThirdRefundNo(hfSeqId);
            if (StrUtil.isNotBlank(transFinishTime)) {
                refundOrder.setRefundTime(LocalDateTime.parse(transFinishTime,
                    DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
            } else {
                refundOrder.setRefundTime(LocalDateTime.now());
            }
            refundOrder.setUpdateTime(LocalDateTime.now());
            paymentRefundOrderMapper.updateById(refundOrder);

            // 2. 同步更新 RefundOrder（System A - 主系统）
            RefundOrder refundOrderA = refundOrderMapper.selectByRefundNo(refundNo);
            if (refundOrderA != null) {
                refundOrderA.setRefundStatus(3); // 退款成功
                refundOrderA.setThirdRefundNo(hfSeqId);
                refundOrderA.setRefundTime(LocalDateTime.now());
                refundOrderA.setUpdateTime(LocalDateTime.now());
                refundOrderMapper.updateById(refundOrderA);
                log.info("【汇付退款回调】同步更新RefundOrder(System A): refundNo={}", refundNo);
            }

            // 3. 查询支付订单
            com.example.ht.payment.entity.PaymentOrder paymentOrder =
                paymentOrderMapper.selectByPayOrderNo(refundOrder.getPayOrderNo());
            if (paymentOrder != null) {
                // 更新支付订单状态为已退款
                paymentOrder.setPayStatus(com.example.ht.payment.enums.PaymentStatus.REFUNDED.getCode());
                paymentOrder.setUpdateTime(LocalDateTime.now());
                paymentOrderMapper.updateById(paymentOrder);
            }

            // 4. 查询并更新业务订单状态
            String bizOrderNo = refundOrderA != null ? refundOrderA.getBizOrderNo() :
                (paymentOrder != null ? paymentOrder.getBizOrderNo() : null);
            if (bizOrderNo != null) {
                OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(bizOrderNo);
                if (orderInfo != null) {
                    // 累加已退款金额
                    BigDecimal currentRefunded = orderInfo.getRefundAmount() != null ? orderInfo.getRefundAmount() : BigDecimal.ZERO;
                    BigDecimal thisRefundAmount = BigDecimal.ZERO;
                    if (refundOrderA != null && refundOrderA.getRefundAmount() != null) {
                        thisRefundAmount = refundOrderA.getRefundAmount();
                    } else if (StrUtil.isNotBlank(actualRefAmt)) {
                        thisRefundAmount = new BigDecimal(actualRefAmt);
                    }
                    BigDecimal totalRefunded = currentRefunded.add(thisRefundAmount);
                    orderInfo.setRefundAmount(totalRefunded);

                    // 根据退款类型和金额判断最终状态
                    int finalStatus;
                    if (refundOrderA != null && refundOrderA.getRefundType() != null && refundOrderA.getRefundType() == 2) {
                        finalStatus = 11; // 退货完成
                    } else if (totalRefunded.compareTo(orderInfo.getTotalAmount()) >= 0) {
                        finalStatus = 7; // 全额退款 → 已退款
                        orderInfo.setPayStatus(3); // 全额退款
                    } else {
                        finalStatus = 17; // 部分退款
                        orderInfo.setPayStatus(2); // 部分退款
                    }

                    orderInfo.setOrderStatus(finalStatus);
                    orderInfo.setRefundTime(LocalDateTime.now());
                    orderInfo.setUpdateTime(LocalDateTime.now());
                    orderInfoMapper.updateById(orderInfo);
                    log.info("【汇付退款回调】更新订单状态: orderNo={}, finalStatus={}, refundAmount={}, totalRefunded={}",
                        bizOrderNo, finalStatus, thisRefundAmount, totalRefunded);
                }
            }

            log.info("【汇付退款回调】========== 退款成功处理完成: refundNo={}, thirdRefundNo={} ==========",
                refundNo, hfSeqId);
            return "success";

        } catch (Exception e) {
            log.error("【汇付退款回调】处理退款成功时发生异常: refundNo={}", refundNo, e);
            return "fail";
        }
    }

    /**
     * 处理退款失败
     */
    private String handleRefundFailure(com.example.ht.payment.entity.PaymentRefundOrder refundOrder,
                                        String respCode, String respDesc) {
        String refundNo = refundOrder.getRefundNo();

        // 1. 更新退款订单状态为失败（PaymentRefundOrder）
        refundOrder.setRefundStatus(4); // 退款失败
        refundOrder.setAuditRemark("汇付退款失败: " + respCode + "|" + respDesc);
        refundOrder.setUpdateTime(LocalDateTime.now());
        paymentRefundOrderMapper.updateById(refundOrder);

        // 2. 同步更新 RefundOrder（System A）
        RefundOrder refundOrderA = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrderA != null) {
            refundOrderA.setRefundStatus(4); // 退款失败
            refundOrderA.setSellerResponse("汇付退款失败: " + respCode + "|" + respDesc);
            refundOrderA.setUpdateTime(LocalDateTime.now());
            refundOrderMapper.updateById(refundOrderA);
            log.info("【汇付退款回调】同步更新RefundOrder(System A)失败状态: refundNo={}", refundNo);
        }

        log.info("【汇付退款回调】========== 退款失败处理完成: refundNo={} ==========", refundNo);
        return "success";
    }

    /**
     * 处理RefundOrder的退款成功（介入判决等场景）
     */
    private String handleRefundOrderSuccess(RefundOrder refundOrderA, String hfSeqId,
                                            String actualRefAmt, String transFinishTime) {
        String refundNo = refundOrderA.getRefundNo();

        try {
            // 1. 幂等检查
            if (refundOrderA.getRefundStatus() == 3) {
                log.info("【汇付退款回调】RefundOrder退款已处理，跳过: refundNo={}", refundNo);
                return "success";
            }

            // 2. 更新RefundOrder状态
            refundOrderA.setRefundStatus(3); // 退款成功
            refundOrderA.setThirdRefundNo(hfSeqId);
            refundOrderA.setRefundTime(LocalDateTime.now());
            refundOrderA.setUpdateTime(LocalDateTime.now());
            refundOrderMapper.updateById(refundOrderA);
            log.info("【汇付退款回调】更新RefundOrder成功: refundNo={}", refundNo);

            // 3. 更新订单状态
            String bizOrderNo = refundOrderA.getBizOrderNo();
            if (bizOrderNo != null) {
                OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(bizOrderNo);
                if (orderInfo != null) {
                    // 累加已退款金额
                    BigDecimal currentRefunded = orderInfo.getRefundAmount() != null ? orderInfo.getRefundAmount() : BigDecimal.ZERO;
                    BigDecimal thisRefundAmount = refundOrderA.getRefundAmount() != null ? refundOrderA.getRefundAmount() : BigDecimal.ZERO;
                    BigDecimal totalRefunded = currentRefunded.add(thisRefundAmount);
                    orderInfo.setRefundAmount(totalRefunded);

                    // 根据退款类型和金额判断最终状态
                    int finalStatus;
                    if (refundOrderA.getRefundType() != null && refundOrderA.getRefundType() == 2) {
                        finalStatus = 11; // 退货完成
                    } else if (totalRefunded.compareTo(orderInfo.getTotalAmount()) >= 0) {
                        finalStatus = 7; // 全额退款 → 已退款
                        orderInfo.setPayStatus(3);
                    } else {
                        finalStatus = 17; // 部分退款
                        orderInfo.setPayStatus(2);
                    }

                    orderInfo.setOrderStatus(finalStatus);
                    orderInfo.setRefundTime(LocalDateTime.now());
                    orderInfo.setUpdateTime(LocalDateTime.now());
                    orderInfoMapper.updateById(orderInfo);
                    log.info("【汇付退款回调】更新订单状态(RefundOrder): orderNo={}, finalStatus={}, refundAmount={}, totalRefunded={}",
                        bizOrderNo, finalStatus, thisRefundAmount, totalRefunded);
                }
            }

            // 4. 尝试更新支付订单状态
            String payOrderNo = refundOrderA.getPayOrderNo();
            if (StrUtil.isNotBlank(payOrderNo)) {
                com.example.ht.payment.entity.PaymentOrder paymentOrder =
                    paymentOrderMapper.selectByPayOrderNo(payOrderNo);
                if (paymentOrder != null) {
                    paymentOrder.setPayStatus(com.example.ht.payment.enums.PaymentStatus.REFUNDED.getCode());
                    paymentOrder.setUpdateTime(LocalDateTime.now());
                    paymentOrderMapper.updateById(paymentOrder);
                }
            }

            log.info("【汇付退款回调】========== RefundOrder退款成功处理完成: refundNo={} ==========", refundNo);
            return "success";

        } catch (Exception e) {
            log.error("【汇付退款回调】处理RefundOrder退款成功时发生异常: refundNo={}", refundNo, e);
            return "fail";
        }
    }

    /**
     * 处理RefundOrder的退款失败（介入判决等场景）
     */
    private String handleRefundOrderFailure(RefundOrder refundOrderA, String respCode, String respDesc) {
        String refundNo = refundOrderA.getRefundNo();

        refundOrderA.setRefundStatus(4); // 退款失败
        refundOrderA.setSellerResponse("汇付退款失败: " + respCode + "|" + respDesc);
        refundOrderA.setUpdateTime(LocalDateTime.now());
        refundOrderMapper.updateById(refundOrderA);

        log.info("【汇付退款回调】========== RefundOrder退款失败处理完成: refundNo={} ==========", refundNo);
        return "success";
    }
}
