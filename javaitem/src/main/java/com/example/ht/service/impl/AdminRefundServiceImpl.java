package com.example.ht.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.PageResult;
import com.example.ht.dto.*;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.RefundEvidence;
import com.example.ht.entity.RefundOrder;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.mapper.RefundEvidenceMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.service.AdminRefundService;
import com.example.ht.service.order.OrderStateMachine;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.util.MerUtil;
import cn.hutool.crypto.SecureUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理后台退款服务实现
 *
 * @author system
 * @date 2026-02-09
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminRefundServiceImpl implements AdminRefundService {

    private final RefundOrderMapper refundOrderMapper;
    private final RefundEvidenceMapper refundEvidenceMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserMapper userMapper;
    private final OrderStateMachine orderStateMachine;
    private final PaymentOrderMapper paymentOrderMapper;
    private final com.example.ht.mapper.OrderInterventionMapper interventionMapper;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    @Override
    public PageResult<RefundOrderDTO> getRefundList(RefundQueryDTO queryDTO) {
        log.info("【管理后台】查询退款列表: {}", queryDTO);

        Page<RefundOrder> page = new Page<>(queryDTO.getPage(), queryDTO.getPageSize());

        LambdaQueryWrapper<RefundOrder> wrapper = new LambdaQueryWrapper<>();

        // 条件筛选
        if (queryDTO.getRefundNo() != null && !queryDTO.getRefundNo().isEmpty()) {
            wrapper.eq(RefundOrder::getRefundNo, queryDTO.getRefundNo());
        }
        if (queryDTO.getBizOrderNo() != null && !queryDTO.getBizOrderNo().isEmpty()) {
            wrapper.eq(RefundOrder::getBizOrderNo, queryDTO.getBizOrderNo());
        }
        if (queryDTO.getUserId() != null) {
            wrapper.eq(RefundOrder::getUserId, queryDTO.getUserId());
        }
        if (queryDTO.getSellerId() != null) {
            wrapper.eq(RefundOrder::getSellerId, queryDTO.getSellerId());
        }
        if (queryDTO.getRefundStatus() != null) {
            wrapper.eq(RefundOrder::getRefundStatus, queryDTO.getRefundStatus());
        }
        if (queryDTO.getRefundType() != null) {
            wrapper.eq(RefundOrder::getRefundType, queryDTO.getRefundType());
        }
        if (queryDTO.getStartTime() != null) {
            wrapper.ge(RefundOrder::getCreateTime, queryDTO.getStartTime());
        }
        if (queryDTO.getEndTime() != null) {
            wrapper.le(RefundOrder::getCreateTime, queryDTO.getEndTime());
        }

        wrapper.orderByDesc(RefundOrder::getCreateTime);

        Page<RefundOrder> result = refundOrderMapper.selectPage(page, wrapper);

        // 转换为DTO
        List<RefundOrderDTO> dtoList = new ArrayList<>();
        for (RefundOrder refund : result.getRecords()) {
            RefundOrderDTO dto = convertToDTO(refund);
            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getPageSize());
    }

    @Override
    public RefundOrderDTO getRefundDetail(String refundNo) {
        log.info("【管理后台】查询退款详情: refundNo={}", refundNo);

        RefundOrder refund = refundOrderMapper.selectByRefundNo(refundNo);
        if (refund == null) {
            return null;
        }

        return convertToDTO(refund);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditRefund(RefundAuditDTO auditDTO) {
        log.info("【管理后台】审核退款: {}", auditDTO);

        RefundOrder refund = refundOrderMapper.selectByRefundNo(auditDTO.getRefundNo());
        if (refund == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 只有申请中状态才能审核
        if (refund.getRefundStatus() != 1) {
            throw new RuntimeException("当前状态不支持审核");
        }

        if (auditDTO.getApproved()) {
            // 审核通过，更新为退款中
            refund.setRefundStatus(2); // 退款中
            refund.setAuditTime(LocalDateTime.now());
            refund.setAuditRemark(auditDTO.getAuditRemark());
            refund.setOperatorId(auditDTO.getOperatorId());

            // 管理员可指定实际退款金额（部分退款）
            if (auditDTO.getRefundAmount() != null && auditDTO.getRefundAmount().compareTo(BigDecimal.ZERO) > 0) {
                if (auditDTO.getRefundAmount().compareTo(refund.getRefundAmount()) > 0) {
                    throw new RuntimeException("退款金额不能超过申请金额");
                }
                refund.setRefundAmount(auditDTO.getRefundAmount());
            }

            refundOrderMapper.updateById(refund);

            // 更新订单状态
            OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
            if (order != null) {
                orderStateMachine.transition(
                    order.getId(),
                    OrderStatus.REFUNDING,
                    auditDTO.getOperatorId(),
                    3, // 管理员操作
                    "管理员审核通过退款"
                );
            }

            // 执行退款
            doExecuteRefund(refund);

            log.info("【管理后台】审核通过: refundNo={}", auditDTO.getRefundNo());
        } else {
            // 审核拒绝，更新为已关闭
            refund.setRefundStatus(5); // 已关闭
            refund.setAuditTime(LocalDateTime.now());
            refund.setAuditRemark(auditDTO.getAuditRemark());
            refund.setOperatorId(auditDTO.getOperatorId());
            refundOrderMapper.updateById(refund);

            // 恢复订单状态
            OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
            if (order != null) {
                orderStateMachine.transition(
                    order.getId(),
                    OrderStatus.PENDING_SHIPMENT,
                    auditDTO.getOperatorId(),
                    3, // 管理员操作
                    "管理员拒绝退款: " + auditDTO.getAuditRemark()
                );
            }

            log.info("【管理后台】审核拒绝: refundNo={}, reason={}", auditDTO.getRefundNo(), auditDTO.getAuditRemark());
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executeRefund(RefundExecuteDTO executeDTO) {
        log.info("【管理后台】强制执行退款: {}", executeDTO);

        RefundOrder refund = refundOrderMapper.selectByRefundNo(executeDTO.getRefundNo());
        if (refund == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 检查退款金额
        OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 计算可退款金额
        BigDecimal refundedAmount = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal maxRefundable = order.getTotalAmount().subtract(refundedAmount);

        if (executeDTO.getRefundAmount().compareTo(maxRefundable) > 0) {
            throw new RuntimeException("退款金额超出可退金额，最大可退: " + maxRefundable);
        }

        // 更新退款金额
        refund.setRefundAmount(executeDTO.getRefundAmount());
        refund.setRefundStatus(2); // 退款中
        refund.setOperatorId(executeDTO.getOperatorId());
        refund.setAuditRemark(executeDTO.getRemark());
        refund.setAuditTime(LocalDateTime.now());
        refundOrderMapper.updateById(refund);

        // 更新订单状态
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.REFUNDING,
            executeDTO.getOperatorId(),
            3, // 管理员操作
            "管理员强制执行退款"
        );

        // 执行退款
        doExecuteRefund(refund);

        log.info("【管理后台】强制退款执行完成: refundNo={}, amount={}", executeDTO.getRefundNo(), executeDTO.getRefundAmount());

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchExecuteRefund(List<String> refundNos, Long operatorId) {
        log.info("【管理后台】批量执行退款: refundNos={}, operatorId={}", refundNos, operatorId);

        int successCount = 0;
        for (String refundNo : refundNos) {
            try {
                RefundExecuteDTO executeDTO = new RefundExecuteDTO();
                executeDTO.setRefundNo(refundNo);
                executeDTO.setOperatorId(operatorId);

                RefundOrder refund = refundOrderMapper.selectByRefundNo(refundNo);
                if (refund != null) {
                    executeDTO.setRefundAmount(refund.getRefundAmount());
                    executeDTO.setRemark("批量退款");
                    executeRefund(executeDTO);
                    successCount++;
                }
            } catch (Exception e) {
                log.error("【管理后台】批量退款失败: refundNo={}, error={}", refundNo, e.getMessage());
            }
        }

        log.info("【管理后台】批量退款完成: total={}, success={}", refundNos.size(), successCount);
        return successCount;
    }

    @Override
    public RefundStatisticsDTO getRefundStatistics() {
        log.info("【管理后台】查询退款统计");

        RefundStatisticsDTO stats = new RefundStatisticsDTO();

        // 查询各状态统计
        List<RefundOrder> allRefunds = refundOrderMapper.selectList(null);

        int totalCount = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        int pendingCount = 0;
        BigDecimal pendingAmount = BigDecimal.ZERO;
        int processingCount = 0;
        BigDecimal processingAmount = BigDecimal.ZERO;
        int successCount = 0;
        BigDecimal successAmount = BigDecimal.ZERO;
        int failedCount = 0;
        BigDecimal failedAmount = BigDecimal.ZERO;
        int closedCount = 0;
        BigDecimal closedAmount = BigDecimal.ZERO;
        int todayCount = 0;
        BigDecimal todayAmount = BigDecimal.ZERO;

        LocalDateTime todayStart = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);

        for (RefundOrder refund : allRefunds) {
            totalCount++;
            BigDecimal amount = refund.getRefundAmount() != null ? refund.getRefundAmount() : BigDecimal.ZERO;
            totalAmount = totalAmount.add(amount);

            Integer status = refund.getRefundStatus();
            if (status != null) {
                switch (status) {
                    case 1: // 申请中
                        pendingCount++;
                        pendingAmount = pendingAmount.add(amount);
                        break;
                    case 2: // 退款中
                        processingCount++;
                        processingAmount = processingAmount.add(amount);
                        break;
                    case 3: // 退款成功
                        successCount++;
                        successAmount = successAmount.add(amount);
                        break;
                    case 4: // 退款失败
                        failedCount++;
                        failedAmount = failedAmount.add(amount);
                        break;
                    case 5: // 已关闭
                        closedCount++;
                        closedAmount = closedAmount.add(amount);
                        break;
                }
            }

            // 今日统计
            if (refund.getCreateTime() != null && refund.getCreateTime().isAfter(todayStart)) {
                todayCount++;
                todayAmount = todayAmount.add(amount);
            }
        }

        stats.setTotalCount(totalCount);
        stats.setTotalAmount(totalAmount);
        stats.setPendingCount(pendingCount);
        stats.setPendingAmount(pendingAmount);
        stats.setProcessingCount(processingCount);
        stats.setProcessingAmount(processingAmount);
        stats.setSuccessCount(successCount);
        stats.setSuccessAmount(successAmount);
        stats.setFailedCount(failedCount);
        stats.setFailedAmount(failedAmount);
        stats.setClosedCount(closedCount);
        stats.setClosedAmount(closedAmount);
        stats.setTodayCount(todayCount);
        stats.setTodayAmount(todayAmount);

        return stats;
    }

    @Override
    public RefundOrder getByRefundNo(String refundNo) {
        return refundOrderMapper.selectByRefundNo(refundNo);
    }

    /**
     * 转换为DTO
     */
    private RefundOrderDTO convertToDTO(RefundOrder refund) {
        RefundOrderDTO dto = new RefundOrderDTO();
        BeanUtils.copyProperties(refund, dto);

        // 设置状态描述
        dto.setRefundStatusDesc(getRefundStatusDesc(refund.getRefundStatus()));
        dto.setRefundTypeDesc(getRefundTypeDesc(refund.getRefundType()));

        // 查询买家信息
        if (refund.getUserId() != null) {
            User buyer = userMapper.selectById(refund.getUserId());
            if (buyer != null) {
                dto.setUserNickname(buyer.getNickname());
                dto.setUserPhone(buyer.getPhone());
            }
        }

        // 查询卖家信息
        if (refund.getSellerId() != null) {
            User seller = userMapper.selectById(refund.getSellerId());
            if (seller != null) {
                dto.setSellerNickname(seller.getNickname());
                dto.setSellerPhone(seller.getPhone());
            }
        }

        // 查询订单信息
        if (refund.getOrderId() != null) {
            OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
            if (order != null) {
                dto.setOrderTotalAmount(order.getTotalAmount());
                dto.setOrderRefundedAmount(order.getRefundAmount());
                dto.setProductName(order.getProductName());
                dto.setProductImage(order.getProductImage());
                dto.setProductSpec(order.getProductSpec());
                dto.setQuantity(order.getQuantity());

                // 从 order_item 补充商品信息（order_info 的字段可能为空）
                if (!StrUtil.isNotBlank(dto.getProductName()) || !StrUtil.isNotBlank(dto.getProductImage())) {
                    try {
                        List<OrderItem> items = orderItemMapper.selectByOrderNo(order.getOrderNo());
                        if (items != null && !items.isEmpty()) {
                            OrderItem firstItem = items.get(0);
                            if (!StrUtil.isNotBlank(dto.getProductName())) {
                                dto.setProductName(firstItem.getProductName());
                            }
                            if (!StrUtil.isNotBlank(dto.getProductImage())) {
                                dto.setProductImage(firstItem.getProductImage());
                            }
                        }
                    } catch (Exception e) {
                        log.warn("查询订单项补充商品信息失败: {}", e.getMessage());
                    }
                }
            }
        }

        // 查询平台介入/判决信息
        try {
            com.example.ht.entity.OrderIntervention intervention = interventionMapper.selectLatestByOrderNo(refund.getBizOrderNo());
            if (intervention != null) {
                dto.setInterventionNo(intervention.getInterventionNo());
                dto.setInterventionStatus(intervention.getStatus());
                dto.setJudgmentResult(intervention.getJudgmentResult());
                dto.setCompensationAmount(intervention.getCompensationAmount());
                dto.setJudgmentDesc(intervention.getResult());
                if (intervention.getJudgmentTime() != null) {
                    dto.setJudgmentTime(intervention.getJudgmentTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                }
                // 判决结果文本
                if (intervention.getJudgmentResult() != null) {
                    switch (intervention.getJudgmentResult()) {
                        case 1: dto.setJudgmentResultText("支持买家(仅退款)"); break;
                        case 2: dto.setJudgmentResultText("支持卖家"); break;
                        case 3: dto.setJudgmentResultText("部分退款"); break;
                        case 4: dto.setJudgmentResultText("支持买家(退货退款)"); break;
                        default: dto.setJudgmentResultText("已判决"); break;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("查询平台介入信息失败: bizOrderNo={}, error={}", refund.getBizOrderNo(), e.getMessage());
        }

        // 查询补充凭证记录
        try {
            List<RefundEvidence> evidenceList = refundEvidenceMapper.selectByRefundNo(refund.getRefundNo());
            dto.setRefundEvidenceList(evidenceList);
        } catch (Exception e) {
            log.warn("查询补充凭证记录失败: refundNo={}, error={}", refund.getRefundNo(), e.getMessage());
        }

        return dto;
    }

    /**
     * 获取退款状态描述
     */
    private String getRefundStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "申请中";
            case 2: return "退款中";
            case 3: return "退款成功";
            case 4: return "退款失败";
            case 5: return "已关闭";
            case 6: return "卖家已拒绝";
            case 7: return "平台介入中";
            default: return "未知";
        }
    }

    /**
     * 获取退款类型描述
     */
    private String getRefundTypeDesc(Integer type) {
        if (type == null) return "未知";
        switch (type) {
            case 1: return "仅退款";
            case 2: return "退货退款";
            default: return "未知";
        }
    }

    /**
     * 执行退款（根据支付渠道分发到对应退款逻辑）
     */
    private void doExecuteRefund(RefundOrder refund) {
        try {
            log.info("【管理后台】开始执行退款: refundNo={}, amount={}", refund.getRefundNo(), refund.getRefundAmount());

            // 1. 查询原支付订单信息
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(refund.getPayOrderNo());
            if (paymentOrder == null) {
                log.error("【管理后台】执行退款失败，原支付订单不存在 payOrderNo={}", refund.getPayOrderNo());
                refund.setRefundStatus(4); // 退款失败
                refund.setAuditRemark("原支付订单不存在");
                refundOrderMapper.updateById(refund);
                throw new RuntimeException("原支付订单不存在");
            }

            // 2. 根据支付渠道分发退款
            String payMethod = paymentOrder.getPayMethod();
            log.info("【管理后台】退款渠道分发 refundNo={}, payMethod={}", refund.getRefundNo(), payMethod);

            switch (payMethod) {
                case "DOUGONG":
                    doExecuteHuifuRefund(refund, paymentOrder);
                    break;
                case "PLATFORM_WECHAT":
                    doExecuteWechatRefund(refund, paymentOrder);
                    break;
                default:
                    refund.setRefundStatus(4);
                    refund.setAuditRemark("不支持的退款渠道: " + payMethod);
                    refundOrderMapper.updateById(refund);
                    throw new RuntimeException("不支持的退款渠道: " + payMethod);
            }

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("【管理后台】退款执行失败: refundNo={}", refund.getRefundNo(), e);
            refund.setRefundStatus(4);
            refund.setAuditRemark("系统异常: " + e.getMessage());
            refundOrderMapper.updateById(refund);
            throw new RuntimeException("退款执行失败: " + e.getMessage());
        }
    }

    /**
     * 汇付渠道退款（商品订单）
     */
    private void doExecuteHuifuRefund(RefundOrder refund, PaymentOrder paymentOrder) {
        String huifuId = paymentOrder.getMerchantNo();
        String refundNo = refund.getRefundNo();
        String refundAmount = refund.getRefundAmount().setScale(2).toPlainString();
        String orgHfSeqId = paymentOrder.getThirdPayNo();
        String orgReqSeqId = paymentOrder.getPayOrderNo();

        String orgReqDate = null;
        if (paymentOrder.getPayTime() != null) {
            orgReqDate = paymentOrder.getPayTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        } else if (paymentOrder.getCreateTime() != null) {
            orgReqDate = paymentOrder.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        }

        log.info("【管理后台】调用汇付退款API huifuId={}, refundNo={}, amount={}, orgHfSeqId={}",
            huifuId, refundNo, refundAmount, orgHfSeqId);

        Map<String, Object> response = MerUtil.paymentScanpayRefund(
            huifuId,
            refundNo,
            refundAmount,
            orgReqDate,
            orgHfSeqId,
            orgReqSeqId,
            null,
            refund.getRefundReason()
        );

        if (response == null) {
            log.error("【管理后台】汇付退款接口调用失败，返回空响应 refundNo={}", refundNo);
            refund.setRefundStatus(4);
            refund.setAuditRemark("汇付接口调用失败");
            refundOrderMapper.updateById(refund);
            throw new RuntimeException("汇付接口调用失败");
        }

        String respCode = StrUtil.toString(response.get("resp_code"));
        String respDesc = StrUtil.toString(response.get("resp_desc"));
        String transStat = StrUtil.toString(response.get("trans_stat"));
        String hfSeqId = StrUtil.toString(response.get("hf_seq_id"));

        log.info("【管理后台】汇付退款响应 refundNo={}, respCode={}, transStat={}, hfSeqId={}",
            refundNo, respCode, transStat, hfSeqId);

        if ("00000000".equals(respCode) || "00000100".equals(respCode)) {
            if ("S".equals(transStat)) {
                refund.setRefundStatus(3);
                refund.setThirdRefundNo(hfSeqId);
                refund.setRefundTime(LocalDateTime.now());
                refundOrderMapper.updateById(refund);

                OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
                if (order != null) {
                    updateOrderAfterRefund(order, refund.getRefundAmount());
                }

                log.info("【管理后台】退款执行成功: refundNo={}, hfSeqId={}", refundNo, hfSeqId);
            } else if ("P".equals(transStat)) {
                refund.setRefundStatus(2);
                if (StrUtil.isNotBlank(hfSeqId)) {
                    refund.setThirdRefundNo(hfSeqId);
                }
                refundOrderMapper.updateById(refund);
                log.info("【管理后台】退款请求已提交，等待回调 refundNo={}", refundNo);
            } else if ("F".equals(transStat)) {
                refund.setRefundStatus(4);
                refund.setAuditRemark("汇付退款失败: " + respDesc);
                refundOrderMapper.updateById(refund);
                log.warn("【管理后台】退款失败 refundNo={}, reason={}", refundNo, respDesc);
                throw new RuntimeException("汇付退款失败: " + respDesc);
            }
        } else {
            refund.setRefundStatus(4);
            refund.setAuditRemark("汇付退款失败: " + respCode + "|" + respDesc);
            refundOrderMapper.updateById(refund);
            log.error("【管理后台】汇付退款接口返回错误 refundNo={}, respCode={}, respDesc={}", refundNo, respCode, respDesc);
            throw new RuntimeException("汇付退款失败: " + respCode + "|" + respDesc);
        }
    }

    /**
     * 微信官方渠道退款（会员/代理商/卡密订单）
     * 参考 CommissionServiceImpl.callWechatEnterprisePayment() 实现
     * 使用手动SSL证书双向认证 + HttpsURLConnection 调用微信退款API
     */
    private void doExecuteWechatRefund(RefundOrder refund, PaymentOrder paymentOrder) {
        String refundNo = refund.getRefundNo();
        log.info("【管理后台】调用微信官方退款API refundNo={}, amount={}, outTradeNo={}",
            refundNo, refund.getRefundAmount(), paymentOrder.getPayOrderNo());

        // 1. 从数据库读取微信支付配置
        String wechatAppId = systemConfigService.getConfigValueByKey("wechat_pay_config_appid");
        String wechatMchId = systemConfigService.getConfigValueByKey("wechat_pay_config_code");
        String wechatApiKey = systemConfigService.getConfigValueByKey("wechat_pay_config_api_key");
        String certBase64 = systemConfigService.getConfigValueByKey("wechat_pay_config_api_ssl");

        if (wechatMchId == null || wechatMchId.isEmpty()) {
            throw new RuntimeException("微信支付商户号未配置(wechat_pay_config_code)");
        }
        if (wechatAppId == null || wechatAppId.isEmpty()) {
            throw new RuntimeException("微信支付AppID未配置(wechat_pay_config_appid)");
        }
        if (wechatApiKey == null || wechatApiKey.isEmpty()) {
            throw new RuntimeException("微信支付API密钥未配置(wechat_pay_config_api_key)");
        }
        if (certBase64 == null || certBase64.isEmpty()) {
            throw new RuntimeException("微信支付API证书未配置(wechat_pay_config_api_ssl)");
        }

        // 2. 构建退款请求参数
        BigDecimal refundAmount = refund.getRefundAmount();
        BigDecimal totalAmount = paymentOrder.getPaymentAmount();

        Map<String, Object> params = new HashMap<>();
        params.put("appid", wechatAppId);
        params.put("mch_id", wechatMchId);
        params.put("nonce_str", generateNonceStr());
        params.put("out_trade_no", paymentOrder.getPayOrderNo());
        params.put("out_refund_no", refundNo);
        params.put("total_fee", totalAmount.multiply(new BigDecimal("100")).longValue());
        params.put("refund_fee", refundAmount.multiply(new BigDecimal("100")).longValue());
        params.put("op_user_id", wechatMchId);
        if (refund.getRefundReason() != null && !refund.getRefundReason().isEmpty()) {
            params.put("refund_desc", refund.getRefundReason());
        }

        // 3. 计算签名
        String sign = calculateSign(params, wechatApiKey);
        params.put("sign", sign);

        // 4. 使用SSL证书发送请求
        try {
            byte[] certBytes = java.util.Base64.getDecoder().decode(certBase64);

            java.security.KeyStore keyStore = java.security.KeyStore.getInstance("PKCS12");
            keyStore.load(new java.io.ByteArrayInputStream(certBytes), wechatMchId.toCharArray());

            javax.net.ssl.KeyManagerFactory kmf = javax.net.ssl.KeyManagerFactory.getInstance(
                    javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(keyStore, wechatMchId.toCharArray());

            javax.net.ssl.SSLContext sslContext = javax.net.ssl.SSLContext.getInstance("TLS");
            sslContext.init(kmf.getKeyManagers(), null, new java.security.SecureRandom());

            java.net.URL url = new java.net.URL("https://api.mch.weixin.qq.com/secapi/pay/refund");
            javax.net.ssl.HttpsURLConnection conn = (javax.net.ssl.HttpsURLConnection) url.openConnection();
            conn.setSSLSocketFactory(sslContext.getSocketFactory());
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/xml; charset=UTF-8");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            String xmlBody = mapToXml(params);
            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(xmlBody.getBytes("UTF-8"));
                os.flush();
            }

            String responseBody;
            try (java.io.InputStream is = conn.getInputStream();
                 java.io.BufferedReader reader = new java.io.BufferedReader(
                         new java.io.InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            log.info("【管理后台】微信退款响应: {}", responseBody);

            // 5. 解析XML响应
            Map<String, String> responseMap = xmlToMap(responseBody);
            String returnCode = responseMap.get("return_code");
            String resultCode = responseMap.get("result_code");

            if ("SUCCESS".equals(returnCode) && "SUCCESS".equals(resultCode)) {
                String wxRefundId = responseMap.get("refund_id");

                refund.setRefundStatus(3); // 退款成功
                refund.setThirdRefundNo(wxRefundId);
                refund.setRefundTime(LocalDateTime.now());
                refundOrderMapper.updateById(refund);

                OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
                if (order != null) {
                    updateOrderAfterRefund(order, refund.getRefundAmount());
                }

                log.info("【管理后台】微信退款成功: refundNo={}, wxRefundId={}", refundNo, wxRefundId);
            } else {
                String errMsg = responseMap.getOrDefault("err_code_des",
                        responseMap.getOrDefault("return_msg", "未知错误"));
                refund.setRefundStatus(4);
                refund.setAuditRemark("微信退款失败: " + errMsg);
                refundOrderMapper.updateById(refund);
                log.error("【管理后台】微信退款失败 refundNo={}, return_code={}, result_code={}, err_code={}, err_msg={}",
                    refundNo, returnCode, resultCode, responseMap.get("err_code"), errMsg);
                throw new RuntimeException("微信退款失败: " + errMsg);
            }

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("【管理后台】微信退款接口异常 refundNo={}", refundNo, e);
            refund.setRefundStatus(4);
            refund.setAuditRemark("微信退款异常: " + e.getMessage());
            refundOrderMapper.updateById(refund);
            throw new RuntimeException("微信退款异常: " + e.getMessage());
        }
    }

    // ==================== 微信支付工具方法（参考CommissionServiceImpl） ====================

    private String generateNonceStr() {
        return String.valueOf(System.currentTimeMillis());
    }

    private String calculateSign(Map<String, Object> params, String apiKey) {
        List<String> keys = new ArrayList<>(params.keySet());
        Collections.sort(keys);

        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            Object value = params.get(key);
            if (value != null && !"".equals(value.toString()) && !"sign".equals(key)) {
                sb.append(key).append("=").append(value).append("&");
            }
        }
        sb.append("key=").append(apiKey);
        return SecureUtil.md5(sb.toString()).toUpperCase();
    }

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

    private Map<String, String> xmlToMap(String xml) {
        Map<String, String> map = new HashMap<>();
        if (xml == null || xml.isEmpty()) return map;
        try {
            javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            javax.xml.parsers.DocumentBuilder builder = factory.newDocumentBuilder();
            org.w3c.dom.Document doc = builder.parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
            org.w3c.dom.NodeList nodeList = doc.getDocumentElement().getChildNodes();
            for (int i = 0; i < nodeList.getLength(); i++) {
                org.w3c.dom.Node node = nodeList.item(i);
                if (node.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) {
                    map.put(node.getNodeName(), node.getTextContent());
                }
            }
        } catch (Exception e) {
            log.error("解析微信XML响应失败", e);
        }
        return map;
    }

    /**
     * 退款成功后更新订单
     */
    private void updateOrderAfterRefund(OrderInfo order, BigDecimal thisRefundAmount) {
        // 1. 累加已退款金额
        BigDecimal currentRefunded = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal totalRefunded = currentRefunded.add(thisRefundAmount);
        order.setRefundAmount(totalRefunded);

        // 2. 更新支付状态
        if (totalRefunded.compareTo(order.getTotalAmount()) >= 0) {
            order.setPayStatus(3); // 全额退款
            order.setOrderStatus(OrderStatus.REFUNDED.getCode()); // 已退款（终态）
        } else {
            order.setPayStatus(2); // 部分退款
            order.setOrderStatus(OrderStatus.PARTIAL_REFUNDED.getCode()); // 部分退款（可继续售后）
        }

        // 3. 记录退款时间
        order.setRefundTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());

        orderInfoMapper.updateById(order);

        log.info("【管理后台】订单退款金额更新: orderNo={}, refundAmount={}, payStatus={}",
            order.getOrderNo(), totalRefunded, order.getPayStatus());
    }
}
