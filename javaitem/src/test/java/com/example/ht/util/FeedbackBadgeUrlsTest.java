package com.example.ht.util;

import com.example.ht.newdata.service.SystemConfigService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FeedbackBadgeUrlsTest {
    private BadgeUrlResolver resolver() {
        SystemConfigService config=mock(SystemConfigService.class);when(config.getBaseDomain()).thenReturn("https://api.example.test/");when(config.getFileBaseUrl()).thenReturn("https://img.example.test/api/files/");return new BadgeUrlResolver(config);
    }
    @Test void resolvesEverySupportedLegacyPathWithoutDuplicatingFilesPrefix() {
        BadgeUrlResolver resolver=resolver();for(String path:new String[]{"images/agent/a.png","/images/agent/a.png","/api/files/images/agent/a.png","files/images/agent/a.png"})assertEquals("https://img.example.test/api/files/images/agent/a.png",resolver.resolve(path));
        assertEquals("https://api.example.test/uploads/a.png",resolver.resolve("/uploads/a.png"));
        assertEquals("https://external.example.test/a.png?sign=1",resolver.resolve("https://external.example.test/a.png?sign=1"));
        assertEquals("https://external.example.test/a.png",resolver.resolve("//external.example.test/a.png"));
    }
    @Test void rejectsDiskPathsUnsafeSchemesAndMissingDomains() {
        BadgeUrlResolver resolver=resolver();for(String path:new String[]{"C:\\uploads\\a.png","javascript:alert(1)","/var/data/a.png","../secret"," ",null})assertNull(resolver.resolve(path));
        SystemConfigService config=mock(SystemConfigService.class);assertNull(new BadgeUrlResolver(config).resolve("images/a.png"));
    }
}
