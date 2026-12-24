package com.example.ht.wechat.official;

import lombok.Data;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Data
@Component
public class OfficialAccountProperties {
    @Autowired private SystemConfigMapper configMapper;
    private MoveNotificationConfig stored(){
        SystemConfig row=configMapper.findByConfigKey(MoveNotificationConfigService.KEY);
        if(row==null || row.getConfigValue()==null)return new MoveNotificationConfig();
        try{return new ObjectMapper().readValue(row.getConfigValue(),MoveNotificationConfig.class);}catch(Exception e){throw new IllegalStateException("搬家通知配置格式无效",e);}
    }
    private String appId;
    private String appSecret;
    private String originalId;
    private String callbackToken;
    private String encodingAesKey;
    private String internalToken;
    private String apiBaseUrl = "https://api.weixin.qq.com";
    public String getAppId(){return configMapper==null?appId:stored().getAppId();}
    public String getAppSecret(){return configMapper==null?appSecret:stored().getAppSecret();}
    public String getOriginalId(){return configMapper==null?originalId:stored().getOriginalId();}
    public String getCallbackToken(){return configMapper==null?callbackToken:stored().getCallbackToken();}
    public String getEncodingAesKey(){return configMapper==null?encodingAesKey:stored().getEncodingAesKey();}
    public String getInternalToken(){return configMapper==null?internalToken:stored().getInternalToken();}
}
