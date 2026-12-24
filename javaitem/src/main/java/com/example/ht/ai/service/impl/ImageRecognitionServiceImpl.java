package com.example.ht.ai.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.TypeReference;
import com.baidu.aip.imagesearch.AipImageSearch;
import com.baidu.aip.ocr.AipOcr;
import com.example.ht.ai.config.AiProperties;
import com.example.ht.ai.dto.*;
import com.example.ht.ai.provider.AiProvider;
import com.example.ht.ai.provider.BaiduAiProvider;
import com.example.ht.ai.service.ImageRecognitionService;
import com.example.ht.ai.util.OcrCovertUtils;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 图像识别服务实现
 * 只在配置了百度AI时才启用
 *
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "baidu_aip.search_image", name = "app_id")
public class ImageRecognitionServiceImpl implements ImageRecognitionService {

    private final Logger LOG = LoggerFactory.getLogger(ImageRecognitionServiceImpl.class);

    private final AiProperties aiProperties;
    private final ProductMapper productMapper;

    private final AipImageSearch imageSearchClient;
    private final AipOcr aipOcrClient;


    @Value("${baidu_aip.search_image.threshold_score}")
    private Double thresholdScore;

    @Value("${baidu_aip.search_image.same_score}")
    private Double sameScore;

    @Override
    public List<ImageRecognitionResult> recognizeProduct(String imageUrl) {
        log.info("商品图像识别: imageUrl={}", imageUrl);

        if (!aiProperties.getEnabled()) {
            log.warn("AI服务未启用，返回空结果");
            return new ArrayList<>();
        }

        AiProvider provider = getAiProvider();
        return provider.recognizeImage(imageUrl);
    }

    @Override
    public List<ImageRecognitionResult> recognizeObject(String imageUrl) {
        log.info("通用物体识别: imageUrl={}", imageUrl);

        if (!aiProperties.getEnabled()) {
            log.warn("AI服务未启用，返回空结果");
            return new ArrayList<>();
        }

        AiProvider provider = getAiProvider();
        return provider.recognizeImage(imageUrl);
    }

    @Override
    public List<Long> searchSimilarProducts(String imageUrl, Integer topN) {
        log.info("相似商品搜索: imageUrl={}, topN={}", imageUrl, topN);

        // 1. 先识别图片中的商品类别和关键词
        List<ImageRecognitionResult> recognitionResults = recognizeProduct(imageUrl);
        
        if (recognitionResults.isEmpty()) {
            return new ArrayList<>();
        }

        // 2. 提取关键词
        List<String> keywords = recognitionResults.stream()
                .flatMap(r -> r.getKeywords() != null ? r.getKeywords().stream() : java.util.stream.Stream.empty())
                .distinct()
                .limit(5)
                .collect(Collectors.toList());

        // 3. 基于关键词搜索商品（简单实现）
        // TODO: 需要在ProductMapper中添加searchByKeywords方法
        // List<Product> products = productMapper.searchByKeywords(keywords, topN);
        List<Product> products = new ArrayList<>(); // 临时返回空列表

        return products.stream()
                .map(Product::getId)
                .collect(Collectors.toList());
    }

    @Override
    public String recognizeText(String imageUrl) {
        log.info("文字识别OCR: imageUrl={}", imageUrl);

        if (!aiProperties.getEnabled()) {
            return "";
        }

        AiProvider provider = getAiProvider();
        return provider.ocrText(imageUrl);
    }

    @Override
    public Integer detectImageQuality(String imageUrl) {
        log.info("图片质量检测: imageUrl={}", imageUrl);

        try {
            // 使用图片质量检测工具
            return com.example.ht.ai.util.ImageQualityDetector.detectQuality(imageUrl);
        } catch (Exception e) {
            log.error("图片质量检测异常: imageUrl={}, error={}", imageUrl, e.getMessage(), e);
            return 60; // 异常时返回中等质量
        }
    }

    @Override
    @Async
    public void importImage(byte[] file, Long id) {
        HashMap<String, String> options = new HashMap<>();
        List<Long> sameImageIds = findSameImage(file);
        // 表示图片库中存在相同图片，进行更新图片中brief即可
        try {
            if (sameImageIds != null && ! sameImageIds.isEmpty()) {
                sameImageIds.add(id);
                updateImage(file, sameImageIds);
            } else {
                options.put("brief", JSON.toJSONString(Collections.singletonList(id)));
                imageSearchClient.productAdd(file, "product_images", options);
            }
        } catch (Exception e) {
            LOG.error("image search image =>" + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    @Async
    public void importImage(String image, Long id) {
        HashMap<String, String> options = new HashMap<>();
        List<Long> sameImageIds = findSameImage(image);
        // 表示图片库中存在相同图片，进行更新图片中brief即可
        try {
            if (sameImageIds != null && ! sameImageIds.isEmpty()) {
                sameImageIds.add(id);
                updateImage(image, sameImageIds);
            } else {
                options.put("brief", JSON.toJSONString(Collections.singletonList(id)));
                imageSearchClient.productAdd(image, "product_images", options);
            }
        } catch (Exception e) {
            LOG.error("image search image =>" + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public SearchImageResult searchImage(byte[] file) {
        return searchImage(file, new HashMap<>());
    }

    @Override
    public SearchImageResult searchImage(String image) {
        return searchImage(image, new HashMap<>());
    }

    @Override
    public SearchImageResult searchImage(byte[] file, int pageNo, int pageSize) {
        HashMap<String, String> options = new HashMap<>();
        options.put("pn", String.valueOf(pageNo - 1));
        options.put("rn", String.valueOf(pageSize));
        return searchImage(file, options);
    }

    @Override
    public SearchImageResult searchImage(byte[] file, HashMap<String, String> options) {
        return getSearchImageResult(imageSearchClient.productSearch(file, options), options);
    }

    @Override
    public SearchImageResult searchImage(String image, HashMap<String, String> options) {
        return getSearchImageResult(imageSearchClient.productSearch(image, options), options);
    }

    @NotNull
    private SearchImageResult getSearchImageResult(JSONObject jsonObject, HashMap<String, String> options) {
        HashSet<Long> ids = new HashSet<>();
        JSONArray result = JSON.parseObject(jsonObject.get("result").toString(), JSONArray.class);
        boolean hasMore = jsonObject.getBoolean("has_more");
        for (Object body : result) {
            com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(body.toString(), com.alibaba.fastjson2.JSONObject.class);
            if (parsed.getDouble("score") >= thresholdScore) {
                ArrayList<Long> itemIds = JSON.parseObject(parsed.getString("brief"), new TypeReference<ArrayList<Long>>() {});
                ids.addAll(itemIds);
            } else {
                hasMore = false;
            }
        }
        return new SearchImageResult(new ArrayList<>(ids), hasMore);
    }

    @Override
    public void updateImage(byte[] file, List<Long> ids) {
        HashMap<String, String> options = new HashMap<>();
        options.put("brief", JSON.toJSONString(ids));
        imageSearchClient.productUpdate(file, options);
    }

    @Override
    public void updateImage(String image, List<Long> ids) {
        HashMap<String, String> options = new HashMap<>();
        options.put("brief", JSON.toJSONString(ids));
        imageSearchClient.productUpdate(image, options);
    }

    @Override
    @Async
    public void deletedImage(byte[] file, Long id) {
        List<Long> sameImageIds = findSameImage(file);
        sameImageIds.remove(id);
        try {
            // 剩余ids为空，表示相同照片绑定商品已空，删除图片库照片
            if (sameImageIds.isEmpty()) {
                imageSearchClient.productDeleteByImage(file, new HashMap<>());
            } else {
                updateImage(file, sameImageIds);
            }
        } catch (Exception e) {
            LOG.error("image search image =>" + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public void deletedImage(String image, Long id) {
        List<Long> sameImageIds = findSameImage(image);
        sameImageIds.remove(id);
        try {
            // 剩余ids为空，表示相同照片绑定商品已空，删除图片库照片
            if (sameImageIds.isEmpty()) {
                imageSearchClient.productDeleteByImage(image, new HashMap<>());
            } else {
                updateImage(image, sameImageIds);
            }
        } catch (Exception e) {
            LOG.error("image search image =>" + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<Long> findSameImage(byte[] file) {
        JSONObject res = imageSearchClient.productSearch(file, new HashMap<>());
        return buildSameImage(res);
    }

    @Override
    public List<Long> findSameImage(String image) {
        JSONObject res = imageSearchClient.productSearch(image, new HashMap<>());
        return buildSameImage(res);
    }

    private List<Long> buildSameImage(JSONObject res) {
        JSONArray result = JSON.parseObject(res.get("result").toString(), JSONArray.class);
        for (Object body : result) {
            com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(body.toString(), com.alibaba.fastjson2.JSONObject.class);
            if (parsed.getDouble("score") >= sameScore) {
                return JSON.parseObject(parsed.getString("brief"), new TypeReference<List<Long>>() {});
            }
        }
        return new ArrayList<>();
    }

    @Override
    public IdCardOcrResult idCardOcr(byte[] file, Boolean isFront) {
        String idCardSide = isFront ? "front" : "back";
        JSONObject result = aipOcrClient.idcard(file, idCardSide, new HashMap<>());
        com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(result.toString(), com.alibaba.fastjson2.JSONObject.class);
        String wordsResultJson = parsed.getString("words_result");
        return OcrCovertUtils.idCardParseFromJson(wordsResultJson, isFront);
    }

    @Override
    public BankCardOcrResult bankCardOcr(byte[] file) {
        JSONObject result = aipOcrClient.bankcard(file, new HashMap<>());
        com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(result.toString(), com.alibaba.fastjson2.JSONObject.class);
        return OcrCovertUtils.bankCardParseFromJson(parsed.getString("result"));
    }

    @Override
    public BusinessLicenseOcrResult businessLicenseOcr(byte[] file) {
        JSONObject result = aipOcrClient.businessLicense(file, new HashMap<>());
        com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(result.toString(), com.alibaba.fastjson2.JSONObject.class);
        return OcrCovertUtils.businessLicenseParseFromJson(parsed.getString("words_result"));
    }

    @Override
    public QrcodeOcrResult qrcodeOcr(byte[] file) {
        JSONObject qrcode = aipOcrClient.qrcode(file, new HashMap<>());
        com.alibaba.fastjson2.JSONObject result = JSON.parseObject(qrcode.toString(), com.alibaba.fastjson2.JSONObject.class);
        JSONArray codes = JSON.parseObject(result.getString("codes_result"), JSONArray.class);
        ArrayList<String> textList = new ArrayList<>();
        for (Object obj : codes) {
            com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(JSON.toJSONString(obj), com.alibaba.fastjson2.JSONObject.class);
            ArrayList<String> resList = JSON.parseObject(parsed.getString("text"), new TypeReference<ArrayList<String>>() {
            });
            textList.addAll(resList);
        }
        return new QrcodeOcrResult(textList);
    }

    @Override
    public List<WaybillOcrResult> waybillOcr(byte[] file) {
//        JSONObject result = aipOcrClient.waybill(file);
        JSONObject result = null;
        com.alibaba.fastjson2.JSONObject parsed = JSON.parseObject(result.toString(), com.alibaba.fastjson2.JSONObject.class);
        return OcrCovertUtils.convertWaybillParseFromJson(parsed.getString("words_result"));
    }

    // ======== 私有方法 ========

    /**
     * 获取AI服务提供商
     */
    private AiProvider getAiProvider() {
        String provider = aiProperties.getProvider();

        if ("baidu".equalsIgnoreCase(provider)) {
            return new BaiduAiProvider(aiProperties);
        } else if ("aliyun".equalsIgnoreCase(provider)) {
            // return new AliyunAiProvider(aiProperties);
            throw new BusinessException(ErrorCode.ERROR, "阿里云AI暂未实现");
        } else if ("tencent".equalsIgnoreCase(provider)) {
            // return new TencentAiProvider(aiProperties);
            throw new BusinessException(ErrorCode.ERROR, "腾讯云AI暂未实现");
        } else {
            throw new BusinessException(ErrorCode.ERROR, "不支持的AI服务商: " + provider);
        }
    }
}

