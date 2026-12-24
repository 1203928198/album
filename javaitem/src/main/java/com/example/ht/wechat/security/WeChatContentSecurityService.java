package com.example.ht.wechat.security;

public interface WeChatContentSecurityService {

    void submitImageCheckAsync(Long docId, String mediaUrl, String openid, Integer scene);

    boolean syncCheckImage(String imageUrl);
}

