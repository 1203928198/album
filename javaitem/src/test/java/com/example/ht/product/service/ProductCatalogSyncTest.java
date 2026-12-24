package com.example.ht.product.service;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.doc.mapper.SysDocMapper;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.*;
import com.example.ht.product.repository.ProductEsRepository;
import com.example.ht.product.service.impl.ProductEsServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.elasticsearch.core.*;
import org.springframework.data.elasticsearch.core.query.IndexQuery;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ProductCatalogSyncTest {
    @Test void singleAndBulkSyncWriteTheProjectionAndPreserveStorageCounts() {
        ProductEsRepository repository=mock(ProductEsRepository.class);ElasticsearchOperations operations=mock(ElasticsearchOperations.class);IndexOperations index=mock(IndexOperations.class);
        when(operations.indexOps(ProductDocument.class)).thenReturn(index);when(index.exists()).thenReturn(true);when(index.putMapping(any(org.springframework.data.elasticsearch.core.document.Document.class))).thenReturn(true);
        ProductCatalogProjection projection=new ProductCatalogProjection(mock(ProductCatalogProjectionMapper.class));
        ProductEsService service=new ProductEsServiceImpl(repository,operations,new ElasticsearchConfig(),null,mock(ProductSourceUserMapper.class),mock(ProductSpecMapper.class),mock(SysDocMapper.class),projection);
        Product product=new Product();product.setId(1L);product.setImageList("[\"old.jpg\",\"v.mp4\"]");product.setViewer("public");product.setDescription("￥20");
        service.syncProduct(product);ArgumentCaptor<ProductDocument> single=ArgumentCaptor.forClass(ProductDocument.class);verify(repository).save(single.capture());
        assertEquals(1,single.getValue().getGalleryImageCount());assertEquals(1,single.getValue().getGalleryVideoCount());assertEquals(0,single.getValue().getImageCount());assertEquals(1,single.getValue().getCatalogVersion());
        service.syncProductsWithResult(Collections.singletonList(product));ArgumentCaptor<List> bulk=ArgumentCaptor.forClass(List.class);verify(operations).bulkIndex(bulk.capture(),eq(IndexCoordinates.of("products")));
        ProductDocument document=(ProductDocument)((IndexQuery)bulk.getValue().get(0)).getObject();assertEquals(1,document.getCatalogVersion());assertTrue(document.getHasPriceText());verify(index,times(1)).putMapping(any(org.springframework.data.elasticsearch.core.document.Document.class));
    }
    @Test void projectionFailureDoesNotWritePartialDocumentsAndKeepsExistingSyncErrorContract() {
        ProductEsRepository repository=mock(ProductEsRepository.class);ElasticsearchOperations operations=mock(ElasticsearchOperations.class);IndexOperations index=mock(IndexOperations.class);
        when(operations.indexOps(ProductDocument.class)).thenReturn(index);when(index.exists()).thenReturn(true);when(index.putMapping(any(org.springframework.data.elasticsearch.core.document.Document.class))).thenReturn(true);
        ProductCatalogProjection projection=mock(ProductCatalogProjection.class);
        doThrow(new IllegalStateException("projection unavailable")).when(projection).apply(anyList(),anyList(),anyMap());
        ProductEsService service=new ProductEsServiceImpl(repository,operations,new ElasticsearchConfig(),null,mock(ProductSourceUserMapper.class),mock(ProductSpecMapper.class),mock(SysDocMapper.class),projection);
        Product product=new Product();product.setId(1L);product.setImageDocIds("[91]");
        assertDoesNotThrow(()->service.syncProduct(product));assertDoesNotThrow(()->service.syncProducts(Collections.singletonList(product)));
        assertThrows(IllegalStateException.class,()->service.syncProductsWithResult(Collections.singletonList(product)));
        verifyNoInteractions(repository);verify(operations,never()).bulkIndex(anyList(),any(IndexCoordinates.class));
    }
}
