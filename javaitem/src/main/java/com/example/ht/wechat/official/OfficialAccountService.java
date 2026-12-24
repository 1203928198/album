package com.example.ht.wechat.official;

import com.example.ht.wechat.mapper.OfficialAccountSubscriberMapper;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OfficialAccountService {
    private final OfficialAccountProperties properties;
    private final OfficialAccountSubscriberMapper subscribers;
    private final OfficialAccountApi api;

    public void receiveEvent(Map<String,String> event) {
        if(!StringUtils.hasText(event.get("MsgType")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"公众号事件内容无效");
        if(!"event".equals(event.get("MsgType")))return;
        String type=event.get("Event");
        if(!"subscribe".equals(type) && !"unsubscribe".equals(type))return;
        String openId=event.get("FromUserName");
        if(!StringUtils.hasText(openId) || !StringUtils.hasText(event.get("ToUserName")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"公众号事件缺少身份");
        if(StringUtils.hasText(properties.getOriginalId()) && !properties.getOriginalId().equals(event.get("ToUserName")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"公众号事件接收账号不符");
        if(!StringUtils.hasText(properties.getAppId()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号AppID未配置");
        long time;
        try{time=Long.parseLong(event.get("CreateTime"));if(time<=0)throw new IllegalArgumentException();}
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"公众号事件时间无效");}
        OfficialAccountSubscriber s=new OfficialAccountSubscriber();s.setAppId(properties.getAppId());s.setOpenId(openId);s.setEventTime(time);
        s.setSubscribed("subscribe".equals(type)?1:0);
        if(s.getSubscribed()==1){
            JsonNode info=api.userInfo(openId);
            if(!openId.equals(info.path("openid").asText()) || !info.has("subscribe"))throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"公众号用户信息不匹配");
            s.setSubscribed(info.path("subscribe").asInt()==1?1:0);
            String unionId=info.path("unionid").asText();
            s.setUnionId(StringUtils.hasText(unionId)?unionId:null);
        }
        subscribers.saveSubscription(s);
    }

    public JsonNode send(OfficialTemplateMessage message) {
        if(message==null || message.getUserId()==null || message.getUserId()<=0 || !StringUtils.hasText(message.getTemplateId()) || message.getData()==null || message.getData().isEmpty())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"模板消息参数不完整");
        for(Map.Entry<String,Map<String,String>> field:message.getData().entrySet()){
            if(!StringUtils.hasText(field.getKey()) || field.getValue()==null || !StringUtils.hasText(field.getValue().get("value")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"模板字段缺少value");
        }
        if(!StringUtils.hasText(properties.getAppId()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号AppID未配置");
        String unionId=subscribers.findUserUnionId(message.getUserId());
        if(!StringUtils.hasText(unionId))throw new ResponseStatusException(HttpStatus.CONFLICT,"用户缺少UnionID");
        List<String> ids=subscribers.findSubscribedOpenIds(properties.getAppId(),unionId);
        if(ids.size()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,ids.isEmpty()?"未找到已关注公众号的用户关联":"公众号用户关联不唯一");
        return api.send(ids.get(0),message);
    }
}
