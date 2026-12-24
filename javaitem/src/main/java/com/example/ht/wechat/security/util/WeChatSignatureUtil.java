package com.example.ht.wechat.security.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

public final class WeChatSignatureUtil {

    private WeChatSignatureUtil() {
    }

    public static boolean verifySignature(String token, String timestamp, String nonce, String signature) {
        if (isBlank(token) || isBlank(timestamp) || isBlank(nonce) || isBlank(signature)) {
            return false;
        }
        String expected = sha1Sorted(token, timestamp, nonce);
        return signature.equalsIgnoreCase(expected);
    }

    public static boolean verifyMsgSignature(String token, String timestamp, String nonce, String encrypt, String msgSignature) {
        if (isBlank(token) || isBlank(timestamp) || isBlank(nonce) || isBlank(encrypt) || isBlank(msgSignature)) {
            return false;
        }
        String expected = sha1Sorted(token, timestamp, nonce, encrypt);
        return msgSignature.equalsIgnoreCase(expected);
    }

    public static String sha1Sorted(String... parts) {
        try {
            String[] copy = Arrays.copyOf(parts, parts.length);
            Arrays.sort(copy);
            StringBuilder sb = new StringBuilder();
            for (String p : copy) {
                sb.append(p);
            }
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return toHexLower(digest);
        } catch (Exception e) {
            return null;
        }
    }

    private static String toHexLower(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >>> 4) & 0x0F, 16));
            sb.append(Character.forDigit(b & 0x0F, 16));
        }
        return sb.toString();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}

