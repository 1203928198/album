package com.example.ht.ocr.service.impl;

import cn.hutool.json.JSONUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONArray;
import com.example.ht.ocr.service.TransferImageTextReader;
import com.example.ht.ocr.service.TransferImageContactCache;
import com.example.ht.ocr.service.ImageContactRules;
import com.example.ht.textregex.TextRegexConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestTemplate;
import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class TransferImageTextReaderImpl implements TransferImageTextReader {
 @Value("${rapidocr.enabled:false}") private boolean enabled;
 @Value("${rapidocr.base-url:http://127.0.0.1:18001}") private String baseUrl="http://127.0.0.1:18001";
 @Value("${rapidocr.ocr-path:/ocr}") private String ocrPath="/ocr";
 @Value("${rapidocr.qrcode-path:/qrcode}") private String qrcodePath="/qrcode";
 @Value("${rapidocr.connect-timeout-ms:5000}") private int connectTimeoutMs=5000;
 @Value("${rapidocr.read-timeout-ms:30000}") private int readTimeoutMs=30000;
 private final TransferImageContactCache contactCache;
 private final TextRegexConfigService textRegexConfigService;
 private final RestTemplate http=new RestTemplate();
 @PostConstruct public void init() {
  SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();
  factory.setConnectTimeout(connectTimeoutMs);factory.setReadTimeout(readTimeoutMs);http.setRequestFactory(factory);
 }
 @Override public String recognize(String imageUrl) {return recognizeBytes(download(imageUrl));}
 private byte[] download(String imageUrl) {
  if(!enabled)throw new IllegalStateException("转存图片RapidOCR未启用");
  byte[] bytes=http.getForObject(imageUrl,byte[].class);
  if(bytes==null || bytes.length==0)throw new IllegalStateException("转存图片内容为空");
  return bytes;
 }
 private String recognizeBytes(byte[] bytes) {
  JSONObject response=postImage(baseUrl,ocrPath,bytes);
  JSONArray words=response.getJSONArray("data");
  if(words==null)throw new IllegalStateException("RapidOCR返回缺少识别结果");
  StringBuilder text=new StringBuilder();
  for(Object word:words){String value=JSONUtil.parseObj(word).getStr("text","");if(!value.isEmpty()){if(text.length()>0)text.append(' ');text.append(value);}}
  return text.toString();
 }
 @Override public ImageResult inspect(String imageUrl) {
  ImageContactRules.Rules rules=textRegexConfigService.imageContactRules();
  ImageResult cached=contactCache.find(imageUrl,rules.getCachePrefix());if(cached!=null)return cached;
  byte[] bytes=download(imageUrl);
  JSONArray qr=postImage(baseUrl,qrcodePath,bytes).getJSONArray("data");
  if(qr==null)throw new IllegalStateException("RapidOCR返回缺少二维码识别结果");
  List<String> codes=new ArrayList<>();for(Object item:qr){String value=JSONUtil.parseObj(item).getStr("data","");if(!value.isEmpty())codes.add(value);}
  String text=codes.isEmpty()?recognizeBytes(bytes):null;
  ImageResult result=new ImageResult(text,!codes.isEmpty() || rules.hasContactText(text),codes);
  contactCache.put(imageUrl,result,rules.getCachePrefix());return result;
 }
 private JSONObject postImage(String origin,String path,byte[] bytes) {
  HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.MULTIPART_FORM_DATA);
  LinkedMultiValueMap<String,Object> form=new LinkedMultiValueMap<>();
  form.add("file",new ByteArrayResource(bytes){@Override public String getFilename(){return "image.jpg";}});
  return checked(http.postForObject(origin.replaceAll("/$","")+path,new HttpEntity<>(form,headers),String.class));
 }
 private JSONObject checked(String body) {
  JSONObject result=JSONUtil.parseObj(body);
  if(result.getInt("code",0)!=200)throw new IllegalStateException("RapidOCR识别返回失败: "+result.getInt("code",0));
  return result;
 }
}
