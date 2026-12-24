package com.example.ht.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.util.ProductVisibility;
import java.util.*;
import java.util.stream.Collectors;

/** Read current MySQL visibility, since the existing ES documents do not carry viewer. */
public final class ProductVisibilityAccess {
    private final ProductMapper mapper;
    public ProductVisibilityAccess(ProductMapper mapper) { this.mapper = mapper; }
    public static void restrictQuery(LambdaQueryWrapper<Product> query, Long userId) {
        query.and(access -> {
            access.apply("(status=1 AND (viewer IS NULL OR TRIM(viewer) IN ('','0','public','公开','所有人可见')))");
            if (userId != null) access.or().eq(Product::getCreateUserId, userId).or()
                    .apply("(status=1 AND viewer='2' AND EXISTS (SELECT 1 FROM sys_product_viewer acl WHERE acl.product_id=sys_product.id AND acl.user_id={0}))", userId);
        });
    }
    public boolean canRead(Product product, Long userId) {
        if (product == null) return false;
        if (Integer.valueOf(1).equals(product.getDeleted())) return false;
        if (!Objects.equals(product.getCreateUserId(), userId) && product.getStatus() != null && !Integer.valueOf(1).equals(product.getStatus())) return false;
        if (ProductVisibility.canRead(product.getViewer(), product.getCreateUserId(), userId)) return true;
        return userId != null && "2".equals(product.getViewer()) && mapper.hasProductViewer(product.getId(), userId) > 0;
    }

    /** Called in the same transaction as the product write. */
    public void saveViewers(Product product, List<Long> requestedIds) {
        String viewer = ProductVisibility.normalize(product.getViewer());
        if (!"2".equals(viewer)) { mapper.deleteProductViewers(product.getId()); return; }
        List<Long> raw = requestedIds == null ? mapper.selectProductViewerIds(product.getId()) : requestedIds;
        if (raw == null || raw.size() > 500 || raw.stream().anyMatch(id -> id == null || id <= 0))
            throw new com.example.ht.exception.BusinessException(400, "请选择有效用户，最多500人");
        List<Long> ids = raw.stream().distinct().filter(id -> !id.equals(product.getCreateUserId())).collect(Collectors.toList());
        if (ids.isEmpty()) throw new com.example.ht.exception.BusinessException(400, "请至少选择一位可查看商品的用户");
        if (mapper.countActiveViewerUsers(ids) != ids.size())
            throw new com.example.ht.exception.BusinessException(400, "部分用户不存在或已停用，请重新选择");
        if (requestedIds != null) {
            mapper.deleteProductViewers(product.getId());
            mapper.insertProductViewers(product.getId(), ids);
        }
    }
    public void retainReadable(List<Product> products, Long currentUserId) {
        if (products == null || products.isEmpty()) return;
        List<Long> ids = products.stream().filter(Objects::nonNull).map(Product::getId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long,Product> metadata = new HashMap<>();
        Set<Long> granted = new HashSet<>();
        for (int start=0; start<ids.size(); start+=500) {
            List<Product> rows = mapper.selectList(new LambdaQueryWrapper<Product>()
                    .select(Product::getId,Product::getCreateUserId,Product::getViewer,Product::getStatus,Product::getDeleted)
                    .in(Product::getId,ids.subList(start,Math.min(start+500,ids.size()))));
            for (Product row:rows) metadata.put(row.getId(),row);
            if (currentUserId != null) {
                List<Long> restricted = rows.stream().filter(row -> "2".equals(row.getViewer()))
                        .map(Product::getId).collect(Collectors.toList());
                if (!restricted.isEmpty()) granted.addAll(mapper.selectAuthorizedProductIds(restricted, currentUserId));
            }
        }
        products.removeIf(product -> {
            Product row = product == null ? null : metadata.get(product.getId());
            if (row != null && !Objects.equals(row.getCreateUserId(), currentUserId)
                    && row.getStatus() != null && !Integer.valueOf(1).equals(row.getStatus())) return true;
            if (row == null || !(ProductVisibility.canRead(row.getViewer(),row.getCreateUserId(),currentUserId)
                    || "2".equals(row.getViewer()) && granted.contains(row.getId()))) return true;
            product.setViewer(row.getViewer());
            product.setStatus(row.getStatus());
            return false;
        });
    }
}
