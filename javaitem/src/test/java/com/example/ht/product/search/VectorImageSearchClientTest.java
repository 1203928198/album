package com.example.ht.product.search;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.exception.BusinessException;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class VectorImageSearchClientTest {

    private MockRestServiceServer server;
    private VectorImageSearchClient client;
    private MockMultipartFile image;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();

        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setBaseUrl("https://legacy-static.test");
        config.setSearchProductsPath("/image-proud/search/products");
        config.setSearchEmbeddingsPath("/image-proud/search/embeddings");
        config.setTopKImages(200);
        config.setTopKProductsMax(500);
        ImageSearchServiceConfig serviceConfig = new ImageSearchServiceConfig();
        serviceConfig.setBaseUrl("https://image-search.test");
        serviceConfig.setSearchProductsPath("/image-proud/search/products");
        ImageSearchServiceEndpointResolver endpointResolver = mock(ImageSearchServiceEndpointResolver.class);
        when(endpointResolver.resolveDefault()).thenReturn(serviceConfig);
        when(endpointResolver.resolveEmbeddingsPath(serviceConfig))
                .thenReturn("/image-proud/search/embeddings");
        client = new VectorImageSearchClient(restTemplate, config, endpointResolver);
        image = new MockMultipartFile("image", "shoe.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }

    @Test
    void shouldHideGatewayHtmlAndReturnStableUnavailableError() {
        server.expect(requestTo(containsString("/image-proud/search/products")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                        .contentType(MediaType.TEXT_HTML)
                        .body("<html><h1>502 Bad Gateway</h1></html>"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> client.searchProducts(image, Arrays.asList(10L), 50));

        assertEquals(503, error.getCode());
        assertEquals("图片搜索服务暂时不可用，请稍后重试", error.getMessage());
        assertFalse(error.getMessage().contains("<html>"));
        server.verify();
    }

    @Test
    void shouldParseSuccessfulProductSearchResponse() {
        server.expect(requestTo(containsString("visible_user_ids=10,20")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String multipartBody = ((MockClientHttpRequest) request).getBodyAsString();
                    assertTrue(multipartBody.contains("name=\"file\""));
                    assertFalse(multipartBody.contains("name=\"image\""));
                })
                .andRespond(withSuccess(
                        "{\"product_ids\":[7],\"items\":[{\"product_id\":7,\"score\":0.91,\"matched_image_url\":\"https://img.test/7.jpg\"}]}",
                        MediaType.APPLICATION_JSON));

        VectorImageSearchClient.VectorSearchResult result =
                client.searchProducts(image, Arrays.asList(10L, 20L), 50);

        assertEquals(Arrays.asList(7L), result.getProductIds());
        assertEquals(0.91D, result.getScoreByProductId().get(7L), 0.0001D);
        assertEquals("https://img.test/7.jpg", result.getMatchedImageUrlByProductId().get(7L));
        assertTrue(result.getMatchedDocIdByProductId().isEmpty());
        server.verify();
    }

    @Test
    void shouldRejectNonJsonUpstreamResponse() {
        server.expect(requestTo(containsString("/image-proud/search/products")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("upstream is starting", MediaType.TEXT_PLAIN));

        BusinessException error = assertThrows(BusinessException.class,
                () -> client.searchProducts(image, Arrays.asList(10L), 50));

        assertEquals(502, error.getCode());
        assertEquals("图片搜索服务响应异常，请稍后重试", error.getMessage());
        server.verify();
    }

    @Test
    void shouldMapConnectionFailureToUnavailableError() {
        // 注意：这里刻意用「连接被拒」而不是 "connect timed out"。
        // 超时（message 里有 timeout/timed out）属于另一条分支 —— 见
        // shouldNotRetryAfterUpstreamTimeout；两者会被拆成不同的用户文案（504 搜索超时 vs 503 暂不可用）。
        server.expect(requestTo(containsString("/image-proud/search/products")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused");
                });

        BusinessException error = assertThrows(BusinessException.class,
                () -> client.searchProducts(image, Arrays.asList(10L), 50));

        assertEquals(503, error.getCode());
        assertEquals("图片搜索服务暂时不可用，请稍后重试", error.getMessage());
        server.verify();
    }

    /**
     * 上游超时：**只发一次请求**，直接返回 504 +「搜索超时」。
     *
     * <p>为什么必须锁死"不重试"：小程序遮罩上限 8s，超时后立刻重发一次会让失败推迟到
     * 2×timeout（DB timeout_ms=15000 时最坏 30s），而用户早在 8s 就重新点了 ——
     * 重试既救不了用户，又让服务端白跑一轮。冷启动改由 Python 侧保温解决。</p>
     *
     * <p>本用例只留一个 expectation：如果实现里重新打开重试，第二次请求会打到
     * MockRestServiceServer 的"没有更多 expectation"上而失败，等于把回归钉住。</p>
     */
    @Test
    void shouldNotRetryAfterUpstreamTimeout() {
        server.expect(requestTo(containsString("/image-proud/search/products")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(request -> {
                    throw new ResourceAccessException("read timed out");
                });

        BusinessException error = assertThrows(BusinessException.class,
                () -> client.searchProducts(image, Arrays.asList(10L), 50));

        assertEquals(504, error.getCode());
        assertEquals("搜索超时，请重试", error.getMessage());
        server.verify();
    }

    @Test
    void shouldParseCanonicalEmbeddingCandidates() {
        server.expect(requestTo(containsString("/image-proud/search/embeddings?top_k=100")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"embedding_id\":88,\"score\":0.91,\"raw_score\":0.90}]}",
                        MediaType.APPLICATION_JSON));

        java.util.List<ImageSearchEmbeddingCandidate> candidates = client.searchEmbeddings(image, 100);

        assertEquals(1, candidates.size());
        assertEquals(88L, candidates.get(0).getEmbeddingId());
        assertEquals(0.91D, candidates.get(0).getScore(), 0.0001D);
        assertEquals(0.90D, candidates.get(0).getRawScore(), 0.0001D);
        server.verify();
    }

    @Test
    void shouldParseCanonicalQueryVariantRegions() {
        server.expect(requestTo(containsString("/image-proud/search/embeddings?top_k=100")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"embedding_id\":88,\"score\":0.91}],"
                                + "\"query_variant_regions\":[{\"id\":\"full\",\"left\":0,\"top\":0,\"right\":400,\"bottom\":900}]}",
                        MediaType.APPLICATION_JSON));

        VectorImageSearchClient.EmbeddingSearchResult result = client.searchEmbeddingsWithVariants(image, 100);

        assertEquals(1, result.getCandidates().size());
        assertEquals(1, result.getQueryVariants().size());
        assertEquals("full", result.getQueryVariants().get(0).getId());
        assertEquals(900, result.getQueryVariants().get(0).getBottom());
        server.verify();
    }

    @Test
    void shouldForwardSelectedScreenshotCandidateToProductSearch() {
        server.expect(requestTo(containsString("query_variant=screenshot_top_media")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"product_ids\":[],\"items\":[],\"query_variant_regions\":[{\"id\":\"screenshot_top_media\",\"left\":0,\"top\":54,\"right\":400,\"bottom\":495}]}",
                        MediaType.APPLICATION_JSON));

        VectorImageSearchClient.VectorSearchResult result =
                client.searchProducts(image, Arrays.asList(10L), 50, "screenshot_top_media");

        assertTrue(result.getProductIds().isEmpty());
        assertEquals("screenshot_top_media", result.getQueryVariants().get(0).getId());
        server.verify();
    }

    @Test
    void shouldForwardSelectedScreenshotCandidateToCanonicalSearch() {
        server.expect(requestTo(containsString("query_variant=screenshot_top_square")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"embedding_id\":88,\"score\":0.91}],"
                                + "\"query_variant_regions\":[{\"id\":\"screenshot_top_square\",\"left\":0,\"top\":54,\"right\":400,\"bottom\":454}]}",
                        MediaType.APPLICATION_JSON));

        VectorImageSearchClient.EmbeddingSearchResult result =
                client.searchEmbeddingsWithVariants(image, 100, "screenshot_top_square");

        assertEquals(1, result.getCandidates().size());
        assertEquals("screenshot_top_square", result.getQueryVariants().get(0).getId());
        server.verify();
    }

    @Test
    void shouldForwardFullVariantToCanonicalSearch() {
        server.expect(requestTo(containsString("query_variant=full")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"embedding_id\":88,\"score\":0.91}],"
                                + "\"query_variant_regions\":[{\"id\":\"full\",\"left\":0,\"top\":0,\"right\":400,\"bottom\":900}]}",
                        MediaType.APPLICATION_JSON));

        VectorImageSearchClient.EmbeddingSearchResult result =
                client.searchEmbeddingsWithVariants(image, 100, "full");

        assertEquals(1, result.getCandidates().size());
        assertEquals("full", result.getQueryVariants().get(0).getId());
        server.verify();
    }

    @Test
    void shouldRejectUnsafeScreenshotCandidateWithoutCallingUpstream() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> client.searchEmbeddingsWithVariants(image, 100, "../../full"));

        assertEquals(400, error.getCode());
        assertEquals("候选图标识不合法", error.getMessage());
    }
}
