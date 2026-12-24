package com.example.ht.product.service.impl;

import com.example.ht.product.dto.ProductSpecGroupedDTO;
import com.example.ht.product.dto.ProductSpecRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.service.ProductSpecService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductSpecServiceImpl implements ProductSpecService {

    private final ProductSpecMapper productSpecMapper;
    private final ProductMapper productMapper;

    // 使用 REQUIRES_NEW，让规格操作在独立事务中完成
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public void saveProductSpecs(ProductSpecRequest request) {
        if (request == null || CollectionUtils.isEmpty(request.getSpecs())) {
            return;
        }

        // 删除现有规格
        productSpecMapper.deleteByProductId(request.getProductId());

        // 如果specs为空，直接返回（表示删除所有规格）
        if (CollectionUtils.isEmpty(request.getSpecs())) {
            log.info("删除商品{}的所有规格", request.getProductId());
            return;
        }

        // 保存新规格
        saveSpecs(request.getProductId(), request.getSpecs());
    }

    @Transactional
    @Override
    public void updateProductSpecs(ProductSpecRequest request) {
        saveProductSpecs(request);
    }

    private void saveSpecs(Long productId, List<ProductSpecRequest.ProductSpecItem> specItems) {
        for (ProductSpecRequest.ProductSpecItem item : specItems) {
            ProductSpec spec = new ProductSpec();
            BeanUtils.copyProperties(item, spec);
            spec.setProductId(productId);

            // 生成规格组合键（规则在前，颜色在后）
            String specKey = generateSpecKey(item);
            spec.setSpecKey(specKey);

            // 设置默认值 - 现在是规则在前
            if (!StringUtils.hasText(spec.getSpecName())) {
                spec.setSpecName("规则");
            }
            if (!StringUtils.hasText(spec.getSubSpecName())) {
                spec.setSubSpecName("颜色");
            }

            productSpecMapper.insert(spec);
        }
    }

    // 生成规格键：规则在前，颜色在后
    private String generateSpecKey(ProductSpecRequest.ProductSpecItem item) {
        // 如果specName是"规则"，则规则在前
        if ("规则".equals(item.getSpecName())) {
            return item.getSpecName() + ":" + item.getSpecValue() + "," +
                    item.getSubSpecName() + ":" + item.getSubSpecValue();
        } else {
            // 否则，确保规则在前
            return "规则:" + item.getSubSpecValue() + "," +
                    "颜色:" + item.getSpecValue();
        }
    }

    @Override
    public ProductSpecGroupedDTO getProductSpecsGrouped(Long productId) {
        ProductSpecGroupedDTO dto = new ProductSpecGroupedDTO();
        dto.setProductId(productId);

        // 获取商品信息
        Product product = productMapper.selectById(productId);
        if (product != null) {
            dto.setProductName(product.getName());
        }

        // 获取所有规格
        List<ProductSpec> allSpecs = productSpecMapper.selectByProductId(productId);

        // 转换为详情列表
        List<ProductSpecGroupedDTO.ProductSpecDetail> detailList = allSpecs.stream()
                .map(this::convertToDetail)
                .collect(Collectors.toList());
        dto.setAllSpecs(detailList);

        // 按规则分组（主要分组方式）：规则 -> 颜色列表
        Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>> ruleGrouped = new LinkedHashMap<>();

        // 按颜色分组（次要分组方式）：颜色 -> 规则列表
        Map<String, List<ProductSpecGroupedDTO.SpecRuleGroup>> colorGrouped = new LinkedHashMap<>();

        // 去重的规则列表和颜色列表
        Set<String> ruleSet = new TreeSet<>(Comparator.comparingInt(this::parseRuleValue));
        Set<String> colorSet = new TreeSet<>();

        for (ProductSpec spec : allSpecs) {
            // 确保规则值在前，颜色值在后
            String ruleValue = getRuleValue(spec);
            String colorValue = getColorValue(spec);

            ruleSet.add(ruleValue);
            colorSet.add(colorValue);

            // 按规则分组
            ProductSpecGroupedDTO.SpecColorGroup ruleGroup = createSpecColorGroup(spec);
            ruleGrouped.computeIfAbsent(ruleValue, k -> new ArrayList<>())
                    .add(ruleGroup);

            // 按颜色分组
            ProductSpecGroupedDTO.SpecRuleGroup colorGroup = createSpecRuleGroup(spec);
            colorGrouped.computeIfAbsent(colorValue, k -> new ArrayList<>())
                    .add(colorGroup);
        }

        dto.setGroupedByRule(ruleGrouped);
        dto.setGroupedByColor(colorGrouped);
        dto.setRuleList(new ArrayList<>(ruleSet));
        dto.setColorList(new ArrayList<>(colorSet));

        return dto;
    }

    @Override
    public Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>> getSpecsGroupedByRule(Long productId) {
        List<ProductSpec> allSpecs = productSpecMapper.selectByProductId(productId);
        Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>> ruleGrouped = new LinkedHashMap<>();

        for (ProductSpec spec : allSpecs) {
            String ruleValue = getRuleValue(spec);
            ProductSpecGroupedDTO.SpecColorGroup group = createSpecColorGroup(spec);
            ruleGrouped.computeIfAbsent(ruleValue, k -> new ArrayList<>())
                    .add(group);
        }

        return ruleGrouped;
    }

    @Override
    public Map<String, List<ProductSpecGroupedDTO.ProductSpecDetail>> getSpecsGroupedByColor(Long productId) {
        List<ProductSpec> specs = productSpecMapper.selectByProductId(productId);
        return convertToDetailMap(specs, this::getColorValue);
    }

    @Override
    public List<ProductSpecGroupedDTO.ProductSpecDetail> getAllSpecs(Long productId) {
        List<ProductSpec> specs = productSpecMapper.selectByProductId(productId);
        return specs.stream().map(this::convertToDetail).collect(Collectors.toList());
    }

    @Override
    public List<String> getAllRules(Long productId) {
        List<ProductSpec> specs = productSpecMapper.selectByProductId(productId);
        return specs.stream()
                .map(this::getRuleValue)
                .distinct()
                .sorted(Comparator.comparingInt(this::parseRuleValue))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getAllColors(Long productId) {
        List<ProductSpec> specs = productSpecMapper.selectByProductId(productId);
        return specs.stream()
                .map(this::getColorValue)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    @Transactional
    @Override
    public void deleteProductSpecs(Long productId) {
        productSpecMapper.deleteByProductId(productId);
    }

    @Override
    public boolean hasSpecs(Long productId) {
        Integer count = productSpecMapper.countByProductId(productId);
        return count != null && count > 0;
    }

    // ============ 辅助方法 ============

    private ProductSpecGroupedDTO.ProductSpecDetail convertToDetail(ProductSpec spec) {
        ProductSpecGroupedDTO.ProductSpecDetail detail = new ProductSpecGroupedDTO.ProductSpecDetail();
        BeanUtils.copyProperties(spec, detail);
        return detail;
    }

    private Map<String, List<ProductSpecGroupedDTO.ProductSpecDetail>> convertToDetailMap(
            List<ProductSpec> specs, java.util.function.Function<ProductSpec, String> keyMapper) {
        return specs.stream()
                .collect(Collectors.groupingBy(
                        keyMapper,
                        Collectors.mapping(this::convertToDetail, Collectors.toList())
                ));
    }

    private ProductSpecGroupedDTO.SpecColorGroup createSpecColorGroup(ProductSpec spec) {
        ProductSpecGroupedDTO.SpecColorGroup group = new ProductSpecGroupedDTO.SpecColorGroup();
        group.setRuleValue(getRuleValue(spec));
        group.setColorValue(getColorValue(spec));
        group.setSpecDetail(convertToDetail(spec));
        return group;
    }

    private ProductSpecGroupedDTO.SpecRuleGroup createSpecRuleGroup(ProductSpec spec) {
        ProductSpecGroupedDTO.SpecRuleGroup group = new ProductSpecGroupedDTO.SpecRuleGroup();
        group.setColorValue(getColorValue(spec));
        group.setRuleValue(getRuleValue(spec));
        group.setSpecDetail(convertToDetail(spec));
        return group;
    }

    // 从规格中获取规则值（确保规则在前）
    private String getRuleValue(ProductSpec spec) {
        if ("规则".equals(spec.getSpecName())) {
            return spec.getSpecValue();
        } else if ("规则".equals(spec.getSubSpecName())) {
            return spec.getSubSpecValue();
        }
        // 默认返回subSpecValue
        return spec.getSubSpecValue();
    }

    // 从规格中获取颜色值
    private String getColorValue(ProductSpec spec) {
        if ("颜色".equals(spec.getSpecName())) {
            return spec.getSpecValue();
        } else if ("颜色".equals(spec.getSubSpecName())) {
            return spec.getSubSpecValue();
        }
        // 默认返回specValue
        return spec.getSpecValue();
    }

    // 将规则值转换为数字以便排序（如"36" -> 36）
    private int parseRuleValue(String ruleValue) {
        try {
            return Integer.parseInt(ruleValue);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}