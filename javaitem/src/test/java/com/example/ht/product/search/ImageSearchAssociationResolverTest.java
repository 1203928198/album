package com.example.ht.product.search;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ImageSearchElasticsearchClient;
import com.example.ht.product.mapper.ImageSearchFactMapper;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageSearchAssociationResolverTest {

    @Test
    void stopsAfterEnoughUniqueProductsAreCollected() {
        ImageSearchFactMapper mapper = mock(ImageSearchFactMapper.class);
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationEmbeddingBatchSize(1);
        config.setAssociationQueryRowLimit(2000);
        config.setAssociationRequestRowLimit(10000);
        ImageSearchFactCandidate row = new ImageSearchFactCandidate();
        row.setProductId(99L);
        when(mapper.selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(2000)))
                .thenReturn(Collections.singletonList(row));

        ImageSearchElasticsearchClient elasticsearchClient = mock(ImageSearchElasticsearchClient.class);
        ImageSearchAssociationResolver resolver = new ImageSearchAssociationResolver(mapper, config, elasticsearchClient);
        assertEquals(1, resolver.resolve(
                Arrays.asList(1L, 2L, 3L),
                Collections.singletonList(8L),
                1
        ).size());

        verify(mapper, times(1)).selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(2000));
        verify(elasticsearchClient, never()).searchAssociations(anyList(), anyList(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void capsEachSqlAndTheWholeRequest() {
        ImageSearchFactMapper mapper = mock(ImageSearchFactMapper.class);
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationEmbeddingBatchSize(1);
        config.setAssociationQueryRowLimit(3000);
        config.setAssociationRequestRowLimit(1);
        when(mapper.selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(1)))
                .thenReturn(Collections.emptyList());

        ImageSearchAssociationResolver resolver = new ImageSearchAssociationResolver(
                mapper,
                config,
                mock(ImageSearchElasticsearchClient.class)
        );
        resolver.resolve(Arrays.asList(1L, 2L), Collections.singletonList(8L), 500);

        verify(mapper, times(1)).selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(1));
    }

    @Test
    void esModeUsesProjectionAndDoesNotQueryMysqlWhenHealthy() {
        ImageSearchFactMapper mapper = mock(ImageSearchFactMapper.class);
        ImageSearchElasticsearchClient elasticsearchClient = mock(ImageSearchElasticsearchClient.class);
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationStore("es");
        config.setElasticsearchProjectionEnabled(true);
        ImageSearchFactCandidate row = candidate(41L);
        when(elasticsearchClient.searchAssociations(anyList(), anyList(), eq(10000)))
                .thenReturn(Collections.singletonList(row));

        ImageSearchAssociationResolver resolver = new ImageSearchAssociationResolver(mapper, config, elasticsearchClient);

        assertEquals(Collections.singletonList(row), resolver.resolve(
                Collections.singletonList(1L),
                Collections.singletonList(8L),
                10
        ));
        verify(mapper, never()).selectByEmbeddingIds(
                org.mockito.ArgumentMatchers.anyString(),
                anyList(),
                anyList(),
                org.mockito.ArgumentMatchers.anyInt()
        );
    }

    @Test
    void esFailureFallsBackToMysql() {
        ImageSearchFactMapper mapper = mock(ImageSearchFactMapper.class);
        ImageSearchElasticsearchClient elasticsearchClient = mock(ImageSearchElasticsearchClient.class);
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationStore("es");
        config.setElasticsearchProjectionEnabled(true);
        ImageSearchFactCandidate mysqlRow = candidate(52L);
        when(elasticsearchClient.searchAssociations(anyList(), anyList(), eq(10000)))
                .thenThrow(new IllegalStateException("ES unavailable"));
        when(mapper.selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(2000)))
                .thenReturn(Collections.singletonList(mysqlRow));

        ImageSearchAssociationResolver resolver = new ImageSearchAssociationResolver(mapper, config, elasticsearchClient);

        assertEquals(Collections.singletonList(mysqlRow), resolver.resolve(
                Collections.singletonList(1L),
                Collections.singletonList(8L),
                10
        ));
        verify(mapper).selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(2000));
    }

    @Test
    void shadowModeAlwaysReturnsMysqlResult() {
        ImageSearchFactMapper mapper = mock(ImageSearchFactMapper.class);
        ImageSearchElasticsearchClient elasticsearchClient = mock(ImageSearchElasticsearchClient.class);
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationStore("shadow");
        config.setElasticsearchProjectionEnabled(true);
        config.setElasticsearchShadowSamplePercent(100);
        ImageSearchFactCandidate mysqlRow = candidate(61L);
        when(mapper.selectByEmbeddingIds(eq("image_search_image_fact"), anyList(), anyList(), eq(2000)))
                .thenReturn(Collections.singletonList(mysqlRow));
        when(elasticsearchClient.searchAssociations(anyList(), anyList(), eq(10000)))
                .thenReturn(Collections.singletonList(candidate(62L)));

        ImageSearchAssociationResolver resolver = new ImageSearchAssociationResolver(mapper, config, elasticsearchClient);

        assertEquals(Collections.singletonList(mysqlRow), resolver.resolve(
                Collections.singletonList(1L),
                Collections.singletonList(8L),
                10
        ));
        verify(elasticsearchClient).searchAssociations(anyList(), anyList(), eq(10000));
    }

    private ImageSearchFactCandidate candidate(Long productId) {
        ImageSearchFactCandidate row = new ImageSearchFactCandidate();
        row.setProductId(productId);
        return row;
    }
}
