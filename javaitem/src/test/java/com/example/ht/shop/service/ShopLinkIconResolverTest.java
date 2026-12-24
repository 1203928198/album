package com.example.ht.shop.service;

import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 相册链接图标取值解析（需求16 排查点4）。
 *
 * <p>核对结论：小程序设置页上传后提交的是 {@code data.fileUrl}（可直接访问的 URL），
 * 所以 linkIcon 正常就是 URL；这里只兜底"历史数据存了 docId"的情况。</p>
 */
class ShopLinkIconResolverTest {

    private SysDocService sysDocService;
    private ShopLinkIconResolver resolver;

    @BeforeEach
    void setUp() {
        sysDocService = mock(SysDocService.class);
        resolver = new ShopLinkIconResolver(sysDocService);
    }

    @Test
    void url原样返回() {
        assertEquals("https://cdn.example.com/a.png", resolver.resolve("https://cdn.example.com/a.png"));
        assertEquals("/api/files/local/images/a.png", resolver.resolve("  /api/files/local/images/a.png  "));
    }

    @Test
    void 空值返回null() {
        assertNull(resolver.resolve(null));
        assertNull(resolver.resolve(""));
        assertNull(resolver.resolve("   "));
        assertNull(resolver.resolve("\u3000"));
    }

    @Test
    void 纯数字按docId解析成可访问URL() {
        SysDoc doc = new SysDoc();
        doc.setId(12345L);
        when(sysDocService.getById(12345L)).thenReturn(doc);
        when(sysDocService.resolveAccessUrl(doc)).thenReturn("https://cdn.example.com/resolved.png");

        assertEquals("https://cdn.example.com/resolved.png", resolver.resolve("12345"));
    }

    @Test
    void docId解析不出URL时返回原值_不把商家数据抹掉() {
        when(sysDocService.getById(999L)).thenReturn(null);

        assertEquals("999", resolver.resolve("999"));
    }

    @Test
    void docId查询异常时返回原值() {
        when(sysDocService.getById(777L)).thenThrow(new RuntimeException("db down"));

        assertEquals("777", resolver.resolve("777"));
    }
}
