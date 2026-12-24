package com.example.ht.product.util;

import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PriceRuleUtilsMultiPriceTest {

    @Test
    void allPriceBaseShouldUseEachOriginalPriceAsBase() {
        Product source = new Product();
        source.setPrice("30");
        source.setPriceNum(new BigDecimal("30"));
        source.setPrice1("10");
        source.setPrice1Num(new BigDecimal("10"));
        source.setPrice2("20");
        source.setPrice2Num(new BigDecimal("20"));

        Product target = new Product();

        MultiPriceRuleDTO rule = new MultiPriceRuleDTO();
        rule.setPriceMode("change");
        rule.setPriceType("multi");

        MultiPriceRuleDTO.MultiPriceConfigDTO cfg = new MultiPriceRuleDTO.MultiPriceConfigDTO();
        cfg.setBasePrice("所有价");
        cfg.setCalcType("fixed");
        cfg.setCalculations(Arrays.asList(
                calc("拿货价", "add", "1"),
                calc("批发价", "add", "2")
        ));
        rule.setMultiPriceConfig(cfg);

        boolean applied = PriceRuleUtils.applyMultiPriceRule(target, source, rule);
        assertTrue(applied);

        assertEquals("11.00", target.getPrice1());
        assertEquals(new BigDecimal("11.00"), target.getPrice1Num());
        assertEquals("22.00", target.getPrice2());
        assertEquals(new BigDecimal("22.00"), target.getPrice2Num());
    }

    @Test
    void multiRatioShouldTreatAmountAsPercent() {
        Product source = new Product();
        source.setPrice("100");
        source.setPriceNum(new BigDecimal("100"));

        Product target = new Product();

        MultiPriceRuleDTO rule = new MultiPriceRuleDTO();
        rule.setPriceMode("change");
        rule.setPriceType("multi");

        MultiPriceRuleDTO.MultiPriceConfigDTO cfg = new MultiPriceRuleDTO.MultiPriceConfigDTO();
        cfg.setBasePrice("售价");
        cfg.setCalcType("ratio");
        cfg.setCalculations(Arrays.asList(calc("批发价", "add", "10")));
        rule.setMultiPriceConfig(cfg);

        boolean applied = PriceRuleUtils.applyMultiPriceRule(target, source, rule);
        assertTrue(applied);
        assertEquals("110.00", target.getPrice2());
        assertEquals(new BigDecimal("110.00"), target.getPrice2Num());
    }

    @Test
    void allPriceBaseShouldWorkForSpecsToo() {
        ProductSpec source = new ProductSpec();
        source.setPrice(new BigDecimal("30"));
        source.setPrice1(new BigDecimal("10"));
        source.setPrice2(new BigDecimal("20"));

        ProductSpec target = new ProductSpec();

        MultiPriceRuleDTO rule = new MultiPriceRuleDTO();
        rule.setPriceMode("change");
        rule.setPriceType("multi");

        MultiPriceRuleDTO.MultiPriceConfigDTO cfg = new MultiPriceRuleDTO.MultiPriceConfigDTO();
        cfg.setBasePrice("所有价");
        cfg.setCalcType("fixed");
        cfg.setCalculations(Arrays.asList(
                calc("拿货价", "add", "1"),
                calc("批发价", "add", "2")
        ));
        rule.setMultiPriceConfig(cfg);

        boolean applied = PriceRuleUtils.applyMultiPriceRuleToSpec(source, target, rule);
        assertTrue(applied);
        assertEquals(new BigDecimal("11.00"), target.getPrice1());
        assertEquals(new BigDecimal("22.00"), target.getPrice2());
    }

    private static MultiPriceRuleDTO.PriceCalculationDTO calc(String priceType, String operation, String amount) {
        MultiPriceRuleDTO.PriceCalculationDTO c = new MultiPriceRuleDTO.PriceCalculationDTO();
        c.setPriceType(priceType);
        c.setOperation(operation);
        c.setAmount(new BigDecimal(amount));
        return c;
    }
}

