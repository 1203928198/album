package com.example.ht.producttag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.producttag.dto.ProductAttrTagCreateDTO;
import com.example.ht.producttag.dto.ProductAttrTagUpdateDTO;
import com.example.ht.producttag.entity.ProductAttrTag;
import com.example.ht.producttag.mapper.ProductAttrTagMapper;
import com.example.ht.producttag.model.ProductAttrTagType;
import com.example.ht.producttag.service.ProductAttrTagService;
import com.example.ht.producttag.vo.ProductAttrTagVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductAttrTagServiceImpl extends ServiceImpl<ProductAttrTagMapper, ProductAttrTag> implements ProductAttrTagService {
    private final ProductAttrTagMapper productAttrTagMapper;

    @Override
    public List<ProductAttrTagVO> listForUser(Long userId, String type, String scope) {
        ProductAttrTagType tagType = ProductAttrTagType.fromString(type);
        String normalizedScope = scope == null ? "ALL" : scope.trim().toUpperCase(Locale.ROOT);

        LambdaQueryWrapper<ProductAttrTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProductAttrTag::getTagType, tagType.getCode());
        if ("SYSTEM".equals(normalizedScope)) {
            wrapper.eq(ProductAttrTag::getOwnerUserId, 0L).eq(ProductAttrTag::getIsSystem, 1);
        } else if ("USER".equals(normalizedScope)) {
            wrapper.eq(ProductAttrTag::getOwnerUserId, userId).eq(ProductAttrTag::getIsSystem, 0);
        } else {
            wrapper.and(w -> w.eq(ProductAttrTag::getOwnerUserId, 0L).eq(ProductAttrTag::getIsSystem, 1)
                    .or()
                    .eq(ProductAttrTag::getOwnerUserId, userId).eq(ProductAttrTag::getIsSystem, 0));
        }
        wrapper.orderByAsc(ProductAttrTag::getSortOrder).orderByAsc(ProductAttrTag::getId);
        List<ProductAttrTag> list = productAttrTagMapper.selectList(wrapper);
        return list.stream()
                .sorted(Comparator.comparing(ProductAttrTag::getSortOrder, Comparator.nullsLast(Integer::compareTo)).thenComparing(ProductAttrTag::getId))
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductAttrTagVO createForUser(Long userId, ProductAttrTagCreateDTO dto) {
        ProductAttrTagType tagType = ProductAttrTagType.fromString(dto.getType());
        ProductAttrTag tag = new ProductAttrTag();
        tag.setTagType(tagType.getCode());
        tag.setName(normalizeName(dto.getName()));
        tag.setColorHex(normalizeColorHex(tagType, dto.getColorHex()));
        tag.setIsSystem(0);
        tag.setOwnerUserId(userId);
        tag.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        tag.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());

        try {
            productAttrTagMapper.insert(tag);
        } catch (DuplicateKeyException e) {
            throw new RuntimeException("标签已存在");
        }
        return toVO(productAttrTagMapper.selectById(tag.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductAttrTagVO updateForUser(Long userId, Long id, ProductAttrTagUpdateDTO dto) {
        ProductAttrTag tag = productAttrTagMapper.selectById(id);
        if (tag == null || !Objects.equals(tag.getDeleted(), 0)) {
            throw new RuntimeException("标签不存在");
        }
        if (Objects.equals(tag.getIsSystem(), 1) || Objects.equals(tag.getOwnerUserId(), 0L)) {
            throw new RuntimeException("系统标签不允许修改");
        }
        if (!Objects.equals(tag.getOwnerUserId(), userId)) {
            throw new RuntimeException("无权限");
        }

        if (dto.getName() != null && !dto.getName().trim().isEmpty()) {
            tag.setName(normalizeName(dto.getName()));
        }
        if (dto.getColorHex() != null) {
            ProductAttrTagType tagType = tag.getTagType() == null ? null : (tag.getTagType() == 2 ? ProductAttrTagType.COLOR : ProductAttrTagType.SPEC);
            tag.setColorHex(normalizeColorHex(tagType, dto.getColorHex()));
        }
        if (dto.getSortOrder() != null) {
            tag.setSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            tag.setStatus(dto.getStatus());
        }

        try {
            productAttrTagMapper.updateById(tag);
        } catch (DuplicateKeyException e) {
            throw new RuntimeException("标签已存在");
        }
        return toVO(productAttrTagMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteForUser(Long userId, Long id) {
        ProductAttrTag tag = productAttrTagMapper.selectById(id);
        if (tag == null || !Objects.equals(tag.getDeleted(), 0)) {
            throw new RuntimeException("标签不存在");
        }
        if (Objects.equals(tag.getIsSystem(), 1) || Objects.equals(tag.getOwnerUserId(), 0L)) {
            throw new RuntimeException("系统标签不允许删除");
        }
        if (!Objects.equals(tag.getOwnerUserId(), userId)) {
            throw new RuntimeException("无权限");
        }
        return this.removeById(id);
    }

    private ProductAttrTagVO toVO(ProductAttrTag tag) {
        if (tag == null) {
            return null;
        }
        ProductAttrTagVO vo = new ProductAttrTagVO();
        BeanUtils.copyProperties(tag, vo);
        vo.setType(toTypeName(tag.getTagType()));
        return vo;
    }

    private String toTypeName(Integer tagType) {
        if (tagType == null) {
            return null;
        }
        if (tagType == 1) {
            return ProductAttrTagType.SPEC.name();
        }
        if (tagType == 2) {
            return ProductAttrTagType.COLOR.name();
        }
        return String.valueOf(tagType);
    }

    private String normalizeName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            throw new RuntimeException("name 不能为空");
        }
        return n;
    }

    private String normalizeColorHex(ProductAttrTagType tagType, String colorHex) {
        if (tagType == null || tagType != ProductAttrTagType.COLOR) {
            if (colorHex == null || colorHex.trim().isEmpty()) {
                return null;
            }
            throw new RuntimeException("仅颜色标签允许设置 colorHex");
        }
        if (colorHex == null) {
            return null;
        }
        String v = colorHex.trim();
        if (v.isEmpty()) {
            return null;
        }
        if (!v.startsWith("#")) {
            v = "#" + v;
        }
        return v.toUpperCase(Locale.ROOT);
    }
}
