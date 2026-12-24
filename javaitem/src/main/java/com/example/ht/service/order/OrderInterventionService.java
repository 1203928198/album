package com.example.ht.service.order;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.entity.InterventionEvidence;
import com.example.ht.entity.InterventionReply;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.OrderIntervention;
import com.example.ht.entity.OrderStateLog;
import com.example.ht.entity.RefundOrder;
import com.example.ht.enums.OrderStatus;
import com.example.ht.inbox.service.InboxService;
import com.example.ht.mapper.InterventionEvidenceMapper;
import com.example.ht.mapper.InterventionReplyMapper;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.mapper.OrderInterventionMapper;
import com.example.ht.mapper.OrderStateLogMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.util.MerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 订单平台介入服务
 * 处理买家/卖家纠纷，平台客服介入判决
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderInterventionService {

    private final OrderInterventionMapper interventionMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final OrderStateMachine orderStateMachine;
    private final OrderStateLogMapper orderStateLogMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final UserMapper userMapper;
    private final InterventionEvidenceMapper interventionEvidenceMapper;
    private final InterventionReplyMapper interventionReplyMapper;
    private final InboxService inboxService;

    /**
     * 买家/卖家申请平台介入
     *
     * @param orderNo 订单号
     * @param applicantId 申请人ID
     * @param applicantType 申请人类型: 1-买家, 2-卖家
     * @param reasonType 介入原因类型
     * @param reasonDesc 介入原因描述
     * @param evidenceImages 证据图片（JSON数组）
     * @param evidenceDesc 证据说明
     * @return 介入编号
     */
    @Transactional(rollbackFor = Exception.class)
    public String applyIntervention(String orderNo, Long applicantId, Integer applicantType,
                                   String reasonType, String reasonDesc,
                                   String evidenceImages, String evidenceDesc) {
        // 1. 查询订单
        OrderInfo order = orderInfoMapper.selectOne(
            new QueryWrapper<OrderInfo>().eq("order_no", orderNo)
        );

        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 2. 校验申请人权限
        if (applicantType == 1 && !order.getUserId().equals(applicantId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (applicantType == 2 && !order.getSellerId().equals(applicantId)) {
            throw new RuntimeException("无权操作此订单");
        }

        // 3. 校验订单状态（只有售后相关状态可以申请介入）
        OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
        if (!currentStatus.isAfterSalesStatus()) {
            throw new RuntimeException("当前订单状态不支持申请平台介入");
        }

        // 4. 检查是否已有介入申请
        OrderIntervention existing = interventionMapper.selectLatestByOrderNo(orderNo);
        if (existing != null && existing.getStatus() < 3) {
            // 状态 < 3 表示待受理或处理中
            throw new RuntimeException("已存在介入申请，请勿重复提交");
        }

        // 5. 创建介入记录
        String interventionNo = generateInterventionNo();
        OrderIntervention intervention = new OrderIntervention();
        intervention.setInterventionNo(interventionNo);
        intervention.setOrderNo(orderNo);
        intervention.setOrderId(order.getId());
        intervention.setApplicantId(applicantId);
        intervention.setApplicantType(applicantType);
        intervention.setInterventionType(reasonType);  // 参数名暂保持不变，内部改用新字段
        intervention.setReason(reasonDesc);            // 参数名暂保持不变，内部改用新字段
        intervention.setEvidenceImages(evidenceImages);
        intervention.setEvidenceDesc(evidenceDesc);
        intervention.setStatus(0); // 0-待受理
        intervention.setCreateTime(LocalDateTime.now());

        interventionMapper.insert(intervention);

        // 6. 更新订单状态为"平台介入中"
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.PLATFORM_INTERVENTION,
            applicantId,
            applicantType == 1 ? 1 : 2, // 买家或卖家
            "申请平台介入: " + reasonType
        );

        log.info("申请平台介入成功 orderNo={}, interventionNo={}, applicantId={}, type={}",
                orderNo, interventionNo, applicantId, applicantType);

        return interventionNo;
    }

    /**
     * 平台管理员受理介入
     *
     * @param interventionNo 介入编号
     * @param adminId 管理员ID
     * @return 受理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean acceptIntervention(String interventionNo, Long adminId) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        if (intervention.getStatus() != 0) {
            throw new RuntimeException("介入状态异常，无法受理");
        }

        // 更新为受理中
        intervention.setStatus(1); // 1-受理中
        intervention.setOperatorId(adminId);
        intervention.setAcceptTime(LocalDateTime.now());
        intervention.setUpdateTime(LocalDateTime.now());
        interventionMapper.updateById(intervention);

        // 通知买卖双方
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order != null) {
            String orderNo = order.getOrderNo();
            try {
                inboxService.createOrderMessage(
                    order.getUserId(),
                    "介入申请已受理",
                    String.format("您的介入申请（订单%s）已被平台受理，请留意后续进展。", orderNo),
                    orderNo, 2, "order_intervention"
                );
                inboxService.createOrderMessage(
                    order.getSellerId(),
                    "平台已介入处理争议",
                    String.format("订单%s的争议已由平台介入处理，请配合提供相关材料。", orderNo),
                    orderNo, 2, "order_intervention"
                );
            } catch (Exception e) {
                log.warn("发送介入受理通知失败 interventionNo={}", interventionNo, e);
            }
        }

        log.info("平台受理介入 interventionNo={}, adminId={}", interventionNo, adminId);

        return true;
    }

    /**
     * 平台管理员开始判决
     *
     * @param interventionNo 介入编号
     * @param adminId 管理员ID
     * @return 判决结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean startJudgment(String interventionNo, Long adminId) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        if (intervention.getStatus() != 1) {
            throw new RuntimeException("介入状态异常，无法判决");
        }

        // 更新订单状态为"平台判决中"
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order != null) {
            orderStateMachine.transition(
                order.getId(),
                OrderStatus.PLATFORM_JUDGING,
                adminId,
                4, // 管理员操作
                "平台开始判决"
            );
        }

        // 更新介入记录为判决中
        intervention.setStatus(2); // 2-判决中
        intervention.setUpdateTime(LocalDateTime.now());
        interventionMapper.updateById(intervention);

        log.info("平台开始判决 interventionNo={}, adminId={}", interventionNo, adminId);

        return true;
    }

    /**
     * 平台管理员做出判决
     *
     * @param interventionNo 介入编号
     * @param adminId 管理员ID
     * @param judgmentResult 判决结果: 1-支持买家, 2-支持卖家, 3-各退一步
     * @param judgmentDesc 判决说明
     * @param compensationAmount 补偿金额（可选）
     * @return 判决结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean judgeIntervention(String interventionNo, Long adminId,
                                    Integer judgmentResult, String judgmentDesc,
                                    java.math.BigDecimal compensationAmount) {
        // 1. 查询介入记录
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        if (intervention.getStatus() != 2) {
            throw new RuntimeException("介入状态异常，无法判决");
        }

        // 2. 查询订单
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 3. 更新介入记录
        intervention.setStatus(3); // 3-已判决
        intervention.setJudgmentResult(judgmentResult);
        intervention.setResult(judgmentDesc);
        intervention.setCompensationAmount(compensationAmount);
        intervention.setJudgmentTime(LocalDateTime.now());
        intervention.setUpdateTime(LocalDateTime.now());
        interventionMapper.updateById(intervention);

        // 4. 根据判决结果执行相应操作
        executeJudgment(order, intervention, judgmentResult, compensationAmount);

        // 5. 通知买卖双方判决结果
        String resultText;
        switch (judgmentResult) {
            case 1: resultText = "支持买家(仅退款)"; break;
            case 2: resultText = "支持卖家"; break;
            case 3: resultText = "部分退款"; break;
            case 4: resultText = "支持买家(退货退款)"; break;
            default: resultText = "已判决"; break;
        }
        try {
            inboxService.createOrderMessage(
                order.getUserId(),
                "平台已做出判决",
                String.format("订单%s的争议已判决，结果：%s。%s", order.getOrderNo(), resultText, judgmentDesc != null ? judgmentDesc : ""),
                order.getOrderNo(), 2, "order_intervention"
            );
            inboxService.createOrderMessage(
                order.getSellerId(),
                "平台已做出判决",
                String.format("订单%s的争议已判决，结果：%s。%s", order.getOrderNo(), resultText, judgmentDesc != null ? judgmentDesc : ""),
                order.getOrderNo(), 2, "order_intervention"
            );
        } catch (Exception e) {
            log.warn("发送介入判决通知失败 interventionNo={}", interventionNo, e);
        }

        log.info("平台判决完成 interventionNo={}, result={}, desc={}",
                interventionNo, judgmentResult, judgmentDesc);

        return true;
    }

    /**
     * 执行判决结果
     *
     * @param order 订单
     * @param intervention 介入记录
     * @param judgmentResult 判决结果
     * @param compensationAmount 补偿金额
     */
    private void executeJudgment(OrderInfo order, OrderIntervention intervention,
                                Integer judgmentResult, java.math.BigDecimal compensationAmount) {
        switch (judgmentResult) {
            case 1:
                // 支持买家 - 执行退款
                executeBuyerWin(order, intervention, compensationAmount);
                break;

            case 2:
                // 支持卖家 - 订单继续进行
                executeSellerWin(order, intervention);
                break;

            case 3:
                // 各退一步 - 部分退款或其他方案
                executeCompromise(order, intervention, compensationAmount);
                break;

            case 4:
                // 支持买家 - 退货退款（买家需先退货）
                executeBuyerReturnRefund(order, intervention);
                break;

            default:
                log.warn("未知的判决结果 judgmentResult={}", judgmentResult);
                break;
        }
    }

    /**
     * 执行"支持买家"判决
     */
    private void executeBuyerWin(OrderInfo order, OrderIntervention intervention,
                                java.math.BigDecimal compensationAmount) {
        // 先落「平台判决完成」，避免管理端/小程序判决后状态空白
        try {
            orderStateMachine.transition(
                order.getId(),
                OrderStatus.PLATFORM_JUDGED,
                null,
                3,
                "平台判决：支持买家"
            );
            order = orderInfoMapper.selectById(order.getId());
        } catch (Exception e) {
            log.warn("判决前写入平台判决完成状态失败 orderNo={}", order.getOrderNo(), e);
        }

        // 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByOrderNo(order.getOrderNo());

        if (refundOrder != null) {
            // 如果有退款单，执行退款
            java.math.BigDecimal refundAmount = refundOrder.getRefundAmount();
            if (compensationAmount != null && compensationAmount.compareTo(java.math.BigDecimal.ZERO) > 0) {
                // 加上补偿金额
                refundAmount = refundAmount.add(compensationAmount);
            }

            // 调用支付系统执行退款
            executeRefund(order, refundOrder, refundAmount, "平台判决：支持买家，执行全额退款");

        } else {
            // 没有退款单，强制关闭订单
            orderStateMachine.transition(
                order.getId(),
                OrderStatus.CLOSED,
                null,
                3, // 系统操作
                "平台判决：支持买家，订单关闭"
            );
        }

        log.info("执行'支持买家'判决 orderNo={}, compensationAmount={}", order.getOrderNo(), compensationAmount);
    }

    /**
     * 执行"支持买家-退货退款"判决
     * 将退款单类型改为退货退款，等待买家填写退货物流信息
     */
    private void executeBuyerReturnRefund(OrderInfo order, OrderIntervention intervention) {
        // 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByOrderNo(order.getOrderNo());

        if (refundOrder != null) {
            // 更新退款类型为退货退款(2)，状态改为退款中(2)等待买家退货
            refundOrder.setRefundType(2);
            refundOrder.setRefundStatus(2);
            refundOrder.setSellerResponse("平台判决：支持买家退货退款");
            refundOrder.setSellerResponseTime(LocalDateTime.now());
            refundOrder.setUpdateTime(LocalDateTime.now());
            refundOrderMapper.updateById(refundOrder);
        }

        // 订单状态流转到"退货中"（等待买家退货）
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.RETURNING,
            null,
            3, // 系统操作
            "平台判决：支持买家退货退款，等待买家退货"
        );

        // 更新介入结果描述
        intervention.setResult("平台判决：支持买家退货退款，请买家退货后由卖家确认收货");
        interventionMapper.updateById(intervention);

        log.info("执行'支持买家-退货退款'判决 orderNo={}", order.getOrderNo());
    }

    /**
     * 执行"支持卖家"判决：从状态日志回退到进入平台介入前的原始订单状态
     */
    private void executeSellerWin(OrderInfo order, OrderIntervention intervention) {
        // 优先取进入「平台介入中」前的 fromStatus；兼容直接进入「平台判决中」的记录
        OrderStateLog stateLog = orderStateLogMapper.selectLastTransitionTo(
            intervention.getOrderNo(), OrderStatus.PLATFORM_INTERVENTION.getCode()
        );
        if (stateLog == null) {
            stateLog = orderStateLogMapper.selectLastTransitionTo(
                intervention.getOrderNo(), OrderStatus.PLATFORM_JUDGING.getCode()
            );
        }

        OrderStatus targetStatus;
        if (stateLog != null && stateLog.getFromStatus() != null) {
            targetStatus = OrderStatus.fromCode(stateLog.getFromStatus());
        } else {
            // 兜底：已发货场景恢复待收货，否则恢复已完成
            targetStatus = OrderStatus.PENDING_RECEIPT;
        }
        if (targetStatus == null
            || targetStatus == OrderStatus.PLATFORM_INTERVENTION
            || targetStatus == OrderStatus.PLATFORM_JUDGING
            || targetStatus == OrderStatus.PLATFORM_JUDGED) {
            targetStatus = OrderStatus.PENDING_RECEIPT;
        }

        orderStateMachine.transition(
            order.getId(),
            targetStatus,
            null,
            3, // 系统操作
            "平台判决：支持卖家，恢复介入前订单状态"
        );

        log.info("执行'支持卖家'判决 orderNo={}, restoreStatus={}", order.getOrderNo(), targetStatus.getName());
    }

    /**
     * 执行"各退一步"判决
     */
    private void executeCompromise(OrderInfo order, OrderIntervention intervention,
                                  java.math.BigDecimal compensationAmount) {
        // 部分退款方案：补偿金额作为退款金额
        if (compensationAmount != null && compensationAmount.compareTo(java.math.BigDecimal.ZERO) > 0) {
            // 查询退款单
            RefundOrder refundOrder = refundOrderMapper.selectByOrderNo(order.getOrderNo());

            if (refundOrder != null) {
                // 更新退款单的退款金额为实际判决金额
                refundOrder.setRefundAmount(compensationAmount);
                refundOrderMapper.updateById(refundOrder);
                // 执行部分退款
                executeRefund(order, refundOrder, compensationAmount, "平台判决：各退一步，执行部分退款");
            } else {
                // 没有退款单，创建一个临时退款单用于部分退款
                RefundOrder tempRefundOrder = new RefundOrder();
                tempRefundOrder.setRefundNo(generateRefundNoForIntervention());
                tempRefundOrder.setBizOrderNo(order.getOrderNo());
                tempRefundOrder.setPayOrderNo(order.getPayOrderNo());
                tempRefundOrder.setOrderId(order.getId());
                tempRefundOrder.setUserId(order.getUserId());
                tempRefundOrder.setSellerId(order.getSellerId());
                tempRefundOrder.setRefundType(1); // 仅退款
                tempRefundOrder.setRefundReason("平台介入判决：各退一步");
                tempRefundOrder.setRefundAmount(compensationAmount);
                tempRefundOrder.setRefundStatus(2); // 退款中
                tempRefundOrder.setCreateTime(LocalDateTime.now());
                refundOrderMapper.insert(tempRefundOrder);

                // 执行部分退款
                executeRefund(order, tempRefundOrder, compensationAmount, "平台判决：各退一步，执行部分退款");
            }
        }

        orderStateMachine.transition(
            order.getId(),
            OrderStatus.PLATFORM_JUDGED,
            null,
            3, // 系统操作
            "平台判决：各退一步，协商解决"
        );

        log.info("执行'各退一步'判决 orderNo={}, compensationAmount={}", order.getOrderNo(), compensationAmount);
    }

    /**
     * 为介入判决生成退款单号
     */
    private String generateRefundNoForIntervention() {
        return "REFINT" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    /**
     * 执行退款（调用汇付支付系统）
     *
     * @param order 订单
     * @param refundOrder 退款单
     * @param refundAmount 退款金额
     * @param reason 退款原因
     */
    private void executeRefund(OrderInfo order, RefundOrder refundOrder,
                              BigDecimal refundAmount, String reason) {
        try {
            log.info("介入判决执行退款 orderNo={}, refundNo={}, amount={}",
                order.getOrderNo(), refundOrder.getRefundNo(), refundAmount);

            // 1. 查询原支付订单信息
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(order.getPayOrderNo());
            if (paymentOrder == null) {
                log.error("执行退款失败，原支付订单不存在 payOrderNo={}", order.getPayOrderNo());
                refundOrder.setRefundStatus(4); // 退款失败
                refundOrder.setSellerResponse("原支付订单不存在");
                refundOrderMapper.updateById(refundOrder);
                return;
            }

            // 2. 获取原交易信息
            String huifuId = paymentOrder.getMerchantNo();
            String refundNo = refundOrder.getRefundNo();
            String refundAmountStr = refundAmount.setScale(2).toPlainString();
            String orgHfSeqId = paymentOrder.getThirdPayNo(); // 原交易汇付流水号
            String orgReqSeqId = paymentOrder.getPayOrderNo(); // 原交易请求流水号

            // 原交易日期
            String orgReqDate = null;
            if (paymentOrder.getPayTime() != null) {
                orgReqDate = paymentOrder.getPayTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            } else if (paymentOrder.getCreateTime() != null) {
                orgReqDate = paymentOrder.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            }

            // 3. 调用汇付退款接口
            log.info("调用汇付退款API(介入判决) huifuId={}, refundNo={}, amount={}, orgHfSeqId={}",
                huifuId, refundNo, refundAmountStr, orgHfSeqId);

            Map<String, Object> response = MerUtil.paymentScanpayRefund(
                huifuId,
                refundNo,
                refundAmountStr,
                orgReqDate,
                orgHfSeqId,
                orgReqSeqId,
                null,  // notifyUrl 由 MerUtil 内部从配置读取
                reason
            );

            // 4. 处理响应
            if (response == null) {
                log.error("汇付退款接口调用失败，返回空响应 refundNo={}", refundNo);
                refundOrder.setRefundStatus(4); // 退款失败
                refundOrder.setSellerResponse("汇付接口调用失败");
                refundOrderMapper.updateById(refundOrder);
                return;
            }

            String respCode = StrUtil.toString(response.get("resp_code"));
            String respDesc = StrUtil.toString(response.get("resp_desc"));
            String transStat = StrUtil.toString(response.get("trans_stat"));
            String hfSeqId = StrUtil.toString(response.get("hf_seq_id"));

            log.info("汇付退款响应(介入判决) refundNo={}, respCode={}, transStat={}, hfSeqId={}",
                refundNo, respCode, transStat, hfSeqId);

            if ("00000000".equals(respCode) || "00000100".equals(respCode)) {
                if ("S".equals(transStat)) {
                    // 同步返回退款成功
                    handleRefundSuccess(order, refundOrder, refundAmount, hfSeqId);
                } else if ("P".equals(transStat)) {
                    // 退款处理中，等待异步回调
                    refundOrder.setRefundStatus(2); // 退款中
                    if (StrUtil.isNotBlank(hfSeqId)) {
                        refundOrder.setThirdRefundNo(hfSeqId);
                    }
                    refundOrderMapper.updateById(refundOrder);
                    log.info("退款请求已提交(介入判决)，等待回调 refundNo={}", refundNo);
                } else if ("F".equals(transStat)) {
                    // 同步返回退款失败
                    refundOrder.setRefundStatus(4); // 退款失败
                    refundOrder.setSellerResponse("汇付退款失败: " + respDesc);
                    refundOrderMapper.updateById(refundOrder);
                    log.warn("退款失败(介入判决) refundNo={}, reason={}", refundNo, respDesc);
                }
            } else {
                // 接口调用失败
                refundOrder.setRefundStatus(4); // 退款失败
                refundOrder.setSellerResponse("汇付退款失败: " + respCode + "|" + respDesc);
                refundOrderMapper.updateById(refundOrder);
                log.error("汇付退款接口返回错误(介入判决) refundNo={}, respCode={}, respDesc={}",
                    refundNo, respCode, respDesc);
            }

        } catch (Exception e) {
            log.error("介入判决执行退款失败 refundNo={}", refundOrder.getRefundNo(), e);
            refundOrder.setRefundStatus(4); // 退款失败
            refundOrder.setSellerResponse("系统异常: " + e.getMessage());
            refundOrderMapper.updateById(refundOrder);
        }
    }

    /**
     * 处理退款成功
     */
    private void handleRefundSuccess(OrderInfo order, RefundOrder refundOrder,
                                    BigDecimal refundAmount, String hfSeqId) {
        // 更新退款单
        refundOrder.setRefundStatus(3); // 退款成功
        refundOrder.setThirdRefundNo(hfSeqId);
        refundOrder.setRefundTime(LocalDateTime.now());
        refundOrderMapper.updateById(refundOrder);

        // 更新订单退款金额
        BigDecimal currentRefunded = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal totalRefunded = currentRefunded.add(refundAmount);
        order.setRefundAmount(totalRefunded);

        // 更新支付状态
        if (totalRefunded.compareTo(order.getTotalAmount()) >= 0) {
            order.setPayStatus(3); // 全额退款
        } else {
            order.setPayStatus(2); // 部分退款
        }
        order.setRefundTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(order);

        // 根据退款类型设置最终状态
        OrderStatus finalStatus = refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2
            ? OrderStatus.RETURN_COMPLETED  // 退货完成(11)
            : OrderStatus.REFUNDED;         // 已退款(7)

        orderStateMachine.transition(
            order.getId(),
            finalStatus,
            null,
            3, // 系统操作
            "介入判决退款成功"
        );

        log.info("介入判决退款成功 orderNo={}, refundNo={}, hfSeqId={}",
            order.getOrderNo(), refundOrder.getRefundNo(), hfSeqId);
    }

    /**
     * 查询介入详情
     *
     * @param interventionNo 介入编号
     * @return 介入记录
     */
    public OrderIntervention getInterventionDetail(String interventionNo) {
        return interventionMapper.selectByInterventionNo(interventionNo);
    }

    /**
     * 查询介入详情（包含完整信息，用于管理后台）
     *
     * @param interventionNo 介入编号
     * @return 介入记录详情Map，包含买卖家昵称、退款单号、争议金额、双方说明等
     */
    public Map<String, Object> getInterventionDetailFull(String interventionNo) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            return null;
        }

        Map<String, Object> result = new java.util.HashMap<>();

        // 基础字段
        result.put("id", intervention.getId());
        result.put("interventionNo", intervention.getInterventionNo());
        result.put("orderNo", intervention.getOrderNo());
        result.put("status", intervention.getStatus());
        result.put("reason", intervention.getReason());
        // 申请时提交的证据始终返回，判决后也不移除
        result.put("evidenceImages", intervention.getEvidenceImages());
        result.put("evidenceDesc", intervention.getEvidenceDesc());
        result.put("applyEvidenceImages", intervention.getEvidenceImages());
        result.put("applyEvidenceDesc", intervention.getEvidenceDesc());
        result.put("judgmentResult", intervention.getJudgmentResult());
        result.put("compensationAmount", intervention.getCompensationAmount());
        result.put("result", intervention.getResult());
        result.put("createTime", intervention.getCreateTime());
        result.put("updateTime", intervention.getUpdateTime());
        result.put("judgmentTime", intervention.getJudgmentTime());

        // 查询订单信息获取买家卖家ID、订单状态、发货单号
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order != null) {
            result.put("buyerId", order.getUserId());
            result.put("sellerId", order.getSellerId());
            result.put("disputeAmount", order.getTotalAmount());
            result.put("orderStatus", order.getOrderStatus());
            result.put("orderStatusText", OrderStatus.getMessageByCode(order.getOrderStatus()));
            result.put("trackingNo", order.getTrackingNo());
            result.put("logisticsCompany", order.getLogisticsCompany());

            // 查询买家昵称
            User buyer = userMapper.selectById(order.getUserId());
            result.put("buyerName", buyer != null ? buyer.getNickname() : null);

            // 查询卖家昵称
            User seller = userMapper.selectById(order.getSellerId());
            result.put("sellerName", seller != null ? seller.getNickname() : null);

            // 商品信息：优先从 order_info 取，为空则从 order_item 取
            String productName = order.getProductName();
            String productImage = order.getProductImage();
            if (!StrUtil.isNotBlank(productName) || !StrUtil.isNotBlank(productImage)) {
                try {
                    List<OrderItem> items = orderItemMapper.selectByOrderNo(order.getOrderNo());
                    if (items != null && !items.isEmpty()) {
                        OrderItem firstItem = items.get(0);
                        if (!StrUtil.isNotBlank(productName)) {
                            productName = firstItem.getProductName();
                        }
                        if (!StrUtil.isNotBlank(productImage)) {
                            productImage = firstItem.getProductImage();
                        }
                    }
                } catch (Exception e) {
                    log.warn("查询订单项补充商品信息失败: {}", e.getMessage());
                }
            }
            result.put("productName", productName);
            result.put("productImage", productImage);
        }

        // 查询退款单获取退款单号和退款金额
        RefundOrder refundOrder = refundOrderMapper.selectByOrderNo(intervention.getOrderNo());
        if (refundOrder != null) {
            result.put("refundNo", refundOrder.getRefundNo());
            result.put("refundStatus", refundOrder.getRefundStatus());
            result.put("refundStatusText", refundStatusText(refundOrder.getRefundStatus()));
            // 如果有退款单，使用退款金额作为争议金额
            result.put("disputeAmount", refundOrder.getRefundAmount());
        }

        // 查询买卖双方的补充证据/说明
        List<InterventionEvidence> evidenceList = interventionEvidenceMapper.selectByInterventionNo(interventionNo);
        String buyerDescription = null;
        String sellerDescription = null;
        List<String> buyerEvidenceImages = new java.util.ArrayList<>();
        List<String> sellerEvidenceImages = new java.util.ArrayList<>();

        for (InterventionEvidence evidence : evidenceList) {
            if (evidence.getSubmitterType() == 1) {
                // 买家的说明
                if (buyerDescription == null && StrUtil.isNotBlank(evidence.getDescription())) {
                    buyerDescription = evidence.getDescription();
                }
                if (StrUtil.isNotBlank(evidence.getImages())) {
                    buyerEvidenceImages.add(evidence.getImages());
                }
            } else if (evidence.getSubmitterType() == 2) {
                // 卖家的说明
                if (sellerDescription == null && StrUtil.isNotBlank(evidence.getDescription())) {
                    sellerDescription = evidence.getDescription();
                }
                if (StrUtil.isNotBlank(evidence.getImages())) {
                    sellerEvidenceImages.add(evidence.getImages());
                }
            }
        }

        // 如果没有补充证据，使用原始的申请说明
        if (buyerDescription == null && intervention.getApplicantType() != null && intervention.getApplicantType() == 1) {
            buyerDescription = intervention.getEvidenceDesc();
        }
        if (sellerDescription == null && intervention.getApplicantType() != null && intervention.getApplicantType() == 2) {
            sellerDescription = intervention.getEvidenceDesc();
        }

        result.put("buyerDescription", buyerDescription);
        result.put("sellerDescription", sellerDescription);

        // 补充证据列表（完整的买卖双方证据时间线）
        List<Map<String, Object>> supplementEvidenceList = new java.util.ArrayList<>();
        for (InterventionEvidence evidence : evidenceList) {
            Map<String, Object> evidenceMap = new java.util.HashMap<>();
            evidenceMap.put("id", evidence.getId());
            evidenceMap.put("submitterId", evidence.getSubmitterId());
            evidenceMap.put("submitterType", evidence.getSubmitterType());
            evidenceMap.put("description", evidence.getDescription());
            evidenceMap.put("createTime", evidence.getCreateTime());
            // 解析图片JSON
            if (StrUtil.isNotBlank(evidence.getImages())) {
                try {
                    evidenceMap.put("images", com.alibaba.fastjson2.JSON.parseArray(evidence.getImages(), String.class));
                } catch (Exception e) {
                    evidenceMap.put("images", java.util.Collections.singletonList(evidence.getImages()));
                }
            } else {
                evidenceMap.put("images", java.util.Collections.emptyList());
            }
            supplementEvidenceList.add(evidenceMap);
        }
        result.put("supplementEvidenceList", supplementEvidenceList);

        // 处理记录（从回复表查询）
        List<InterventionReply> replies = interventionReplyMapper.selectByInterventionNo(interventionNo);
        List<Map<String, Object>> processRecords = new java.util.ArrayList<>();
        for (InterventionReply reply : replies) {
            Map<String, Object> record = new java.util.HashMap<>();
            record.put("id", reply.getId());
            record.put("operatorName", reply.getOperatorName() != null ? reply.getOperatorName() : "平台客服");
            record.put("action", getReplyTypeDesc(reply.getReplyType()));
            record.put("remark", reply.getContent());
            record.put("createTime", reply.getCreateTime());
            // 解析图片JSON
            if (StrUtil.isNotBlank(reply.getImages())) {
                try {
                    record.put("images", com.alibaba.fastjson2.JSON.parseArray(reply.getImages(), String.class));
                } catch (Exception e) {
                    record.put("images", java.util.Collections.singletonList(reply.getImages()));
                }
            }
            processRecords.add(record);
        }
        result.put("processRecords", processRecords);

        return result;
    }

    /**
     * 通过订单号查询最新介入记录
     *
     * @param orderNo 订单号
     * @return 介入记录
     */
    public OrderIntervention getLatestInterventionByOrderNo(String orderNo) {
        return interventionMapper.selectLatestByOrderNo(orderNo);
    }

    /**
     * 查询待处理的介入列表（管理员）
     *
     * @param status 状态
     * @param offset 偏移量
     * @param limit 数量
     * @return 介入列表
     */
    public List<OrderIntervention> getPendingList(Integer status, Integer offset, Integer limit) {
        return interventionMapper.selectPendingList(status, offset, limit);
    }

    /**
     * 生成介入编号
     *
     * @return 介入编号
     */
    private String generateInterventionNo() {
        // 格式: INV + 时间戳 + 随机数
        return "INV" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /**
     * 检查用户是否有权限查看介入记录
     * 买家和卖家都有权查看相关的介入记录
     *
     * @param intervention 介入记录
     * @param userId 用户ID
     * @return true-有权限, false-无权限
     */
    public boolean checkInterventionPermission(OrderIntervention intervention, Long userId) {
        if (intervention == null || userId == null) {
            return false;
        }

        // 申请人可以查看
        if (userId.equals(intervention.getApplicantId())) {
            return true;
        }

        // 查询订单，判断用户是否为买家或卖家
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order == null) {
            return false;
        }

        // 买家可以查看
        if (userId.equals(order.getUserId())) {
            return true;
        }

        // 卖家可以查看
        if (userId.equals(order.getSellerId())) {
            return true;
        }

        return false;
    }

    /**
     * 关闭介入申请
     *
     * @param interventionNo 介入编号
     * @param adminId 管理员ID
     * @param reason 关闭原因
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean closeIntervention(String interventionNo, Long adminId, String reason) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        // 只有待受理(0)、受理中(1)、判决中(2) 状态可以关闭
        if (intervention.getStatus() > 2) {
            throw new RuntimeException("介入状态异常，无法关闭");
        }

        // 更新为已关闭
        intervention.setStatus(4); // 4-已关闭
        intervention.setResult("管理员关闭: " + reason);
        intervention.setOperatorId(adminId);
        intervention.setUpdateTime(LocalDateTime.now());
        interventionMapper.updateById(intervention);

        // 恢复订单状态
        OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
        if (order != null) {
            orderStateMachine.transition(
                order.getId(),
                OrderStatus.COMPLETED,
                adminId,
                4, // 管理员操作
                "介入申请已关闭: " + reason
            );
        }

        log.info("关闭介入申请 interventionNo={}, adminId={}, reason={}", interventionNo, adminId, reason);

        return true;
    }

    /**
     * 分页查询介入列表
     *
     * @param interventionNo 介入编号（模糊查询）
     * @param refundNo 退款单号（模糊查询）
     * @param status 状态
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @param page 页码
     * @param pageSize 每页数量
     * @return 分页结果
     */
    public Map<String, Object> getInterventionList(String interventionNo, String refundNo,
                                                   Integer status, String startDate, String endDate,
                                                   Integer page, Integer pageSize) {
        // 构建查询条件
        QueryWrapper<OrderIntervention> wrapper = new QueryWrapper<>();

        if (interventionNo != null && !interventionNo.trim().isEmpty()) {
            wrapper.like("intervention_no", interventionNo);
        }

        // 退款单号需要通过关联订单查询
        // 暂时跳过退款单号查询，后续可以优化

        if (status != null) {
            wrapper.eq("status", status);
        }

        if (startDate != null && !startDate.trim().isEmpty()) {
            wrapper.ge("create_time", startDate + " 00:00:00");
        }

        if (endDate != null && !endDate.trim().isEmpty()) {
            wrapper.le("create_time", endDate + " 23:59:59");
        }

        wrapper.orderByDesc("create_time");

        // 分页查询
        long offset = (long)(page - 1) * pageSize;
        List<OrderIntervention> list = interventionMapper.selectList(wrapper);

        // 手动分页（MyBatis Plus分页需要配置，这里简化处理）
        int total = list.size();
        int fromIndex = (int) Math.min(offset, total);
        int toIndex = (int) Math.min(offset + pageSize, total);
        List<OrderIntervention> records = list.subList(fromIndex, toIndex);

        // 组装返回结果
        List<Map<String, Object>> resultList = new java.util.ArrayList<>();
        for (OrderIntervention intervention : records) {
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", intervention.getId());
            item.put("interventionNo", intervention.getInterventionNo());
            item.put("orderNo", intervention.getOrderNo());
            item.put("status", intervention.getStatus());
            item.put("reason", intervention.getReason());
            item.put("judgmentResult", intervention.getJudgmentResult());
            item.put("compensationAmount", intervention.getCompensationAmount());
            item.put("createTime", intervention.getCreateTime());

            // 查询订单信息获取买家卖家信息
            OrderInfo order = orderInfoMapper.selectById(intervention.getOrderId());
            if (order != null) {
                item.put("buyerId", order.getUserId());
                item.put("sellerId", order.getSellerId());
                item.put("disputeAmount", order.getTotalAmount());
                item.put("orderStatus", order.getOrderStatus());
                item.put("orderStatusText", OrderStatus.getMessageByCode(order.getOrderStatus()));

                // 查询买家昵称
                User buyer = userMapper.selectById(order.getUserId());
                item.put("buyerName", buyer != null ? buyer.getNickname() : null);

                // 查询卖家昵称
                User seller = userMapper.selectById(order.getSellerId());
                item.put("sellerName", seller != null ? seller.getNickname() : null);

                // 商品信息：优先从 order_info 取，为空则从 order_item 取
                String productName = order.getProductName();
                String productImage = order.getProductImage();
                if (!StrUtil.isNotBlank(productName) || !StrUtil.isNotBlank(productImage)) {
                    try {
                        List<OrderItem> items = orderItemMapper.selectByOrderNo(order.getOrderNo());
                        if (items != null && !items.isEmpty()) {
                            OrderItem firstItem = items.get(0);
                            if (!StrUtil.isNotBlank(productName)) {
                                productName = firstItem.getProductName();
                            }
                            if (!StrUtil.isNotBlank(productImage)) {
                                productImage = firstItem.getProductImage();
                            }
                        }
                    } catch (Exception e) {
                        log.warn("查询订单项补充商品信息失败: {}", e.getMessage());
                    }
                }
                item.put("productName", productName);
                item.put("productImage", productImage);
            }

            // 查询退款单获取退款单号
            RefundOrder refundOrder = refundOrderMapper.selectByOrderNo(intervention.getOrderNo());
            if (refundOrder != null) {
                item.put("refundNo", refundOrder.getRefundNo());
                item.put("refundStatus", refundOrder.getRefundStatus());
                item.put("refundStatusText", refundStatusText(refundOrder.getRefundStatus()));
            }

            resultList.add(item);
        }

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("records", resultList);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);

        return result;
    }

    /**
     * 获取介入回复列表
     *
     * @param interventionNo 介入编号
     * @return 回复列表
     */
    public List<InterventionReply> getReplyList(String interventionNo) {
        return interventionReplyMapper.selectByInterventionNo(interventionNo);
    }

    /**
     * 管理员回复介入
     *
     * @param interventionNo 介入编号
     * @param adminId 管理员ID
     * @param replyType 回复类型: 1-普通回复, 2-要求买家补充, 3-要求卖家补充
     * @param content 回复内容
     * @param images 附件图片(JSON数组)
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addReply(String interventionNo, Long adminId, Integer replyType, String content, String images) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        if (intervention.getStatus() > 2) {
            throw new RuntimeException("介入已结束，无法回复");
        }

        // 查询管理员姓名
        String operatorName = "平台客服";
        User admin = userMapper.selectById(adminId);
        if (admin != null && StrUtil.isNotBlank(admin.getNickname())) {
            operatorName = admin.getNickname();
        }

        InterventionReply reply = new InterventionReply();
        reply.setInterventionNo(interventionNo);
        reply.setReplyType(replyType);
        reply.setContent(content);
        reply.setImages(images);
        reply.setOperatorId(adminId);
        reply.setOperatorName(operatorName);
        reply.setCreateTime(LocalDateTime.now());
        interventionReplyMapper.insert(reply);

        log.info("管理员回复介入 interventionNo={}, adminId={}, replyType={}", interventionNo, adminId, replyType);

        return true;
    }

    /**
     * 获取回复类型描述
     */
    private String getReplyTypeDesc(Integer replyType) {
        if (replyType == null) return "回复";
        switch (replyType) {
            case 1: return "回复了介入";
            case 2: return "要求买家补充材料";
            case 3: return "要求卖家补充材料";
            default: return "回复了介入";
        }
    }

    /**
     * 申请人主动撤销介入
     *
     * @param interventionNo 介入编号
     * @param userId 当前用户ID
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelIntervention(String interventionNo, Long userId) {
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        // 仅申请人可撤销
        if (!intervention.getApplicantId().equals(userId)) {
            throw new RuntimeException("仅申请人可撤销介入");
        }

        // 只有待受理(0)、受理中(1) 可撤销
        if (intervention.getStatus() > 1) {
            throw new RuntimeException("当前状态不可撤销");
        }

        // 1. 更新介入记录为已关闭
        intervention.setStatus(4); // 4-已关闭
        intervention.setResult("申请人主动撤销");
        intervention.setUpdateTime(LocalDateTime.now());
        interventionMapper.updateById(intervention);

        // 2. 恢复订单到介入前的状态
        //    从 order_state_log 查找该订单从 X→12 的那条记录，取 fromStatus
        OrderStateLog stateLog = orderStateLogMapper.selectLastTransitionTo(
            intervention.getOrderNo(), OrderStatus.PLATFORM_INTERVENTION.getCode()
        );
        OrderStatus restoreStatus;
        if (stateLog != null) {
            restoreStatus = OrderStatus.fromCode(stateLog.getFromStatus());
        } else {
            // 兜底：默认恢复到退款申请中
            restoreStatus = OrderStatus.REFUND_REQUESTED;
        }

        orderStateMachine.transition(
            intervention.getOrderId(),
            restoreStatus,
            userId,
            intervention.getApplicantType(), // 买家或卖家
            "申请人撤销介入，恢复订单状态"
        );

        log.info("撤销介入申请 interventionNo={}, userId={}, restoreStatus={}",
                interventionNo, userId, restoreStatus.getName());

        return true;
    }

    private String refundStatusText(Integer status) {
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
}
