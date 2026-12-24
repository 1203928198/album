package com.example.ht.product.search;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VectorImageSearchLiveIntegrationTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "IMAGE_SEARCH_LIVE_URL", matches = ".+")
    @EnabledIfEnvironmentVariable(named = "IMAGE_SEARCH_LIVE_IMAGE", matches = ".+")
    void exactCanonicalImageIsReturnedFirstByTheLiveService() throws Exception {
        String baseUrl = System.getenv("IMAGE_SEARCH_LIVE_URL");
        Path imagePath = Paths.get(System.getenv("IMAGE_SEARCH_LIVE_IMAGE"));
        long expectedEmbeddingId = Long.parseLong(
                System.getenv().getOrDefault("IMAGE_SEARCH_LIVE_EXPECTED_EMBEDDING_ID", "1")
        );

        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setBaseUrl(baseUrl);
        config.setSearchEmbeddingsPath("/search/embeddings");
        config.setSearchCandidateMax(20);
        ImageSearchServiceConfig serviceConfig = new ImageSearchServiceConfig();
        serviceConfig.setBaseUrl(baseUrl);
        serviceConfig.setSearchProductsPath("/search/products");
        ImageSearchServiceEndpointResolver endpointResolver = mock(ImageSearchServiceEndpointResolver.class);
        when(endpointResolver.resolveDefault()).thenReturn(serviceConfig);
        when(endpointResolver.resolveEmbeddingsPath(serviceConfig)).thenReturn("/search/embeddings");
        VectorImageSearchClient client = new VectorImageSearchClient(new RestTemplate(), config, endpointResolver);
        MockMultipartFile image = new MockMultipartFile(
                "image",
                imagePath.getFileName().toString(),
                "application/octet-stream",
                Files.readAllBytes(imagePath)
        );

        List<ImageSearchEmbeddingCandidate> candidates = client.searchEmbeddings(image, 20);

        assertFalse(candidates.isEmpty());
        assertEquals(expectedEmbeddingId, candidates.get(0).getEmbeddingId());
        assertEquals(1.0D, candidates.get(0).getScore(), 0.001D);
    }
}
