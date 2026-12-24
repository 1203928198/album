package com.example.ht.imagesearch.service.impl;

import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class ImageSearchServiceConfigServiceStatusTest {

    @Test
    void exposesPythonApiRuntimeMetadataFromHealthEndpoint() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            byte[] body = ("{\"ok\":true,\"mysql_ok\":true,\"qdrant_ok\":true,"
                    + "\"status\":\"active\",\"node_ip\":\"210.16.181.197\","
                    + "\"version\":\"20260830-test\","
                    + "\"started_at\":\"2026-08-30T00:00:00+00:00\","
                    + "\"uptime_seconds\":3600,"
                    + "\"last_heartbeat_time\":\"2026-08-30T01:00:00+00:00\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        try {
            ImageSearchServiceConfig config = new ImageSearchServiceConfig();
            config.setId(1L);
            config.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            config.setSearchProductsPath("/search/products");
            config.setTimeoutMs(3000);

            ImageSearchServiceEndpointResolver endpointResolver = mock(ImageSearchServiceEndpointResolver.class);
            when(endpointResolver.resolve(1L)).thenReturn(config);
            ImageSearchServiceConfigServiceImpl service = spy(
                    new ImageSearchServiceConfigServiceImpl(
                            endpointResolver,
                            new ObjectMapper()
                    )
            );
            doReturn(config).when(service).getById(1L);

            Map<String, Object> status = service.getStatus(1L);

            assertTrue(Boolean.TRUE.equals(status.get("ok")));
            assertEquals("active", status.get("apiStatus"));
            assertEquals("210.16.181.197", status.get("apiNodeIp"));
            assertEquals("20260830-test", status.get("apiVersion"));
            assertEquals("2026-08-30T00:00:00+00:00", status.get("startedAt"));
            assertEquals(3600, status.get("uptimeSeconds"));
            assertEquals("2026-08-30T01:00:00+00:00", status.get("lastHeartbeatTime"));
            assertEquals(Boolean.TRUE, status.get("mysqlOk"));
            assertEquals(Boolean.TRUE, status.get("qdrantOk"));
        } finally {
            server.stop(0);
        }
    }
}
