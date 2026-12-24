package com.example.ht.monitor;

import com.example.ht.exception.BusinessException;
import com.example.ht.util.AdminPermissionUtil;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackServiceHealthTest {
    @Test @SuppressWarnings("unchecked") void showsActualStatesAndNeverReturnsConnectionSecrets() {
        HealthContributorRegistry registry=mock(HealthContributorRegistry.class);
        when(registry.getContributor("db")).thenReturn((HealthIndicator)()->Health.up().withDetail("password","secret-value").build());
        when(registry.getContributor("rabbit")).thenReturn((HealthIndicator)()->Health.down().withDetail("connection","private-host").build());
        AdminServiceHealthService service=new AdminServiceHealthService(registry);
        try {Map<String,Object> result=service.check();List<Map<String,Object>> rows=(List<Map<String,Object>>)result.get("services");assertEquals("UP",rows.get(0).get("status"));assertEquals("NOT_CONFIGURED",rows.get(1).get("status"));assertEquals("DOWN",rows.get(2).get("status"));assertFalse(result.toString().contains("secret-value"));assertFalse(result.toString().contains("private-host"));assertSame(result,service.check());}
        finally {service.close();}
    }
    @Test @SuppressWarnings("unchecked") void timeoutReturnsWithinBudgetAndDoesNotPreventOtherServicesCompleting() {
        HealthContributorRegistry registry=mock(HealthContributorRegistry.class);
        when(registry.getContributor("db")).thenReturn((HealthIndicator)()->{try{Thread.sleep(10000);}catch(InterruptedException e){Thread.currentThread().interrupt();}return Health.down().build();});
        when(registry.getContributor("redis")).thenReturn((HealthIndicator)()->Health.up().build());
        AdminServiceHealthService service=new AdminServiceHealthService(registry);long started=System.nanoTime();
        try {List<Map<String,Object>> rows=(List<Map<String,Object>>)service.check().get("services");assertEquals("TIMEOUT",rows.get(0).get("status"));assertEquals("UP",rows.get(1).get("status"));assertTrue((Long)rows.get(1).get("elapsedMs")<1000);assertTrue((System.nanoTime()-started)/1000000<5000);}
        finally {service.close();}
    }
    @Test void controllerDoesNotProbeForUnauthorizedAdmin() {
        AdminPermissionUtil permission=mock(AdminPermissionUtil.class);AdminServiceHealthService service=mock(AdminServiceHealthService.class);doThrow(new BusinessException(403,"拒绝")).when(permission).checkAdminPermission(anyString(),eq("system:settings"));
        assertThrows(BusinessException.class,()->new AdminServiceHealthController(service,permission).check());verifyNoInteractions(service);
    }
}
