package com.example.ht.security;

import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdministratorMapper;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FeedbackUploadPolicyTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void login() { SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("7",null,Collections.singletonList(new SimpleGrantedAuthority(SecurityUserUtil.ROLE_BACKOFFICE_ADMIN)))); }
    @Test void exactPostUploadWhitelistWorksWithoutOperationCodeIncludingContextPath() {
        login(); AdministratorMapper mapper=mock(AdministratorMapper.class);
        AdminOperationCodeInterceptor interceptor=new AdminOperationCodeInterceptor(mapper,mock(PasswordEncoder.class));
        for(String path:Arrays.asList("/local-file/upload","/local-file/upload/dto","/local-file/upload/dtot","/local-file/upload/batch","/local-file/upload/from-url","/local-file/upload-text")) {
            MockHttpServletRequest request=new MockHttpServletRequest("POST","/api"+path);request.setContextPath("/api");
            assertTrue(interceptor.preHandle(request,new MockHttpServletResponse(),new Object()),path);
        }
        verifyNoInteractions(mapper);
    }
    @Test void savingDeletingAndLookalikePathsStillRequireCode() {
        login(); AdminOperationCodeInterceptor interceptor=new AdminOperationCodeInterceptor(mock(AdministratorMapper.class),mock(PasswordEncoder.class));
        for(String path:Arrays.asList("/admin/system-config/batch-update","/local-file/delete","/local-file/upload/erase","/local-file/upload-text-extra"))
            assertThrows(BusinessException.class,()->interceptor.preHandle(new MockHttpServletRequest("POST",path),new MockHttpServletResponse(),new Object()));
        assertThrows(BusinessException.class,()->interceptor.preHandle(new MockHttpServletRequest("DELETE","/local-file/upload/dtot"),new MockHttpServletResponse(),new Object()));
    }
    @Test void configuredOperationCodeStillValidatesOnBusinessSave() {
        login(); AdministratorMapper mapper=mock(AdministratorMapper.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
        Administrator a=new Administrator();a.setStatus(0);a.setOperationCode("encoded");when(mapper.selectById(7L)).thenReturn(a);when(encoder.matches("correct","encoded")).thenReturn(true);
        AdminOperationCodeInterceptor interceptor=new AdminOperationCodeInterceptor(mapper,encoder);
        MockHttpServletRequest request=new MockHttpServletRequest("PUT","/admin/feature-entries");request.addHeader(AdminOperationCodeInterceptor.HEADER_NAME,"wrong");
        assertThrows(BusinessException.class,()->interceptor.preHandle(request,new MockHttpServletResponse(),new Object()));
        request.removeHeader(AdminOperationCodeInterceptor.HEADER_NAME);request.addHeader(AdminOperationCodeInterceptor.HEADER_NAME,"correct");assertTrue(interceptor.preHandle(request,new MockHttpServletResponse(),new Object()));
    }
}
