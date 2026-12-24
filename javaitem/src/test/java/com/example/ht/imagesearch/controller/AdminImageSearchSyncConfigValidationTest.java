package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.service.SyncHotConfigService;
import com.example.ht.security.PermissionService;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 保存接口的"两阶段写入 + 白名单"契约。
 *
 * <p>回归的是 2026-10-19 代码审查发现的两个缺陷：
 * <ul>
 *   <li>原实现边校验边写——前几项已落库后才返回"保存失败"，配置停在半生效状态；</li>
 *   <li>key 不做白名单——{@code system_config} 里还有 base_domain、微信支付 v3 key、
 *       短信 SecretKey，透传写入等于把"改搜图参数"的权限放大成"改任意系统配置"。</li>
 * </ul>
 *
 * <p>纯 Mockito 单测，不启动 Spring 上下文：{@code SecurityUserUtil.currentUserIdOrNull()}
 * 在没有 SecurityContext 时返回 null，配合 mock 的 PermissionService 即可。
 */
class AdminImageSearchSyncConfigValidationTest {

    private final SyncHotConfigService service = mock(SyncHotConfigService.class);
    private final AdminImageSearchSyncConfigController controller =
            new AdminImageSearchSyncConfigController(service, mock(PermissionService.class));

    @Test
    void rejectsWholeRequestWhenAnyKeyIsOutsideWhitelist() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("sync_image_max_embed_pixels", "1000000");
        // base_domain 是 system_config 里真实存在的键，但不在搜图参数白名单内
        body.put("base_domain", "http://attacker.example.com");
        when(service.validateSyncParam("sync_image_max_embed_pixels", "1000000")).thenReturn(true);
        when(service.validateSyncParam("base_domain", "http://attacker.example.com")).thenReturn(false);

        Result<Map<String, Object>> result = controller.updateSyncConfig(body);

        assertFalse(result.getSuccess());
        // 关键：合法的那个键也不能被写入，避免"半生效"
        verify(service, never()).setSyncParam(anyString(), anyString());
    }

    @Test
    void rejectsWholeRequestWhenValueIsOutOfRange() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("sync_image_max_pixels", "999999999999");  // 超过 meta.max
        when(service.validateSyncParam("sync_image_max_pixels", "999999999999")).thenReturn(false);

        Result<Map<String, Object>> result = controller.updateSyncConfig(body);

        assertFalse(result.getSuccess());
        verify(service, never()).setSyncParam(anyString(), anyString());
    }

    @Test
    void writesEveryKeyWhenAllValuesPassValidation() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("sync_image_max_embed_pixels", "1000000");
        body.put("sync_image_max_pixels", "40000000");
        when(service.validateSyncParam(anyString(), anyString())).thenReturn(true);
        when(service.setSyncParam(anyString(), anyString())).thenReturn(true);
        when(service.getSnapshot()).thenReturn(Collections.emptyMap());

        Result<Map<String, Object>> result = controller.updateSyncConfig(body);

        assertTrue(result.getSuccess());
        verify(service).setSyncParam("sync_image_max_embed_pixels", "1000000");
        verify(service).setSyncParam("sync_image_max_pixels", "40000000");
    }

    @Test
    void emptyBodyDoesNotWriteAnything() {
        Result<Map<String, Object>> result = controller.updateSyncConfig(Collections.emptyMap());

        assertFalse(result.getSuccess());
        verify(service, never()).setSyncParam(anyString(), anyString());
    }
}
