package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.search.ImageSearchFactCandidate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageSearchElasticsearchLiveIntegrationTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "IMAGE_SEARCH_ES_LIVE_URL", matches = ".+")
    @EnabledIfEnvironmentVariable(named = "IMAGE_SEARCH_ES_LIVE_CA", matches = ".+")
    void readsAssociationAndProductThroughConfiguredHttpsClient() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchUrl(System.getenv("IMAGE_SEARCH_ES_LIVE_URL"));
        config.setElasticsearchUsername(System.getenv("IMAGE_SEARCH_ES_LIVE_USER"));
        config.setElasticsearchPassword(System.getenv("IMAGE_SEARCH_ES_LIVE_PASSWORD"));
        config.setElasticsearchCaCertificatePath(System.getenv("IMAGE_SEARCH_ES_LIVE_CA"));
        config.setElasticsearchAssociationAlias(System.getenv().getOrDefault(
                "IMAGE_SEARCH_ES_LIVE_ASSOCIATION_ALIAS",
                "booss-image-associations-test-corrected"
        ));
        config.setElasticsearchProductAlias(System.getenv().getOrDefault(
                "IMAGE_SEARCH_ES_LIVE_PRODUCT_ALIAS",
                "products"
        ));

        long embeddingId = Long.parseLong(System.getenv().getOrDefault(
                "IMAGE_SEARCH_ES_LIVE_EMBEDDING_ID",
                "4476"
        ));
        long ownerUserId = Long.parseLong(System.getenv().getOrDefault(
                "IMAGE_SEARCH_ES_LIVE_OWNER_USER_ID",
                "525"
        ));
        long productId = Long.parseLong(System.getenv().getOrDefault(
                "IMAGE_SEARCH_ES_LIVE_PRODUCT_ID",
                "6847950"
        ));

        ObjectMapper objectMapper = new ObjectMapper();
        ImageSearchElasticsearchClient elasticsearchClient =
                new ImageSearchElasticsearchClient(config, objectMapper);
        ShopProductElasticsearchClient productClient =
                new ShopProductElasticsearchClient(config, elasticsearchClient, objectMapper);

        assertTrue(elasticsearchClient.isHealthy());

        List<ImageSearchFactCandidate> associations = elasticsearchClient.searchAssociations(
                Collections.singletonList(embeddingId),
                Collections.singletonList(ownerUserId),
                100
        );
        assertFalse(associations.isEmpty());
        assertEquals(productId, associations.get(0).getProductId().longValue());

        List<Product> products = productClient.findByIds(Collections.singletonList(productId));
        assertFalse(products.isEmpty());
        assertEquals(productId, products.get(0).getId().longValue());
        assertEquals(Integer.valueOf(1), products.get(0).getStatus());
        assertEquals(Integer.valueOf(0), products.get(0).getDeleted());
    }
}
