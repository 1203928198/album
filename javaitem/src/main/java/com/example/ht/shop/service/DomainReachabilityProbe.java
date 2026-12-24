package com.example.ht.shop.service;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 自有域名可达性探测。
 *
 * <p>只做一次 TCP 连接探测：把域名已经解析出来的 IP 逐个连一次目标端口，
 * 任一个连通即视为可达。之所以不直接用 HTTP 请求，是因为：
 * <ul>
 *   <li>审核阶段域名指向的是我们自己的服务器，nginx 的 server 块可能还没生成
 *       （部署任务尚未执行），HTTP 状态码不能反映"能不能访问"；TCP 连通性则与 server_name 无关，
 *       只反映网络链路 + 服务是否监听，因此可以安全地作为"可失败"的硬校验；</li>
 *   <li>纯 socket 探测不引入任何新依赖（{@code InetAddress} 本来就在用），且可以直接单测。</li>
 * </ul>
 *
 * <p>探测有明确超时（默认 {@link #DEFAULT_CONNECT_TIMEOUT_MS} 毫秒/每个 IP），
 * 最坏耗时 = IP 个数 × 超时，不会无限阻塞；每个失败原因都会被归类成可读中文。
 */
public class DomainReachabilityProbe {

    /** 单个 IP 的连接超时（毫秒）。 */
    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 3000;

    /** 失败类型：DNS 没有给出任何可用 IP（域名未解析到我们的服务器）。 */
    public static final String FAILURE_DNS_UNRESOLVED = "DNS_UNRESOLVED";

    /** 失败类型：能解析出 IP，但目标端口连不上（防火墙/安全组未放通，或服务未监听）。 */
    public static final String FAILURE_PORT_UNREACHABLE = "PORT_UNREACHABLE";

    private final int connectTimeoutMs;

    public DomainReachabilityProbe() {
        this(DEFAULT_CONNECT_TIMEOUT_MS);
    }

    public DomainReachabilityProbe(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs > 0 ? connectTimeoutMs : DEFAULT_CONNECT_TIMEOUT_MS;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    /**
     * 探测 {@code resolvedIps} 上 {@code port} 端口是否可达。
     *
     * @param domain      域名（仅用于拼装可读原因文案）
     * @param resolvedIps 域名已解析出的 IP 列表（由调用方通过 {@code InetAddress.getAllByName} 得到）
     * @param port        目标端口（HTTP=80，HTTPS=443）
     */
    public ProbeResult probe(String domain, Collection<String> resolvedIps, int port) {
        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException("端口不合法: " + port);
        }
        Set<String> ips = new LinkedHashSet<>();
        if (resolvedIps != null) {
            for (String ip : resolvedIps) {
                if (ip != null && !ip.trim().isEmpty()) {
                    ips.add(ip.trim());
                }
            }
        }
        if (ips.isEmpty()) {
            return ProbeResult.failed(FAILURE_DNS_UNRESOLVED,
                    "域名 " + domain + " 未解析到我们的服务器（DNS 没有返回任何 IP）");
        }

        String lastFailure = "连接失败";
        for (String ip : ips) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(InetAddress.getByName(ip), port), connectTimeoutMs);
                return ProbeResult.reachable(
                        "域名已解析到 " + ip + "，端口 " + port + " 连接正常");
            } catch (SocketTimeoutException e) {
                lastFailure = ip + " 连接超时（" + connectTimeoutMs + "ms 内未建立连接）";
            } catch (ConnectException e) {
                lastFailure = ip + " 连接被拒绝（端口 " + port + " 没有服务在监听）";
            } catch (UnknownHostException e) {
                lastFailure = ip + " 不是可用的 IP 地址";
            } catch (Exception e) {
                lastFailure = ip + " " + describe(e);
            } finally {
                try {
                    socket.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响探测结论
                }
            }
        }
        return ProbeResult.failed(FAILURE_PORT_UNREACHABLE,
                "域名已解析到我们的服务器（" + String.join(", ", ips) + "），但端口 " + port
                        + " 无法连接：" + lastFailure
                        + "。请确认该端口已放通（服务器防火墙 / 云安全组）且网站服务已启动");
    }

    private String describe(Exception e) {
        String message = e.getMessage();
        return message != null && !message.trim().isEmpty() ? message : e.getClass().getSimpleName();
    }

    /** 探测结论：是否可达 + 失败类型 + 可直接展示给管理员的中文原因。 */
    public static class ProbeResult {

        private final boolean reachable;
        private final String failureType;
        private final String reason;

        private ProbeResult(boolean reachable, String failureType, String reason) {
            this.reachable = reachable;
            this.failureType = failureType;
            this.reason = reason;
        }

        static ProbeResult reachable(String reason) {
            return new ProbeResult(true, null, reason);
        }

        static ProbeResult failed(String failureType, String reason) {
            return new ProbeResult(false, failureType, reason);
        }

        public boolean isReachable() {
            return reachable;
        }

        /** 仅失败时有值，见 {@link #FAILURE_DNS_UNRESOLVED} / {@link #FAILURE_PORT_UNREACHABLE}。 */
        public String getFailureType() {
            return failureType;
        }

        public String getReason() {
            return reason;
        }
    }
}
