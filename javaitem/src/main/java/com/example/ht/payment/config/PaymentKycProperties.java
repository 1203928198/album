package com.example.ht.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 汇付 KYC 配置
 * 默认关闭，避免影响现有流程/测试。
 */
@Component
@ConfigurationProperties(prefix = "payment.kyc")
public class PaymentKycProperties {

    /** 是否启用支付前置KYC校验（默认 false） */
    private boolean enabled = false;

    /** 是否使用本地模拟（默认 true，生产应关闭） */
    private boolean mock = true;

    /** 模拟结果：true=通过，false=拒绝（仅在 mock=true 时生效） */
    private boolean mockPass = true;

    /** 汇付网关地址，如：https://openapi.huifu.com */
    private String baseUrl;

    /** 接口路径（相对），例如：/openapi/xxx（可按需覆盖） */
    private String apiPath;

    /** 机构/商户相关标识（按接入文档配置） */
    private String orgId;
    private String merchantNo;
    private String appId;

    /** 签名算法，如：RSA2、SHA256withRSA */
    private String signType = "RSA2";

    /** 私钥/公钥（PEM）或配置引用 */
    private String privateKey;
    private String publicKey;

    /** 请求超时（毫秒） */
    private int timeoutMs = 5000;

    /** KYC结果有效期（天），默认365天 */
    private int expireDays = 365;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isMock() { return mock; }
    public void setMock(boolean mock) { this.mock = mock; }

    public boolean isMockPass() { return mockPass; }
    public void setMockPass(boolean mockPass) { this.mockPass = mockPass; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getApiPath() { return apiPath; }
    public void setApiPath(String apiPath) { this.apiPath = apiPath; }

    public String getOrgId() { return orgId; }
    public void setOrgId(String orgId) { this.orgId = orgId; }

    public String getMerchantNo() { return merchantNo; }
    public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }

    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }

    public String getSignType() { return signType; }
    public void setSignType(String signType) { this.signType = signType; }

    public String getPrivateKey() { return privateKey; }
    public void setPrivateKey(String privateKey) { this.privateKey = privateKey; }

    public String getPublicKey() { return publicKey; }
    public void setPublicKey(String publicKey) { this.publicKey = publicKey; }

    public int getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }

    public int getExpireDays() { return expireDays; }
    public void setExpireDays(int expireDays) { this.expireDays = expireDays; }
}

