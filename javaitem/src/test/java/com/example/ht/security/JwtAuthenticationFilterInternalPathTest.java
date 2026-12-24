package com.example.ht.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 回归测试：部署器内部接口 /internal/domain-deploy/** 必须绕过 JWT 过滤器。
 *
 * <p>背景（2026-09-16）：自有域名部署器（certificate-deployer）只发送
 * {@code X-Deploy-Token} 请求头，不带 {@code Authorization: Bearer}。
 * JwtAuthenticationFilter.shouldSkipAuthentication() 原先没有放行 /internal/，
 * 导致部署器所有请求在进入 Controller 之前就被拦成 401 MISSING_AUTH_HEADER，
 * 部署任务永远领不到、nginx 配置永远不会被写入。
 * SimpleSecurityConfig 里对 /internal/domain-deploy/** 的 permitAll 拦不住这种情况，
 * 因为本过滤器比 Spring Security 的授权判断更早短路。
 */
class JwtAuthenticationFilterInternalPathTest {

    /** 用默认构造：放行路径不会触碰 JwtUtil/黑名单，因此两个 provider 为 null 也不影响。 */
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter();

    private boolean reachedChain(String method, String uri, MockHttpServletResponse response) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        AtomicBoolean reached = new AtomicBoolean(false);
        filter.doFilterInternal(request, response, (req, res) -> reached.set(true));
        return reached.get();
    }

    @Test
    void deployerClaimPathIsNotIntercepted() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(reachedChain("POST", "/api/internal/domain-deploy/tasks/claim", response),
                "带 /api 前缀（线上 context-path 为 /api）的部署器领任务接口必须放行");
        assertEquals(200, response.getStatus());
    }

    @Test
    void deployerCompleteAndFilePathsAreNotIntercepted() throws Exception {
        MockHttpServletResponse complete = new MockHttpServletResponse();
        assertTrue(reachedChain("POST", "/api/internal/domain-deploy/tasks/12/complete", complete),
                "任务完成回调必须放行");

        MockHttpServletResponse file = new MockHttpServletResponse();
        assertTrue(reachedChain("GET", "/api/internal/domain-deploy/files/34", file),
                "证书/私钥文件下载接口必须放行");
    }

    @Test
    void deployerPathsWithoutContextPrefixAreNotIntercepted() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(reachedChain("POST", "/internal/domain-deploy/tasks/claim", response),
                "不带 /api 前缀的写法同样必须放行");
    }

    @Test
    void normalBusinessPathIsStillRejected() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(reachedChain("GET", "/api/user/profile", response),
                "普通业务接口在缺少 Authorization 头时仍必须被拦下（确认放行范围没有被放大）");
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("MISSING_AUTH_HEADER"));
    }
}
