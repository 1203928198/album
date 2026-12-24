//package com.example.ht.service.impl;
//
//import cn.hutool.core.util.StrUtil;
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.example.ht.dto.CartAddDTO;
//import com.example.ht.dto.CartItemDTO;
//import com.example.ht.dto.CartUpdateDTO;
//import com.example.ht.entity.ShoppingCart;
//import com.example.ht.exception.BusinessException;
//import com.example.ht.mapper.PessimisticLockCartMapper;
//import com.example.ht.mapper.ShoppingCartMapper;
//import com.example.ht.product.entity.Product;
//import com.example.ht.product.mapper.ProductMapper;
//import com.example.ht.service.CartConcurrencyService;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Isolation;
//import org.springframework.transaction.annotation.Propagation;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.time.LocalDateTime;
//import java.time.format.DateTimeFormatter;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.TimeUnit;
//import java.util.stream.Collectors;
//
///**
// * 购物车并发控制服务实现类
// * 支持悲观锁和乐观锁两种策略
// *
// * @author ht
// * @since 2024-01-01
// */
//@Slf4j
//@Service
//@RequiredArgsConstructor
//public class CartConcurrencyServiceImpl implements CartConcurrencyService {
//
//    private final ShoppingCartMapper shoppingCartMapper;
//    private final ProductMapper productMapper;
//    private final PessimisticLockCartMapper pessimisticLockCartMapper;
//
//    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//    private static final int MAX_RETRY_ATTEMPTS = 3;
//    private static final long RETRY_DELAY_MS = 100;
//
//    /**
//     * 悲观锁策略：添加商品到购物车
//     * 使用SELECT ... FOR UPDATE锁定相关记录
//     */
//    @Override
//    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
//    public boolean addToCartWithPessimisticLock(Long userId, CartAddDTO dto) {
//        long startTime = System.currentTimeMillis();
//        try {
//            log.info("使用悲观锁策略：用户{}添加商品{}到购物车，数量:{}", userId, dto.getProductId(), dto.getQuantity());
//
//            // 1. 使用悲观锁查询并锁定商品记录
//            Product product = pessimisticLockCartMapper.selectProductForUpdate(dto.getProductId());
//            if (product == null) {
//                throw new BusinessException(30001, "商品不存在");
//            }
//            if (product.getStatus() != 1) {
//                throw new BusinessException(30004, "商品已下架");
//            }
//
//            // 2. 使用悲观锁查询并锁定购物车记录
//            ShoppingCart existingCart = pessimisticLockCartMapper.selectCartForUpdate(
//                userId, dto.getProductId(), dto.getProductSpec());
//
//            int totalQuantity = dto.getQuantity();
//            if (existingCart != null) {
//                totalQuantity += existingCart.getQuantity();
//            }
//
//            // 3. 严格的库存校验（在锁定状态下）
//            if (product.getInventory() != null && product.getInventory() < totalQuantity) {
//                throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
//                    product.getInventory(), totalQuantity));
//            }
//
//            // 4. 执行购物车操作
//            if (existingCart != null) {
//                // 更新现有购物车项
//                existingCart.setQuantity(totalQuantity);
//                existingCart.setUpdateTime(LocalDateTime.now());
//                shoppingCartMapper.updateById(existingCart);
//
//                log.info("悲观锁策略：更新购物车项成功，用户:{}, 商品:{}, 新数量:{}",
//                    userId, dto.getProductId(), totalQuantity);
//            } else {
//                // 创建新购物车项
//                ShoppingCart newCart = new ShoppingCart();
//                newCart.setUserId(userId);
//                newCart.setProductId(dto.getProductId());
//                newCart.setProductSpec(dto.getProductSpec());
//                newCart.setQuantity(dto.getQuantity());
//                newCart.setSelected(1);
//                newCart.setCreateTime(LocalDateTime.now());
//                newCart.setUpdateTime(LocalDateTime.now());
//                shoppingCartMapper.insert(newCart);
//
//                log.info("悲观锁策略：创建购物车项成功，用户:{}, 商品:{}, 数量:{}",
//                    userId, dto.getProductId(), dto.getQuantity());
//            }
//
//            long endTime = System.currentTimeMillis();
//            log.info("悲观锁策略完成，耗时:{}ms", endTime - startTime);
//            return true;
//
//        } catch (BusinessException e) {
//            log.warn("悲观锁策略业务异常：{}", e.getMessage());
//            throw e;
//        } catch (Exception e) {
//            log.error("悲观锁策略系统异常", e);
//            throw new BusinessException(500, "添加到购物车失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 乐观锁策略：添加商品到购物车
//     * 使用版本号或时间戳进行乐观锁控制
//     */
//    @Override
//    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
//    public boolean addToCartWithOptimisticLock(Long userId, CartAddDTO dto) {
//        long startTime = System.currentTimeMillis();
//
//        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
//            try {
//                log.info("使用乐观锁策略：用户{}添加商品{}到购物车，数量:{}, 尝试次数:{}",
//                    userId, dto.getProductId(), dto.getQuantity(), attempt);
//
//                // 1. 读取商品信息（无锁）
//                Product product = productMapper.selectById(dto.getProductId());
//                if (product == null) {
//                    throw new BusinessException(30001, "商品不存在");
//                }
//                if (product.getStatus() != 1) {
//                    throw new BusinessException(30004, "商品已下架");
//                }
//
//                // 2. 读取购物车信息（无锁）
//                ShoppingCart existingCart = shoppingCartMapper.selectByUserAndProduct(
//                    userId, dto.getProductId(), dto.getProductSpec());
//
//                int totalQuantity = dto.getQuantity();
//                if (existingCart != null) {
//                    totalQuantity += existingCart.getQuantity();
//                }
//
//                // 3. 预检查库存
//                if (product.getInventory() != null && product.getInventory() < totalQuantity) {
//                    throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
//                        product.getInventory(), totalQuantity));
//                }
//
//                // 4. 使用乐观锁执行更新
//                boolean success;
//                if (existingCart != null) {
//                    // 更新现有购物车项（基于更新时间的乐观锁）
//                    LocalDateTime originalUpdateTime = existingCart.getUpdateTime();
//                    existingCart.setQuantity(totalQuantity);
//                    existingCart.setUpdateTime(LocalDateTime.now());
//
//                    success = pessimisticLockCartMapper.updateCartWithOptimisticLock(
//                        existingCart.getId(), totalQuantity, LocalDateTime.now(), originalUpdateTime) > 0;
//
//                    if (success) {
//                        log.info("乐观锁策略：更新购物车项成功，用户:{}, 商品:{}, 新数量:{}, 尝试次数:{}",
//                            userId, dto.getProductId(), totalQuantity, attempt);
//                    }
//                } else {
//                    // 创建新购物车项
//                    ShoppingCart newCart = new ShoppingCart();
//                    newCart.setUserId(userId);
//                    newCart.setProductId(dto.getProductId());
//                    newCart.setProductSpec(dto.getProductSpec());
//                    newCart.setQuantity(dto.getQuantity());
//                    newCart.setSelected(1);
//                    newCart.setCreateTime(LocalDateTime.now());
//                    newCart.setUpdateTime(LocalDateTime.now());
//
//                    int insertResult = shoppingCartMapper.insert(newCart);
//                    success = insertResult > 0;
//
//                    if (success) {
//                        log.info("乐观锁策略：创建购物车项成功，用户:{}, 商品:{}, 数量:{}, 尝试次数:{}",
//                            userId, dto.getProductId(), dto.getQuantity(), attempt);
//                    }
//                }
//
//                if (success) {
//                    long endTime = System.currentTimeMillis();
//                    log.info("乐观锁策略完成，耗时:{}ms, 尝试次数:{}", endTime - startTime, attempt);
//                    return true;
//                } else {
//                    log.warn("乐观锁策略第{}次尝试失败，数据已被其他事务修改", attempt);
//                }
//
//            } catch (BusinessException e) {
//                log.warn("乐观锁策略业务异常：{}", e.getMessage());
//                throw e;
//            } catch (Exception e) {
//                log.warn("乐观锁策略第{}次尝试异常：{}", attempt, e.getMessage());
//                if (attempt == MAX_RETRY_ATTEMPTS) {
//                    throw new BusinessException(500, "添加到购物车失败，请重试: " + e.getMessage());
//                }
//            }
//
//            // 重试前等待一段时间
//            if (attempt < MAX_RETRY_ATTEMPTS) {
//                try {
//                    TimeUnit.MILLISECONDS.sleep(RETRY_DELAY_MS * attempt);
//                } catch (InterruptedException ie) {
//                    Thread.currentThread().interrupt();
//                    throw new BusinessException(500, "操作被中断");
//                }
//            }
//        }
//
//        throw new BusinessException(12003, "并发冲突，操作失败，请重试");
//    }
//
//    /**
//     * 悲观锁策略：更新购物车数量
//     */
//    @Override
//    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
//    public boolean updateCartWithPessimisticLock(Long userId, CartUpdateDTO dto) {
//        long startTime = System.currentTimeMillis();
//        try {
//            log.info("使用悲观锁策略：用户{}更新购物车项{}数量为{}", userId, dto.getCartItemId(), dto.getQuantity());
//
//            // 1. 使用悲观锁锁定购物车项
//            ShoppingCart cart = pessimisticLockCartMapper.selectCartByIdForUpdate(dto.getCartItemId());
//            if (cart == null || !cart.getUserId().equals(userId)) {
//                throw new BusinessException(40001, "购物车项不存在");
//            }
//
//            // 2. 使用悲观锁锁定商品记录
//            Product product = pessimisticLockCartMapper.selectProductForUpdate(cart.getProductId());
//            if (product == null) {
//                throw new BusinessException(30001, "商品不存在");
//            }
//
//            // 3. 库存校验
//            if (product.getInventory() != null && product.getInventory() < dto.getQuantity()) {
//                throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
//                    product.getInventory(), dto.getQuantity()));
//            }
//
//            // 4. 更新数量
//            cart.setQuantity(dto.getQuantity());
//            cart.setUpdateTime(LocalDateTime.now());
//            shoppingCartMapper.updateById(cart);
//
//            long endTime = System.currentTimeMillis();
//            log.info("悲观锁策略更新完成，耗时:{}ms", endTime - startTime);
//            return true;
//
//        } catch (BusinessException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("悲观锁策略更新异常", e);
//            throw new BusinessException(500, "更新购物车失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 乐观锁策略：更新购物车数量
//     */
//    @Override
//    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
//    public boolean updateCartWithOptimisticLock(Long userId, CartUpdateDTO dto) {
//        long startTime = System.currentTimeMillis();
//
//        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
//            try {
//                log.info("使用乐观锁策略：用户{}更新购物车项{}数量为{}, 尝试次数:{}",
//                    userId, dto.getCartItemId(), dto.getQuantity(), attempt);
//
//                // 1. 读取购物车项信息
//                ShoppingCart cart = shoppingCartMapper.selectById(dto.getCartItemId());
//                if (cart == null || !cart.getUserId().equals(userId)) {
//                    throw new BusinessException(40001, "购物车项不存在");
//                }
//
//                // 2. 读取商品信息
//                Product product = productMapper.selectById(cart.getProductId());
//                if (product == null) {
//                    throw new BusinessException(30001, "商品不存在");
//                }
//
//                // 3. 库存校验
//                if (product.getInventory() != null && product.getInventory() < dto.getQuantity()) {
//                    throw new BusinessException(30003, String.format("商品库存不足，可用库存:%d，需要数量:%d",
//                        product.getInventory(), dto.getQuantity()));
//                }
//
//                // 4. 使用乐观锁更新
//                LocalDateTime originalUpdateTime = cart.getUpdateTime();
//                int updateResult = pessimisticLockCartMapper.updateCartWithOptimisticLock(
//                    cart.getId(), dto.getQuantity(), LocalDateTime.now(), originalUpdateTime);
//
//                if (updateResult > 0) {
//                    long endTime = System.currentTimeMillis();
//                    log.info("乐观锁策略更新完成，耗时:{}ms, 尝试次数:{}", endTime - startTime, attempt);
//                    return true;
//                } else {
//                    log.warn("乐观锁策略更新第{}次尝试失败，数据已被其他事务修改", attempt);
//                }
//
//            } catch (BusinessException e) {
//                throw e;
//            } catch (Exception e) {
//                log.warn("乐观锁策略更新第{}次尝试异常：{}", attempt, e.getMessage());
//                if (attempt == MAX_RETRY_ATTEMPTS) {
//                    throw new BusinessException(500, "更新购物车失败，请重试: " + e.getMessage());
//                }
//            }
//
//            // 重试前等待一段时间
//            if (attempt < MAX_RETRY_ATTEMPTS) {
//                try {
//                    TimeUnit.MILLISECONDS.sleep(RETRY_DELAY_MS * attempt);
//                } catch (InterruptedException ie) {
//                    Thread.currentThread().interrupt();
//                    throw new BusinessException(500, "操作被中断");
//                }
//            }
//        }
//
//        throw new BusinessException(12003, "并发冲突，操作失败，请重试");
//    }
//
//    /**
//     * 批量合并购物车项（悲观锁策略）
//     * 用于处理多个商品同时添加的场景
//     */
//    @Override
//    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
//    public boolean batchMergeCartWithPessimisticLock(Long userId, List<CartAddDTO> dtoList) {
//        long startTime = System.currentTimeMillis();
//        try {
//            log.info("使用悲观锁策略：用户{}批量合并购物车，商品数量:{}", userId, dtoList.size());
//
//            // 1. 按商品ID排序，避免死锁
//            List<CartAddDTO> sortedDtoList = dtoList.stream()
//                .sorted((a, b) -> Long.compare(a.getProductId(), b.getProductId()))
//                .collect(Collectors.toList());
//
//            // 2. 批量锁定商品记录
//            List<Long> productIds = sortedDtoList.stream()
//                .map(CartAddDTO::getProductId)
//                .distinct()
//                .collect(Collectors.toList());
//
//            List<Product> products = pessimisticLockCartMapper.selectProductsForUpdate(productIds);
//
//            // 3. 逐个处理购物车项
//            for (CartAddDTO dto : sortedDtoList) {
//                Product product = products.stream()
//                    .filter(p -> p.getId().equals(dto.getProductId()))
//                    .findFirst()
//                    .orElseThrow(() -> new BusinessException(30001, "商品不存在: " + dto.getProductId()));
//
//                if (product.getStatus() != 1) {
//                    throw new BusinessException(30004, "商品已下架: " + product.getName());
//                }
//
//                // 锁定购物车项
//                ShoppingCart existingCart = pessimisticLockCartMapper.selectCartForUpdate(
//                    userId, dto.getProductId(), dto.getProductSpec());
//
//                int totalQuantity = dto.getQuantity();
//                if (existingCart != null) {
//                    totalQuantity += existingCart.getQuantity();
//                }
//
//                // 库存校验
//                if (product.getInventory() != null && product.getInventory() < totalQuantity) {
//                    throw new BusinessException(30003, String.format("商品[%s]库存不足，可用:%d，需要:%d",
//                        product.getName(), product.getInventory(), totalQuantity));
//                }
//
//                // 执行合并操作
//                if (existingCart != null) {
//                    existingCart.setQuantity(totalQuantity);
//                    existingCart.setUpdateTime(LocalDateTime.now());
//                    shoppingCartMapper.updateById(existingCart);
//                } else {
//                    ShoppingCart newCart = new ShoppingCart();
//                    newCart.setUserId(userId);
//                    newCart.setProductId(dto.getProductId());
//                    newCart.setProductSpec(dto.getProductSpec());
//                    newCart.setQuantity(dto.getQuantity());
//                    newCart.setSelected(1);
//                    newCart.setCreateTime(LocalDateTime.now());
//                    newCart.setUpdateTime(LocalDateTime.now());
//                    shoppingCartMapper.insert(newCart);
//                }
//            }
//
//            long endTime = System.currentTimeMillis();
//            log.info("悲观锁策略批量合并完成，耗时:{}ms, 商品数量:{}", endTime - startTime, dtoList.size());
//            return true;
//
//        } catch (BusinessException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("悲观锁策略批量合并异常", e);
//            throw new BusinessException(500, "批量合并购物车失败: " + e.getMessage());
//        }
//    }
//}