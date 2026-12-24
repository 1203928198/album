package com.example.ht.util;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.Result;
import com.example.ht.dto.merchant.BaseMerchantRegistrationRequest;
import com.example.ht.dto.merchant.EnterpriseMerchantRequest;
import com.example.ht.dto.merchant.IndividualMerchantRequest;
import com.huifu.bspay.sdk.opps.client.BasePayClient;
import com.huifu.bspay.sdk.opps.core.exception.BasePayException;
import com.huifu.bspay.sdk.opps.core.request.*;
import com.example.ht.onboard.dto.MerchantBusiOpenRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 汇付支付工具类
 * 只在配置了mer.sysId时启用
 */
@Component
@ConditionalOnProperty(prefix = "mer", name = "sysId")
@Slf4j
public class MerUtil {

    private static String PRIVATE_KEY_BASE64;
    private static String PUBLIC_KEY_BASE64;
    private static com.example.ht.newdata.service.SystemConfigService systemConfigService;
    private static com.example.ht.service.FeeRateConfigService feeRateConfigService;

    @Value("${mer.rsaPrivateKey}")
    public void setPrivateKeyBase64(String privateKeyBase64) {
        PRIVATE_KEY_BASE64 = privateKeyBase64;
    }

    @Value("${mer.rsaPublicKey}")
    public void setPublicKeyBase64(String publicKeyBase64) {
        PUBLIC_KEY_BASE64 = publicKeyBase64;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public void setSystemConfigService(com.example.ht.newdata.service.SystemConfigService service) {
        MerUtil.systemConfigService = service;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setFeeRateConfigService(com.example.ht.service.FeeRateConfigService service) {
        MerUtil.feeRateConfigService = service;
    }

    /**
     * 根据商户类型和结算周期获取结算费率（从数据库）
     */
    private static String getSettleFeeRateFromDB(String merchantType, String settleCycle) {
        if (feeRateConfigService == null) {
            log.warn("[费率配置] Service未注入，使用默认费率");
            return "T1".equals(settleCycle) ? "0.00" : "0.05";
        }
        return feeRateConfigService.getSettleFeeRate(merchantType, settleCycle);
    }

    /**
     * 根据商户类型和取现类型获取取现费率（从数据库）
     */
    private static String getCashFeeRateFromDB(String merchantType, String cashType) {
        if (feeRateConfigService == null) {
            log.warn("[费率配置] Service未注入，使用默认费率");
            if ("T1".equals(cashType)) return "0.00";
            if ("D0".equals(cashType) || "DM".equals(cashType)) return "0.10";
            return "0.05";
        }
        return feeRateConfigService.getCashFeeRate(merchantType, cashType);
    }

    /**
     * RSA私钥签名：签名方式SHA256WithRSA
     * @param data 待签名字符串
     * @return 签名byte[]
     * @throws Exception
     */
    public static String sign(String data) {
        // Base64 --> Key
        try {
            byte[] bytes = Base64.getDecoder().decode(PRIVATE_KEY_BASE64);
            PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(bytes);
            KeyFactory keyFactory;
            keyFactory = KeyFactory.getInstance("RSA");
            PrivateKey privateKey = keyFactory.generatePrivate(keySpec);
            // Sign
            Signature signature = Signature.getInstance("SHA256WithRSA");
            signature.initSign(privateKey);
            signature.update(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (Exception e) {
            return null;
        }
    }

    public static String sign(Object obj) {
        return sign(JSONObject.toJSONString(JSONObject.parseObject(JSONObject.toJSONString(obj), TreeMap.class)));
    }

    /**
     * 使用汇付RSA公钥验签
     * @param data 待签名字符串
     * @param publicKeyBase64 公钥（Base64编码）
     * @return 验签结果
     * @throws Exception
     */
    public static boolean verify(String data, String publicKeyBase64, String sign) {
        // Base64 --> Key
        try {
            byte[] bytes = Base64.getDecoder().decode(publicKeyBase64);
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(bytes);
            KeyFactory keyFactory;
            keyFactory = KeyFactory.getInstance("RSA");
            PublicKey publicKey = keyFactory.generatePublic(keySpec);
            // verify
            Signature signature = Signature.getInstance("SHA256WithRSA");
            signature.initVerify(publicKey);
            signature.update(data.getBytes("UTF-8"));
            return signature.verify(Base64.getDecoder().decode(sign));
        } catch (Exception e) {
            log.error("Exception", e);
            return false;
        }

    }

    /**
     * 使用默认配置的汇付公钥验签
     * @param data 待验签字符串
     * @param sign 签名
     * @return 验签结果
     */
    public static boolean verify(String data, String sign) {
        if (StrUtil.isBlank(PUBLIC_KEY_BASE64)) {
            log.error("汇付公钥未配置");
            return false;
        }
        return verify(data, PUBLIC_KEY_BASE64, sign);
    }

    public static Map<String, Object> supplementaryPicture(String url, String type) {
        V2SupplementaryPictureRequest request = new V2SupplementaryPictureRequest();
        request.setReqSeqId(RandomUtil.randomString(32));
        request.setReqDate(DateUtil.format(DateUtil.date(), "yyyyMMdd"));
        request.setFileType(type);
//        request.setExtendInfo(Map.of("file_url", url));
        try {
            return BasePayClient.upload(request, getFileByUrl(url));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("supplementaryPicture Exception：", e);
            return null;
        }
    }

    private static File getFileByUrl(String url) {
        // 1. 识别本项目的图片URL，直接从文件系统读取（避免HTTP下载导致图片失真）
        //    URL格式: http://xxx/api/files/pictures/2026/01/29/xxx.jpg
        //    实际路径: {uploadPath}/pictures/2026/01/29/xxx.jpg
        if (StrUtil.isNotBlank(url) && url.contains("/api/files/")) {
            try {
                // 提取 /api/files/ 后面的相对路径
                int index = url.indexOf("/api/files/");
                String relativePath = url.substring(index + "/api/files".length()); // 保留开头的 /

                // 获取上传目录（优先从系统属性获取，否则使用默认值）
                String uploadPath = System.getProperty("file.upload.path");
                if (StrUtil.isBlank(uploadPath)) {
                    // 默认使用项目目录下的 uploads 文件夹
                    uploadPath = System.getProperty("user.dir") + "/uploads";
                }

                // 拼接完整文件路径
                Path filePath = Paths.get(uploadPath + relativePath);
                File file = filePath.toFile();

                if (file.exists() && file.isFile()) {
                    log.info("从本地文件系统读取图片: {}", filePath);
                    return file;
                } else {
                    log.warn("本地文件不存在，降级为HTTP下载: url={}, localPath={}", url, filePath);
                }
            } catch (Exception e) {
                log.warn("解析本地文件路径失败，降级为HTTP下载: url={}, error={}", url, e.getMessage());
            }
        }

        // 2. 其他 http/https URL，通过HTTP下载
        if (StrUtil.startWith(url, "http")) {
            // 从URL提取文件扩展名（汇付API根据扩展名校验图片格式）
            String suffix = ".jpg";
            try {
                String path = new java.net.URL(url).getPath();
                int dotIndex = path.lastIndexOf('.');
                if (dotIndex > 0) {
                    suffix = path.substring(dotIndex);
                }
            } catch (Exception e) {
                log.warn("解析URL扩展名失败，使用默认.jpg: url={}", url);
            }
            return HttpUtil.downloadFileFromUrl(url, FileUtil.createTempFile(suffix, true));
        }

        // 3. /uploads 开头的相对路径，直接读取本地文件
        if (StrUtil.startWith(url, "/uploads")) {
            String dir = System.getProperty("user.dir") + "/";
            Path path = Paths.get(dir + url);
            return path.toFile();
        }

        // 4. 本地绝对路径（如 /Users/xxx/... 或 /data/xxx/...），直接读取
        if (StrUtil.startWith(url, "/") && !StrUtil.startWith(url, "/uploads")) {
            File file = new File(url);
            if (file.exists() && file.isFile()) {
                log.info("从本地绝对路径读取文件: {}", url);
                return file;
            } else {
                log.warn("本地文件不存在: {}", url);
            }
        }

        return null;
    }

    public static String setPic(String url, String type) {
        log.info("{} : {}", url, type);

        Map<String, Object> objectMap = supplementaryPicture(url, type);
        if (objectMap == null) {
            throw new RuntimeException("上传图片失败！");
        }
        log.info("{} : {}", objectMap, objectMap.get("result_code"));
        JSONObject data = JSONObject.parseObject(JSONObject.toJSONString(objectMap)).getJSONObject("data").getJSONObject("data");
        if (StrUtil.equals("00000000", data.getString("resp_code"))) {
            return data.getString("file_id");
        }
        return null;
    }

    /**
     * 个体商户进件
     *
     * @param individualMerchantRequest 个体商户进件参数
     * @return 结果
     */
    public static Result<String> merchantBasicdataIndv(BaseMerchantRegistrationRequest individualMerchantRequest) {
        try {
            // ========== 临时测试：注释掉实际API调用，返回模拟数据 ==========
//            log.info("个人进件测试模式 - 不调用汇付API，返回模拟数据");
            log.info("请求参数: {}", JSONObject.toJSONString(individualMerchantRequest));

//            // 返回模拟数据
//            String mockResponse = "{\"data\":{\"apply_no\":\"2026012876337352\",\"huifu_id\":\"6666000188858218\",\"resp_code\":\"90000000\",\"resp_desc\":\"审核中\"},\"sign\":\"HbUiuaXFCB0jjeKBoW3XVyq0LMfqp6td4DaETPFNX2SBFf5+dOzeXN2uzVI1rlEJEDlQM0Z6pH386Sq4tzlPDLWSiQvIn2U9VRrc+HAadgupaeK0XV7di1SLa1TBORGN9YqOzbJpc4hZc7tPtPCKPD7r3wNMRbRJVoQEYdrYyvyrtf5D4lwUavxYw8B48WyRsP7wPVCEIrm206O1Jz3S2yuCA7PcuFI13mU2JVIgLU8db9dO+/gXy9k4yV31D6AFGkoRVsLqXFacxHbh+c1GvsY+OJtlwnWLB1ivKdS7+IgJtYSlt3xFMNv6CLGBD+FhRzmAJTc92Kuiw7TretQ14w==\"}";
//            return Result.success(mockResponse);


            V2MerchantBasicdataIndvRequest request = BeanUtil.copyProperties(individualMerchantRequest, V2MerchantBasicdataIndvRequest.class);

            // 个人商户图片上传（文件类型参考汇付API文档）
            // 必填图片
            request.setSettleCardFrontPic(setPic(individualMerchantRequest.getSettleCardFrontPic(), "F13"));    // 银行卡正面
            request.setLegalCertFrontPic(setPic(individualMerchantRequest.getLegalCertFrontPic(), "F40"));      // 负责人身份证人像面
            request.setLegalCertBackPic(setPic(individualMerchantRequest.getLegalCertBackPic(), "F41"));        // 负责人身份证国徽面
            request.setStoreHeaderPic(setPic(individualMerchantRequest.getStoreHeaderPic(), "F22"));            // 店铺门头照
            request.setStoreIndoorPic(setPic(individualMerchantRequest.getStoreIndoorPic(), "F24"));            // 店铺内景照
            request.setStoreCashierDeskPic(setPic(individualMerchantRequest.getStoreCashierDeskPic(), "F105")); // 收银台照

            Map<String, Object> extendInfos = request.getExtendInfos();

            // ========== 结算配置（已注释 - 进件时不传 settle_config） ==========
            // 【恢复说明】取消下面的注释即可恢复
            /*
            String settleConfigJson;
            if (individualMerchantRequest.getSettleConfig() == null || individualMerchantRequest.getSettleConfig().isEmpty()) {
                Map<String, Object> defaultSettleConfig = new HashMap<>();
                defaultSettleConfig.put("settle_cycle", "D1");
                defaultSettleConfig.put("settle_pattern", "P0");
                defaultSettleConfig.put("settle_batch_no", "100");
                defaultSettleConfig.put("out_settle_flag", "2");
                defaultSettleConfig.put("is_priority_receipt", "N");
                defaultSettleConfig.put("fixed_ratio", getSettleFeeRateFromDB("PERSONAL", "D1"));
                defaultSettleConfig.put("constant_amt", "0.00");
                settleConfigJson = JSONObject.toJSONString(defaultSettleConfig);
                log.info("[个人进件] settle_config 使用默认值: {}", settleConfigJson);
            } else {
                Map<String, Object> config = new HashMap<>(individualMerchantRequest.getSettleConfig());
                String settleCycle = (String) config.getOrDefault("settle_cycle", "D1");
                String feeRate = getSettleFeeRateFromDB("PERSONAL", settleCycle);
                config.put("fixed_ratio", feeRate);
                config.putIfAbsent("constant_amt", "0.00");
                settleConfigJson = JSONObject.toJSONString(config);
                log.info("[个人进件] settle_config 周期={}, 费率={}", settleCycle, feeRate);
            }
            extendInfos.put("settle_config", settleConfigJson);
            */
            log.info("[个人进件] settle_config 已禁用，不传给汇付");

            // ========== 取现配置（从数据库获取费率） ==========
            String cashConfigJson;
            if (individualMerchantRequest.getCashConfig() == null || individualMerchantRequest.getCashConfig().isEmpty()) {
                List<Map<String, Object>> defaultCashConfig = new ArrayList<>();
                Map<String, Object> cashItem = new HashMap<>();
                cashItem.put("cash_type", "D1");
                cashItem.put("fix_amt", "0.00");
                cashItem.put("fee_rate", getCashFeeRateFromDB("PERSONAL", "D1"));
                cashItem.put("out_fee_flag", "2");
                cashItem.put("is_priority_receipt", "N");
                defaultCashConfig.add(cashItem);
                cashConfigJson = JSONObject.toJSONString(defaultCashConfig);
                log.info("[个人进件] cash_config 使用默认值: {}", cashConfigJson);
            } else {
                List<Map<String, Object>> configList = individualMerchantRequest.getCashConfig();
                for (Map<String, Object> item : configList) {
                    String cashType = (String) item.getOrDefault("cash_type", "D1");
                    String feeRate = getCashFeeRateFromDB("PERSONAL", cashType);
                    item.put("fee_rate", feeRate);
                    item.putIfAbsent("fix_amt", "0.00");
                    log.info("[个人进件] cash_config 类型={}, 费率={}", cashType, feeRate);
                }
                cashConfigJson = JSONObject.toJSONString(configList);
            }
            extendInfos.put("cash_config", cashConfigJson);

            // ========== 异步通知地址 ==========
            if (StrUtil.isBlank(individualMerchantRequest.getAsyncReturnUrl()) && systemConfigService != null) {
                individualMerchantRequest.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");
            }
            if (StrUtil.isNotBlank(individualMerchantRequest.getAsyncReturnUrl())) {
                extendInfos.put("async_return_url", individualMerchantRequest.getAsyncReturnUrl());
                log.info("设置异步通知地址: {}", individualMerchantRequest.getAsyncReturnUrl());
            }

            extendInfos.put("sign", sign(request));

            Map<String, Object> response = BasePayClient.request(request);
            log.info("{} : {}", response, response.get("result_code"));
            String respCode = StrUtil.toString(response.get("resp_code"));
            // 00000000=成功，90000000=审核中，都算正常
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode))
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            return Result.success(JSONObject.toJSONString(response));

        } catch (Exception e) {
            log.error("merchantBasicdataIndv Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 企业/个体户 商户进件
     *
     * @param individualMerchantRequest 进件参数
     * @return 结果
     */
    public static Result<String> merchantBasicdataEnt(BaseMerchantRegistrationRequest individualMerchantRequest) {
        try {
            V2MerchantBasicdataEntRequest request = BeanUtil.copyProperties(individualMerchantRequest, V2MerchantBasicdataEntRequest.class);
//            request.setCardInfo(JSONObject.toJSONString(individualMerchantRequest.getCardInfo()));
            // 企业商户图片上传（文件类型参考汇付API文档）
            // 必填图片
            request.setLicensePic(setPic(request.getLicensePic(), "F07"));           // 营业执照
            request.setSettleCardFrontPic(setPic(request.getSettleCardFrontPic(), "F13")); // 银行卡正面
            request.setLegalCertFrontPic(setPic(request.getLegalCertFrontPic(), "F02"));   // 企业法人身份证人像面
            request.setLegalCertBackPic(setPic(request.getLegalCertBackPic(), "F03"));     // 企业法人身份证国徽面
            request.setStoreHeaderPic(setPic(request.getStoreHeaderPic(), "F22"));         // 店铺门头照
            request.setStoreIndoorPic(setPic(request.getStoreIndoorPic(), "F24"));         // 店铺内景照
            request.setStoreCashierDeskPic(setPic(request.getStoreCashierDeskPic(), "F105")); // 收银台照
            // 条件必填图片（有值时才上传）
            if (StrUtil.isNotBlank(request.getRegAcctPic())) {
                request.setRegAcctPic(setPic(request.getRegAcctPic(), "F08"));             // 开户许可证（对公必填）
            }
            if (StrUtil.isNotBlank(request.getSettleCertFrontPic())) {
                request.setSettleCertFrontPic(setPic(request.getSettleCertFrontPic(), "F55")); // 持卡人身份证人像面（对私必填）
            }
            if (StrUtil.isNotBlank(request.getSettleCertBackPic())) {
                request.setSettleCertBackPic(setPic(request.getSettleCertBackPic(), "F56"));   // 持卡人身份证国徽面（对私必填）
            }
            if (StrUtil.isNotBlank(request.getAuthEntrustPic())) {
                request.setAuthEntrustPic(setPic(request.getAuthEntrustPic(), "F15"));     // 授权委托书（对私非法人/对公非同名）
            }

            Map<String, Object> extendInfos = request.getExtendInfos();

            // ========== 结算配置处理（已注释 - 进件时不传 settle_config） ==========
            // 【恢复说明】取消下面的注释即可恢复
            /*
            String settleConfigJson;
            Map<String, Object> settleConfig;
            if (individualMerchantRequest.getSettleConfig() == null || individualMerchantRequest.getSettleConfig().isEmpty()) {
                // 前端未传结算配置，使用默认值
                settleConfig = new HashMap<>();
                settleConfig.put("settle_cycle", "D1");           // 下个自然日到账
                settleConfig.put("settle_pattern", "P0");         // 批次结算
                settleConfig.put("settle_batch_no", "100");       // 1点余额结算批次
                settleConfig.put("out_settle_flag", "2");         // 内扣
                settleConfig.put("is_priority_receipt", "N");     // 不优先到账
            } else {
                // 前端已传结算配置
                settleConfig = new HashMap<>(individualMerchantRequest.getSettleConfig());
            }
            // 强制使用数据库费率（覆盖前端传入值）
            String settleCycle = StrUtil.toString(settleConfig.getOrDefault("settle_cycle", "D1"));
            String dbSettleFeeRate = getSettleFeeRateFromDB("ENTERPRISE", settleCycle);
            settleConfig.put("fixed_ratio", dbSettleFeeRate);
            settleConfig.put("constant_amt", "0.00");
            settleConfigJson = JSONObject.toJSONString(settleConfig);
            log.info("企业进件 settle_config（费率来自数据库）: cycle={}, feeRate={}", settleCycle, dbSettleFeeRate);
            extendInfos.put("settle_config", settleConfigJson);
            */
            log.info("[企业进件] settle_config 已禁用，不传给汇付");

            // ========== 取现配置处理（使用数据库费率） ==========
            String cashConfigJson;
            List<Map<String, Object>> cashConfigList;
            if (individualMerchantRequest.getCashConfig() == null || individualMerchantRequest.getCashConfig().isEmpty()) {
                // 前端未传取现配置，使用默认值
                cashConfigList = new ArrayList<>();
                Map<String, Object> cashItem = new HashMap<>();
                cashItem.put("cash_type", "D1");              // 下个自然日到账
                cashItem.put("fix_amt", "0.00");              // 不收固定手续费
                cashItem.put("out_fee_flag", "2");            // 内扣
                cashItem.put("is_priority_receipt", "N");     // 不优先到账
                // 使用数据库费率
                cashItem.put("fee_rate", getCashFeeRateFromDB("ENTERPRISE", "D1"));
                cashConfigList.add(cashItem);
            } else {
                // 前端已传取现配置，强制覆盖费率
                cashConfigList = new ArrayList<>();
                for (Map<String, Object> item : individualMerchantRequest.getCashConfig()) {
                    Map<String, Object> cashItem = new HashMap<>(item);
                    String cashType = StrUtil.toString(cashItem.getOrDefault("cash_type", "D1"));
                    String dbCashFeeRate = getCashFeeRateFromDB("ENTERPRISE", cashType);
                    cashItem.put("fee_rate", dbCashFeeRate);
                    cashItem.put("fix_amt", "0.00");
                    cashConfigList.add(cashItem);
                    log.info("企业进件 cash_config（费率来自数据库）: cashType={}, feeRate={}", cashType, dbCashFeeRate);
                }
            }
            cashConfigJson = JSONObject.toJSONString(cashConfigList);
            extendInfos.put("cash_config", cashConfigJson);

            // ========== 异步通知地址 ==========
            if (StrUtil.isBlank(individualMerchantRequest.getAsyncReturnUrl()) && systemConfigService != null) {
                individualMerchantRequest.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");
            }
            if (StrUtil.isNotBlank(individualMerchantRequest.getAsyncReturnUrl())) {
                extendInfos.put("async_return_url", individualMerchantRequest.getAsyncReturnUrl());
                log.info("企业进件设置异步通知地址: {}", individualMerchantRequest.getAsyncReturnUrl());
            }

            Map<String, Object> response = BasePayClient.request(request);
            log.info("{} : {}", response, response.get("result_code"));
            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("merchantBasicdataInde Exception：", e);
            return Result.error(e.getMessage());
        }
    }


    /**
     * 商户业务开通
     *
     * @param busiOpenRequest 商户业务开通参数
     * @return 结果
     */
    public static Result<String> merchantBusiOpen(MerchantBusiOpenRequest busiOpenRequest) {
        try {
            V2MerchantBusiOpenRequest request = BeanUtil.copyProperties(busiOpenRequest, V2MerchantBusiOpenRequest.class);

            Map<String, Object> extendInfos = new HashMap<>();

            // 微信配置
            if (StrUtil.isNotBlank(busiOpenRequest.getWxConfList())) {
                extendInfos.put("wx_conf_list", busiOpenRequest.getWxConfList());
            }

            // 支付宝配置
            if (StrUtil.isNotBlank(busiOpenRequest.getAliConfList())) {
                extendInfos.put("ali_conf_list", busiOpenRequest.getAliConfList());
            }

            // 银联二维码配置
            if (StrUtil.isNotBlank(busiOpenRequest.getUnionConfList())) {
                extendInfos.put("union_conf_list", busiOpenRequest.getUnionConfList());
            }

            // 银行卡配置
            if (StrUtil.isNotBlank(busiOpenRequest.getBankCardConf())) {
                extendInfos.put("bank_card_conf", busiOpenRequest.getBankCardConf());
            }

            // 签约人信息
            if (StrUtil.isNotBlank(busiOpenRequest.getSignUserInfo())) {
                extendInfos.put("sign_user_info", busiOpenRequest.getSignUserInfo());
            }

            // 商户简称
            if (StrUtil.isNotBlank(busiOpenRequest.getShortName())) {
                extendInfos.put("short_name", busiOpenRequest.getShortName());
            }

            // 延迟入账
            if (StrUtil.isNotBlank(busiOpenRequest.getDelayFlag())) {
                extendInfos.put("delay_flag", busiOpenRequest.getDelayFlag());
            }
            if (StrUtil.isNotBlank(busiOpenRequest.getForcedDelayFlag())) {
                extendInfos.put("forced_delay_flag", busiOpenRequest.getForcedDelayFlag());
            }

            // 退款配置
            if (StrUtil.isNotBlank(busiOpenRequest.getOnlineRefund())) {
                extendInfos.put("online_refund", busiOpenRequest.getOnlineRefund());
            }
            if (StrUtil.isNotBlank(busiOpenRequest.getPlatformRefund())) {
                extendInfos.put("platform_refund", busiOpenRequest.getPlatformRefund());
            }

            // 异步通知地址
            if (StrUtil.isNotBlank(busiOpenRequest.getAsyncReturnUrl())) {
                extendInfos.put("async_return_url", busiOpenRequest.getAsyncReturnUrl());
            }
            if (StrUtil.isNotBlank(busiOpenRequest.getBusiAsyncReturnUrl())) {
                extendInfos.put("busi_async_return_url", busiOpenRequest.getBusiAsyncReturnUrl());
            }

            // 分账配置
            if (StrUtil.isNotBlank(busiOpenRequest.getSplitConfInfo())) {
                extendInfos.put("split_conf_info", busiOpenRequest.getSplitConfInfo());
            }

            // 余额支付配置
            if (StrUtil.isNotBlank(busiOpenRequest.getBalancePayConfig())) {
                extendInfos.put("balance_pay_config", busiOpenRequest.getBalancePayConfig());
            }

            // 手续费外扣配置
            if (StrUtil.isNotBlank(busiOpenRequest.getOutFeeFlag())) {
                extendInfos.put("out_fee_flag", busiOpenRequest.getOutFeeFlag());
            }
            if (StrUtil.isNotBlank(busiOpenRequest.getOutFeeHuifuid())) {
                extendInfos.put("out_fee_huifuid", busiOpenRequest.getOutFeeHuifuid());
            }
            if (StrUtil.isNotBlank(busiOpenRequest.getOutFeeAcctType())) {
                extendInfos.put("out_fee_acct_type", busiOpenRequest.getOutFeeAcctType());
            }

            request.setExtendInfo(extendInfos);

            // 协议信息
            if (StrUtil.isNotBlank(busiOpenRequest.getAgreementInfo())) {
                request.setAgreementInfo(busiOpenRequest.getAgreementInfo());
            } else {
                // 默认使用电子协议
                request.setAgreementInfo("{\"agreement_type\":\"0\"}");
            }

            log.info("===== 商户业务开通请求参数 =====");
            log.info("V2MerchantBusiOpenRequest={}", JSONObject.toJSONString(request));
            log.info("extendInfos={}", JSONObject.toJSONString(extendInfos));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("商户业务开通响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("merchantBusiOpen Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 申请单查询
     */
    public static Result<String> applyQuery() {
        try {
            V2MerchantBasicdataStatusQueryRequest request = new V2MerchantBasicdataStatusQueryRequest();
            request.setApplyNo("2026012775465789");
            request.setHuifuId("6666000169961295");
            // 设置请求流水号，格式：BUSI_OPEN + 当前时间戳
            request.setReqSeqId("BUSI_OPEN" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));

            Map<String, Object> response = BasePayClient.request(request);
            log.info("{} : {}", response, response.get("result_code"));
            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("merchantBusiOpen Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    public static Map<String, Object> merchantUploadFile(File file, String fileType) {
        Map<String, Object> res;
        V2SupplementaryPictureRequest request = new V2SupplementaryPictureRequest();
        request.setFileType(fileType);
        request.setReqDate(DateUtil.format(new Date(), "yyyyMMdd"));
        request.setReqSeqId("Upload" + System.currentTimeMillis());
        try {
            res = BasePayClient.upload(request, file);
        } catch (BasePayException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
        return res;
    }

    public static Result<String> merchantBasicdataModify(BaseMerchantRegistrationRequest merchantRegistrationRequest) {
        try {
            BaseRequest baseRequest = null;
            if (merchantRegistrationRequest instanceof IndividualMerchantRequest)
                baseRequest = BeanUtil.copyProperties(merchantRegistrationRequest, V2MerchantBasicdataIndvRequest.class);
            else if (merchantRegistrationRequest instanceof EnterpriseMerchantRequest)
                baseRequest = BeanUtil.copyProperties(merchantRegistrationRequest, V2MerchantBasicdataEntRequest.class);
            V2MerchantBasicdataModifyRequest request = BeanUtil.copyProperties(baseRequest, V2MerchantBasicdataModifyRequest.class);
            request.setExtendInfo(JSONObject.parseObject(JSONObject.toJSONString(baseRequest)));
//            request.setSettleCardFrontPic(setPic(request.getSettleCardFrontPic(), "F13"));
//            request.setLegalCertFrontPic(setPic(request.getLegalCertFrontPic(), "F40"));
//            request.setLegalCertBackPic(setPic(request.getLegalCertBackPic(), "F41"));
//            request.setStoreHeaderPic(setPic(request.getStoreHeaderPic(), "F22"));
//            request.setStoreIndoorPic(setPic(request.getStoreIndoorPic(), "F24"));
//            request.setStoreCashierDeskPic(setPic(request.getStoreCashierDeskPic(), "F105"));
            Map<String, Object> response = BasePayClient.request(request);
            log.info("{} : {}", response, response.get("result_code"));
            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("merchantBasicdataModify Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 商户基本信息修改（新版本，使用MerchantModifyRequest）
     * 用于进件失败/补件后的修改提交
     *
     * @param modifyRequest 修改请求参数
     * @param merchantType  商户类型：ENTERPRISE/INDIVIDUAL/PERSONAL
     * @return 结果
     */
    public static Result<String> merchantBasicdataModifyV2(com.example.ht.dto.merchant.MerchantModifyRequest modifyRequest, String merchantType) {
        try {
            log.info("【商户信息修改】开始处理，huifuId={}, merchantType={}", modifyRequest.getHuifuId(), merchantType);

            V2MerchantBasicdataModifyRequest request = new V2MerchantBasicdataModifyRequest();

            // 必填字段
            request.setReqSeqId(modifyRequest.getReqSeqId());
            request.setReqDate(modifyRequest.getReqDate());
            request.setUpperHuifuId(modifyRequest.getUpperHuifuId());
            request.setHuifuId(modifyRequest.getHuifuId());

            // 构建扩展信息
            Map<String, Object> extendInfo = new HashMap<>();

            // ====== 基本信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getRegName())) {
                extendInfo.put("reg_name", modifyRequest.getRegName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getShortName())) {
                extendInfo.put("short_name", modifyRequest.getShortName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getReceiptName())) {
                extendInfo.put("receipt_name", modifyRequest.getReceiptName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getMerEnName())) {
                extendInfo.put("mer_en_name", modifyRequest.getMerEnName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getEntType())) {
                extendInfo.put("ent_type", modifyRequest.getEntType());
            }
            if (StrUtil.isNotBlank(modifyRequest.getMcc())) {
                extendInfo.put("mcc", modifyRequest.getMcc());
            }

            // ====== 营业执照信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getLicenseType())) {
                extendInfo.put("license_type", modifyRequest.getLicenseType());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLicenseCode())) {
                extendInfo.put("license_code", modifyRequest.getLicenseCode());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLicenseValidityType())) {
                extendInfo.put("license_validity_type", modifyRequest.getLicenseValidityType());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLicenseBeginDate())) {
                extendInfo.put("license_begin_date", modifyRequest.getLicenseBeginDate());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLicenseEndDate())) {
                extendInfo.put("license_end_date", modifyRequest.getLicenseEndDate());
            }
            // 营业执照图片
            if (StrUtil.isNotBlank(modifyRequest.getLicensePic())) {
                String fileId = setPic(modifyRequest.getLicensePic(), "F07");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("license_pic", fileId);
                }
            }

            // ====== 注册信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getRegProvId())) {
                extendInfo.put("reg_prov_id", modifyRequest.getRegProvId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getRegAreaId())) {
                extendInfo.put("reg_area_id", modifyRequest.getRegAreaId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getRegDistrictId())) {
                extendInfo.put("reg_district_id", modifyRequest.getRegDistrictId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getRegDetail())) {
                extendInfo.put("reg_detail", modifyRequest.getRegDetail());
            }
            if (StrUtil.isNotBlank(modifyRequest.getRegCapital())) {
                extendInfo.put("reg_capital", modifyRequest.getRegCapital());
            }
            if (StrUtil.isNotBlank(modifyRequest.getBusinessScope())) {
                extendInfo.put("business_scope", modifyRequest.getBusinessScope());
            }
            if (StrUtil.isNotBlank(modifyRequest.getFoundDate())) {
                extendInfo.put("found_date", modifyRequest.getFoundDate());
            }

            // ====== 经营地址 ======
            if (StrUtil.isNotBlank(modifyRequest.getProvId())) {
                extendInfo.put("prov_id", modifyRequest.getProvId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getAreaId())) {
                extendInfo.put("area_id", modifyRequest.getAreaId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getDistrictId())) {
                extendInfo.put("district_id", modifyRequest.getDistrictId());
            }
            if (StrUtil.isNotBlank(modifyRequest.getDetailAddr())) {
                extendInfo.put("detail_addr", modifyRequest.getDetailAddr());
            }

            // ====== 法人信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getLegalName())) {
                extendInfo.put("legal_name", modifyRequest.getLegalName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertType())) {
                extendInfo.put("legal_cert_type", modifyRequest.getLegalCertType());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertNo())) {
                extendInfo.put("legal_cert_no", modifyRequest.getLegalCertNo());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertValidityType())) {
                extendInfo.put("legal_cert_validity_type", modifyRequest.getLegalCertValidityType());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertBeginDate())) {
                extendInfo.put("legal_cert_begin_date", modifyRequest.getLegalCertBeginDate());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertEndDate())) {
                extendInfo.put("legal_cert_end_date", modifyRequest.getLegalCertEndDate());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalAddr())) {
                extendInfo.put("legal_addr", modifyRequest.getLegalAddr());
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalMobileNo())) {
                extendInfo.put("legal_mobile_no", modifyRequest.getLegalMobileNo());
            }
            // 法人身份证图片（企业/个体户使用F02/F03，个人使用F40/F41）
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertFrontPic())) {
                String fileType = "PERSONAL".equals(merchantType) ? "F40" : "F02";
                String fileId = setPic(modifyRequest.getLegalCertFrontPic(), fileType);
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("legal_cert_front_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getLegalCertBackPic())) {
                String fileType = "PERSONAL".equals(merchantType) ? "F41" : "F03";
                String fileId = setPic(modifyRequest.getLegalCertBackPic(), fileType);
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("legal_cert_back_pic", fileId);
                }
            }

            // ====== 联系人信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getContactName())) {
                extendInfo.put("contact_name", modifyRequest.getContactName());
            }
            if (StrUtil.isNotBlank(modifyRequest.getContactEmail())) {
                extendInfo.put("contact_email", modifyRequest.getContactEmail());
            }
            if (StrUtil.isNotBlank(modifyRequest.getServicePhone())) {
                extendInfo.put("service_phone", modifyRequest.getServicePhone());
            }
            if (StrUtil.isNotBlank(modifyRequest.getContactMobileNo())) {
                extendInfo.put("contact_mobile_no", modifyRequest.getContactMobileNo());
            }

            // ====== 结算卡信息 ======
            if (StrUtil.isNotBlank(modifyRequest.getCardInfo())) {
                extendInfo.put("card_info", modifyRequest.getCardInfo());
            }

            // ====== 图片资料 ======
            if (StrUtil.isNotBlank(modifyRequest.getStoreHeaderPic())) {
                String fileId = setPic(modifyRequest.getStoreHeaderPic(), "F22");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("store_header_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getStoreIndoorPic())) {
                String fileId = setPic(modifyRequest.getStoreIndoorPic(), "F24");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("store_indoor_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getStoreCashierDeskPic())) {
                String fileId = setPic(modifyRequest.getStoreCashierDeskPic(), "F105");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("store_cashier_desk_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getRegAcctPic())) {
                String fileId = setPic(modifyRequest.getRegAcctPic(), "F08");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("reg_acct_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getSettleCertFrontPic())) {
                String fileId = setPic(modifyRequest.getSettleCertFrontPic(), "F55");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("settle_cert_front_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getSettleCertBackPic())) {
                String fileId = setPic(modifyRequest.getSettleCertBackPic(), "F56");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("settle_cert_back_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getSettleCardFrontPic())) {
                String fileId = setPic(modifyRequest.getSettleCardFrontPic(), "F13");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("settle_card_front_pic", fileId);
                }
            }
            if (StrUtil.isNotBlank(modifyRequest.getAuthEntrustPic())) {
                String fileId = setPic(modifyRequest.getAuthEntrustPic(), "F15");
                if (StrUtil.isNotBlank(fileId)) {
                    extendInfo.put("auth_entrust_pic", fileId);
                }
            }

            // ====== 个人商户特有字段 ======
            if ("PERSONAL".equals(merchantType) && StrUtil.isNotBlank(modifyRequest.getOccupation())) {
                extendInfo.put("occupation", modifyRequest.getOccupation());
            }

            // ====== 基本存款账户 ======
            if (StrUtil.isNotBlank(modifyRequest.getOpenLicenceNo())) {
                extendInfo.put("open_licence_no", modifyRequest.getOpenLicenceNo());
            }

            // ====== 结算配置（使用数据库费率）- 已修改：settle_status 固定为 "0"（关闭） ======
            // 【恢复说明】将 settle_status 的值从 "0" 改回 "1" 即可恢复
            if (modifyRequest.getSettleConfig() != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> originalSettleConfig = (Map<String, Object>) modifyRequest.getSettleConfig();
                Map<String, Object> settleConfig = new HashMap<>(originalSettleConfig);
                // 强制设置 settle_status 为 "0"（关闭结算），恢复时改为 "1"
                settleConfig.put("settle_status", "0");
                // 强制使用数据库费率
                String settleCycle = StrUtil.toString(settleConfig.getOrDefault("settle_cycle", "D1"));
                String dbMerchantType = "PERSONAL".equals(merchantType) ? "PERSONAL" : "ENTERPRISE";
                String dbSettleFeeRate = getSettleFeeRateFromDB(dbMerchantType, settleCycle);
                settleConfig.put("fixed_ratio", dbSettleFeeRate);
                settleConfig.put("constant_amt", "0.00");
                String settleConfigJson = JSONObject.toJSONString(settleConfig);
                extendInfo.put("settle_config", settleConfigJson);
                log.info("商户修改 settle_config（settle_status=0 已关闭）: merchantType={}, cycle={}, feeRate={}", dbMerchantType, settleCycle, dbSettleFeeRate);
            }

            // ====== 取现配置（使用数据库费率） ======
            if (modifyRequest.getCashConfig() != null) {
                List<Map<String, Object>> cashConfigList = new ArrayList<>();
                String dbMerchantType = "PERSONAL".equals(merchantType) ? "PERSONAL" : "ENTERPRISE";
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> originalCashConfig = (List<Map<String, Object>>) modifyRequest.getCashConfig();
                for (Map<String, Object> item : originalCashConfig) {
                    Map<String, Object> cashItem = new HashMap<>(item);
                    String cashType = StrUtil.toString(cashItem.getOrDefault("cash_type", "D1"));
                    String dbCashFeeRate = getCashFeeRateFromDB(dbMerchantType, cashType);
                    cashItem.put("fee_rate", dbCashFeeRate);
                    cashItem.put("fix_amt", "0.00");
                    cashConfigList.add(cashItem);
                    log.info("商户修改 cash_config（费率来自数据库）: merchantType={}, cashType={}, feeRate={}", dbMerchantType, cashType, dbCashFeeRate);
                }
                String cashConfigJson = JSONObject.toJSONString(cashConfigList);
                extendInfo.put("cash_config", cashConfigJson);
            }

            // ====== 异步通知地址 ======
            if (StrUtil.isBlank(modifyRequest.getAsyncReturnUrl()) && systemConfigService != null) {
                modifyRequest.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/merchant/onboard/notify/basicdata");
            }
            if (StrUtil.isNotBlank(modifyRequest.getAsyncReturnUrl())) {
                extendInfo.put("async_return_url", modifyRequest.getAsyncReturnUrl());
            }

            // ====== 协议信息（商户已签署协议时必填） ======
            if (StrUtil.isNotBlank(modifyRequest.getAgreementInfo())) {
                extendInfo.put("agreement_info", modifyRequest.getAgreementInfo());
            }

            // ====== 签约人信息（电子协议时必填） ======
            if (StrUtil.isNotBlank(modifyRequest.getSignUserInfo())) {
                extendInfo.put("sign_user_info", modifyRequest.getSignUserInfo());
            }

            request.setExtendInfo(extendInfo);

            log.info("【商户信息修改】请求参数: {}", JSONObject.toJSONString(request));

            // 调用汇付API
            Map<String, Object> response = BasePayClient.request(request);
            log.info("【商户信息修改】响应结果: {}", JSONObject.toJSONString(response));

            String respCode = StrUtil.toString(response.get("resp_code"));
            // 00000000=成功，90000000=审核中
            if (!StrUtil.equals("00000000", respCode) && !StrUtil.equals("90000000", respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("【商户信息修改】异常：", e);
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("【商户信息修改】系统异常：", e);
            return Result.error("系统异常: " + e.getMessage());
        }
    }

    /**
     * 汇付聚合正扫支付（微信小程序）
     * 对接汇付API: POST https://api.huifu.com/v3/trade/payment/jspay
     *
     * @param sysId      系统号（渠道商huifu_id）
     * @param merchantId 商户号（huifu_id）
     * @param orderNo    订单号（请求流水号）
     * @param amount     金额（单位：元，如 1.00）
     * @param goodsDesc  商品描述
     * @param notifyUrl  异步通知地址
     * @param clientIp   客户端IP
     * @param subAppId   微信小程序AppID（wx_data.sub_appid）
     * @param subOpenId  用户在小程序下的openid（wx_data.sub_openid）
     * @return 汇付API响应
     */
    public static Map<String, Object> paymentJsPay(String sysId, String merchantId, String orderNo,
                                                   String amount, String goodsDesc, String notifyUrl,
                                                   String clientIp, String subAppId, String subOpenId, String tradeType) {
        return paymentJsPay(sysId, merchantId, orderNo, amount, goodsDesc, notifyUrl,
                clientIp, subAppId, subOpenId, tradeType, null, null);
    }

    /**
     * 汇付聚合正扫支付（微信小程序）- 完整参数版本
     * 对接汇付API: POST https://api.huifu.com/v3/trade/payment/jspay
     *
     * @param sysId      系统号（渠道商huifu_id）
     * @param merchantId 商户号（huifu_id）
     * @param orderNo    订单号（请求流水号）
     * @param amount     金额（单位：元，如 1.00）
     * @param goodsDesc  商品描述
     * @param notifyUrl  异步通知地址
     * @param clientIp   客户端IP
     * @param subAppId   微信小程序AppID（wx_data.sub_appid）
     * @param subOpenId  用户在小程序下的openid（wx_data.sub_openid）
     * @param remark     备注（回调时原样返回）
     * @param attach     附加数据（回调时原样返回）
     * @return 汇付API响应
     */
    public static Map<String, Object> paymentJsPay(String sysId, String merchantId, String orderNo,
                                                   String amount, String goodsDesc, String notifyUrl,
                                                   String clientIp, String subAppId, String subOpenId,
                                                   String tradeType, String remark, String attach) {
        try {
            log.info("[汇付支付] 开始创建支付订单: merchantId={}, orderNo={}, amount={}, subAppId={}, subOpenId={}",
                    merchantId, orderNo, amount, subAppId, subOpenId);

            V3TradePaymentJspayRequest request = new V3TradePaymentJspayRequest();

            // 基础参数
            request.setReqDate(DateUtil.format(DateUtil.date(), "yyyyMMdd"));
            request.setReqSeqId(orderNo);
            request.setHuifuId(merchantId);
            request.setGoodsDesc(goodsDesc);
            request.setTradeType(tradeType);
            // request.setTradeType("T_MINIAPP"); // 微信小程序支付
            request.setTransAmt(amount);

            // 扩展参数（通过 extendInfos 设置）
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }

            // 交易有效期：30分钟后过期
            String timeExpire = DateUtil.format(
                    DateUtil.offsetMinute(DateUtil.date(), 30),
                    "yyyyMMddHHmmss"
            );
            extendInfos.put("time_expire", timeExpire);

            // 延迟入账标志：非延迟（实时入账）
            extendInfos.put("delay_acct_flag", "N");

            // 异步通知地址
            if (StrUtil.isNotBlank(notifyUrl)) {
                extendInfos.put("notify_url", notifyUrl);
            }

            // 备注（回调时原样返回）
            if (StrUtil.isNotBlank(remark)) {
                extendInfos.put("remark", remark);
            }

            // 微信小程序参数（T_MINIAPP场景必填 sub_appid + sub_openid）
            Map<String, Object> wxData = new HashMap<>();
            wxData.put("sub_appid", subAppId);
            wxData.put("sub_openid", subOpenId);
            // 附加数据，回调时原样返回
            if (StrUtil.isNotBlank(attach)) {
                wxData.put("attach", attach);
            }
            // 终端IP
            if (StrUtil.isNotBlank(clientIp)) {
                wxData.put("spbill_create_ip", clientIp);
            }
            extendInfos.put("wx_data", JSONObject.toJSONString(wxData));

            // 风控信息
            if (StrUtil.isNotBlank(clientIp)) {
                Map<String, Object> riskData = new HashMap<>();
                riskData.put("ip_addr", clientIp);
                extendInfos.put("risk_check_data", JSONObject.toJSONString(riskData));
            }

            // 签名
            extendInfos.put("sign", sign(request));

            // 调用汇付API
            Map<String, Object> response = BasePayClient.request(request);
            log.info("[汇付支付] API响应: {}", JSONObject.toJSONString(response));
            return response;
        } catch (BasePayException | IllegalAccessException e) {
            log.error("[汇付支付] SDK异常：", e);
            return null;
        } catch (Exception e) {
            log.error("[汇付支付] 异常：", e);
            return null;
        }
    }

    /**
     * 汇付扫码/聚合支付交易查询（查单补偿）
     * 对接汇付API: POST https://api.huifu.com/v3/trade/payment/scanpay/query
     *
     * @param huifuId     子商户号
     * @param orgReqDate  原交易请求日期 yyyyMMdd
     * @param orgReqSeqId 原交易请求流水号（payOrderNo）
     * @param orgHfSeqId  原交易汇付全局流水号（优先）
     * @return 汇付响应（含 trans_stat：S/P/F）
     */
    public static Map<String, Object> paymentScanpayQuery(String huifuId,
                                                          String orgReqDate,
                                                          String orgReqSeqId,
                                                          String orgHfSeqId) {
        try {
            log.info("[汇付查单] huifuId={}, orgReqDate={}, orgReqSeqId={}, orgHfSeqId={}",
                    huifuId, orgReqDate, orgReqSeqId, orgHfSeqId);

            V3TradePaymentScanpayQueryRequest request = new V3TradePaymentScanpayQueryRequest();
            request.setHuifuId(huifuId);
            request.setOrgReqDate(orgReqDate);
            if (StrUtil.isNotBlank(orgHfSeqId)) {
                request.setOrgHfSeqId(orgHfSeqId);
            }
            if (StrUtil.isNotBlank(orgReqSeqId)) {
                request.setOrgReqSeqId(orgReqSeqId);
            }

            Map<String, Object> response = BasePayClient.request(request);
            log.info("[汇付查单] 响应: {}", JSONObject.toJSONString(response));
            return response;
        } catch (BasePayException | IllegalAccessException e) {
            log.error("[汇付查单] SDK异常：", e);
            return null;
        } catch (Exception e) {
            log.error("[汇付查单] 异常：", e);
            return null;
        }
    }

    /**
     * 汇付取现接口
     * 接口地址：POST https://api.huifu.com/v2/trade/settlement/encashment
     * 用于商户、用户从汇付账户取现到绑定的银行卡
     *
     * @param huifuId    取现方汇付ID
     * @param withdrawNo 请求流水号
     * @param amount     取现金额（单位：元，保留两位小数）
     * @param tokenNo    取现卡序列号
     * @param notifyUrl  异步通知地址
     * @return 汇付API响应
     */
    public static Map<String, Object> encashment(String huifuId,
                                                 String withdrawNo,
                                                 String amount,
                                                 String tokenNo,
                                                 String notifyUrl) {
        try {
            // 创建汇付取现请求对象 - 对应接口 /v2/trade/settlement/encashment
            V2TradeSettlementEncashmentRequest request = new V2TradeSettlementEncashmentRequest();

            request.setReqDate(DateUtil.format(DateUtil.date(), "yyyyMMdd"));
            request.setReqSeqId(withdrawNo);
            request.setHuifuId(huifuId);

            // 设置业务参数
            request.setCashAmt(amount);
            // D0：当日到账；T1：次工作日到账；D1：次自然日到账；DM：当日到账（不包括当天交易资金）
            request.setIntoAcctDateType("D1");
            request.setTokenNo(tokenNo);

            // 扩展参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }

            // 设置异步通知地址
            if (StrUtil.isNotBlank(notifyUrl)) {
                extendInfos.put("notify_url", notifyUrl);
                log.info("[汇付取现] 设置异步通知地址: {}", notifyUrl);
            }

            // 生成签名
            extendInfos.put("sign", sign(request));

            log.info("[汇付取现] 请求参数: huifuId={}, withdrawNo={}, amount={}, tokenNo={}",
                    huifuId, withdrawNo, amount, tokenNo);

            // 调用汇付API
            Map<String, Object> response = BasePayClient.request(request);
            log.info("[汇付取现] 响应结果: {}", response);
            return response;
        } catch (BasePayException | IllegalAccessException e) {
            log.error("encashment Exception：", e);
            return null;
        } catch (Exception e) {
            log.error("encashment Exception：", e);
            return null;
        }
    }

    /**
     * 申请单状态查询
     * 接口地址：v2/merchant/basicdata/status/query
     *
     * @param applyNo 申请单号（汇付返回的apply_no）
     * @param huifuId 汇付客户Id（进件成功后返回的huifu_id）
     * @return 查询结果，包含 apply_status: Y=审核通过, P=审核中, N=审核拒绝, F=系统处理失败
     */
    public static Result<Map<String, Object>> queryApplyStatus(String applyNo, String huifuId) {
        try {
            V2MerchantBasicdataStatusQueryRequest request = new V2MerchantBasicdataStatusQueryRequest();
            // 请求流水号，同一商户号当天唯一
            request.setReqSeqId("QUERY" + System.currentTimeMillis());
            // 请求日期，格式yyyyMMdd
            request.setReqDate(DateUtil.format(new Date(), "yyyyMMdd"));
            // 申请单号
            request.setApplyNo(applyNo);
            // 汇付客户Id
            request.setHuifuId(huifuId);

            Map<String, Object> response = BasePayClient.request(request);
            log.info("申请单状态查询结果: applyNo={}, huifuId={}, response={}", applyNo, huifuId, response);

            // 检查响应码
            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                String respDesc = StrUtil.toString(response.get("resp_desc"));
                log.warn("申请单状态查询失败: respCode={}, respDesc={}", respCode, respDesc);
                return Result.error(respDesc);
            }

            return Result.success(response);
        } catch (BasePayException | IllegalAccessException e) {
            log.error("queryApplyStatus Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 商户详细信息查询
     *
     * @param huifuId 汇付客户ID
     * @return 商户详细信息
     */
    public static Result<Map<String, Object>> queryMerchantBasicdata(String huifuId) {
        try {
            V2MerchantBasicdataQueryRequest request = new V2MerchantBasicdataQueryRequest();
            // 请求流水号
            request.setReqSeqId("MQ" + System.currentTimeMillis());
            // 请求日期
            request.setReqDate(DateUtil.format(new Date(), "yyyyMMdd"));
            // 汇付客户ID
            request.setHuifuId(huifuId);

            log.info("商户详细信息查询请求: huifuId={}", huifuId);
            Map<String, Object> response = BasePayClient.request(request);
            log.info("商户详细信息查询响应: {}", JSONObject.toJSONString(response));

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                String respDesc = StrUtil.toString(response.get("resp_desc"));
                log.warn("商户详细信息查询失败: respCode={}, respDesc={}", respCode, respDesc);
                return Result.error(respDesc);
            }

            return Result.success(response);
        } catch (BasePayException | IllegalAccessException e) {
            log.error("queryMerchantBasicdata Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 微信实名认证（统一使用法人信息认证）
     * 接口地址：v2/merchant/busi/realname
     *
     * @param huifuId 汇付客户ID
     * @param name 法人姓名
     * @param mobile 法人手机号
     * @param idCardNumber 法人身份证号
     * @param extraParams 根据商户类型传入的额外参数，放入extendInfos
     * @return 结果
     */
    public static Result<String> wxRealNameAuth(String huifuId,
                                                 String name,
                                                 String mobile,
                                                 String idCardNumber,
                                                 Map<String, Object> extraParams) {
        try {
            V2MerchantBusiRealnameRequest request = new V2MerchantBusiRealnameRequest();

            // 基础参数
            request.setReqSeqId("RN" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));
            request.setHuifuId(huifuId);
            request.setName(name);
            request.setMobile(mobile);
            request.setIdCardNumber(idCardNumber);

            // 默认使用法人信息认证，允许通过 extraParams 覆盖 contact_type
            String contactType = "LEGAL";
            if (extraParams != null && extraParams.containsKey("contact_type")) {
                Object val = extraParams.get("contact_type");
                if (val != null) {
                    contactType = String.valueOf(val);
                }
                // 避免重复放入 extendInfos
                extraParams.remove("contact_type");
            }
            request.setContactType(contactType);

            // 额外参数
            if (extraParams != null && !extraParams.isEmpty()) {
                request.getExtendInfos().putAll(extraParams);
            }

            log.info("===== 微信实名认证请求参数 =====");
            log.info("huifuId={}, name={}, mobile={}", huifuId, name, mobile);
            log.info("V2MerchantBusiRealnameRequest={}", JSONObject.toJSONString(request));
            log.info("extendInfos={}", JSONObject.toJSONString(request.getExtendInfos()));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("微信实名认证响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("wxRealNameAuth Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 微信实名认证状态查询
     *
     * @param huifuId 汇付客户ID
     * @return 查询结果
     */
    public static Result<Map<String, Object>> wxRealNameAuthQuery(String huifuId) {
        try {
            V2MerchantBusiRealnameQueryRequest request = new V2MerchantBusiRealnameQueryRequest();

            // 基础参数
            request.setReqSeqId("RNQ" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));
            request.setHuifuId(huifuId);

            log.info("===== 微信实名认证状态查询请求参数 =====");
            log.info("huifuId={}", huifuId);
            log.info("V2MerchantBusiRealnameQueryRequest={}", JSONObject.toJSONString(request));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("微信实名认证状态查询响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(response);
        } catch (BasePayException | IllegalAccessException e) {
            log.error("wxRealNameAuthQuery Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 微信商户配置
     * 配置微信公众号和小程序支付的APPID和授权目录
     * 对应汇付接口：/v2/merchant/busi/config
     *
     * @param configRequest 微信商户配置参数
     * @return 结果
     */
    public static Result<String> wxMerchantConfig(com.example.ht.onboard.dto.WxMerchantConfigRequest configRequest) {
        try {
            V2MerchantBusiConfigRequest request = new V2MerchantBusiConfigRequest();

            // 基础参数
            request.setReqSeqId("WXCFG" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));
            request.setHuifuId(configRequest.getHuifuId());
            request.setFeeType(configRequest.getFeeType());

            // 扩展参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }

            // 公众号支付Appid
            if (StrUtil.isNotBlank(configRequest.getWxWoaAppId())) {
                extendInfos.put("wx_woa_app_id", configRequest.getWxWoaAppId());
            }

            // 微信公众号授权目录
            if (StrUtil.isNotBlank(configRequest.getWxWoaPath())) {
                extendInfos.put("wx_woa_path", configRequest.getWxWoaPath());
            }

            // 微信公众号APPID对应的秘钥
            if (StrUtil.isNotBlank(configRequest.getWxWoaSecret())) {
                extendInfos.put("wx_woa_secret", configRequest.getWxWoaSecret());
            }

            // 微信小程序APPID
            if (StrUtil.isNotBlank(configRequest.getWxAppletAppId())) {
                extendInfos.put("wx_applet_app_id", configRequest.getWxAppletAppId());
            }

            // 微信小程序APPID对应的秘钥
            if (StrUtil.isNotBlank(configRequest.getWxAppletSecret())) {
                extendInfos.put("wx_applet_secret", configRequest.getWxAppletSecret());
            }

            // 微信反扫类交易APPID
            if (StrUtil.isNotBlank(configRequest.getMicroSubAppid())) {
                extendInfos.put("micro_sub_appid", configRequest.getMicroSubAppid());
            }

            // 渠道号
            if (StrUtil.isNotBlank(configRequest.getBankChannelNo())) {
                extendInfos.put("bank_channel_no", configRequest.getBankChannelNo());
            }

            // 异步消息接收地址
            if (StrUtil.isNotBlank(configRequest.getAsyncReturnUrl())) {
                extendInfos.put("async_return_url", configRequest.getAsyncReturnUrl());
            }

            request.setExtendInfo(extendInfos);

            log.info("===== 微信商户配置请求参数 =====");
            log.info("V2MerchantBusiConfigRequest={}", JSONObject.toJSONString(request));
            log.info("extendInfos={}", JSONObject.toJSONString(extendInfos));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("微信商户配置响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode) && !"90000000".equals(respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("wxMerchantConfig Exception：", e);
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("wxMerchantConfig 未预期异常：", e);
            return Result.error("微信商户配置未预期异常：" + e.getMessage());
        }
    }

    // ==================== 支付宝实名认证接口 ====================

    /**
     * 支付宝实名认证申请
     * 对应汇付接口：/v2/merchant/busi/ali/realname/apply
     *
     * @param huifuId 汇付客户ID
     * @param authIdentityInfo 主体信息JSON
     * @param legalPersonInfo 法人身份信息JSON（可选）
     * @param contactPersonInfo 联系人信息JSON
     * @param uboInfo 受益人信息JSON（可选，企业商户必填）
     * @return 结果
     */
    public static Result<String> aliRealNameAuth(String huifuId,
                                                  JSONObject authIdentityInfo,
                                                  JSONObject legalPersonInfo,
                                                  JSONObject contactPersonInfo,
                                                  JSONObject uboInfo) {
        try {
            V2MerchantBusiAliRealnameApplyRequest request = new V2MerchantBusiAliRealnameApplyRequest();

            // 基础参数
            request.setReqSeqId("ALI_RN" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));
            request.setHuifuId(huifuId);

            // 扩展参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }

            // 支付场景：1-线下扫码
            extendInfos.put("pay_scene", "1");

            // 主体信息（必填）
            if (authIdentityInfo != null) {
                extendInfos.put("auth_identity_info", authIdentityInfo.toJSONString());
            }

            // 法人身份信息（可选）
            if (legalPersonInfo != null) {
                extendInfos.put("legal_person_info", legalPersonInfo.toJSONString());
            }

            // 联系人信息（必填）
            if (contactPersonInfo != null) {
                extendInfos.put("contact_person_info", contactPersonInfo.toJSONString());
            }

            // 受益人信息（企业商户必填）
            if (uboInfo != null) {
                extendInfos.put("ubo_info", uboInfo.toJSONString());
            }

            request.setExtendInfo(extendInfos);

            log.info("===== 支付宝实名认证请求参数 =====");
            log.info("huifuId={}", huifuId);
            log.info("V2MerchantBusiAliRealnameApplyRequest={}", JSONObject.toJSONString(request));
            log.info("extendInfos={}", JSONObject.toJSONString(extendInfos));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("支付宝实名认证响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(JSONObject.toJSONString(response));
        } catch (BasePayException | IllegalAccessException e) {
            log.error("aliRealNameAuth Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 支付宝实名认证状态查询
     * 对应汇付接口：/v2/merchant/busi/ali/realname/query
     *
     * @param huifuId 汇付客户ID
     * @return 查询结果
     */
    public static Result<Map<String, Object>> aliRealNameAuthQuery(String huifuId) {
        try {
            V2MerchantBusiAliRealnameQueryRequest request = new V2MerchantBusiAliRealnameQueryRequest();

            // 基础参数
            request.setReqSeqId("ALI_RNQ" + System.currentTimeMillis());
            request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));
            request.setHuifuId(huifuId);

            // 扩展参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }
            // 支付场景：1-线下扫码
            extendInfos.put("pay_scene", "1");
            request.setExtendInfo(extendInfos);

            log.info("===== 支付宝实名认证状态查询请求参数 =====");
            log.info("huifuId={}", huifuId);
            log.info("V2MerchantBusiAliRealnameQueryRequest={}", JSONObject.toJSONString(request));
            log.info("===== 请求参数打印结束 =====");

            Map<String, Object> response = BasePayClient.request(request);
            log.info("支付宝实名认证状态查询响应: {}", response);

            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                return Result.error(StrUtil.toString(response.get("resp_desc")));
            }
            return Result.success(response);
        } catch (BasePayException | IllegalAccessException e) {
            log.error("aliRealNameAuthQuery Exception：", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 汇付扫码交易退款
     * 对接汇付API: POST https://api.huifu.com/v3/trade/payment/scanpay/refund
     *
     * @param huifuId        商户号（子商户huifu_id）
     * @param refundNo       退款请求流水号（同一huifu_id下当天唯一）
     * @param refundAmount   退款金额（单位：元，保留两位小数）
     * @param orgReqDate     原交易请求日期（格式：yyyyMMdd）
     * @param orgHfSeqId     原交易全局流水号（与org_party_order_id、org_req_seq_id三选一）
     * @param orgReqSeqId    原交易请求流水号（与org_hf_seq_id、org_party_order_id三选一）
     * @param notifyUrl      异步通知地址（可选）
     * @param remark         备注（可选，原样返回）
     * @return 汇付API响应
     */
    public static Map<String, Object> paymentScanpayRefund(String huifuId,
                                                            String refundNo,
                                                            String refundAmount,
                                                            String orgReqDate,
                                                            String orgHfSeqId,
                                                            String orgReqSeqId,
                                                            String notifyUrl,
                                                            String remark) {
        try {
            log.info("[汇付退款] 开始处理退款: huifuId={}, refundNo={}, amount={}, orgReqDate={}, orgHfSeqId={}, orgReqSeqId={}",
                    huifuId, refundNo, refundAmount, orgReqDate, orgHfSeqId, orgReqSeqId);

            // 创建退款请求对象
            V3TradePaymentScanpayRefundRequest request = new V3TradePaymentScanpayRefundRequest();

            // 基础参数
            request.setReqDate(DateUtil.format(DateUtil.date(), "yyyyMMdd"));
            request.setReqSeqId(refundNo);
            request.setHuifuId(huifuId);
            request.setOrdAmt(refundAmount);
            request.setOrgReqDate(orgReqDate);

            // 扩展参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }

            // 原交易标识（三选一）- 通过extendInfos设置
            if (StrUtil.isNotBlank(orgHfSeqId)) {
                extendInfos.put("org_hf_seq_id", orgHfSeqId);
            } else if (StrUtil.isNotBlank(orgReqSeqId)) {
                extendInfos.put("org_req_seq_id", orgReqSeqId);
            }

            // 异步通知地址（如果未传入则使用配置的默认地址）
            String refundNotifyUrl = notifyUrl;
            if (StrUtil.isBlank(refundNotifyUrl) && systemConfigService != null) {
                String apiBaseUrl = systemConfigService.getApiBaseUrl();
                if (StrUtil.isNotBlank(apiBaseUrl)) {
                    refundNotifyUrl = apiBaseUrl + "/payment/notify/huifu/refund";
                }
            }
            if (StrUtil.isNotBlank(refundNotifyUrl)) {
                extendInfos.put("notify_url", refundNotifyUrl);
                log.info("[汇付退款] 退款回调地址: {}", refundNotifyUrl);
            }

            // 备注
            if (StrUtil.isNotBlank(remark)) {
                extendInfos.put("remark", remark);
            }

            // 将扩展参数设置回 request 对象
            request.setExtendInfo(extendInfos);

            log.info("[汇付退款] 请求参数: {}", JSONObject.toJSONString(request));

            // 调用汇付API
            Map<String, Object> response = BasePayClient.request(request);
            log.info("[汇付退款] 响应结果: {}", JSONObject.toJSONString(response));

            return response;
        } catch (BasePayException | IllegalAccessException e) {
            log.error("[汇付退款] SDK异常：", e);
            return null;
        } catch (Exception e) {
            log.error("[汇付退款] 系统异常：", e);
            return null;
        }
    }

    /**
     * 查询商户账户余额信息
     * 汇付接口：POST /v2/trade/acctpayment/balance/query
     *
     * @param huifuId 商户汇付ID
     * @return 账户余额信息列表
     */
    public static Result<List<Map<String, Object>>> queryAccountBalance(String huifuId) {
        try {
            log.info("[汇付余额查询] 开始查询，huifuId={}", huifuId);

            // 创建请求对象
            V2TradeAcctpaymentBalanceQueryRequest request = new V2TradeAcctpaymentBalanceQueryRequest();

            // 通过 extendInfos 设置参数
            Map<String, Object> extendInfos = request.getExtendInfos();
            if (extendInfos == null) {
                extendInfos = new HashMap<>();
            }
            extendInfos.put("req_seq_id", "BAL" + System.currentTimeMillis());
            extendInfos.put("req_date", DateUtil.format(new Date(), "yyyyMMdd"));
            extendInfos.put("huifu_id", huifuId);

            log.info("[汇付余额查询] 请求参数: {}", JSONObject.toJSONString(request));

            // 调用汇付API
            Map<String, Object> response = BasePayClient.request(request);
            log.info("[汇付余额查询] 响应结果: {}", JSONObject.toJSONString(response));

            // 检查响应码
            String respCode = StrUtil.toString(response.get("resp_code"));
            if (!"00000000".equals(respCode)) {
                String respDesc = StrUtil.toString(response.get("resp_desc"));
                log.warn("[汇付余额查询] 查询失败: respCode={}, respDesc={}", respCode, respDesc);
                return Result.error(respDesc);
            }

            // 解析账户信息列表
            String acctInfoListStr = StrUtil.toString(response.get("acctInfo_list"));
            if (StrUtil.isBlank(acctInfoListStr)) {
                log.warn("[汇付余额查询] 账户信息为空");
                return Result.success(new ArrayList<>());
            }

            List<Map<String, Object>> acctInfoList = JSONObject.parseObject(
                acctInfoListStr,
                new com.alibaba.fastjson.TypeReference<List<Map<String, Object>>>() {}
            );

            log.info("[汇付余额查询] 查询成功，账户数量: {}", acctInfoList.size());
            return Result.success(acctInfoList);

        } catch (BasePayException | IllegalAccessException e) {
            log.error("[汇付余额查询] SDK异常：", e);
            return Result.error("查询账户余额失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[汇付余额查询] 系统异常：", e);
            return Result.error("查询账户余额失败: " + e.getMessage());
        }
    }

}
