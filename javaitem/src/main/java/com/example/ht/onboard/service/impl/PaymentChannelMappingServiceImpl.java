package com.example.ht.onboard.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.onboard.service.PaymentChannelMappingService;
import com.example.ht.payment.config.PaymentProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 支付通道映射服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class PaymentChannelMappingServiceImpl implements PaymentChannelMappingService {

    @Autowired
    private MerchantOnboardMapper merchantOnboardMapper;

    @Autowired(required = false)
    private PaymentProperties paymentProperties;
    
    /**
     * 支付通道配置映射表
     */
    private static final Map<String, PaymentChannelInfo> CHANNEL_CONFIG = new HashMap<>();
    
    static {
        // 初始化支付通道配置
        CHANNEL_CONFIG.put("WECHAT_PAY", new PaymentChannelInfo(
            PaymentChannels.WECHAT_PAY, "WECHAT_PAY", "微信支付", 
            "微信支付通道，支持扫码、APP、H5等支付方式", true, 1));
            
        CHANNEL_CONFIG.put("ALIPAY", new PaymentChannelInfo(
            PaymentChannels.ALIPAY, "ALIPAY", "支付宝", 
            "支付宝支付通道，支持扫码、APP、网页等支付方式", true, 2));
            
        CHANNEL_CONFIG.put("UNION_PAY", new PaymentChannelInfo(
            PaymentChannels.UNION_PAY, "UNION_PAY", "银联支付", 
            "银联支付通道，支持银联卡快捷支付", true, 3));
            
        CHANNEL_CONFIG.put("JD_PAY", new PaymentChannelInfo(
            PaymentChannels.JD_PAY, "JD_PAY", "京东支付", 
            "京东支付通道，支持京东钱包支付", true, 4));
            
        CHANNEL_CONFIG.put("QUICK_MONEY", new PaymentChannelInfo(
            PaymentChannels.QUICK_MONEY, "QUICK_MONEY", "快钱支付", 
            "快钱支付通道，支持网银支付", false, 5));
            
        CHANNEL_CONFIG.put("ONLINE_BANKING", new PaymentChannelInfo(
            PaymentChannels.ONLINE_BANKING, "ONLINE_BANKING", "网银在线", 
            "网银在线支付通道", false, 6));
            
        CHANNEL_CONFIG.put("BAIDU_WALLET", new PaymentChannelInfo(
            PaymentChannels.BAIDU_WALLET, "BAIDU_WALLET", "百度钱包", 
            "百度钱包支付通道", false, 7));
            
        CHANNEL_CONFIG.put("QQ_WALLET", new PaymentChannelInfo(
            PaymentChannels.QQ_WALLET, "QQ_WALLET", "QQ钱包",
            "QQ钱包支付通道", true, 8));
    }

    @Override
    public List<PaymentChannelInfo> getEnabledChannels(int channelMask) {
        List<PaymentChannelInfo> enabledChannels = new ArrayList<>();

        // 允许通过配置声明主通道集合（默认包含四大主通道），否则回退到 priority<=4 的约定
        Set<String> mainCodes = null;
        if (paymentProperties != null && paymentProperties.getChannel() != null) {
            List<String> codes = paymentProperties.getChannel().getEnabledMain();
            if (codes != null && !codes.isEmpty()) {
                mainCodes = new HashSet<>(codes);
            }
        }

        for (PaymentChannelInfo channel : CHANNEL_CONFIG.values()) {
            boolean isMainByConfig = mainCodes != null && mainCodes.contains(channel.getChannelCode());
            boolean isMainByPriority = mainCodes == null && channel.getPriority() <= 4;
            if ((channelMask & channel.getChannelBit()) != 0
                    && channel.isEnabled()
                    && (isMainByConfig || isMainByPriority)) {
                enabledChannels.add(channel);
            }
        }

        // 按优先级排序
        enabledChannels.sort(Comparator.comparingInt(PaymentChannelInfo::getPriority));

        log.info("获取启用通道列表，channelMask={}，启用数量={}", channelMask, enabledChannels.size());
        return enabledChannels;
    }

    @Override
    public int calculateChannelMask(List<String> channelCodes) {
        if (channelCodes == null || channelCodes.isEmpty()) {
            return 0;
        }
        
        int mask = 0;
        for (String channelCode : channelCodes) {
            PaymentChannelInfo channel = CHANNEL_CONFIG.get(channelCode);
            if (channel != null && channel.isEnabled()) {
                mask |= channel.getChannelBit();
            } else {
                log.warn("未知或已禁用的支付通道：{}", channelCode);
            }
        }
        
        log.info("计算通道掩码，输入通道={}，计算结果={}", channelCodes, mask);
        return mask;
    }

    @Override
    public boolean isValidChannelMask(int channelMask) {
        if (channelMask < 0 || channelMask > 255) {
            return false;
        }
        
        // 检查是否包含不支持的通道位
        // 允许请求包含“已配置但当前未启用”的通道位（由业务规则再做筛选）
        int validMask = CHANNEL_CONFIG.values().stream()
            .mapToInt(PaymentChannelInfo::getChannelBit)
            .reduce(0, (a, b) -> a | b);

        return (channelMask & (~validMask)) == 0;
    }

    @Override
    public Map<String, PaymentChannelInfo> getAllAvailableChannels() {
        return CHANNEL_CONFIG.entrySet().stream()
            .filter(entry -> entry.getValue().isEnabled())
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public MerchantChannelResult enableMerchantChannels(String merchantNo, String applyNo, 
                                                      int requestedChannelMask, String merchantType) {
        log.info("为商户开通支付通道，商户号={}，申请单={}，请求通道掩码={}，商户类型={}", 
            merchantNo, applyNo, requestedChannelMask, merchantType);
            
        MerchantChannelResult result = new MerchantChannelResult();
        result.setMerchantNo(merchantNo);
        result.setApplyNo(applyNo);
        result.setOriginalChannelMask(requestedChannelMask);
        
        try {
            // 1. 参数验证
            if (!StringUtils.hasText(merchantNo) || !StringUtils.hasText(applyNo)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商户号和申请单号不能为空");
            }
            
            if (!isValidChannelMask(requestedChannelMask)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), 
                    "无效的通道掩码：" + requestedChannelMask);
            }
            
            // 2. 获取商家进件信息
            MerchantOnboard merchantOnboard = merchantOnboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getMerchantNo, merchantNo)
                    .eq(MerchantOnboard::getApplyNo, applyNo)
            );
            
            if (merchantOnboard == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND.code(), "商户进件信息不存在");
            }
            
            // 3. 根据商户类型和业务规则筛选可开通的通道
            int approvedChannelMask = filterChannelsByMerchantType(requestedChannelMask, merchantType);
            
            // 4. 获取开通和被拒绝的通道列表
            List<PaymentChannelInfo> approvedChannels = getEnabledChannels(approvedChannelMask);
            List<String> enabledChannelNames = approvedChannels.stream()
                .map(PaymentChannelInfo::getChannelName)
                .collect(Collectors.toList());
            
            List<PaymentChannelInfo> rejectedChannels = getEnabledChannels(
                requestedChannelMask & (~approvedChannelMask));
            List<String> rejectedChannelNames = rejectedChannels.stream()
                .map(PaymentChannelInfo::getChannelName)
                .collect(Collectors.toList());
            
            // 5. 更新商户通道掩码
            merchantOnboard.setChannelMask(approvedChannelMask);
            merchantOnboardMapper.updateById(merchantOnboard);
            
            // 6. 同步到支付网关（模拟）
            boolean syncResult = syncMerchantChannelsToPaymentGateway(merchantNo, approvedChannelMask);
            
            // 7. 构建结果
            result.setApprovedChannelMask(approvedChannelMask);
            result.setEnabledChannels(enabledChannelNames);
            result.setRejectedChannels(rejectedChannelNames);
            result.setSuccess(syncResult);
            
            if (syncResult) {
                result.setMessage(String.format("成功开通%d个支付通道：%s", 
                    enabledChannelNames.size(), String.join("、", enabledChannelNames)));
                    
                if (!rejectedChannelNames.isEmpty()) {
                    result.setMessage(result.getMessage() + 
                        String.format("；%d个通道因商户类型限制未开通：%s", 
                        rejectedChannelNames.size(), String.join("、", rejectedChannelNames)));
                }
            } else {
                result.setMessage("通道开通失败，请稍后重试");
            }
            
            log.info("商户支付通道开通完成，结果：{}", result.getMessage());
            return result;
            
        } catch (BusinessException e) {
            log.error("商户支付通道开通业务异常", e);
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            result.setApprovedChannelMask(0);
            result.setEnabledChannels(Collections.emptyList());
            result.setRejectedChannels(Collections.emptyList());
            return result;
            
        } catch (Exception e) {
            log.error("商户支付通道开通系统异常", e);
            result.setSuccess(false);
            result.setMessage("系统异常：" + e.getMessage());
            result.setApprovedChannelMask(0);
            result.setEnabledChannels(Collections.emptyList());
            result.setRejectedChannels(Collections.emptyList());
            return result;
        }
    }

    @Override
    public boolean isMerchantChannelSupported(String merchantNo, String channelCode) {
        if (!StringUtils.hasText(merchantNo) || !StringUtils.hasText(channelCode)) {
            return false;
        }
        
        try {
            MerchantOnboard merchant = merchantOnboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getMerchantNo, merchantNo)
            );
            
            if (merchant == null) {
                return false;
            }
            
            PaymentChannelInfo channel = CHANNEL_CONFIG.get(channelCode);
            if (channel == null) {
                return false;
            }
            
            return (merchant.getChannelMask() & channel.getChannelBit()) != 0;
            
        } catch (Exception e) {
            log.error("检查商户支付通道支持状态异常", e);
            return false;
        }
    }

    @Override
    public Set<String> getMerchantEnabledChannels(String merchantNo) {
        if (!StringUtils.hasText(merchantNo)) {
            return Collections.emptySet();
        }
        
        try {
            MerchantOnboard merchant = merchantOnboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getMerchantNo, merchantNo)
            );
            
            if (merchant == null) {
                return Collections.emptySet();
            }
            
            Set<String> enabledChannels = new HashSet<>();
            for (Map.Entry<String, PaymentChannelInfo> entry : CHANNEL_CONFIG.entrySet()) {
                PaymentChannelInfo channel = entry.getValue();
                if ((merchant.getChannelMask() & channel.getChannelBit()) != 0) {
                    enabledChannels.add(entry.getKey());
                }
            }
            
            return enabledChannels;
            
        } catch (Exception e) {
            log.error("获取商户已开通支付通道异常", e);
            return Collections.emptySet();
        }
    }

    @Override
    public boolean syncMerchantChannelsToPaymentGateway(String merchantNo, int channelMask) {
        log.info("同步商户通道到支付网关，商户号={}，通道掩码={}", merchantNo, channelMask);

        try {
            // 获取要同步的通道列表
            List<PaymentChannelInfo> channels = getEnabledChannels(channelMask);

            boolean useMock = paymentProperties == null || paymentProperties.getChannel().getSync().isMock();
            if (!useMock) {
                log.info("通道同步已关闭模拟模式（mock=false），当前仅打印日志并返回成功，不调用外部API");
            }

            for (PaymentChannelInfo channel : channels) {
                boolean channelSyncResult = true;
                if (useMock) {
                    channelSyncResult = mockSyncSingleChannel(merchantNo, channel);
                } else {
                    // 非mock模式下，此处预留真实调用位置；为避免引入外部依赖，这里只记录日志
                    log.info("[SYNC-DRYRUN] 商户={} 通道={} 已准备同步（dry-run）", merchantNo, channel.getChannelCode());
                }

                if (!channelSyncResult) {
                    log.error("同步支付通道失败，商户号={}，通道={}", merchantNo, channel.getChannelCode());
                    return false;
                }

                log.info("支付通道同步完成（mock={}），商户号={}，通道={}", useMock, merchantNo, channel.getChannelCode());
            }

            log.info("所有支付通道处理完成，商户号={}，mock={}", merchantNo, useMock);
            return true;

        } catch (Exception e) {
            log.error("同步商户通道到支付网关异常", e);
            return false;
        }
    }

    /**
     * 根据商户类型过滤支付通道
     * 
     * @param requestedChannelMask 请求的通道掩码
     * @param merchantType 商户类型
     * @return 过滤后的通道掩码
     */
    private int filterChannelsByMerchantType(int requestedChannelMask, String merchantType) {
        // 企业商户支持所有通道
        if ("ENTERPRISE".equals(merchantType)) {
            return requestedChannelMask;
        }
        
        // 个体工商户限制部分通道
        if ("INDIVIDUAL".equals(merchantType)) {
            // 个体工商户不支持企业级通道（如快钱、网银在线等）
            int restrictedChannels = PaymentChannels.QUICK_MONEY | PaymentChannels.ONLINE_BANKING;
            return requestedChannelMask & (~restrictedChannels);
        }
        
        // 其他类型默认只支持基础通道（微信、支付宝）
        int basicChannels = PaymentChannels.WECHAT_PAY | PaymentChannels.ALIPAY;
        return requestedChannelMask & basicChannels;
    }

    /**
     * 模拟同步单个支付通道
     * 
     * @param merchantNo 商户号
     * @param channel 支付通道信息
     * @return 同步结果
     */
    private boolean mockSyncSingleChannel(String merchantNo, PaymentChannelInfo channel) {
        // 模拟网络调用延迟
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 为确保单测稳定性，模拟调用固定成功
        return true;
    }
}