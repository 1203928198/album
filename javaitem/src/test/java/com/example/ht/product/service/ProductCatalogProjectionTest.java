package com.example.ht.product.service;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductCatalogProjectionMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ProductCatalogProjectionTest {
    @Test void urlsObjectsLegacyVideoAndDocMetadataShareTheSamePositionalCount() {
        SysDoc doc=new SysDoc();doc.setMimeType("video/mp4");Map<Long,SysDoc> media=Collections.singletonMap(91L,doc);
        assertArrayEquals(new int[]{1,2},ProductCatalogProjection.count("[\"a.jpg\",\"b.MP4?token=x\",{\"fileUrl\":\"opaque\",\"type\":\"video\"},\"\",null]",null,media));
        assertArrayEquals(new int[]{0,1},ProductCatalogProjection.count("[\"looks-like-image.jpg\"]","[91]",media));
        assertArrayEquals(new int[]{0,1},ProductCatalogProjection.count(null,"[91]",media));
        assertArrayEquals(new int[]{1,0},ProductCatalogProjection.count("old.jpg",null,media));
        assertArrayEquals(new int[]{0,0},ProductCatalogProjection.count("[]",null,media));
        assertArrayEquals(new int[]{0,1},ProductCatalogProjection.count("\"old.mp4\"",null,media));
        assertArrayEquals(new int[]{0,0},ProductCatalogProjection.count(null,"91",media));
    }
    @Test void galleryAndDetailCountsAreSeparateFromStorageCountsAndMainImageIsAFallback() {
        ProductCatalogProjectionMapper mapper=mock(ProductCatalogProjectionMapper.class);ProductCatalogProjection projection=new ProductCatalogProjection(mapper);
        Product product=new Product();product.setId(1L);product.setMainImage("cover.jpg");product.setImageList("[]");product.setDetailList("[\"detail.jpg\",\"v.mp4\"]");product.setDescription("批发价：80");product.setViewer("指定用户可见");product.setCategoryList("[{\"id\":\"15\"}]");
        Map<String,Object> acl=new HashMap<>();acl.put("productId",1L);acl.put("userId",9L);when(mapper.viewers(anyList())).thenReturn(Collections.singletonList(acl));
        ProductDocument doc=ProductDocument.builder().id(1L).imageCount(99).build();projection.apply(Collections.singletonList(product),Collections.singletonList(doc),Collections.emptyMap());
        assertEquals(1,doc.getGalleryImageCount());assertEquals(0,doc.getGalleryVideoCount());assertEquals(1,doc.getDetailImageCount());assertEquals(1,doc.getDetailVideoCount());assertEquals(99,doc.getImageCount());
        assertTrue(doc.getHasPriceText());assertEquals("2",doc.getViewer());assertEquals(Collections.singletonList(9L),doc.getViewerUserIds());assertEquals(Collections.singletonList("15"),doc.getCatalogCategoryIds());
        assertEquals(ProductCatalogProjection.VERSION,doc.getCatalogVersion());verify(mapper,times(1)).viewers(anyList());verify(mapper,times(1)).codes(anyList());
    }
    @Test void invalidVisibilityIsPrivateAndModelNumbersAreNotPriceText() {
        ProductCatalogProjection projection=new ProductCatalogProjection(mock(ProductCatalogProjectionMapper.class));Product p=new Product();p.setId(1L);p.setViewer("bad legacy value");p.setDescription("型号123 尺码40");
        ProductDocument doc=ProductDocument.builder().id(1L).build();projection.apply(Collections.singletonList(p),Collections.singletonList(doc),Collections.emptyMap());assertEquals("1",doc.getViewer());assertFalse(doc.getHasPriceText());
        assertEquals("wildcard",((Map)((Map)ProductCatalogProjection.mapping().get("properties")).get("catalogName")).get("type"));
    }
}
