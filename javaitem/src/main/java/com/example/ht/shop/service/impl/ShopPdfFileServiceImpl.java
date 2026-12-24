package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageList;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.shop.entity.ShopPdfFile;
import com.example.ht.shop.mapper.ShopPdfFileMapper;
import com.example.ht.shop.service.ShopPdfFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopPdfFileServiceImpl
        extends ServiceImpl<ShopPdfFileMapper, ShopPdfFile>
        implements ShopPdfFileService {

    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_DISABLED = 0;
    private static final long MAX_PAGE_SIZE = 100;

    private final SysDocService sysDocService;

    @Override
    public PageList<ShopPdfFile> pageEnabledByShopId(Long shopId, long page, long size) {
        requireShopId(shopId);
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<ShopPdfFile> p = page(new Page<>(safePage, safeSize), new LambdaQueryWrapper<ShopPdfFile>()
                .eq(ShopPdfFile::getShopId, shopId)
                .eq(ShopPdfFile::getStatus, STATUS_ENABLED)
                .orderByAsc(ShopPdfFile::getSortOrder)
                .orderByAsc(ShopPdfFile::getId));
        return PageList.of(p.getTotal(), p.getCurrent(), p.getSize(), p.getRecords());
    }

    @Override
    public List<ShopPdfFile> listAllByShopId(Long shopId) {
        requireShopId(shopId);
        return list(new LambdaQueryWrapper<ShopPdfFile>()
                .eq(ShopPdfFile::getShopId, shopId)
                .orderByAsc(ShopPdfFile::getSortOrder)
                .orderByAsc(ShopPdfFile::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopPdfFile createFile(ShopPdfFile file) {
        validate(file);
        if (file.getSortOrder() == null) {
            file.setSortOrder(0);
        }
        if (file.getStatus() == null) {
            file.setStatus(STATUS_ENABLED);
        }
        if (!StringUtils.hasText(file.getFileName())) {
            file.setFileName(null);
        }
        save(file);
        return getById(file.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopPdfFile updateFile(Long id, ShopPdfFile file) {
        ShopPdfFile existing = requireExisting(id);
        if (file == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        // shopId/docId/userId 归属字段不允许通过更新修改
        file.setId(id);
        file.setShopId(null);
        file.setDocId(null);
        file.setUserId(null);
        file.setDeleted(null);
        if (file.getSortOrder() == null) {
            file.setSortOrder(existing.getSortOrder());
        }
        if (file.getStatus() == null) {
            file.setStatus(existing.getStatus());
        } else if (file.getStatus() != STATUS_ENABLED && file.getStatus() != STATUS_DISABLED) {
            throw new IllegalArgumentException("状态只能是 1(启用) 或 0(禁用)");
        }
        updateById(file);
        return getById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFile(Long id) {
        requireExisting(id);
        removeById(id);
    }

    @Override
    public void fillFileUrls(List<ShopPdfFile> files) {
        if (files == null || files.isEmpty()) {
            return;
        }
        Set<Long> docIds = files.stream()
                .map(ShopPdfFile::getDocId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (docIds.isEmpty()) {
            return;
        }
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
        for (ShopPdfFile file : files) {
            if (file.getDocId() == null) {
                continue;
            }
            String url = urlMap.get(file.getDocId());
            if (StringUtils.hasText(url)) {
                file.setFileUrl(url);
            }
        }
    }

    private void validate(ShopPdfFile file) {
        if (file == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        if (file.getShopId() == null) {
            throw new IllegalArgumentException("店铺ID不能为空");
        }
        if (file.getDocId() == null) {
            throw new IllegalArgumentException("PDF文件docId不能为空");
        }
        if (file.getStatus() != null
                && file.getStatus() != STATUS_ENABLED
                && file.getStatus() != STATUS_DISABLED) {
            throw new IllegalArgumentException("状态只能是 1(启用) 或 0(禁用)");
        }
    }

    private void requireShopId(Long shopId) {
        if (shopId == null) {
            throw new IllegalArgumentException("店铺ID不能为空");
        }
    }

    private ShopPdfFile requireExisting(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID不能为空");
        }
        ShopPdfFile file = getById(id);
        if (file == null) {
            throw new IllegalArgumentException("店铺PDF文件不存在");
        }
        return file;
    }
}
