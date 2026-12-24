package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.imagesearch.service.UserVectorSyncStatusService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserVectorSyncStatusControllerTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void syncHistoryUsesAuthenticatedOwnerAndNeverPlatformWorkerHistory() {
        UserVectorSyncStatusService vectorService = mock(UserVectorSyncStatusService.class);
        ImageSearchSyncStatsService statsService = mock(ImageSearchSyncStatsService.class);
        UserVectorSyncStatusController controller =
                new UserVectorSyncStatusController(vectorService, statsService);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("37", null));

        Map<String, Object> ownerHistory = new LinkedHashMap<>();
        ownerHistory.put("scope", "current_owner");
        ownerHistory.put("items", new ArrayList<>());
        when(statsService.ownerHistory(null, 37L, 168)).thenReturn(ownerHistory);

        Result<Map<String, Object>> result = controller.syncHistory(168);

        assertEquals(200, result.getCode());
        assertEquals("current_owner", result.getData().get("scope"));
        assertFalse(result.getData().containsKey("nodes"));
        verify(statsService).ownerHistory(null, 37L, 168);
        verify(statsService, never()).workerHistory(null, 168);
    }
}
