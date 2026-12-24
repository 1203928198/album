package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 快递100配置
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "kuaidi100")
public class Kuaidi100Config {

    /**
     * 快递100 API URL（轨迹查询）
     */
    private String apiUrl = "https://poll.kuaidi100.com/poll/query.do";

    /**
     * 上门取件 / 电子面单下单 API
     */
    private String orderApiUrl = "https://poll.kuaidi100.com/order/borderapi.do";

    /**
     * 客户授权key
     */
    private String customer;

    /**
     * 签名密钥
     */
    private String key;

    /**
     * 电子面单 / 上门取件 secret（与 key 配对，未配置则取件接口不可用）
     */
    private String secret;

    /**
     * 快递100 用户 userid（部分下单接口需要）
     */
    private String userid;
}




