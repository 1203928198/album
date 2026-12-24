package com.example.ht.product.service;

import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.entity.Product;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ProductPriceServiceVisibilityTest {

    @Test
    void shouldNotLeakPrivatePriceToNonOwner() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);
        product.setPrice("100");
        product.setPriceNum(new BigDecimal("100"));
        product.setPriceType(2);
        product.setSpecDetailList("[{\"specValue\":\"A\",\"subSpecValue\":\"B\",\"price\":99}]");

        service.calculateDisplayPrices(Collections.singletonList(product), 2L);

        assertNull(product.getDisplayPrice());
        assertEquals("价格私密", product.getDisplayPriceLabel());
        assertNull(product.getPrice());
        assertTrue(product.getSpecDetailList() == null || !product.getSpecDetailList().contains("\"price\""));
    }

    @Test
    void ownerShouldStillSeeOwnPrivatePrice() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);
        product.setPrice("100");
        product.setPriceNum(new BigDecimal("100"));
        product.setPriceType(2);

        service.calculateDisplayPrices(Collections.singletonList(product), 1L);

        assertEquals("100", product.getDisplayPrice());
        assertEquals("售价", product.getDisplayPriceLabel());
        assertEquals("100", product.getPrice());
    }

    @Test
    void listShouldPreferSalePriceOverLowerWholesaleWhenAllPublic() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);
        product.setPrice("100");
        product.setPriceNum(new BigDecimal("100"));
        product.setPriceType(1);

        product.setPrice2("50");
        product.setPrice2Num(new BigDecimal("50"));
        product.setPrice2Type(1);

        service.calculateDisplayPrices(Collections.singletonList(product), 2L);

        assertEquals("100", product.getDisplayPrice());
        assertEquals("售价", product.getDisplayPriceLabel());
        assertEquals("100", product.getPrice());
    }

    @Test
    void listShouldPreferPartialVisiblePriceOverPublicPriceForIncludedUser() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        when(customerTagMemberMapper.countCustomerInTags(eq(2L), eq(Arrays.asList(10L)))).thenReturn(1);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);

        product.setPrice("100");
        product.setPriceNum(new BigDecimal("100"));
        product.setPriceType(1);

        product.setPrice2("80");
        product.setPrice2Num(new BigDecimal("80"));
        product.setPrice2Type(3);
        product.setPrice2Users("[10]");

        service.calculateDisplayPrices(Collections.singletonList(product), 2L);

        assertEquals("80", product.getDisplayPrice());
        assertEquals("批发价", product.getDisplayPriceLabel());
        assertEquals("80", product.getPrice());
    }

    @Test
    void listShouldIgnorePartialVisiblePriceWhenUserNotIncluded() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        when(customerTagMemberMapper.countCustomerInTags(anyLong(), eq(Arrays.asList(10L)))).thenReturn(0);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);

        product.setPrice("100");
        product.setPriceNum(new BigDecimal("100"));
        product.setPriceType(1);

        product.setPrice2("80");
        product.setPrice2Num(new BigDecimal("80"));
        product.setPrice2Type(3);
        product.setPrice2Users("[10]");

        service.calculateDisplayPrices(Collections.singletonList(product), 2L);

        assertEquals("100", product.getDisplayPrice());
        assertEquals("售价", product.getDisplayPriceLabel());
        assertEquals("100", product.getPrice());
    }

    @Test
    void listShouldShowRangeStringWhenPriceIsRange() {
        CustomerTagMemberMapper customerTagMemberMapper = mock(CustomerTagMemberMapper.class);
        ProductPriceService service = new ProductPriceService(customerTagMemberMapper);

        Product product = new Product();
        product.setCreateUserId(1L);
        product.setPrice("5~6");
        product.setPriceType(1);

        service.calculateDisplayPrices(Collections.singletonList(product), 2L);

        assertEquals("5~6", product.getDisplayPrice());
        assertTrue(product.getShowPriceRange());
        assertEquals("5~6", product.getPrice());
    }
}
