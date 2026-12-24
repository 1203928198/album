package com.example.ht.shop.service;

import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自有域名可达性探测单测（需求：管理端"点检测就通过"修复）。
 *
 * <p>覆盖三类结论：端口连通、能解析但端口连不上、DNS 没有解析结果。</p>
 */
class DomainReachabilityProbeTest {

    private final DomainReachabilityProbe probe = new DomainReachabilityProbe(1000);

    @Test
    void 端口监听时可探测成功() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            DomainReachabilityProbe.ProbeResult result =
                    probe.probe("shop.example.com", Collections.singletonList("127.0.0.1"), port);
            assertTrue(result.isReachable(), result.getReason());
            assertNull(result.getFailureType());
            assertTrue(result.getReason().contains("端口 " + port + " 连接正常"), result.getReason());
        }
    }

    @Test
    void 能解析但端口连不上时失败且原因是连接被拒绝() throws Exception {
        int closedPort;
        try (ServerSocket server = new ServerSocket(0)) {
            closedPort = server.getLocalPort();
        }
        DomainReachabilityProbe.ProbeResult result =
                probe.probe("shop.example.com", Collections.singletonList("127.0.0.1"), closedPort);
        assertFalse(result.isReachable());
        assertEquals(DomainReachabilityProbe.FAILURE_PORT_UNREACHABLE, result.getFailureType());
        assertTrue(result.getReason().contains("已解析到我们的服务器"), result.getReason());
        assertTrue(result.getReason().contains("端口 " + closedPort + " 无法连接"), result.getReason());
        assertTrue(result.getReason().contains("127.0.0.1"), result.getReason());
    }

    @Test
    void 多个IP时任一可用即视为可达() throws Exception {
        int closedPort;
        try (ServerSocket server = new ServerSocket(0)) {
            closedPort = server.getLocalPort();
        }
        DomainReachabilityProbe.ProbeResult result;
        try (ServerSocket server = new ServerSocket(0)) {
            // 第一个 IP 连通即返回，不依赖后续 IP 的解析行为
            result = probe.probe("shop.example.com",
                    Arrays.asList("127.0.0.1", "127.0.0.2"), server.getLocalPort());
            assertTrue(result.isReachable(), result.getReason());
        }
        // 反向：IP 都不可达时结论是失败
        DomainReachabilityProbe.ProbeResult failed =
                probe.probe("shop.example.com", Arrays.asList("127.0.0.1"), closedPort);
        assertFalse(failed.isReachable());
        assertEquals(DomainReachabilityProbe.FAILURE_PORT_UNREACHABLE, failed.getFailureType());
    }

    @Test
    void DNS没有解析结果时失败类型是未解析() {
        DomainReachabilityProbe.ProbeResult empty =
                probe.probe("shop.example.com", Collections.<String>emptyList(), 80);
        assertFalse(empty.isReachable());
        assertEquals(DomainReachabilityProbe.FAILURE_DNS_UNRESOLVED, empty.getFailureType());
        assertTrue(empty.getReason().contains("未解析到我们的服务器"), empty.getReason());

        DomainReachabilityProbe.ProbeResult nullIps = probe.probe("shop.example.com", null, 80);
        assertFalse(nullIps.isReachable());
        assertEquals(DomainReachabilityProbe.FAILURE_DNS_UNRESOLVED, nullIps.getFailureType());
    }

    @Test
    void 默认超时与非法端口校验() {
        assertEquals(DomainReachabilityProbe.DEFAULT_CONNECT_TIMEOUT_MS,
                new DomainReachabilityProbe().getConnectTimeoutMs());
        assertEquals(DomainReachabilityProbe.DEFAULT_CONNECT_TIMEOUT_MS,
                new DomainReachabilityProbe(0).getConnectTimeoutMs());
        assertThrows(IllegalArgumentException.class,
                () -> probe.probe("shop.example.com", Collections.singletonList("127.0.0.1"), 0));
        assertThrows(IllegalArgumentException.class,
                () -> probe.probe("shop.example.com", Collections.singletonList("127.0.0.1"), 70000));
    }
}
