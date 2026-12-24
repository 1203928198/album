package com.example.ht.wechat.security.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeChatSignatureUtilTest {

    @Test
    void sha1Sorted_shouldMatchKnownValue() {
        String sig = WeChatSignatureUtil.sha1Sorted("token", "1415273589", "1402929516");
        assertEquals("0bf95488031a63e6da4966ebab971ff7537542ea", sig);

        String msgSig = WeChatSignatureUtil.sha1Sorted("token", "1415273589", "1402929516", "encrypt");
        assertEquals("db0b237caba552c2183e91e5ffc98fcf53bc45a2", msgSig);
    }

    @Test
    void verifySignature_shouldWork() {
        assertTrue(WeChatSignatureUtil.verifySignature("token", "1415273589", "1402929516", "0bf95488031a63e6da4966ebab971ff7537542ea"));
        assertFalse(WeChatSignatureUtil.verifySignature("token", "1415273589", "1402929516", "bad"));
    }

    @Test
    void verifyMsgSignature_shouldWork() {
        assertTrue(WeChatSignatureUtil.verifyMsgSignature("token", "1415273589", "1402929516", "encrypt", "db0b237caba552c2183e91e5ffc98fcf53bc45a2"));
        assertFalse(WeChatSignatureUtil.verifyMsgSignature("token", "1415273589", "1402929516", "encrypt", "bad"));
    }
}

