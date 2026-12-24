package com.example.ht.marketing.service;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.exception.BusinessException;
import com.example.ht.shop.service.WxQrCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Arrays;

/** Marketing QR settings are isolated from existing shop and product QR behavior. */
@Service @RequiredArgsConstructor
public class MarketingQrCodeService {
    private final WxQrCodeService wx;
    @Value("${marketing.qrcode.environment:release}")
    private String environment="release";
    @Value("${marketing.qrcode.check-path:true}")
    private boolean checkPath=true;

    public byte[] generate(String page,String scene) {
        if(!Arrays.asList("release","trial","develop").contains(environment))
            throw new BusinessException(400,"营销小程序码环境配置无效");
        if("release".equals(environment) && checkPath)
            return wx.generateProductQrCodeBytes(page,scene);
        JSONObject params=JSONUtil.createObj().set("page",page).set("scene",scene)
                .set("env_version",environment).set("check_path",checkPath)
                .set("width",430).set("is_hyaline",true).set("auto_color",false)
                .set("line_color",JSONUtil.createObj().set("r",0).set("g",0).set("b",0));
        return request(wx.getAccessToken(),params);
    }

    protected byte[] request(String accessToken,JSONObject params) {
        try(HttpResponse response=HttpRequest.post("https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token="+accessToken)
                .body(params.toString()).contentType("application/json").timeout(30000).execute()) {
            byte[] bytes=response.bodyBytes();
            String type=response.header("Content-Type");
            if(type!=null && type.contains("application/json")) {
                JSONObject error=JSONUtil.parseObj(response.body());
                throw new BusinessException(400,"微信小程序码返回错误："+error.getInt("errcode")+" "+error.getStr("errmsg"));
            }
            byte[] signature={(byte)137,80,78,71,13,10,26,10};
            if(response.getStatus()!=200 || bytes==null || bytes.length<8 || !Arrays.equals(signature,Arrays.copyOf(bytes,8)))
                throw new BusinessException(400,"微信小程序码图片格式无效");
            return bytes;
        }
    }
}
