package com.example.ht.feature;

import com.example.ht.exception.BusinessException;
import com.example.ht.util.AdminPermissionUtil;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackFeatureEntriesTest {
    private FeatureEntryService service(String json) {
        JdbcTemplate db=mock(JdbcTemplate.class);when(db.queryForList(anyString(),eq(String.class),eq(FeatureEntryService.CONFIG_KEY))).thenReturn(json==null?Collections.emptyList():Collections.singletonList(json));return new FeatureEntryService(db);
    }
    @Test void unconfiguredKeepsExistingEntriesEnabledAndReturnedMapCannotChangeCache() {
        FeatureEntryService service=service(null);Map<String,Boolean> values=service.read();assertEquals(3,values.size());assertFalse(values.containsValue(false));values.put("materialSync",false);assertTrue(service.read().get("materialSync"));
    }
    @Test void savingIsAtomicAndImmediatelyBlocksDisabledEntries() {
        FeatureEntryService service=service(null);Map<String,Boolean> values=service.read();values.put("materialSync",false);service.save(values);
        assertThrows(BusinessException.class,()->service.requireEnabled("materialSync"));assertDoesNotThrow(()->service.requireEnabled("oneClickTransfer"));
        values.put("materialSync",true);service.save(values);assertDoesNotThrow(()->service.requireEnabled("materialSync"));
        values.put("unknown",true);assertThrows(BusinessException.class,()->service.save(values));
    }
    @Test void corruptStoredConfigFailsClosedRatherThanReopeningFeatures() {
        FeatureEntryService service=service("{\"materialSync\":false}");assertThrows(BusinessException.class,service::read);assertThrows(BusinessException.class,()->service.requireEnabled("materialSync"));
    }
    @Test void methodGateCannotBeBypassedByCallingExecutionEndpointDirectly() {
        FeatureEntryService service=service("{\"materialSync\":false,\"oneClickTransfer\":true,\"autoTransfer\":true}");
        AspectJProxyFactory factory=new AspectJProxyFactory(new Execution());factory.addAspect(new FeatureEntryAspect(service));Execution execution=factory.getProxy();
        assertThrows(BusinessException.class,execution::start);assertEquals("stopped",execution.stop());
    }
    public static class Execution {
        @FeatureEntryRequired("materialSync") public String start() {return "started";}
        public String stop() {return "stopped";}
    }
    @Test void adminReadAndWriteRequirePermissionButPublicReadContainsOnlyFlags() {
        FeatureEntryService service=service(null);AdminPermissionUtil permission=mock(AdminPermissionUtil.class);
        FeatureEntryController controller=new FeatureEntryController(service,permission);assertEquals(3,controller.publicRead().getData().size());verifyNoInteractions(permission);
        doThrow(new BusinessException(403,"拒绝")).when(permission).checkAdminPermission(anyString(),eq("system:settings"));
        assertThrows(BusinessException.class,controller::read);assertThrows(BusinessException.class,()->controller.save(new LinkedHashMap<>()));
    }
}
