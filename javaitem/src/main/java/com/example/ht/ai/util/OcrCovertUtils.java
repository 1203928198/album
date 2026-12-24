package com.example.ht.ai.util;

import com.example.ht.ai.dto.BankCardOcrResult;
import com.example.ht.ai.dto.BusinessLicenseOcrResult;
import com.example.ht.ai.dto.IdCardOcrResult;
import com.example.ht.ai.dto.WaybillOcrResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 身份证工具类
 * @author Truman
 */
public class OcrCovertUtils {

    private OcrCovertUtils() {}
    /**
     * 验证身份证号码格式
     */
    public static boolean validateIdNumberFormat(String idNumber) {
        if (idNumber == null) {
            return true;
        }

        return !idNumber.matches("^[1-9]\\d{5}(19|20)\\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\\d{3}[0-9Xx]$");
    }

    /**
     * 将身份证识别返回的 JSON 字符串解析为 IdCardInfo
     * @param jsonStr OCR返回的完整JSON字符串
     */
    public static IdCardOcrResult idCardParseFromJson(String jsonStr, Boolean isFront) {
        JsonObject wordsResult = JsonParser.parseString(jsonStr).getAsJsonObject();

        IdCardOcrResult idCard = new IdCardOcrResult();

        if (isFront) {
            // 解析正面信息
            idCard.setName(wordsResult.getAsJsonObject("姓名").get("words").getAsString());
            idCard.setGender(wordsResult.getAsJsonObject("性别").get("words").getAsString());
            idCard.setEthnicity(wordsResult.getAsJsonObject("民族").get("words").getAsString());
            idCard.setBirthday(wordsResult.getAsJsonObject("出生").get("words").getAsString());
            idCard.setIdNumber(wordsResult.getAsJsonObject("公民身份号码").get("words").getAsString());
            idCard.setAddress(wordsResult.getAsJsonObject("住址").get("words").getAsString());
        } else {
            // 反面信息解析
            if (wordsResult.has("签发机关")) {
                idCard.setIssueAuthority(wordsResult.getAsJsonObject("签发机关").get("words").getAsString());
            }
            if (wordsResult.has("签发日期")) {
                idCard.setIssueDate(wordsResult.getAsJsonObject("签发日期").get("words").getAsString());
            }
            if (wordsResult.has("失效日期")) {
                idCard.setExpirationDate(wordsResult.getAsJsonObject("失效日期").get("words").getAsString());
            }
        }

        return idCard;
    }

    public static BankCardOcrResult bankCardParseFromJson(String jsonStr) {
        JsonObject result = JsonParser.parseString(jsonStr).getAsJsonObject();
        BankCardOcrResult bankCard = new BankCardOcrResult();
        bankCard.setBankCardNumber(result.get("bank_card_number").getAsString());
        bankCard.setBankName(result.get("bank_name").getAsString());
        bankCard.setBankCardType(result.get("bank_card_type").getAsInt());
        bankCard.setValidDate(result.get("valid_date").getAsString());
        return bankCard;
    }

    public static BusinessLicenseOcrResult businessLicenseParseFromJson(String jsonStr) {
        JsonObject wordsResult = JsonParser.parseString(jsonStr).getAsJsonObject();
        BusinessLicenseOcrResult result = new BusinessLicenseOcrResult();
        result.setCompanyName(wordsResult.getAsJsonObject("单位名称").get("words").getAsString());
        result.setLegalRepresentative(wordsResult.getAsJsonObject("法人").get("words").getAsString());
        result.setType(wordsResult.getAsJsonObject("类型").get("words").getAsString());
        result.setAddress(wordsResult.getAsJsonObject("地址").get("words").getAsString());
        result.setSocialCreditCode(wordsResult.getAsJsonObject("社会信用代码").get("words").getAsString());
        result.setCertificateNumber(wordsResult.getAsJsonObject("证件编号").get("words").getAsString());
        result.setRegisteredCapital(wordsResult.getAsJsonObject("注册资本").get("words").getAsString());
        result.setPaidUpCapital(wordsResult.getAsJsonObject("实收资本").get("words").getAsString());
        result.setEstablishmentDate(convertToStandardFormat(wordsResult.getAsJsonObject("成立日期").get("words").getAsString()));
        result.setValidityStartDate(convertToStandardFormat(wordsResult.getAsJsonObject("有效期起始日期").get("words").getAsString()));
        result.setValidityEndDate(convertToStandardFormat(wordsResult.getAsJsonObject("有效期").get("words").getAsString()));
        result.setApprovalDate(convertToStandardFormat(wordsResult.getAsJsonObject("核准日期").get("words").getAsString()));
        result.setBusinessScope(wordsResult.getAsJsonObject("经营范围").get("words").getAsString());
        result.setRegistrationAuthority(wordsResult.getAsJsonObject("登记机关").get("words").getAsString());
        result.setTaxRegistrationNumber(wordsResult.getAsJsonObject("税务登记号").get("words").getAsString());
        result.setBusinessForm(wordsResult.getAsJsonObject("组成形式").get("words").getAsString());
        return result;
    }

    /**
     * 将中文日期格式转换为标准格式(yyyy-MM-dd)
     * @param chineseDate 中文日期字符串，如"2016年10月10日"
     * @return 标准格式日期字符串，如"2016-10-10"
     * @throws ParseException 当日期格式不合法时抛出异常
     */
    public static String convertToStandardFormat(String chineseDate) {
        // 定义中文日期格式
        SimpleDateFormat chineseFormat = new SimpleDateFormat("yyyy年MM月dd日");
        // 定义标准日期格式
        SimpleDateFormat standardFormat = new SimpleDateFormat("yyyy-MM-dd");

        // 解析中文日期字符串为Date对象
        Date date;
        try {
            date = chineseFormat.parse(chineseDate);
        } catch (ParseException e) {
            return "";
        }
        // 将Date对象格式化为标准格式字符串
        return standardFormat.format(date);
    }

    public static List<WaybillOcrResult> convertWaybillParseFromJson(String json) {
        ArrayList<WaybillOcrResult> result = new ArrayList<>();
        JsonArray wordsResult = JsonParser.parseString(json).getAsJsonArray();
        for (JsonElement element : wordsResult) {
            WaybillOcrResult ocrResult = new WaybillOcrResult();
            JsonObject body = element.getAsJsonObject();
            ocrResult.setBarCode(findFiledList(body, "bar_code"));
            ocrResult.setWaybillNumber(findFiledList(body, "waybill_number"));
            ocrResult.setThreeSegmentCode(findFiledList(body, "three_segment_code"));
            ocrResult.setRecipientName(findFiledList(body, "recipient_name"));
            ocrResult.setSenderName(findFiledList(body, "sender_name"));
            ocrResult.setRecipientAddr(findFiledList(body, "recipient_addr"));
            ocrResult.setSenderAddr(findFiledList(body, "sender_addr"));
            ocrResult.setRecipientPhone(findFiledList(body, "recipient_phone"));
            ocrResult.setSenderPhone(findFiledList(body, "sender_phone"));
            result.add(ocrResult);
        }
        return result;
    }

    private static List<String> findFiledList(JsonObject body, String filed) {
        ArrayList<String> res = new ArrayList<>();
        JsonArray array = body.getAsJsonArray(filed);
        for (JsonElement element : array) {
            res.add(element.getAsJsonObject().get("word").getAsString());
        }
        return res;
    }
}
