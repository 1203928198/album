package com.example.ht.security;

import com.example.ht.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 订单实名信息加密服务。
 *
 * <p>身份证号只以 AES-256-GCM 密文保存，密钥必须通过环境变量
 * {@code ORDER_IDENTITY_ENCRYPTION_KEY} 提供（Base64 编码的 32 字节随机值）。</p>
 */
@Service
public class OrderIdentityCryptoService {

    private static final String PREFIX = "OIDv1:";
    private static final int GCM_TAG_LENGTH = 128;
    private static final int IV_LENGTH = 12;

    @Value("${order.identity.encryption-key:${ORDER_IDENTITY_ENCRYPTION_KEY:}}")
    private String encryptionKey;

    public String encrypt(String plainText) {
        if (!StringUtils.hasText(plainText)) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, createSecretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "订单实名信息加密失败");
        }
    }

    public String decrypt(String cipherText) {
        if (!StringUtils.hasText(cipherText)) {
            return null;
        }
        if (!cipherText.startsWith(PREFIX)) {
            // 兼容历史数据；新订单不会以明文写入该字段。
            return cipherText;
        }
        try {
            byte[] payload = Base64.getDecoder().decode(cipherText.substring(PREFIX.length()));
            if (payload.length <= IV_LENGTH) {
                throw new IllegalArgumentException("无效的密文数据");
            }
            byte[] iv = Arrays.copyOfRange(payload, 0, IV_LENGTH);
            byte[] encrypted = Arrays.copyOfRange(payload, IV_LENGTH, payload.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, createSecretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "订单实名信息读取失败");
        }
    }

    private SecretKeySpec createSecretKey() {
        if (!StringUtils.hasText(encryptionKey)) {
            throw new BusinessException(500, "系统未配置订单实名信息加密密钥");
        }
        try {
            byte[] keyBytes = Base64.getDecoder().decode(encryptionKey.trim());
            if (keyBytes.length != 32) {
                throw new IllegalArgumentException("密钥长度不是 32 字节");
            }
            return new SecretKeySpec(keyBytes, "AES");
        } catch (IllegalArgumentException e) {
            throw new BusinessException(500, "订单实名信息加密密钥配置无效");
        }
    }
}
