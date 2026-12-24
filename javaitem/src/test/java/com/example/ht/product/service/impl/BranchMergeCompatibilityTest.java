package com.example.ht.product.service.impl;

import com.example.ht.exception.BusinessException;
import com.example.ht.feature.FeatureEntryService;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.processor.ProductTransferProcessor;
import com.example.ht.product.service.ProductPriceService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Regression checks for the product classes modified on both sides of this merge. */
class BranchMergeCompatibilityTest {
    @Test
    void transferKeepsIncomingImagePriorityAndDoesNotMutateSourceMedia() {
        Product source = new Product();
        source.setId(10L);
        source.setMainImage("https://media.example.test/clip.mp4");
        source.setMainImageDocId(11L);
        source.setImageList("[\"https://media.example.test/clip.mp4\",\"https://media.example.test/photo.jpg\"]");
        source.setImageDocIds("[11,12]");
        ProductPriceService prices = mock(ProductPriceService.class);
        ProductPriceService.PriceDisplayInfo display = mock(ProductPriceService.PriceDisplayInfo.class);
        when(display.getDisplayPrice()).thenReturn("12.00");
        when(prices.calculateDisplayPriceForList(source, 7L)).thenReturn(display);
        ProductTransferProcessor processor = mock(ProductTransferProcessor.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(processor, "productPriceService", prices);

        Product copied = ReflectionTestUtils.invokeMethod(processor, "createNewProduct", source, 7L, null);

        assertNotNull(copied);
        assertEquals("https://media.example.test/photo.jpg", copied.getMainImage());
        assertEquals(12L, copied.getMainImageDocId());
        assertEquals(7L, copied.getCreateUserId());
        assertEquals(2, copied.getSourceType());
        assertEquals(source.getImageList(), copied.getImageList());
        assertEquals(source.getImageDocIds(), copied.getImageDocIds());
        assertEquals("https://media.example.test/clip.mp4", source.getMainImage());
        assertEquals(11L, source.getMainImageDocId());
    }

    @Test
    void singleTransferStillChecksFeatureSwitchBeforeIncomingProductCreationLogic() {
        FeatureEntryService features = mock(FeatureEntryService.class);
        doThrow(new BusinessException(403, "该功能暂未开放")).when(features).requireEnabled("oneClickTransfer");
        ProductServiceImpl service = mock(ProductServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "featureEntries", features);
        ProductRequest request = new ProductRequest();
        request.setSourceType(2);

        BusinessException error = assertThrows(BusinessException.class, () -> service.addProduct(request, 7L));

        assertEquals(403, error.getCode());
        verify(features).requireEnabled("oneClickTransfer");
    }
}
