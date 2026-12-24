package com.example.ht.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ht.user.util.UserAvatarResolver;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.service.impl.SelfIncomeDisplayFormatter;
import com.example.ht.security.PermissionService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/admin/wallet")
@RequiredArgsConstructor
public class AdminSelfIncomeController {
    private final TransactionRecordMapper transactionRecordMapper;
    private final UserMapper userMapper;
    private final SysDocService sysDocService;
    private final AdminPermissionUtil adminPermissionUtil;
    private final OrderInfoMapper orderInfoMapper;
    private final RefundOrderMapper refundOrderMapper;

    @GetMapping("/self-income/records")
    @Operation(summary = "自营收入收支明细", description = "按微信端自营账户流水口径查询所有用户")
    public Result<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer transactionType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        adminPermissionUtil.checkAdminPermission("自营收入明细查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        if (transactionType != null && transactionType != 1 && transactionType != 2) {
            return Result.error(400, "交易类型只能选择收入或支出");
        }
        LocalDateTime start = StringUtils.hasText(startDate) ? LocalDate.parse(startDate).atStartOfDay() : null;
        LocalDateTime end = StringUtils.hasText(endDate) ? LocalDate.parse(endDate).atTime(LocalTime.MAX) : null;
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        int offset = (int) Math.min((long) (safePage - 1) * safeSize, Integer.MAX_VALUE);
        String usernameKeyword = StringUtils.hasText(username) ? username.trim() : null;
        List<TransactionRecord> records = transactionRecordMapper.pageSelfIncomeDisplay(
                null, usernameKeyword, transactionType, null, start, end, offset, safeSize);

        List<Long> userIds = records.stream().map(TransactionRecord::getUserId)
                .filter(java.util.Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, User> users = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) users.put(user.getId(), user);
        }
        List<Long> avatarDocIds = users.values().stream().map(User::getAvatarDocId)
                .filter(java.util.Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, String> avatarUrls = avatarDocIds.isEmpty() ? Collections.emptyMap()
                : sysDocService.resolveAccessUrlByIds(avatarDocIds);

        Map<TransactionRecord, String> buyerAvatars = resolveBuyerAvatars(records);
        List<Map<String, Object>> items = new ArrayList<>();
        for (TransactionRecord record : records) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", record.getId());
            item.put("transactionNo", record.getTransactionNo());
            item.put("orderNo", StringUtils.hasText(record.getLinkedOrderNo())
                    ? record.getLinkedOrderNo() : record.getOrderNo());
            item.put("transactionType", record.getTransactionType());
            item.put("businessType", record.getBusinessType());
            item.put("title", SelfIncomeDisplayFormatter.title(record));
            item.put("orderRelated", buyerAvatars.containsKey(record));
            item.put("buyerAvatar", buyerAvatars.get(record));
            item.put("amount", record.getAmount() != null ? record.getAmount() : record.getAmountYuan());
            item.put("status", record.getStatus());
            item.put("statusText", statusText(record.getBusinessType(), record.getStatus()));
            item.put("createTime", record.getCreateTime());
            User user = users.get(record.getUserId());
            if (user != null) {
                item.put("username", user.getUsername());
                item.put("nickname", user.getNickname());
                String avatar = avatarUrls.get(user.getAvatarDocId());
                item.put("avatarUrl", StringUtils.hasText(avatar) ? avatar : user.getAvatarUrl());
            }
            items.add(item);
        }
        long total = transactionRecordMapper.countSelfIncomeDisplay(
                null, usernameKeyword, transactionType, null, start, end);
        return Result.success(new PageResult<>(items, total, safePage, safeSize));
    }

    /** 仅补充本页订单买家头像；Map中存在但值为空表示订单业务使用默认头像。 */
    private Map<TransactionRecord, String> resolveBuyerAvatars(List<TransactionRecord> records) {
        Set<String> refundNos = records.stream()
                .filter(record -> Integer.valueOf(5).equals(record.getBusinessType()))
                .filter(record -> !StringUtils.hasText(orderNo(record)))
                .map(TransactionRecord::getTransactionNo).filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        Map<String, String> refundOrders = new HashMap<>();
        if (!refundNos.isEmpty()) {
            refundOrderMapper.selectList(Wrappers.<RefundOrder>lambdaQuery()
                    .select(RefundOrder::getRefundNo, RefundOrder::getBizOrderNo)
                    .in(RefundOrder::getRefundNo, refundNos)).forEach(refund -> {
                        if (StringUtils.hasText(refund.getBizOrderNo())) {
                            refundOrders.put(refund.getRefundNo(), refund.getBizOrderNo());
                        }
                    });
        }
        Set<String> orderNos = records.stream()
                .map(record -> StringUtils.hasText(orderNo(record)) ? orderNo(record)
                        : refundOrders.get(record.getTransactionNo()))
                .filter(StringUtils::hasText).collect(Collectors.toSet());
        Map<String, OrderInfo> orders = new HashMap<>();
        if (!orderNos.isEmpty()) {
            orderInfoMapper.selectList(Wrappers.<OrderInfo>lambdaQuery()
                    .select(OrderInfo::getOrderNo, OrderInfo::getUserId, OrderInfo::getSellerId)
                    .in(OrderInfo::getOrderNo, orderNos)).forEach(order -> orders.put(order.getOrderNo(), order));
        }
        Map<TransactionRecord, Long> buyers = new java.util.IdentityHashMap<>();
        for (TransactionRecord record : records) {
            String linkedOrder = StringUtils.hasText(orderNo(record)) ? orderNo(record)
                    : refundOrders.get(record.getTransactionNo());
            OrderInfo order = orders.get(linkedOrder);
            boolean orderRelated = Integer.valueOf(1).equals(record.getBusinessType())
                    || Integer.valueOf(5).equals(record.getBusinessType())
                    || "fee".equals(record.getRecordType()) || order != null;
            if (!orderRelated) continue;
            Long buyerId = null;
            if (order != null && record.getUserId() != null
                    && (Objects.equals(record.getUserId(), order.getSellerId())
                    || Objects.equals(record.getUserId(), order.getUserId()))) {
                buyerId = order.getUserId();
            } else {
                log.warn("管理端自营头像缺少可靠订单买家: userId={}, recordType={}, recordId={}",
                        record.getUserId(), record.getRecordType(), record.getId());
            }
            buyers.put(record, buyerId);
        }
        Set<Long> buyerIds = buyers.values().stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> avatars = buyerIds.isEmpty() ? Collections.emptyMap()
                : new UserAvatarResolver(sysDocService).resolveByUserId(userMapper.selectBatchIds(buyerIds));
        Map<TransactionRecord, String> result = new java.util.IdentityHashMap<>();
        buyers.forEach((record, buyerId) -> result.put(record, avatars.get(buyerId)));
        return result;
    }

    private String orderNo(TransactionRecord record) {
        return StringUtils.hasText(record.getLinkedOrderNo()) ? record.getLinkedOrderNo() : record.getOrderNo();
    }

    private String statusText(Integer businessType, Integer status) {
        if (status == null) return "-";
        if (Integer.valueOf(4).equals(businessType)) {
            switch (status) {
                case 1: return "申请中";
                case 2: return "审核通过";
                case 3: return "审核拒绝";
                case 4: return "打款中";
                case 5: return "已完成";
                case 6: return "已取消";
                default: return "未知";
            }
        }
        switch (status) {
            case 0: return "失败";
            case 1: return "成功";
            case 2: return "处理中";
            default: return "未知";
        }
    }
}
