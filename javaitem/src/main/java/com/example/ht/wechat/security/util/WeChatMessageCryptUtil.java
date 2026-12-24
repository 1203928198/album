package com.example.ht.wechat.security.util;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

public final class WeChatMessageCryptUtil {

    private WeChatMessageCryptUtil() {
    }

    public static String decrypt(String encodingAesKey, String appId, String encryptedBase64) throws Exception {
        byte[] aesKey = Base64.getDecoder().decode(encodingAesKey + "=");
        byte[] iv = Arrays.copyOfRange(aesKey, 0, 16);

        Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
        SecretKeySpec keySpec = new SecretKeySpec(aesKey, "AES");
        cipher.init(Cipher.DECRYPT_MODE, keySpec, new IvParameterSpec(iv));

        byte[] encrypted = Base64.getDecoder().decode(encryptedBase64);
        byte[] plainPadded = cipher.doFinal(encrypted);
        byte[] plain = pkcs7Unpad(plainPadded);

        int xmlLength = readNetworkOrderInt(Arrays.copyOfRange(plain, 16, 20));
        int xmlOffset = 20;
        if (xmlLength < 0 || xmlOffset + xmlLength > plain.length) {
            throw new IllegalArgumentException("invalid decrypted length");
        }
        String xml = new String(plain, xmlOffset, xmlLength, StandardCharsets.UTF_8);
        String fromAppId = new String(plain, xmlOffset + xmlLength, plain.length - (xmlOffset + xmlLength), StandardCharsets.UTF_8).trim();
        if (appId != null && !appId.trim().isEmpty() && !fromAppId.equals(appId)) {
            throw new IllegalArgumentException("appid mismatch");
        }
        return xml;
    }

    private static int readNetworkOrderInt(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        buffer.order(ByteOrder.BIG_ENDIAN);
        return buffer.getInt();
    }

    private static byte[] pkcs7Unpad(byte[] decrypted) {
        int pad = decrypted[decrypted.length - 1] & 0xFF;
        if (pad < 1 || pad > 32) {
            return decrypted;
        }
        return Arrays.copyOfRange(decrypted, 0, decrypted.length - pad);
    }
}

