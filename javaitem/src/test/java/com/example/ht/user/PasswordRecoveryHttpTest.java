package com.example.ht.user;

import com.example.ht.user.controller.PasswordResetController;
import com.example.ht.user.dto.PasswordResetRequest;
import com.example.ht.user.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordRecoveryHttpTest {
    @Test void anonymousRecoveryEndpointsBindAndReturnOnlyTheRecoveredAccountId() throws Exception {
        PasswordResetService service=mock(PasswordResetService.class);when(service.reset(any())).thenReturn(7L);
        MockMvc api=MockMvcBuilders.standaloneSetup(new PasswordResetController(service)).build();
        api.perform(post("/user/auth/password-reset/code").contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"13800000007\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        api.perform(post("/user/auth/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"13800000007\",\"code\":\"123456\",\"newPassword\":\"new-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(7)).andExpect(jsonPath("$.password").doesNotExist());
        verify(service).sendCode(eq("13800000007"),anyString());verify(service).reset(any(PasswordResetRequest.class));
    }
    @Test void malformedOrBypassCodesNeverReachTheResetService() throws Exception {
        PasswordResetService service=mock(PasswordResetService.class);MockMvc api=MockMvcBuilders.standaloneSetup(new PasswordResetController(service)).build();
        api.perform(post("/user/auth/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"13800000007\",\"code\":\"GRACE\",\"newPassword\":\"new-password\"}"))
                .andExpect(status().isBadRequest());
        api.perform(post("/user/auth/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"bad\",\"code\":\"123456\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
}
