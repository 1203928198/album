package com.example.ht.onboard.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 支付通道映射服务接口
 * 负责管理商家进件的channelMask与实际支付通道的映射关系
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface PaymentChannelMappingService {
    
    /**
     * 支付通道常量定义
     */
    interface PaymentChannels {
        /** 微信支付 */
        int WECHAT_PAY = 1;
        /** 支付宝 */
        int ALIPAY = 2;
        /** 银联 */
        int UNION_PAY = 4;
        /** 京东支付 */
        int JD_PAY = 8;
        /** 快钱支付 */
        int QUICK_MONEY = 16;
        /** 网银在线 */
        int ONLINE_BANKING = 32;
        /** 百度钱包 */
        int BAIDU_WALLET = 64;
        /** QQ钱包 */
        int QQ_WALLET = 128;
    }
    
    /**
     * 支付通道信息
     */
    class PaymentChannelInfo {
        private int channelBit;
        private String channelCode;
        private String channelName;
        private String description;
        private boolean enabled;
        private int priority;
        
        public PaymentChannelInfo() {}
        
        public PaymentChannelInfo(int channelBit, String channelCode, String channelName, 
                                String description, boolean enabled, int priority) {
            this.channelBit = channelBit;
            this.channelCode = channelCode;
            this.channelName = channelName;
            this.description = description;
            this.enabled = enabled;
            this.priority = priority;
        }
        
        // Getters and Setters
        public int getChannelBit() { return channelBit; }
        public void setChannelBit(int channelBit) { this.channelBit = channelBit; }
        
        public String getChannelCode() { return channelCode; }
        public void setChannelCode(String channelCode) { this.channelCode = channelCode; }
        
        public String getChannelName() { return channelName; }
        public void setChannelName(String channelName) { this.channelName = channelName; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        
        public int getPriority() { return priority; }
        public void setPriority(int priority) { this.priority = priority; }
    }

    /**
     * 商户通道开通结果
     */
    class MerchantChannelResult {
        private String merchantNo;
        private String applyNo;
        private int originalChannelMask;
        private int approvedChannelMask;
        private List<String> enabledChannels;
        private List<String> rejectedChannels;
        private String message;
        private boolean success;
        
        // Getters and Setters
        public String getMerchantNo() { return merchantNo; }
        public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
        
        public String getApplyNo() { return applyNo; }
        public void setApplyNo(String applyNo) { this.applyNo = applyNo; }
        
        public int getOriginalChannelMask() { return originalChannelMask; }
        public void setOriginalChannelMask(int originalChannelMask) { this.originalChannelMask = originalChannelMask; }
        
        public int getApprovedChannelMask() { return approvedChannelMask; }
        public void setApprovedChannelMask(int approvedChannelMask) { this.approvedChannelMask = approvedChannelMask; }
        
        public List<String> getEnabledChannels() { return enabledChannels; }
        public void setEnabledChannels(List<String> enabledChannels) { this.enabledChannels = enabledChannels; }
        
        public List<String> getRejectedChannels() { return rejectedChannels; }
        public void setRejectedChannels(List<String> rejectedChannels) { this.rejectedChannels = rejectedChannels; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
    }

    /**
     * 根据channelMask获取支持的支付通道列表
     * 
     * @param channelMask 通道掩码
     * @return 支付通道列表
     */
    List<PaymentChannelInfo> getEnabledChannels(int channelMask);

    /**
     * 根据通道代码列表计算channelMask
     * 
     * @param channelCodes 通道代码列表
     * @return channelMask值
     */
    int calculateChannelMask(List<String> channelCodes);

    /**
     * 验证channelMask是否有效
     * 
     * @param channelMask 通道掩码
     * @return 是否有效
     */
    boolean isValidChannelMask(int channelMask);

    /**
     * 获取所有可用的支付通道
     * 
     * @return 支付通道映射表 key=通道代码, value=通道信息
     */
    Map<String, PaymentChannelInfo> getAllAvailableChannels();

    /**
     * 为商户开通支付通道
     * 
     * @param merchantNo 商户号
     * @param applyNo 申请单号
     * @param requestedChannelMask 请求的通道掩码
     * @param merchantType 商户类型
     * @return 开通结果
     */
    MerchantChannelResult enableMerchantChannels(String merchantNo, String applyNo, 
                                               int requestedChannelMask, String merchantType);

    /**
     * 检查商户是否支持指定支付通道
     * 
     * @param merchantNo 商户号
     * @param channelCode 通道代码
     * @return 是否支持
     */
    boolean isMerchantChannelSupported(String merchantNo, String channelCode);

    /**
     * 获取商户当前开通的支付通道
     * 
     * @param merchantNo 商户号
     * @return 通道代码列表
     */
    Set<String> getMerchantEnabledChannels(String merchantNo);

    /**
     * 同步商户通道开通状态到支付侧
     * 
     * @param merchantNo 商户号
     * @param channelMask 通道掩码
     * @return 同步结果
     */
    boolean syncMerchantChannelsToPaymentGateway(String merchantNo, int channelMask);
}