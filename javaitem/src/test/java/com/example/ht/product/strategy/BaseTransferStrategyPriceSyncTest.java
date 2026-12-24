package com.example.ht.product.strategy;

import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.entity.Product;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class BaseTransferStrategyPriceSyncTest {

    @Test
    void shouldSyncAllOtherPricesToSalePrice() {
        CustomerTagMemberMapper customerTagMemberMapper = Mockito.mock(CustomerTagMemberMapper.class);
        BaseTransferStrategy strategy = new BaseTransferStrategy(customerTagMemberMapper);

        Product source = new Product();
        source.setPrice("100");
        source.setPriceNum(new BigDecimal("100"));
        source.setPrice1("50");
        source.setPrice1Num(new BigDecimal("50"));
        source.setPrice2("60");
        source.setPrice2Num(new BigDecimal("60"));

        Product target = new Product();
        target.setPrice("123.45");
        target.setPriceNum(new BigDecimal("123.45"));
        target.setPrice1("1");
        target.setPrice1Num(new BigDecimal("1"));
        target.setPrice2("2");
        target.setPrice2Num(new BigDecimal("2"));
        target.setPrice3("3");
        target.setPrice3Num(new BigDecimal("3"));
        target.setPrice4("4");
        target.setPrice4Num(new BigDecimal("4"));

        TransferContext ctx = new TransferContext();
        Map<String, Object> other = new HashMap<>();
        other.put("syncOtherPricesToSalePrice", true);
        ctx.setOtherConfig(other);

        Product out = strategy.applyTransferStrategy(source, target, ctx);

        assertEquals("123.45", out.getPrice1());
        assertEquals(new BigDecimal("123.45"), out.getPrice1Num());
        assertEquals("123.45", out.getPrice2());
        assertEquals(new BigDecimal("123.45"), out.getPrice2Num());
        assertEquals("123.45", out.getPrice3());
        assertEquals(new BigDecimal("123.45"), out.getPrice3Num());
        assertEquals("123.45", out.getPrice4());
        assertEquals(new BigDecimal("123.45"), out.getPrice4Num());
    }

    @Test
    void removeOriginalPriceShouldKeepOtherPricesEmptyToo() {
        CustomerTagMemberMapper customerTagMemberMapper = Mockito.mock(CustomerTagMemberMapper.class);
        BaseTransferStrategy strategy = new BaseTransferStrategy(customerTagMemberMapper);

        Product source = new Product();
        source.setPrice("100");
        source.setPriceNum(new BigDecimal("100"));
        source.setPrice1("50");
        source.setPrice1Num(new BigDecimal("50"));

        Product target = new Product();
        target.setPrice("100");
        target.setPriceNum(new BigDecimal("100"));

        TransferContext ctx = new TransferContext();
        Map<String, Object> priceRules = new HashMap<>();
        priceRules.put("removeOriginalPrice", true);
        ctx.setPriceRules(priceRules);

        Map<String, Object> other = new HashMap<>();
        other.put("syncOtherPricesToSalePrice", true);
        ctx.setOtherConfig(other);

        Product out = strategy.applyTransferStrategy(source, target, ctx);

        assertTrue(out.getPrice() == null || out.getPrice().isEmpty());
        assertTrue(out.getPrice1() == null || out.getPrice1().isEmpty());
        assertTrue(out.getPrice2() == null || out.getPrice2().isEmpty());
        assertTrue(out.getPrice3() == null || out.getPrice3().isEmpty());
        assertTrue(out.getPrice4() == null || out.getPrice4().isEmpty());
    }

    @Test
    void partialVisibleOtherPriceShouldBeKeptForCurrentUser() {
        CustomerTagMemberMapper customerTagMemberMapper = Mockito.mock(CustomerTagMemberMapper.class);
        Mockito.when(customerTagMemberMapper.countCustomerInTags(Mockito.eq(9L), Mockito.eq(Collections.singletonList(1L))))
                .thenReturn(1);
        BaseTransferStrategy strategy = new BaseTransferStrategy(customerTagMemberMapper);

        Product source = new Product();
        source.setPrice("100");
        source.setPriceNum(new BigDecimal("100"));
        source.setPrice1("50");
        source.setPrice1Num(new BigDecimal("50"));
        source.setPrice1Type(3);
        source.setPrice1Users("[1]");

        Product target = new Product();
        target.setPrice("123.45");
        target.setPriceNum(new BigDecimal("123.45"));
        target.setPrice1("");
        target.setPrice1Num(BigDecimal.ZERO);

        TransferContext ctx = new TransferContext();
        ctx.setUserId(9L);
        Map<String, Object> other = new HashMap<>();
        other.put("syncOtherPricesToSalePrice", true);
        ctx.setOtherConfig(other);

        Product out = strategy.applyTransferStrategy(source, target, ctx);

        assertEquals("50", out.getPrice1());
        assertEquals(new BigDecimal("50"), out.getPrice1Num());
        assertEquals("123.45", out.getPrice2());
        assertEquals(new BigDecimal("123.45"), out.getPrice2Num());
    }
}
