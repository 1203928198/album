package com.example.ht.product.strategy;

import cn.hutool.json.JSONUtil;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class BaseTransferStrategyMultiPriceOverrideTest {

    @Test
    void multiPriceRuleShouldNotBeOverriddenBySyncOtherPricesToSalePrice() {
        Product source = new Product();
        source.setPriceNum(new BigDecimal("100"));
        source.setPrice2Num(new BigDecimal("70"));

        Product target = new Product();
        target.setPrice("100");
        target.setPriceNum(new BigDecimal("100"));

        MultiPriceRuleDTO rule = new MultiPriceRuleDTO();
        rule.setPriceMode("change");
        rule.setPriceType("multi");
        rule.setRoundToTwo(true);

        MultiPriceRuleDTO.MultiPriceConfigDTO config = new MultiPriceRuleDTO.MultiPriceConfigDTO();
        config.setBasePrice("售价");
        MultiPriceRuleDTO.PriceCalculationDTO sale = new MultiPriceRuleDTO.PriceCalculationDTO();
        sale.setPriceType("售价");
        sale.setOperation("add");
        sale.setAmount(BigDecimal.ZERO);
        MultiPriceRuleDTO.PriceCalculationDTO wholesale = new MultiPriceRuleDTO.PriceCalculationDTO();
        wholesale.setPriceType("批发价");
        wholesale.setOperation("subtract");
        wholesale.setAmount(new BigDecimal("10"));
        config.setCalculations(Arrays.asList(sale, wholesale));
        rule.setMultiPriceConfig(config);

        Map<String, Object> otherConfig = new HashMap<>();
        otherConfig.put("syncOtherPricesToSalePrice", true);

        TransferContext context = new TransferContext();
        context.setMultiPriceRules(JSONUtil.toJsonStr(rule));
        context.setOtherConfig(otherConfig);

        CustomerTagMemberMapper customerTagMemberMapper = Mockito.mock(CustomerTagMemberMapper.class);
        BaseTransferStrategy strategy = new BaseTransferStrategy(customerTagMemberMapper);
        Product result = strategy.applyTransferStrategy(source, target, context);

        assertEquals("100.00", result.getPrice());
        assertEquals("90.00", result.getPrice2());
    }
}
