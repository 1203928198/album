package com.example.ht.product.service.impl;

import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.*;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.ShoppingCart;
import com.example.ht.product.mapper.PessimisticLockCartMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.mapper.ShoppingCartMapper;
import com.example.ht.product.service.CartService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.util.CartPriceUtils;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.entity.User;
import com.example.ht.user.util.UserAvatarResolver;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.product.cache.CartCacheService;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import cn.hutool.core.util.StrUtil;
import java.math.BigDecimal;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 购物车服务实现类
 * 提供购物车的基本操作和并发控制策略实现
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final ShoppingCartMapper shoppingCartMapper;
    private final ProductMapper productMapper;
    private final PessimisticLockCartMapper pessimisticLockCartMapper;
    private final ProductService productService;
    private final UserMapper userMapper;
    private final ProductSpecMapper productSpecMapper;
    private final ProductPriceService productPriceService;
    private final SysDocService sysDocService;
    private final CartCacheService cartCacheService;
    private final UserInfoCacheService userInfoCacheService;
    private final UserAvatarResolver userAvatarResolver;
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 20;

    // ========== 基本购物车操作 ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addToCart(Long userId, CartAddDTO dto) {
        return addToCartWithPessimisticLock(userId, dto); // 默认使用悲观锁策略
    }

    /**
     * 获取用户购物车列表（支持搜索）
     *
     * @param userId 用户ID
     * @param keyword 搜索关键词（可选），用于过滤商品名称或规格
     * @return 购物车列表（按卖家分组）
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    @Override
    @Transactional(readOnly = true)
    public List<SellerCartGroupDTO> getCartList(Long userId, String keyword) {
        List<ShoppingCart> cartList = loadCartItemsFromCacheOrDb(userId);

        if (cartList == null || cartList.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> productIds = cartList.stream()
                .map(ShoppingCart::getProductId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, Product> productMap = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        productPriceService.calculateDisplayPrices(new ArrayList<>(productMap.values()), userId);

        Map<Long, List<ProductSpec>> specsByProductId = productSpecMapper.selectByProductIds(productIds).stream()
                .collect(Collectors.groupingBy(ProductSpec::getProductId));

        List<CartItemDTO> allItems = cartList.stream().map(cart -> {
            CartItemDTO dto = new CartItemDTO();
            BeanUtils.copyProperties(cart, dto);

            Product product = productMap.get(cart.getProductId());
            if (product == null) {
                dto.setProductName("商品不存在");
                dto.setProductStatus(2);
                dto.setProductPrice(BigDecimal.ZERO);
                dto.setProductStock(0);
                return dto;
            }

            // 商品名称：name为空时使用description兜底
            String productName = product.getName();
            if (productName == null || productName.trim().isEmpty()) {
                productName = product.getDescription();
            }
            dto.setProductName(productName != null ? productName : "");

            // 商品图片：imageList → mainImage → imageDocIds 三级兜底
            if (dto.getProductImage() == null) {
                String imageList = product.getImageList();
                if (imageList != null && !imageList.trim().isEmpty() && !"[]".equals(imageList.trim())) {
                    dto.setProductImage(imageList);
                } else if (product.getMainImage() != null && !product.getMainImage().trim().isEmpty()) {
                    dto.setProductImage("[\"" + product.getMainImage() + "\"]");
                } else {
                    // 最终兜底：通过imageDocIds解析图片URL
                    try {
                        String docIdsStr = product.getImageDocIds();
                        if (docIdsStr != null && !docIdsStr.trim().isEmpty() && !"[]".equals(docIdsStr.trim())) {
                            List<Long> docIds = JSONUtil.toList(JSONUtil.parseArray(docIdsStr), Long.class);
                            if (!docIds.isEmpty()) {
                                Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                                List<String> urls = new ArrayList<>();
                                for (Long docId : docIds) {
                                    String url = urlMap.get(docId);
                                    if (url != null && !url.trim().isEmpty()) {
                                        urls.add(url);
                                    }
                                }
                                if (!urls.isEmpty()) {
                                    dto.setProductImage(JSONUtil.toJsonStr(urls));
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.warn("购物车解析商品imageDocIds失败, productId: {}", product.getId(), e);
                    }
                }
            }

            // 商品规格：清理包含null的规格值
            String spec = dto.getProductSpec();
            if (spec != null && spec.contains("null")) {
                StringBuilder cleanSpec = new StringBuilder();
                for (String part : spec.split("\\|")) {
                    if (part != null && !part.contains("null")) {
                        if (cleanSpec.length() > 0) cleanSpec.append("|");
                        cleanSpec.append(part);
                    }
                }
                dto.setProductSpec(cleanSpec.length() > 0 ? cleanSpec.toString() : null);
            }
            dto.setProductStatus(product.getStatus());

            dto.setSellerId(product.getCreateUserId());
            // 卖家信息在分组后再批量补（减少 N+1 查询）

            List<ProductSpec> productSpecs = specsByProductId.getOrDefault(product.getId(), Collections.emptyList());
            boolean hasSpec = productSpecs != null && !productSpecs.isEmpty();
            ProductSpec matchedSpec = CartPriceUtils.matchCartSpec(productSpecs, cart.getProductSpec());
            String priceKey = CartPriceUtils.getActivePriceKey(product.getDisplayPriceLabel());

            dto.setProductPrice(CartPriceUtils.resolveUnitPrice(product, matchedSpec, priceKey));
            dto.setProductStock(CartPriceUtils.resolveStock(product, matchedSpec, hasSpec));

            return dto;
        }).collect(Collectors.toList());

        // ✅ 如果有搜索关键词，进行过滤
        if (keyword != null && !keyword.trim().isEmpty()) {
            String keywordLower = keyword.trim().toLowerCase();
            log.info("用户{}搜索购物车，关键词：{}", userId, keywordLower);

            allItems = allItems.stream()
                    .filter(item -> {
                        // 商品名称匹配
                        boolean nameMatch = item.getProductName() != null &&
                                item.getProductName().toLowerCase().contains(keywordLower);

                        // 商品规格匹配
                        boolean specMatch = item.getProductSpec() != null &&
                                item.getProductSpec().toLowerCase().contains(keywordLower);

                        return nameMatch || specMatch;
                    })
                    .collect(Collectors.toList());

            log.info("用户{}购物车搜索完成，原始数量：{}，过滤后数量：{}",
                    userId, cartList.size(), allItems.size());
        }

        // 批量补齐卖家信息（用缓存，避免 N+1 查询）
        Set<Long> sellerIds = allItems.stream()
                .map(CartItemDTO::getSellerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> sellerMap = userInfoCacheService.batchGetUsers(sellerIds);
        Map<Long, String> avatarDocUrlMap = userAvatarResolver.resolveDocUrls(sellerMap.values());
        allItems.forEach(item -> {
            User seller = sellerMap.get(item.getSellerId());
            if (seller != null) {
                item.setSellerName(seller.getNickname());
                item.setSellerAvatarName(userAvatarResolver.resolve(seller, avatarDocUrlMap));
            }
        });

        // 按照卖家ID分组并转换为SellerCartGroupDTO列表
        Map<Long, List<CartItemDTO>> groupedBySeller = allItems.stream()
                .filter(item -> item.getSellerId() != null)
                .collect(Collectors.groupingBy(CartItemDTO::getSellerId));

        return groupedBySeller.entrySet().stream().map(entry -> {
            SellerCartGroupDTO group = new SellerCartGroupDTO();
            CartItemDTO firstItem = entry.getValue().get(0); // 取第一个项目获取卖家信息

            group.setSellerId(firstItem.getSellerId());
            group.setSellerName(firstItem.getSellerName());
            group.setSellerAvatarName(firstItem.getSellerAvatarName());
            group.setItems(entry.getValue());

            return group;
        }).collect(Collectors.toList());
    }

    /**
     * 读取用户购物车原始项：优先读 Redis，未命中回表并回填缓存。
     */
    private List<ShoppingCart> loadCartItemsFromCacheOrDb(Long userId) {
        List<ShoppingCart> cached = cartCacheService.getCartItems(userId);
        if (cached != null) {
            return cached;
        }
        List<ShoppingCart> dbList = shoppingCartMapper.selectByUserId(userId);
        if (dbList != null && !dbList.isEmpty()) {
            cartCacheService.putCartItems(userId, dbList);
        } else {
            cartCacheService.markCartEmpty(userId); // 缓存击穿防护：空购物车标记 60s
        }
        return dbList == null ? Collections.emptyList() : dbList;
    }
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCart(Long userId, CartUpdateDTO dto) {
        return updateCartWithPessimisticLock(userId, dto); // 默认使用悲观锁策略
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFromCart(Long userId, CartRemoveDTO dto) {
        // 处理批量删除
        if (dto.getCartItemIds() != null && !dto.getCartItemIds().isEmpty()) {
            // 验证所有购物车项是否属于当前用户
            List<ShoppingCart> carts = shoppingCartMapper.selectBatchIds(dto.getCartItemIds());
            boolean allBelongToUser = carts.stream()
                    .allMatch(cart -> cart != null && cart.getUserId().equals(userId));

            if (!allBelongToUser) {
                log.warn("批量移除购物车项中存在不属于用户{}的项", userId);
                return false;
            }

            // 批量删除
            int deletedCount = shoppingCartMapper.deleteBatchIds(dto.getCartItemIds());
            if (deletedCount > 0) {
                cartCacheService.removeCartItems(userId, dto.getCartItemIds());
            }
            log.info("用户{}批量移除{}个购物车项", userId, deletedCount);
            return deletedCount > 0;
        }

        // 处理单个删除（保持向后兼容）
        if (dto.getCartItemId() != null) {
            ShoppingCart cart = shoppingCartMapper.selectById(dto.getCartItemId());

            if (cart == null || !cart.getUserId().equals(userId)) {
                log.warn("购物车项{}不存在或不属于用户{}", dto.getCartItemId(), userId);
                return false;
            }

            shoppingCartMapper.deleteById(dto.getCartItemId());
            cartCacheService.removeCartItem(userId, dto.getCartItemId());
            log.info("用户{}移除购物车项{}", userId, dto.getCartItemId());
            return true;
        }

        log.warn("移除购物车项请求参数无效");
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean clearCart(Long userId) {
        int deleted = shoppingCartMapper.deleteByUserId(userId);
        cartCacheService.clearCart(userId);
        log.info("用户{}清空购物车，删除{}项", userId, deleted);
        return deleted > 0;
    }

    @Override
    public Integer getCartCount(Long userId) {
        Integer cachedCount = cartCacheService.getCartCount(userId);
        if (cachedCount != null) {
            return cachedCount;
        }
        // 未命中回表并回填缓存
        List<ShoppingCart> dbList = loadCartItemsFromCacheOrDb(userId);
        return dbList.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchUpdateSelected(Long userId, CartBatchSelectDTO dto) {
        int updated = shoppingCartMapper.batchUpdateSelected(userId, dto.getCartItemIds(), dto.getSelectStatus());
        if (updated > 0) {
            int selected = Boolean.TRUE.equals(dto.getSelectStatus()) ? 1 : 0;
            for (Long cartItemId : dto.getCartItemIds()) {
                cartCacheService.updateItemSelected(userId, cartItemId, selected);
            }
        }
        log.info("用户{}批量更新{}个购物车项选中状态为{}", userId, updated, dto.getSelectStatus());
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean selectAll(Long userId) {
        int updated = shoppingCartMapper.updateSelectedByUserId(userId, true);
        if (updated > 0) {
            cartCacheService.updateAllSelected(userId, 1);
        }
        log.info("用户{}全选购物车，更新{}项", userId, updated);
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unselectAll(Long userId) {
        int updated = shoppingCartMapper.updateSelectedByUserId(userId, false);
        if (updated > 0) {
            cartCacheService.updateAllSelected(userId, 0);
        }
        log.info("用户{}取消全选购物车，更新{}项", userId, updated);
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean invertSelection(Long userId) {
        // 获取用户所有购物车项
        List<ShoppingCart> cartList = shoppingCartMapper.selectByUserId(userId);

        // 反转选中状态
        for (ShoppingCart cart : cartList) {
            cart.setSelected(cart.getSelected() == 0 ? 1 : 0);
            shoppingCartMapper.updateById(cart);
        }

        // 反选涉及全量状态变化，直接清缓存让下次读取重建
        cartCacheService.evictCart(userId);
        log.info("用户{}反选购物车，处理{}项", userId, cartList.size());
        return true;
    }

    @Override
    public List<CartItemDTO> getSelectedCartItems(Long userId) {
        // 优先走全量缓存，未命中回表并回填
        List<ShoppingCart> allCarts = loadCartItemsFromCacheOrDb(userId);
        List<ShoppingCart> selectedCarts = allCarts.stream()
                .filter(cart -> cart.getSelected() == 1)
                .collect(Collectors.toList());

        return selectedCarts.stream().map(cart -> {
            CartItemDTO dto = new CartItemDTO();
            BeanUtils.copyProperties(cart, dto);

            // 获取商品详细信息
            ProductInfoDTO productInfo = productService.getProductInfo(cart.getProductId());
            if (productInfo != null) {
                dto.setProductName(productInfo.getName());
                dto.setProductImage(productInfo.getImage());
                dto.setProductPrice(productInfo.getPrice());
                dto.setProductStock(productInfo.getStock());
            }

            return dto;
        }).collect(Collectors.toList());
    }

    // ========== 并发控制策略实现 ==========

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public boolean addToCartWithPessimisticLock(Long userId, CartAddDTO dto) {
        long startTime = System.currentTimeMillis();
        try {
            log.info("使用悲观锁策略：用户{}添加商品{}到购物车，数量:{}", userId, dto.getProductId(), dto.getQuantity());

            // 1. 使用悲观锁查询并锁定商品记录
            Product product = pessimisticLockCartMapper.selectProductForUpdate(dto.getProductId());
            if (product == null) {
                throw new BusinessException(30001, "商品不存在");
            }
            if (product.getStatus() != 1) {
                throw new BusinessException(30004, "商品已下架");
            }

            // 2. 使用悲观锁查询并锁定购物车记录
            ShoppingCart existingCart = pessimisticLockCartMapper.selectCartForUpdate(
                    userId, dto.getProductId(), dto.getProductSpec());

            int totalQuantity = dto.getQuantity();
            if (existingCart != null) {
                totalQuantity += existingCart.getQuantity();
            }

            // 3. 严格的库存校验（在锁定状态下）
            if (product.getInventory() != null && product.getInventory() < totalQuantity) {
                throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
                        product.getInventory(), totalQuantity));
            }

            // 4. 执行购物车操作
            if (existingCart != null) {
            // 更新现有购物车项
            existingCart.setQuantity(totalQuantity);
            existingCart.setUpdateTime(LocalDateTime.now());
            shoppingCartMapper.updateById(existingCart);
            cartCacheService.putCartItem(userId, existingCart);

            log.info("悲观锁策略：更新购物车项成功，用户:{}, 商品:{}, 新数量:{}",
                    userId, dto.getProductId(), totalQuantity);
            } else {
            // 创建新购物车项
            ShoppingCart newCart = new ShoppingCart();
            newCart.setUserId(userId);
            newCart.setProductId(dto.getProductId());
            newCart.setProductSpec(dto.getProductSpec());
            newCart.setQuantity(dto.getQuantity());
            newCart.setSelected(1);
            newCart.setCreateTime(LocalDateTime.now());
            newCart.setUpdateTime(LocalDateTime.now());
            shoppingCartMapper.insert(newCart);
            cartCacheService.putCartItem(userId, newCart);

            log.info("悲观锁策略：创建购物车项成功，用户:{}, 商品:{}, 数量:{}",
                    userId, dto.getProductId(), dto.getQuantity());
            }

            long endTime = System.currentTimeMillis();
            log.info("悲观锁策略完成，耗时:{}ms", endTime - startTime);
            return true;

        } catch (BusinessException e) {
            log.warn("悲观锁策略业务异常：{}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("悲观锁策略系统异常", e);
            throw new BusinessException(500, "添加到购物车失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
    public boolean addToCartWithOptimisticLock(Long userId, CartAddDTO dto) {
        long startTime = System.currentTimeMillis();

        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                log.info("使用乐观锁策略：用户{}添加商品{}到购物车，数量:{}, 尝试次数:{}",
                        userId, dto.getProductId(), dto.getQuantity(), attempt);

                // 1. 读取商品信息（无锁）
                Product product = productMapper.selectById(dto.getProductId());
                if (product == null) {
                    throw new BusinessException(30001, "商品不存在");
                }
                if (product.getStatus() != 1) {
                    throw new BusinessException(30004, "商品已下架");
                }

                // 2. 读取购物车信息（无锁）
                ShoppingCart existingCart = shoppingCartMapper.selectByUserAndProduct(
                        userId, dto.getProductId(), dto.getProductSpec());

                int totalQuantity = dto.getQuantity();
                if (existingCart != null) {
                    totalQuantity += existingCart.getQuantity();
                }

                // 3. 预检查库存
                if (product.getInventory() != null && product.getInventory() < totalQuantity) {
                    throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
                            product.getInventory(), totalQuantity));
                }

                // 4. 使用乐观锁执行更新
                boolean success;
                if (existingCart != null) {
                    // 更新现有购物车项（基于更新时间的乐观锁）
                    LocalDateTime originalUpdateTime = existingCart.getUpdateTime();
                    existingCart.setQuantity(totalQuantity);
                    existingCart.setUpdateTime(LocalDateTime.now());

                    success = pessimisticLockCartMapper.updateCartWithOptimisticLock(
                            existingCart.getId(), totalQuantity, LocalDateTime.now(), originalUpdateTime) > 0;

                    if (success) {
                        log.info("乐观锁策略：更新购物车项成功，用户:{}, 商品:{}, 新数量:{}, 尝试次数:{}",
                                userId, dto.getProductId(), totalQuantity, attempt);
                        cartCacheService.putCartItem(userId, existingCart);
                    }
                    } else {
                    // 创建新购物车项
                    ShoppingCart newCart = new ShoppingCart();
                    newCart.setUserId(userId);
                    newCart.setProductId(dto.getProductId());
                    newCart.setProductSpec(dto.getProductSpec());
                    newCart.setQuantity(dto.getQuantity());
                    newCart.setSelected(1);
                    newCart.setCreateTime(LocalDateTime.now());
                    newCart.setUpdateTime(LocalDateTime.now());

                    int insertResult = shoppingCartMapper.insert(newCart);
                    success = insertResult > 0;

                    if (success) {
                        log.info("乐观锁策略：创建购物车项成功，用户:{}, 商品:{}, 数量:{}, 尝试次数:{}",
                                userId, dto.getProductId(), dto.getQuantity(), attempt);
                        cartCacheService.putCartItem(userId, newCart);
                    }
                    }

                    if (success) {
                    long endTime = System.currentTimeMillis();
                    log.info("乐观锁策略完成，耗时:{}ms, 尝试次数:{}", endTime - startTime, attempt);
                    return true;
                } else {
                    log.warn("乐观锁策略第{}次尝试失败，数据已被其他事务修改", attempt);
                }

            } catch (BusinessException e) {
                log.warn("乐观锁策略业务异常：{}", e.getMessage());
                throw e;
            } catch (Exception e) {
                log.warn("乐观锁策略第{}次尝试异常：{}", attempt, e.getMessage());
                if (attempt == MAX_RETRY_ATTEMPTS) {
                    throw new BusinessException(500, "添加到购物车失败，请重试: " + e.getMessage());
                }
            }

            // 重试前等待一段时间
            if (attempt < MAX_RETRY_ATTEMPTS) {
                try {
                    TimeUnit.MILLISECONDS.sleep(RETRY_DELAY_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(500, "操作被中断");
                }
            }
        }

        throw new BusinessException(12003, "并发冲突，操作失败，请重试");
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public boolean updateCartWithPessimisticLock(Long userId, CartUpdateDTO dto) {
        long startTime = System.currentTimeMillis();
        try {
            log.info("使用悲观锁策略：用户{}更新购物车项{}数量为{}", userId, dto.getCartItemId(), dto.getQuantity());

            // 1. 使用悲观锁锁定购物车项
            ShoppingCart cart = pessimisticLockCartMapper.selectCartByIdForUpdate(dto.getCartItemId());
            if (cart == null || !cart.getUserId().equals(userId)) {
                throw new BusinessException(40001, "购物车项不存在");
            }

            // 2. 如果更新数量，需要锁定商品并校验库存
            if (dto.getQuantity() != null) {
                Product product = pessimisticLockCartMapper.selectProductForUpdate(cart.getProductId());
                if (product == null) {
                    throw new BusinessException(30001, "商品不存在");
                }

                // 3. 库存校验
                if (product.getInventory() != null && product.getInventory() < dto.getQuantity()) {
                    throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
                            product.getInventory(), dto.getQuantity()));
                }
                
                cart.setQuantity(dto.getQuantity());
            }

            // 4. 更新选中状态
            if (dto.getSelected() != null) {
                cart.setSelected(dto.getSelected());
            }
            
            cart.setUpdateTime(LocalDateTime.now());
            shoppingCartMapper.updateById(cart);
            cartCacheService.putCartItem(userId, cart);

            long endTime = System.currentTimeMillis();
            log.info("悲观锁策略更新完成，耗时:{}ms", endTime - startTime);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("悲观锁策略更新异常", e);
            throw new BusinessException(500, "更新购物车失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
    public boolean updateCartWithOptimisticLock(Long userId, CartUpdateDTO dto) {
        long startTime = System.currentTimeMillis();

        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                log.info("使用乐观锁策略：用户{}更新购物车项{}数量为{}, 尝试次数:{}",
                        userId, dto.getCartItemId(), dto.getQuantity(), attempt);

                // 1. 读取购物车项信息
                ShoppingCart cart = shoppingCartMapper.selectById(dto.getCartItemId());
                if (cart == null || !cart.getUserId().equals(userId)) {
                    throw new BusinessException(40001, "购物车项不存在");
                }

                // 2. 读取商品信息
                Product product = productMapper.selectById(cart.getProductId());
                if (product == null) {
                    throw new BusinessException(30001, "商品不存在");
                }

                // 3. 库存校验
                if (product.getInventory() != null && product.getInventory() < dto.getQuantity()) {
                    throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
                            product.getInventory(), dto.getQuantity()));
                }

                // 4. 使用乐观锁更新
                LocalDateTime originalUpdateTime = cart.getUpdateTime();
                int updateResult = pessimisticLockCartMapper.updateCartWithOptimisticLock(
                        cart.getId(), dto.getQuantity(), LocalDateTime.now(), originalUpdateTime);

                if (updateResult > 0) {
                    cart.setQuantity(dto.getQuantity());
                    if (dto.getSelected() != null) {
                        cart.setSelected(dto.getSelected());
                    }
                    cart.setUpdateTime(LocalDateTime.now());
                    cartCacheService.putCartItem(userId, cart);
                    long endTime = System.currentTimeMillis();
                    log.info("乐观锁策略更新完成，耗时:{}ms, 尝试次数:{}", endTime - startTime, attempt);
                    return true;
                } else {
                    log.warn("乐观锁策略更新第{}次尝试失败，数据已被其他事务修改", attempt);
                }

            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.warn("乐观锁策略更新第{}次尝试异常：{}", attempt, e.getMessage());
                if (attempt == MAX_RETRY_ATTEMPTS) {
                    throw new BusinessException(500, "更新购物车失败，请重试:{} "+e.getMessage());
                }
            }

            // 重试前等待一段时间
            if (attempt < MAX_RETRY_ATTEMPTS) {
                try {
                    TimeUnit.MILLISECONDS.sleep(RETRY_DELAY_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(500, "操作被中断");
                }
            }
        }

        throw new BusinessException(12003, "并发冲突，操作失败，请重试");
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public boolean batchMergeCartWithPessimisticLock(Long userId, List<CartAddDTO> dtoList) {
        long startTime = System.currentTimeMillis();
        try {
            log.info("使用悲观锁策略：用户{}批量合并购物车，商品数量:{}", userId, dtoList.size());

            // 1. 按商品ID排序，避免死锁
            List<CartAddDTO> sortedDtoList = dtoList.stream()
                    .sorted((a, b) -> Long.compare(a.getProductId(), b.getProductId()))
                    .collect(Collectors.toList());

            // 2. 批量锁定商品记录
            List<Long> productIds = sortedDtoList.stream()
                    .map(CartAddDTO::getProductId)
                    .distinct()
                    .collect(Collectors.toList());

            List<Product> products = pessimisticLockCartMapper.selectProductsForUpdate(productIds);

            // 3. 逐个处理购物车项
            for (CartAddDTO dto : sortedDtoList) {
                Product product = products.stream()
                        .filter(p -> p.getId().equals(dto.getProductId()))
                        .findFirst()
                        .orElseThrow(() -> new BusinessException(30001, "商品不存在: " + dto.getProductId()));

                if (product.getStatus() != 1) {
                    throw new BusinessException(30004, "商品已下架: " + product.getName());
                }

                // 锁定购物车项
                ShoppingCart existingCart = pessimisticLockCartMapper.selectCartForUpdate(
                        userId, dto.getProductId(), dto.getProductSpec());

                int totalQuantity = dto.getQuantity();
                if (existingCart != null) {
                    totalQuantity += existingCart.getQuantity();
                }

                // 库存校验
                if (product.getInventory() != null && product.getInventory() < totalQuantity) {
                    throw new BusinessException(30003, String.format("商品[%s]库存不足，可用:%d，需要:%d",
                            product.getName(), product.getInventory(), totalQuantity));
                }

                // 执行合并操作
                if (existingCart != null) {
                    existingCart.setQuantity(totalQuantity);
                    existingCart.setUpdateTime(LocalDateTime.now());
                    shoppingCartMapper.updateById(existingCart);
                } else {
                    ShoppingCart newCart = new ShoppingCart();
                    newCart.setUserId(userId);
                    newCart.setProductId(dto.getProductId());
                    newCart.setProductSpec(dto.getProductSpec());
                    newCart.setQuantity(dto.getQuantity());
                    newCart.setSelected(1);
                    newCart.setCreateTime(LocalDateTime.now());
                    newCart.setUpdateTime(LocalDateTime.now());
                    shoppingCartMapper.insert(newCart);
                }
            }

            // 批量合并涉及多个购物车项变更，直接清缓存让下次读取重建
            cartCacheService.evictCart(userId);

            long endTime = System.currentTimeMillis();
            log.info("悲观锁策略批量合并完成，耗时:{}ms, 商品数量:{}", endTime - startTime, dtoList.size());
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("悲观锁策略批量合并异常", e);
            throw new BusinessException(500, "批量合并购物车失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchMergeCartWithOptimisticLock(Long userId, List<CartAddDTO> dtoList) {
        long startTime = System.currentTimeMillis();

        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                log.info("使用乐观锁策略：用户{}批量合并购物车，商品数量:{}, 尝试次数:{}",
                        userId, dtoList.size(), attempt);

                List<ShoppingCart> insertList = new ArrayList<>();
                List<Map.Entry<LocalDateTime, ShoppingCart>> updateList = new ArrayList<>();
                boolean allSuccess = true;

                // 1. 先集中做读取与库存校验，分离出 insert/update 两类数据
                for (CartAddDTO dto : dtoList) {
                    Product product = productMapper.selectById(dto.getProductId());
                    if (product == null) {
                        throw new BusinessException(30001, "商品不存在");
                    }
                    if (product.getStatus() != 1) {
                        throw new BusinessException(30004, "商品已下架");
                    }

                    ShoppingCart existingCart = shoppingCartMapper.selectByUserAndProduct(
                            userId, dto.getProductId(), dto.getProductSpec());

                    int totalQuantity = dto.getQuantity();
                    if (existingCart != null) {
                        totalQuantity += existingCart.getQuantity();
                    }

                    if (product.getInventory() != null && product.getInventory() < totalQuantity) {
                        throw new BusinessException(30003, String.format("商品[%s]库存不足，可用:%d，需要:%d",
                                product.getName(), product.getInventory(), totalQuantity));
                    }

                    if (existingCart != null) {
                        LocalDateTime originalUpdateTime = existingCart.getUpdateTime();
                        existingCart.setQuantity(totalQuantity);
                        existingCart.setUpdateTime(LocalDateTime.now());
                        updateList.add(new AbstractMap.SimpleEntry<>(originalUpdateTime, existingCart));
                    } else {
                        ShoppingCart newCart = new ShoppingCart();
                        newCart.setUserId(userId);
                        newCart.setProductId(dto.getProductId());
                        newCart.setProductSpec(dto.getProductSpec());
                        newCart.setQuantity(dto.getQuantity());
                        newCart.setSelected(1);
                        newCart.setCreateTime(LocalDateTime.now());
                        newCart.setUpdateTime(LocalDateTime.now());
                        insertList.add(newCart);
                    }
                }

                // 2. 批量写入新购物车项
                if (!insertList.isEmpty()) {
                    pessimisticLockCartMapper.batchInsertCarts(insertList);
                }

                // 3. 批量更新已有购物车项（乐观锁逐条校验版本）
                for (Map.Entry<LocalDateTime, ShoppingCart> entry : updateList) {
                    ShoppingCart cart = entry.getValue();
                    int affected = pessimisticLockCartMapper.updateCartWithOptimisticLock(
                            cart.getId(), cart.getQuantity(), cart.getUpdateTime(), entry.getKey());
                    if (affected == 0) {
                        allSuccess = false;
                        break;
                    }
                }

                if (allSuccess) {
                    // 批量合并涉及多个购物车项变更，直接清缓存让下次读取重建
                    cartCacheService.evictCart(userId);
                    long endTime = System.currentTimeMillis();
                    log.info("乐观锁策略批量合并完成，耗时:{}ms, 尝试次数:{}", endTime - startTime, attempt);
                    return true;
                } else {
                    log.warn("乐观锁策略批量合并第{}次尝试失败", attempt);
                }

            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.warn("乐观锁策略批量合并第{}次尝试异常：{}", attempt, e.getMessage());
                if (attempt == MAX_RETRY_ATTEMPTS) {
                    throw new BusinessException(500, "批量合并购物车失败，请重试: " + e.getMessage());
                }
            }

            // 重试前等待一段时间
            if (attempt < MAX_RETRY_ATTEMPTS) {
                try {
                    TimeUnit.MILLISECONDS.sleep(RETRY_DELAY_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(500, "操作被中断");
                }
            }
        }

        throw new BusinessException(12003, "并发冲突，批量操作失败，请重试");
    }
}
