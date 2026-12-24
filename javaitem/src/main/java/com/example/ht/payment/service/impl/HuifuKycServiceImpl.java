package com.example.ht.payment.service.impl;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.asymmetric.Sign;
import cn.hutool.crypto.asymmetric.SignAlgorithm;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.payment.config.PaymentKycProperties;
import com.example.ht.payment.dto.HuifuKycRequestDTO;
import com.example.ht.payment.dto.HuifuKycResponseDTO;
import com.example.ht.payment.service.HuifuKycService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 汇付KYC服务实现
 * 说明：签名/字段以汇付文档为准；此处采用通用“参数排序后 RSA2 签名(base64)”方案。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HuifuKycServiceImpl implements HuifuKycService {

    private final PaymentKycProperties kycProps;

    @Override
    public HuifuKycResponseDTO kyc(HuifuKycRequestDTO req) {
        if (kycProps.isMock()) {
            HuifuKycResponseDTO mock = new HuifuKycResponseDTO();
            mock.setRespCode("0000");
            mock.setRespMsg("MOCK");
            mock.setPassed(kycProps.isMockPass());
            mock.setTransNo("MOCK-" + System.currentTimeMillis());
            mock.setExtra("{}");
            return mock;
        }

        if (kycProps.getBaseUrl() == null || kycProps.getApiPath() == null) {
            throw new BusinessException(ErrorCode.REMOTE_SERVICE_ERROR, "汇付KYC未配置网关地址或接口路径");
        }

        String url = kycProps.getBaseUrl() + kycProps.getApiPath();
        try {
            // 业务参数
            Map<String, Object> biz = new HashMap<>();
            biz.put("out_order_id", req.getOutOrderId());
            biz.put("name", req.getName());
            biz.put("cert_type", req.getCertType());
            biz.put("cert_no", req.getCertNo());
            biz.put("mobile", req.getMobile());

            // 公共参数（示例）
            Map<String, Object> common = new HashMap<>();
            common.put("org_id", kycProps.getOrgId());
            common.put("merchant_no", kycProps.getMerchantNo());
            common.put("app_id", kycProps.getAppId());
            common.put("sign_type", kycProps.getSignType());
            common.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));
            common.put("nonce_str", IdUtil.fastSimpleUUID());

            // 组装签名
            TreeMap<String, Object> toSign = new TreeMap<>();
            toSign.putAll(common);
            toSign.putAll(biz);
            String canonical = buildCanonicalQuery(toSign);
            String sign = signIfConfigured(canonical);

            // 组合最终请求体
            Map<String, Object> payload = new HashMap<>();
            payload.putAll(common);
            payload.putAll(biz);
            payload.put("sign", sign);

            String body = JSONUtil.toJsonStr(payload);
            HttpRequest httpReq = HttpUtil.createPost(url)
                    .charset(StandardCharsets.UTF_8)
                    .body(body)
                    .timeout(kycProps.getTimeoutMs())
                    .header("Content-Type", "application/json");

            HttpResponse httpResp = httpReq.execute();
            int status = httpResp.getStatus();
            String respBody = httpResp.body();
            log.info("Huifu KYC resp: status={}, body={}", status, respBody);
            if (status != 200) {
                throw new BusinessException(ErrorCode.REMOTE_SERVICE_ERROR, "汇付KYC HTTP错误:" + status);
            }
            Map<String, Object> m = JSONUtil.parseObj(respBody);
            HuifuKycResponseDTO resp = new HuifuKycResponseDTO();
            resp.setRespCode(String.valueOf(m.getOrDefault("resp_code", "")));
            resp.setRespMsg(String.valueOf(m.getOrDefault("resp_msg", "")));
            String pass = String.valueOf(m.getOrDefault("passed", "false"));
            resp.setPassed("true".equalsIgnoreCase(pass) || "Y".equalsIgnoreCase(pass));
            resp.setTransNo(String.valueOf(m.getOrDefault("trans_no", "")));
            resp.setExtra(respBody);
            return resp;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用汇付KYC失败", e);
            throw new BusinessException(ErrorCode.REMOTE_SERVICE_ERROR, "调用汇付KYC失败:" + e.getMessage());
        }
    }

    private String buildCanonicalQuery(Map<String, Object> params) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> e : params.entrySet()) {
            if (e.getValue() == null) continue;
            if (sb.length() > 0) sb.append('&');
            sb.append(e.getKey()).append('=').append(String.valueOf(e.getValue()));
        }
        return sb.toString();
    }

    private String signIfConfigured(String content) {
        if (kycProps.getPrivateKey() == null || kycProps.getSignType() == null) {
            throw new BusinessException(ErrorCode.REMOTE_SERVICE_ERROR, "汇付KYC签名参数未配置");
        }
        String type = kycProps.getSignType();
        if ("RSA2".equalsIgnoreCase(type) || "SHA256withRSA".equalsIgnoreCase(type)) {
            Sign signer = SecureUtil.sign(SignAlgorithm.SHA256withRSA, kycProps.getPrivateKey(), null);
            byte[] sig = signer.sign(content.getBytes(StandardCharsets.UTF_8));
            return Base64.encode(sig);
        }
        throw new BusinessException(ErrorCode.REMOTE_SERVICE_ERROR, "不支持的签名算法:" + type);
    }
}

