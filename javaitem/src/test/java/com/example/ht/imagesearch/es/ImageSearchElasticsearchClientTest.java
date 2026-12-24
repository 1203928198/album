package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.search.ImageSearchFactCandidate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ImageSearchElasticsearchClientTest {

    @Test
    void associationSearchRequestsOnlyFieldsUsedByJava() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/search_stat_test/_search", exchange -> {
            requestBody.set(readBody(exchange));
            respond(exchange, "{\"hits\":{\"hits\":[{\"_source\":{"
                    + "\"embedding_id\":7,\"index_id\":8,\"product_id\":9,"
                    + "\"owner_user_id\":10,\"doc_id\":11,\"role\":1,"
                    + "\"doc_deleted\":0,\"sync_status\":1}}]}}");
        });
        server.start();
        try {
            ImageSearchClientConfig config = new ImageSearchClientConfig();
            config.setElasticsearchUrl("http://127.0.0.1:" + server.getAddress().getPort());
            config.setElasticsearchAssociationAlias("search_stat_test");
            ObjectMapper objectMapper = new ObjectMapper();
            ImageSearchElasticsearchClient client = new ImageSearchElasticsearchClient(config, objectMapper);

            List<ImageSearchFactCandidate> rows = client.searchAssociations(
                    Collections.singletonList(7L),
                    Collections.singletonList(10L),
                    100
            );

            assertEquals(1, rows.size());
            assertEquals(Long.valueOf(9L), rows.get(0).getProductId());
            JsonNode request = objectMapper.readTree(requestBody.get());
            assertFalse(request.path("track_total_hits").asBoolean(true));
            assertEquals(
                    Arrays.asList(
                            "embedding_id", "index_id", "product_id", "owner_user_id",
                            "doc_id", "role", "doc_deleted", "sync_status"
                    ),
                    objectMapper.convertValue(request.path("_source"), List.class)
            );
        } finally {
            server.stop(0);
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream input = exchange.getRequestBody(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void respond(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
