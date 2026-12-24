package com.example.ht.wechat.official;

import lombok.Data;

@Data
public class OfficialAccountSubscriber {
    private String appId;
    private String openId;
    private String unionId;
    private Integer subscribed;
    private Long eventTime;
}
