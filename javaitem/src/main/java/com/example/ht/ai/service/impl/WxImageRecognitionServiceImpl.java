package com.example.ht.ai.service.impl;

import com.example.ht.ai.dto.*;
import com.example.ht.ai.service.WxImageRecognitionService;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.service.WeChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * 微信图像识别服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxImageRecognitionServiceImpl implements WxImageRecognitionService {

    private static final String BASE_URL = "https://api.weixin.qq.com";

    private final WeChatService weChatService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 调用微信OCR接口（公共方法）
     */
    private JsonNode callOcr(String path, MultipartFile image) {
        try {
            String accessToken = weChatService.getAccessToken();
            if (accessToken == null) {
                throw new BusinessException(ErrorCode.WX_API_ERROR, "获取微信access_token失败");
            }

            String url = BASE_URL + path + "?access_token=" + accessToken;
            log.info("调用微信OCR: {}", url);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("img", new ByteArrayResource(image.getBytes()) {
                @Override
                public String getFilename() {
                    return image.getOriginalFilename();
                }
            });

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode json = objectMapper.readTree(response.getBody());
                if (json.has("errcode") && json.get("errcode").asInt() != 0) {
                    int errCode = json.get("errcode").asInt();
                    String errMsg = json.has("errmsg") ? json.get("errmsg").asText() : "未知错误";
                    log.error("微信OCR失败: errcode={}, errmsg={}", errCode, errMsg);

                    // access_token 相关错误，清除缓存
                    if (errCode == 40001 || errCode == 40014 || errCode == 42001) {
                        weChatService.clearAccessTokenCache();
                    }

                    throw new BusinessException(ErrorCode.WX_API_ERROR, "OCR识别失败: " + errMsg);
                }
                return json;
            }
            throw new BusinessException(ErrorCode.WX_API_ERROR, "微信OCR接口调用失败");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信OCR异常", e);
            throw new BusinessException(ErrorCode.WX_API_ERROR, "OCR识别异常: " + e.getMessage());
        }
    }

    /**
     * 安全获取JSON字段值
     */
    private String getText(JsonNode json, String field) {
        return json.has(field) ? json.get(field).asText() : null;
    }

    /**
     * 格式化日期：20160203 -> 2016-02-03
     */
    private String formatDate(String date) {
        if (date == null || date.length() != 8) {
            return date;
        }
        try {
            return date.substring(0, 4) + "-" + date.substring(4, 6) + "-" + date.substring(6, 8);
        } catch (Exception e) {
            return date;
        }
    }

    /**
     * 格式化中文日期：2020年03月26日 -> 2020-03-26
     * 支持格式：
     * - "2020年03月26日"
     * - "2020年3月26日"
     */
    private String formatChineseDate(String date) {
        if (date == null || date.isEmpty()) {
            return date;
        }
        // 如果是"长期"或"永久"，直接返回
        if (date.contains("长期") || date.contains("永久")) {
            return date;
        }
        // 如果已经是 YYYY-MM-DD 格式，直接返回
        if (date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return date;
        }
        try {
            // 匹配中文日期格式：2020年03月26日 或 2020年3月26日
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d{4})年(\\d{1,2})月(\\d{1,2})日?");
            java.util.regex.Matcher matcher = pattern.matcher(date);
            if (matcher.find()) {
                String year = matcher.group(1);
                String month = String.format("%02d", Integer.parseInt(matcher.group(2)));
                String day = String.format("%02d", Integer.parseInt(matcher.group(3)));
                return year + "-" + month + "-" + day;
            }
        } catch (Exception e) {
            log.warn("日期格式化失败: {}", date, e);
        }
        return date;
    }

    @Override
    public IdCardOcrResult idCardOcr(MultipartFile image, Boolean isFront) {
        JsonNode json = callOcr("/cv/ocr/idcard", image);
        IdCardOcrResult result = new IdCardOcrResult();
        if (Boolean.TRUE.equals(isFront)) {
            result.setName(getText(json, "name"));
            result.setGender(getText(json, "gender"));
            result.setEthnicity(getText(json, "nationality"));
            result.setBirthday(getText(json, "birth"));
            result.setAddress(getText(json, "addr"));
            result.setIdNumber(getText(json, "id"));
        } else {
            result.setIssueAuthority(getText(json, "authority"));
            // valid_date 格式为 "20150901-20250901"，需要拆分并格式化
            String validDate = getText(json, "valid_date");
            if (validDate != null && validDate.contains("-")) {
                String[] dates = validDate.split("-");
                if (dates.length == 2) {
                    result.setIssueDate(formatDate(dates[0]));
                    result.setExpirationDate(formatDate(dates[1]));
                }
            }
        }
        return result;
    }

    @Override
    public BankCardOcrResult bankCardOcr(MultipartFile image) {
        JsonNode json = callOcr("/cv/ocr/bankcard", image);
        BankCardOcrResult result = new BankCardOcrResult();
        result.setBankCardNumber(getText(json, "number"));
        return result;
    }

    @Override
    public BusinessLicenseOcrResult bizLicenseOcr(MultipartFile image) {
        JsonNode json = callOcr("/cv/ocr/bizlicense", image);
        BusinessLicenseOcrResult result = new BusinessLicenseOcrResult();

        // 注册号/统一社会信用代码
        result.setSocialCreditCode(getText(json, "reg_num"));
        // 编号
        result.setCertificateNumber(getText(json, "serial"));
        // 企业名称
        result.setCompanyName(getText(json, "enterprise_name"));
        // 法定代表人
        result.setLegalRepresentative(getText(json, "legal_representative"));
        // 公司类型
        result.setType(getText(json, "type_of_enterprise"));
        // 组成形式
        result.setBusinessForm(getText(json, "type_of_organization"));
        // 地址
        result.setAddress(getText(json, "address"));
        // 经营范围
        result.setBusinessScope(getText(json, "business_scope"));
        // 注册资本
        result.setRegisteredCapital(getText(json, "registered_capital"));
        // 实收资本
        result.setPaidUpCapital(getText(json, "paid_in_capital"));
        // 成立日期（格式化中文日期）
        result.setEstablishmentDate(formatChineseDate(getText(json, "registered_date")));

        // 营业期限 - 需要解析，格式可能是 "2019年1月1日至2029年1月1日" 或 "长期"
        String validPeriod = getText(json, "valid_period");
        if (validPeriod != null) {
            parseValidPeriod(validPeriod, result);
        }

        return result;
    }

    /**
     * 解析营业期限
     * 格式可能是：
     * - "2019年1月1日至2029年1月1日"
     * - "2019年01月01日至2029年01月01日"
     * - "长期"
     * - "永久"
     */
    private void parseValidPeriod(String validPeriod, BusinessLicenseOcrResult result) {
        if (validPeriod == null || validPeriod.trim().isEmpty()) {
            return;
        }

        // 如果是"长期"或"永久"，设置截止日期为"长期"
        if (validPeriod.contains("长期") || validPeriod.contains("永久")) {
            result.setValidityEndDate("长期");
            return;
        }

        // 尝试按"至"分割
        if (validPeriod.contains("至")) {
            String[] parts = validPeriod.split("至");
            if (parts.length == 2) {
                result.setValidityStartDate(formatChineseDate(parts[0].trim()));
                result.setValidityEndDate(formatChineseDate(parts[1].trim()));
                return;
            }
        }

        // 尝试按"-"分割
        if (validPeriod.contains("-") && !validPeriod.matches("\\d{4}-\\d{2}-\\d{2}")) {
            String[] parts = validPeriod.split("-");
            if (parts.length == 2) {
                result.setValidityStartDate(formatChineseDate(parts[0].trim()));
                result.setValidityEndDate(formatChineseDate(parts[1].trim()));
                return;
            }
        }

        // 无法解析，将整个值设置为截止日期
        result.setValidityEndDate(validPeriod);
    }

    @Override
    public DrivingLicenseOcrResult drivingLicenseOcr(MultipartFile image) {
        JsonNode json = callOcr("/cv/ocr/drivinglicense", image);
        DrivingLicenseOcrResult result = new DrivingLicenseOcrResult();
        result.setIdNumber(getText(json, "id_num"));
        result.setName(getText(json, "name"));
        result.setGender(getText(json, "sex"));
        result.setNationality(getText(json, "nationality"));
        result.setAddress(getText(json, "address"));
        result.setBirthday(getText(json, "birth_date"));
        result.setIssueDate(getText(json, "issue_date"));
        result.setVehicleClass(getText(json, "car_class"));
        result.setValidFrom(getText(json, "valid_from"));
        result.setValidTo(getText(json, "valid_to"));
        result.setOfficialSeal(getText(json, "official_seal"));
        return result;
    }

    @Override
    public VehicleLicenseOcrResult vehicleLicenseOcr(MultipartFile image) {
        JsonNode json = callOcr("/cv/ocr/driving", image);
        VehicleLicenseOcrResult result = new VehicleLicenseOcrResult();
        // 主页信息
        result.setPlateNumber(getText(json, "plate_num"));
        result.setVehicleType(getText(json, "vehicle_type"));
        result.setOwner(getText(json, "owner"));
        result.setAddress(getText(json, "addr"));
        result.setUseCharacter(getText(json, "use_character"));
        result.setModel(getText(json, "model"));
        result.setVin(getText(json, "vin"));
        result.setEngineNumber(getText(json, "engine_num"));
        result.setRegisterDate(getText(json, "register_date"));
        result.setIssueDate(getText(json, "issue_date"));
        // 副页信息
        result.setPlateNumberB(getText(json, "plate_num_b"));
        result.setRecord(getText(json, "record"));
        result.setPassengersNum(getText(json, "passengers_num"));
        result.setTotalQuality(getText(json, "total_quality"));
        result.setPrepareQuality(getText(json, "prepare_quality"));
        result.setOverallSize(getText(json, "overall_size"));
        return result;
    }
}
