package com.example.ht.textregex;

import com.example.ht.common.Result;
import com.example.ht.ocr.service.TransferOcrProcessingService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.AiSettingsDTO;
import com.example.ht.user.service.UserSettingsService;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackRecognitionRulesTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private Map<String,List<String>> rules() { return new LinkedHashMap<>(TextRegexConfigService.defaultRules()); }
    private TextRegexConfigService config(String raw) {
        JdbcTemplate db=mock(JdbcTemplate.class);when(db.queryForList(anyString(),eq(String.class),eq(TextRegexConfigService.CONFIG_KEY))).thenReturn(raw==null?Collections.emptyList():Collections.singletonList(raw));
        return new TextRegexConfigService(db);
    }
    @Test void legacyFourGroupConfigurationRemainsReadableAndUsesCodeDefaults() {
        CodeRecognitionService service=new CodeRecognitionService(config("{\"contactMask\":null,\"priceMask\":null,\"priceExtract\":null,\"imageContact\":null}"));
        assertEquals("AB-123",service.extract("productCode","货号:AB-123"));assertEquals("1234567890123",service.extract("barcode","EAN:1234567890123"));
        assertNull(service.extract("barcode","1234567890123456789"));
    }
    @Test void customRulesReplaceDefaultsAndOnlyAcceptValidCapturedValues() {
        Map<String,List<String>> rules=rules();rules.put("productCodeExtract",Collections.singletonList("款式=([A-Z0-9-]+)"));rules.put("barcodeExtract",Collections.singletonList("编码=([0-9]+)"));
        CodeRecognitionService service=new CodeRecognitionService(config(TextRegexConfigService.encode(rules)));
        assertEquals("AA-7",service.extract("productCode","款式=AA-7"));assertNull(service.extract("productCode","货号:AB-123"));
        assertEquals("12345678",service.extract("barcode","编码=12345678"));assertNull(service.extract("barcode","编码=123"));
        assertThrows(IllegalArgumentException.class,()->service.extract("unknown","abc"));
        assertThrows(IllegalArgumentException.class,()->service.extract("barcode",String.join("",Collections.nCopies(20001,"x"))));
    }
    @Test void validationRejectsBrokenOrNonCapturingRulesAndIncompleteSave() {
        Map<String,List<String>> rules=rules();rules.put("barcodeExtract",Collections.singletonList("["));assertThrows(IllegalArgumentException.class,()->TextRegexConfigService.encode(rules));
        rules.put("barcodeExtract",Collections.singletonList("[0-9]+"));assertThrows(IllegalArgumentException.class,()->TextRegexConfigService.encode(rules));
        rules.remove("barcodeExtract");assertThrows(IllegalArgumentException.class,()->TextRegexConfigService.encode(rules));
    }
    @Test void invalidateMakesNewPolicyEffectiveImmediately() {
        JdbcTemplate db=mock(JdbcTemplate.class);AtomicReference<String> raw=new AtomicReference<>();
        when(db.queryForList(anyString(),eq(String.class),eq(TextRegexConfigService.CONFIG_KEY))).thenAnswer(call->raw.get()==null?Collections.emptyList():Collections.singletonList(raw.get()));
        TextRegexConfigService config=new TextRegexConfigService(db);CodeRecognitionService service=new CodeRecognitionService(config);
        assertEquals("AB-7",service.extract("productCode","货号:AB-7"));Map<String,List<String>> rules=rules();rules.put("productCodeExtract",Collections.singletonList("款式=([A-Z0-9-]+)"));raw.set(TextRegexConfigService.encode(rules));config.invalidate();
        assertNull(service.extract("productCode","货号:AB-7"));assertEquals("BB-9",service.extract("productCode","款式=BB-9"));
    }
    @Test void realOcrResultAndTransferProcessorUseSameConfiguredPolicy() {
        Map<String,List<String>> rules=rules();rules.put("productCodeExtract",Collections.singletonList("款式=([A-Z0-9-]+)"));CodeRecognitionService service=new CodeRecognitionService(config(TextRegexConfigService.encode(rules)));
        for(Class<?> type:Arrays.asList(TransferOcrProcessingService.class,com.example.ht.product.processor.ProductTransferProcessor.class)) {
            Object processor=mock(type,CALLS_REAL_METHODS);ReflectionTestUtils.setField(processor,"codeRecognitionService",service);
            assertEquals("AA-77",ReflectionTestUtils.invokeMethod(processor,"extractProductCodeFromText","款式=AA-77"));
            assertNull(ReflectionTestUtils.invokeMethod(processor,"extractProductCodeFromText","货号:AB-7"));
        }
    }
    @Test void endpointRejectsAnonymousAndDisabledSettingAndReturnsConfiguredResult() {
        UserSettingsService settings=mock(UserSettingsService.class);CodeRecognitionController controller=new CodeRecognitionController(new CodeRecognitionService(config(null)),settings);
        CodeRecognitionController.Request request=new CodeRecognitionController.Request();request.setKind("barcode");request.setText("EAN:12345678");
        assertEquals(401,controller.recognize(request).getCode());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("7",null));
        AiSettingsDTO flags=new AiSettingsDTO();flags.setBarcodeEnabled(false);when(settings.getAiSettings(7L)).thenReturn(flags);assertEquals(403,controller.recognize(request).getCode());
        flags.setBarcodeEnabled(true);Result<Map<String,String>> response=controller.recognize(request);assertEquals(200,response.getCode());assertEquals("12345678",response.getData().get("value"));
    }
}
