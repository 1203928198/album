package com.example.ht.wechat.official;

import com.example.ht.wechat.security.util.WeChatMessageCryptUtil;
import com.example.ht.wechat.security.util.WeChatSignatureUtil;
import com.example.ht.wechat.security.util.WeChatXmlUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/wechat/official/callback")
public class OfficialAccountCallbackController {
    private final OfficialAccountProperties properties;
    private final OfficialAccountService service;

    @GetMapping(produces=MediaType.TEXT_PLAIN_VALUE)
    public String verify(@RequestParam(required=false) String signature,@RequestParam String timestamp,@RequestParam String nonce,@RequestParam String echostr,@RequestParam(value="msg_signature",required=false) String msgSignature) {
        requireToken();
        if(StringUtils.hasText(msgSignature)){verifyEncrypted(timestamp,nonce,echostr,msgSignature);return decrypt(echostr);}
        verifyPlain(timestamp,nonce,signature);return echostr;
    }

    @PostMapping(consumes=MediaType.ALL_VALUE,produces=MediaType.TEXT_PLAIN_VALUE)
    public String receive(@RequestParam(required=false) String signature,@RequestParam String timestamp,@RequestParam String nonce,@RequestParam(value="msg_signature",required=false) String msgSignature,@RequestParam(value="encrypt_type",required=false) String encryptType,@RequestBody String body) {
        requireToken();
        Map<String,String> event;
        // 明文验签前不解析XML；安全/兼容模式使用Encrypt和msg_signature验签。
        if("aes".equals(encryptType) || StringUtils.hasText(msgSignature)){
            String encrypted=WeChatXmlUtil.parseToMap(body).get("Encrypt");
            verifyEncrypted(timestamp,nonce,encrypted,msgSignature);
            event=WeChatXmlUtil.parseToMap(decrypt(encrypted));
        } else {verifyPlain(timestamp,nonce,signature);event=WeChatXmlUtil.parseToMap(body);}
        service.receiveEvent(event);
        return "success";
    }
    private void requireToken(){if(!StringUtils.hasText(properties.getCallbackToken()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号回调Token未配置");}
    private void verifyPlain(String time,String nonce,String sign){if(!WeChatSignatureUtil.verifySignature(properties.getCallbackToken(),time,nonce,sign))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"公众号回调签名无效");}
    private void verifyEncrypted(String time,String nonce,String value,String sign){if(!WeChatSignatureUtil.verifyMsgSignature(properties.getCallbackToken(),time,nonce,value,sign))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"公众号加密回调签名无效");}
    private String decrypt(String encrypted){
        if(!StringUtils.hasText(properties.getEncodingAesKey()) || !StringUtils.hasText(properties.getAppId()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号加密配置未完整填写");
        try{return WeChatMessageCryptUtil.decrypt(properties.getEncodingAesKey(),properties.getAppId(),encrypted);}
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"公众号加密消息无效");}
    }
}
