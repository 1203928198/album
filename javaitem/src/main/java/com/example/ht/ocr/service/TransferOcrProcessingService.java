package com.example.ht.ocr.service;
import com.example.ht.textregex.TextRegexConfigService;
import cn.hutool.json.*;
import com.example.ht.product.entity.Product;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;
@Service
@RequiredArgsConstructor
public class TransferOcrProcessingService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.textregex.CodeRecognitionService codeRecognitionService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private java.util.List<java.util.regex.Pattern> textPatterns(String group, java.util.List<java.util.regex.Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

 @org.springframework.beans.factory.annotation.Autowired(required = false)
 private BaseTransferStrategy baseTransferStrategy;
 private final JdbcTemplate jdbc;
 private final TransferImageTextReader imageReader;
 @org.springframework.beans.factory.annotation.Autowired
 private TransferDocumentUrlResolver documentUrlResolver;
 private static final List<Pattern> CONTACT=Arrays.asList(
  Pattern.compile("(?i)(?:微\\s*信\\s*号?|w\\s*x|v\\s*x|weixin|wechat)\\s*[:：=\\-—_\\s]*[a-z][a-z0-9_-]{5,19}"),
  Pattern.compile("(?i)(?:电\\s*话|手\\s*机\\s*号?|联\\s*系\\s*电\\s*话|phone|tel|whatsapp)\\s*[:：=\\-—_\\s]*(?:\\+?86[-\\s]?)?1[3-9]\\d{9}"),
  Pattern.compile("(?i)(?:Q\\s*Q\\s*号?|Q\\s*Q|企鹅)\\s*[:：=\\-—_\\s]*[1-9]\\d{4,11}"),
  Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)"));
 private BaseTransferStrategy priceStrategy() {
  if (baseTransferStrategy != null) return baseTransferStrategy;
  return new BaseTransferStrategy(null, textRegexConfigService);
 }
 public static boolean hasContactText(String text) {
  return ImageContactRules.hasContactText(text);
 }
 public Map<String,Boolean> settings(Long userId) {
  Map<String,Boolean> flags=new HashMap<>();
  jdbc.query("SELECT setting_key,setting_value FROM user_settings WHERE user_id=? AND setting_type='transfer'",rs->{flags.put(rs.getString(1),"true".equals(rs.getString(2)));},userId);
  flags.put("barcodeEnabled",false);flags.put("productCodeEnabled",false);
  // Existing global AI switches remain owned by /user/settings/ai.
  jdbc.query("SELECT setting_key,setting_value FROM user_settings WHERE user_id=? AND setting_type='ai' AND setting_key IN ('barcodeEnabled','productCodeEnabled')",rs->{flags.put(rs.getString(1),"true".equals(rs.getString(2)));},userId);
  return flags;
 }
 public void apply(Product source,Product target,Long userId,String productType) {
  validateType(productType);
  PreparedOcr policy=planImages(source,target,userId,true,true);
  applyPrepared(source,target,userId,productType,policy);
 }
 /** 自动转存先在写事务外完成网络识别；结果仅保存在本次调用的内存中。 */
 public PreparedOcr prepare(Product target,Long userId) {
  return prepare(target,target,userId,true,true);
 }
 /** 文案判断使用来源原文与文案正则；与文案是否需要屏蔽相互独立。 */
 public PreparedOcr planImages(Product source,Product target,Long userId,boolean imageList,boolean detailList) {
  Map<String,Boolean> flags=settings(userId);
  boolean enabled=Boolean.TRUE.equals(flags.get("hideContactImage"));
  boolean hit=false;
  if(enabled && (imageList || detailList) && source!=null && source.getDescription()!=null) {
   for(Pattern pattern:textPatterns("contactMask",CONTACT)) {
    if(pattern.matcher(source.getDescription()).find()) {hit=true;break;}
   }
  }
  PreparedOcr policy=new PreparedOcr(flags,enabled && imageList,enabled && detailList,hit);
  if(hit) clearSourceImages(target,policy);
  else {
   if(policy.imageList) hydrateDocumentImages(target, true);
   if(policy.detailList) hydrateDocumentImages(target, false);
  }
  return policy;
 }
 public PreparedOcr prepare(Product source,Product target,Long userId,boolean imageList,boolean detailList) {
  return prepare(target,planImages(source,target,userId,imageList,detailList));
 }
 public PreparedOcr prepare(Product target,PreparedOcr prepared) {
  if(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
   throw new IllegalStateException("转存OCR预处理必须在数据库事务外执行");
  }
  prepared.networkPrepared=true;
  if(!prepared.textContactHit) {
   List<String> images=new ArrayList<>();
   for(String json:Arrays.asList(prepared.imageList?target.getImageList():null,prepared.detailList?target.getDetailList():null)) {
    if(StringUtils.hasText(json)) images.addAll(JSONUtil.parseArray(json).toList(String.class));
   }
   for(String url:new LinkedHashSet<>(images)) {
    if(isVideoUrl(url)) continue;
    try {prepared.results.put(url,imageReader.inspect(url));}
    catch(RuntimeException error) {prepared.errors.put(url,error);}
   }
  }
  return prepared;
 }
 /** Only writable, non-short-circuited image fields need document URL resolution. */
 private void hydrateDocumentImages(Product target,boolean gallery) {
  String existing=gallery?target.getImageList():target.getDetailList();
  if(StringUtils.hasText(existing) && !JSONUtil.parseArray(existing).isEmpty()) return;
  String documents=gallery?target.getImageDocIds():target.getDetailDocIds();
  List<Long> ids=StringUtils.hasText(documents)?JSONUtil.parseArray(documents).toList(Long.class):new ArrayList<>();
  if(ids.isEmpty() && gallery && target.getMainImageDocId()!=null) ids.add(target.getMainImageDocId());
  if(ids.isEmpty()) return;
  Map<Long,String> resolved=documentUrlResolver.resolve(ids);
  List<String> urls=new ArrayList<>();
  for(Long id:ids) urls.add(resolved.get(id));
  if(gallery) {target.setImageList(JSONUtil.toJsonStr(urls));target.setImageDocIds(JSONUtil.toJsonStr(ids));}
  else target.setDetailList(JSONUtil.toJsonStr(urls));
 }
 private static boolean isVideoUrl(String url) {
  if(!StringUtils.hasText(url)) return false;
  String path=url.split("\\?",2)[0].toLowerCase(Locale.ROOT);
  return path.endsWith(".mp4") || path.endsWith(".mov") || path.endsWith(".m4v")
   || path.endsWith(".avi") || path.endsWith(".mkv") || path.endsWith(".webm")
   || path.endsWith(".wmv") || path.endsWith(".3gp") || path.endsWith(".m3u8");
 }
 private void clearSourceImages(Product target,PreparedOcr policy) {
  if(policy.imageList) {target.setImageList("[]");target.setImageDocIds("[]");target.setMainImage(null);target.setMainImageDocId(null);}
  if(policy.detailList) {target.setDetailList("[]");target.setDetailDocIds("[]");}
 }
 public void applyPrepared(Product source,Product target,Long userId,String productType,PreparedOcr prepared) {
  Objects.requireNonNull(prepared,"OCR预处理结果不能为空");
  apply(source,target,userId,productType,prepared.flags,prepared);
 }
 public static final class PreparedOcr {
  private final Map<String,Boolean> flags;
  private final Map<String,TransferImageTextReader.ImageResult> results=new HashMap<>();
  private final Map<String,RuntimeException> errors=new HashMap<>();
  private final boolean imageList,detailList,textContactHit;
  private boolean networkPrepared;
  private PreparedOcr(Map<String,Boolean> flags,boolean imageList,boolean detailList,boolean textContactHit) {
   this.flags=new HashMap<>(flags);this.imageList=imageList;this.detailList=detailList;this.textContactHit=textContactHit;
  }
  private TransferImageTextReader.ImageResult inspect(String url) {
   if(errors.containsKey(url)) throw errors.get(url);
   if(!results.containsKey(url)) throw new IllegalStateException("缺少图片OCR预处理结果");
   return results.get(url);
  }
 }
 private void apply(Product source,Product target,Long userId,String productType,Map<String,Boolean> flags,PreparedOcr prepared) {
  validateType(productType);
  if (flags.values().stream().noneMatch(Boolean.TRUE::equals)) return;
  String description=target.getDescription()==null?"":target.getDescription();
  if (Boolean.TRUE.equals(flags.get("barcodeEnabled")) && !StringUtils.hasText(target.getBarcode())) {
   target.setBarcode(extractBarcodeFromText(description));
  }
  if (Boolean.TRUE.equals(flags.get("productCodeEnabled")) && !StringUtils.hasText(target.getProductCode())) {
   target.setProductCode(extractProductCodeFromText(description));
  }
  if(Boolean.TRUE.equals(flags.get("autoFillPrice"))) {
   String original=source.getDescription()==null?"":source.getDescription();
   BigDecimal value=priceStrategy().extractPriceFromDescription(original);
   if(target.getPriceNum()==null && (target.getPrice()==null || target.getPrice().trim().isEmpty()) && value!=null) {target.setPrice(value.toPlainString());target.setPriceNum(value);}
   textRecord(source,target,userId,productType,"desc_price_extract",original,target.getPrice());
  }
  if(Boolean.TRUE.equals(flags.get("hideContact"))) {
   String before=description;for(Pattern p:textPatterns("contactMask", CONTACT)) description=p.matcher(description).replaceAll("");
   textRecord(source,target,userId,productType,"desc_contact_mask",before,description);
  }
  if(Boolean.TRUE.equals(flags.get("hideDescPrice"))) {
   String before=description;for(Pattern p:textPatterns("priceMask", BaseTransferStrategy.removeOfficialPricePatterns)) description=p.matcher(description).replaceAll("");
   textRecord(source,target,userId,productType,"desc_price_mask",before,description);
  }
  target.setDescription(description);
  if(Boolean.TRUE.equals(flags.get("hideContactImage")) && !prepared.textContactHit && (prepared.imageList || prepared.detailList)) {
   Long taskId=task(source,target,userId,productType,"image_contact_mask","pending",null);
   boolean[] failed={false};Map<String,Boolean> hits=new HashMap<>();
   if(prepared.imageList) {
    String original=target.getImageList();
    target.setImageList(filterImages(original,source,target,userId,productType,hits,failed,taskId,prepared));
    if(hasImageHit(original,hits)) {
     target.setImageDocIds(filterDocumentIds(original,target.getImageDocIds(),hits));
     List<String> kept=JSONUtil.parseArray(target.getImageList()).toList(String.class);
     int cover=-1;
     for(int i=0;i<kept.size();i++) if(!isVideoUrl(kept.get(i))) {cover=i;break;}
     target.setMainImage(cover<0?null:kept.get(cover));
     JSONArray ids=JSONUtil.parseArray(target.getImageDocIds());
     target.setMainImageDocId(cover<0||cover>=ids.size()?null:ids.getLong(cover));
    }
   }
   if(prepared.detailList) {
    String original=target.getDetailList();
    target.setDetailList(filterImages(original,source,target,userId,productType,hits,failed,taskId,prepared));
    if(hasImageHit(original,hits)) target.setDetailDocIds(filterDocumentIds(original,target.getDetailDocIds(),hits));
   }
   jdbc.update("UPDATE ocr_task SET ocr_status=?,fail_reason=?,update_time=NOW() WHERE id=? AND user_id=? AND product_id=? AND product_type=? AND ocr_type='image_contact_mask' AND ocr_status='pending'",
    failed[0]?"failed":"recognized",failed[0]?"部分图片OCR失败，未确认图片保留，详见识别记录":null,taskId,userId,target.getId(),productType);
  }
 }
 private boolean hasImageHit(String images,Map<String,Boolean> hits) {
  if(!StringUtils.hasText(images))return false;
  for(String url:JSONUtil.parseArray(images).toList(String.class))if(Boolean.TRUE.equals(hits.get(url)))return true;
  return false;
 }
 /** 只移除命中图片对应的文档ID；缺少可靠位置关系时不猜测关联。 */
 private String filterDocumentIds(String images,String documents,Map<String,Boolean> hits) {
  List<String> urls=JSONUtil.parseArray(images).toList(String.class);
  JSONArray ids=StringUtils.hasText(documents)?JSONUtil.parseArray(documents):new JSONArray();
  List<Object> kept=new ArrayList<>();
  for(int i=0;i<urls.size();i++)if(!Boolean.TRUE.equals(hits.get(urls.get(i))))kept.add(ids.size()==urls.size()?ids.get(i):null);
  return JSONUtil.toJsonStr(kept);
 }
 private void validateType(String productType) {
  if(!"batch_transfer".equals(productType) && !"auto_transfer".equals(productType) && !"single_transfer".equals(productType)) throw new IllegalArgumentException("非法转存OCR来源");
 }
 private String filterImages(String json,Product source,Product target,Long userId,String type,Map<String,Boolean> hits,boolean[] failed,Long taskId,PreparedOcr prepared) {
  if(json==null || json.trim().isEmpty()) return json;
  List<String> kept=new ArrayList<>();
  for(String url:JSONUtil.parseArray(json).toList(String.class)) {
   if(isVideoUrl(url)) {kept.add(url);continue;}
   if(hits.containsKey(url)) {if(!hits.get(url)) kept.add(url);continue;}
   try {
    TransferImageTextReader.ImageResult inspection=prepared.networkPrepared?prepared.inspect(url):imageReader.inspect(url);String text=inspection.getText();boolean hit=inspection.isHitContact();
    hits.put(url,hit);record(target,userId,type,"image_contact_mask","recognized",url,text,new JSONObject().set("hitContact",hit).set("qrData",inspection.getQrData()).set("fromCache",inspection.isFromCache()).toString(),null,hit?1:0,0,taskId);
    if(!hit) kept.add(url);
   } catch(RuntimeException error) {
    failed[0]=true;hits.put(url,false);kept.add(url);record(target,userId,type,"image_contact_mask","failed",url,null,null,"图片OCR调用失败: "+error.getClass().getSimpleName(),0,0,taskId);
   }
  }
  return JSONUtil.toJsonStr(kept);
 }
 private void textRecord(Product source,Product target,Long userId,String type,String ocrType,String before,String after) {
  Long taskId=task(source,target,userId,type,ocrType,"recognized",null);
  record(target,userId,type,ocrType,"recognized",null,before,JSONUtil.toJsonStr(Collections.singletonMap("result",after)),null,
   "desc_contact_mask".equals(ocrType)&&!Objects.equals(before,after)?1:0,"desc_price_mask".equals(ocrType)&&!Objects.equals(before,after)?1:0,taskId);
 }
 private String sourceCover(Product source) {
  if(StringUtils.hasText(source.getMainImage())) return source.getMainImage();
  if(!StringUtils.hasText(source.getImageList())) return null;
  return JSONUtil.parseArray(source.getImageList()).toList(String.class).stream()
   .filter(StringUtils::hasText).findFirst().orElse(null);
 }
 private Long task(Product source,Product target,Long userId,String type,String ocrType,String status,String error) {
  org.springframework.jdbc.support.GeneratedKeyHolder key=new org.springframework.jdbc.support.GeneratedKeyHolder();
  jdbc.update(connection->{java.sql.PreparedStatement stmt=connection.prepareStatement("INSERT INTO ocr_task (user_id,product_id,product_old_id,product_name,product_description,product_cover_image,product_type,ocr_type,ocr_status,fail_reason,create_time,update_time) VALUES (?,?,?,?,?,?,?,?,?,?,NOW(),NOW())",java.sql.Statement.RETURN_GENERATED_KEYS);
   Object[] values={userId,target.getId(),String.valueOf(source.getId()),target.getName(),source.getDescription(),sourceCover(source),type,ocrType,status,error};
   for(int i=0;i<values.length;i++) stmt.setObject(i+1,values[i]);return stmt;},key);
  if(key.getKey()==null) throw new IllegalStateException("转存OCR任务登记失败");return key.getKey().longValue();
 }
 private void record(Product target,Long userId,String type,String ocrType,String status,String image,String text,String result,String error,int contact,int price,Long taskId) {
  JSONObject payload=result==null?new JSONObject():JSONUtil.parseObj(result);payload.set("taskId",taskId);result=payload.toString();
  jdbc.update("INSERT INTO ocr_record (user_id,product_id,product_type,ocr_type,ocr_status,source_image_url,source_text,ocr_result_json,ocr_error_msg,hit_contact,hit_price,recognize_time,create_time,update_time) VALUES (?,?,?,?,?,?,?,?,?,?,?,NOW(),NOW(),NOW())",
   userId,target.getId(),type,ocrType,status,image,text,result,error,contact,price);
 }
    private String extractBarcodeFromText(String text) {
        if (codeRecognitionService != null) return codeRecognitionService.extract("barcode", text);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        // 匹配"条形码"、"条码"、"EAN"、"UPC"等关键词后的数字
        java.util.regex.Pattern[] patterns = {
            java.util.regex.Pattern.compile("(?:条形码|条码|barcode|EAN|UPC)[：:＝=\\s]*([0-9]{8,13})"),
            java.util.regex.Pattern.compile("(?i)(?:bar\\s*code)[：:＝=\\s]*([0-9]{8,13})")
        };
        for (java.util.regex.Pattern p : patterns) {
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }

    /**
     * 从文案中提取货号
     */
    private String extractProductCodeFromText(String text) {
        if (codeRecognitionService != null) return codeRecognitionService.extract("productCode", text);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        // 匹配"货号"、"款号"、"编号"、"型号"、"article"等关键词后的编码
        java.util.regex.Pattern[] patterns = {
            java.util.regex.Pattern.compile("(?:货号|款号|编号|型号|商品编码|article)[：:＝=\\s]*([A-Za-z0-9_\\-]{3,30})"),
            java.util.regex.Pattern.compile("(?i)(?:item\\s*(?:no|number|code)|sku|style\\s*(?:no|number))[：:＝=\\s]*([A-Za-z0-9_\\-]{3,30})")
        };
        for (java.util.regex.Pattern p : patterns) {
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }
}
