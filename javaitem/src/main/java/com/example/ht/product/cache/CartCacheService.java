package com.example.ht.product.cache;

import cn.hutool.json.JSONUtil;
import com.example.ht.product.entity.ShoppingCart;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 购物车 Redis 缓存服务
 * <p>
 * 用于优化 {@code /cart/list} 等购物车查询接口的性能，降低数据库 IO。
 * <p>
 * Redis 存储结构（Hash）：
 * <ul>
 *   <li>key: {@code cart:user:{userId}}</li>
 *   <li>field: 购物车项主键 {@code cartItemId}（String）</li>
 *   <li>value: {@link ShoppingCart} 的 JSON 字符串</li>
 * </ul>
 * <p>
 * 策略：MySQL 仍是主持久化存储；写操作先落库再同步刷新/删除缓存；读操作优先读 Redis，
 * 未命中回表并回填。缓存 TTL 7 天，用户清空购物车时删除整个 key。
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartCacheService {

    private static final String CART_KEY_PREFIX = "cart:user:";
    private static final long CART_TTL_SECONDS = 7 * 24 * 60 * 60L;
    private static final String EMPTY_MARK_KEY_SUFFIX = ":empty";
    private static final long EMPTY_MARK_TTL_SECONDS = 60L;

    private final StringRedisTemplate stringRedisTemplate;

    private String keyOf(Long userId) {
        return CART_KEY_PREFIX + userId;
    }

    /**
     * 获取用户购物车全部原始项。缓存 key 不存在返回 null（触发回表）；key 存在但为空返回空列表。
     */
    public List<ShoppingCart> getCartItems(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        if (isCartMarkedEmpty(userId)) {
            return Collections.emptyList(); // 命中空标记，直接返回空购物车
        }
        String key = keyOf(userId);
        try {
            Boolean hasKey = stringRedisTemplate.hasKey(key);
            if (Boolean.FALSE.equals(hasKey)) {
                return null; // 缓存未命中
            }
            Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(key);
            if (entries == null || entries.isEmpty()) {
                return Collections.emptyList(); // 购物车为空
            }
            return entries.values().stream()
                    .map(v -> parseItem((String) v))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("读取购物车缓存失败, userId={}", userId, e);
            return null; // 降级为未命中
        }
    }

    /**
     * 批量回填购物车缓存（首次从数据库加载时调用）
     */
    public void putCartItems(Long userId, List<ShoppingCart> items) {
        if (userId == null || items == null || items.isEmpty()) {
            return;
        }
        String key = keyOf(userId);
        try {
            Map<String, String> map = items.stream()
                    .filter(item -> item.getId() != null)
                    .collect(Collectors.toMap(
                            item -> String.valueOf(item.getId()),
                            JSONUtil::toJsonStr,
                            (v1, v2) -> v1
                    ));
            if (!map.isEmpty()) {
                stringRedisTemplate.opsForHash().putAll(key, map);
                stringRedisTemplate.expire(key, CART_TTL_SECONDS, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.error("回填购物车缓存失败, userId={}", userId, e);
        }
    }

    /**
     * 新增或覆盖单条购物车缓存（add/update 后调用）
     */
    public void putCartItem(Long userId, ShoppingCart item) {
        if (userId == null || item == null || item.getId() == null) {
            return;
        }
        String key = keyOf(userId);
        try {
            stringRedisTemplate.opsForHash().put(key, String.valueOf(item.getId()), JSONUtil.toJsonStr(item));
            stringRedisTemplate.expire(key, CART_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("写入购物车缓存失败, userId={}, cartItemId={}", userId, item.getId(), e);
        }
    }

    /**
     * 删除单条购物车缓存
     */
    public void removeCartItem(Long userId, Long cartItemId) {
        if (userId == null || cartItemId == null) {
            return;
        }
        String key = keyOf(userId);
        try {
            stringRedisTemplate.opsForHash().delete(key, String.valueOf(cartItemId));
        } catch (Exception e) {
            log.error("删除购物车缓存失败, userId={}, cartItemId={}", userId, cartItemId, e);
        }
    }

    /**
     * 批量删除购物车缓存
     */
    public void removeCartItems(Long userId, Collection<Long> cartItemIds) {
        if (userId == null || cartItemIds == null || cartItemIds.isEmpty()) {
            return;
        }
        String key = keyOf(userId);
        try {
            Object[] ids = cartItemIds.stream()
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .toArray(Object[]::new);
            if (ids.length > 0) {
                stringRedisTemplate.opsForHash().delete(key, ids);
            }
        } catch (Exception e) {
            log.error("批量删除购物车缓存失败, userId={}, cartItemIds={}", userId, cartItemIds, e);
        }
    }

    /**
     * 更新单条购物车项的选中状态（缓存存在才更新，不存在不处理）
     */
    public void updateItemSelected(Long userId, Long cartItemId, int selected) {
        if (userId == null || cartItemId == null) {
            return;
        }
        String key = keyOf(userId);
        try {
            Object value = stringRedisTemplate.opsForHash().get(key, String.valueOf(cartItemId));
            if (value == null) {
                return;
            }
            ShoppingCart item = parseItem((String) value);
            if (item == null) {
                return;
            }
            item.setSelected(selected);
            stringRedisTemplate.opsForHash().put(key, String.valueOf(cartItemId), JSONUtil.toJsonStr(item));
            stringRedisTemplate.expire(key, CART_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("更新购物车缓存选中状态失败, userId={}, cartItemId={}", userId, cartItemId, e);
        }
    }

    /**
     * 更新用户全部购物车项选中状态
     */
    public void updateAllSelected(Long userId, int selected) {
        if (userId == null) {
            return;
        }
        String key = keyOf(userId);
        try {
            Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(key);
            if (entries == null || entries.isEmpty()) {
                return;
            }
            Map<String, String> updated = entries.entrySet().stream()
                    .map(e -> {
                        ShoppingCart item = parseItem((String) e.getValue());
                        if (item == null) {
                            return null;
                        }
                        item.setSelected(selected);
                        return new AbstractMap.SimpleEntry<>((String) e.getKey(), JSONUtil.toJsonStr(item));
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            if (!updated.isEmpty()) {
                stringRedisTemplate.opsForHash().putAll(key, updated);
                stringRedisTemplate.expire(key, CART_TTL_SECONDS, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.error("更新购物车缓存全选状态失败, userId={}", userId, e);
        }
    }

    /**
     * 清空/删除用户购物车缓存
     */
    public void clearCart(Long userId) {
        if (userId == null) {
            return;
        }
        String key = keyOf(userId);
        try {
            stringRedisTemplate.delete(key);
        } catch (Exception e) {
            log.error("清空购物车缓存失败, userId={}", userId, e);
        }
    }

    /**
     * 获取购物车数量（从缓存）。key 不存在返回 null 以触发回表；key 存在但为空返回 0。
     */
    public Integer getCartCount(Long userId) {
        if (userId == null) {
            return null;
        }
        String key = keyOf(userId);
        try {
            Boolean hasKey = stringRedisTemplate.hasKey(key);
            if (Boolean.FALSE.equals(hasKey)) {
                return null;
            }
            Long size = stringRedisTemplate.opsForHash().size(key);
            return size == null ? null : size.intValue();
        } catch (Exception e) {
            log.error("读取购物车数量缓存失败, userId={}", userId, e);
            return null;
        }
    }

    /**
     * 获取选中项（从缓存）
     */
    public List<ShoppingCart> getSelectedItems(Long userId) {
        List<ShoppingCart> items = getCartItems(userId);
        if (items == null) {
            return null;
        }
        return items.stream()
                .filter(item -> item.getSelected() == 1)
                .collect(Collectors.toList());
    }

    /**
     * 删除用户购物车缓存（商品调价/库存变动等场景外部调用）
     */
    public void evictCart(Long userId) {
        clearCart(userId);
    }

    /**
     * 标记用户购物车为空（防止缓存击穿，TTL 60s）
     */
    public void markCartEmpty(Long userId) {
        if (userId == null) {
            return;
        }
        String key = keyOf(userId) + EMPTY_MARK_KEY_SUFFIX;
        try {
            stringRedisTemplate.opsForValue().set(key, "1", EMPTY_MARK_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("写入购物车空标记失败, userId={}", userId, e);
        }
    }

    private boolean isCartMarkedEmpty(Long userId) {
        String key = keyOf(userId) + EMPTY_MARK_KEY_SUFFIX;
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("读取购物车空标记失败, userId={}", userId, e);
            return false;
        }
    }

    /**
     * 按商品ID清理所有用户购物车缓存中的对应项（商品下架/价格变动时调用）
     * 简单实现：遍历 cart:user:* 全量 key；数据量大时建议改为反向索引或异步任务。
     */
    public void evictCartsByProductId(Long productId) {
        if (productId == null) {
            return;
        }
        String targetId = String.valueOf(productId);
        try {
            Set<String> keys = stringRedisTemplate.keys(CART_KEY_PREFIX + "*");
            if (keys == null || keys.isEmpty()) {
                return;
            }
            for (String key : keys) {
                Long userId = extractUserId(key);
                if (userId == null) {
                    continue;
                }
                Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(key);
                if (entries == null || entries.isEmpty()) {
                    continue;
                }
                List<Long> cartItemIds = entries.entrySet().stream()
                        .filter(e -> {
                            ShoppingCart item = parseItem((String) e.getValue());
                            return item != null && item.getProductId() != null
                                    && String.valueOf(item.getProductId()).equals(targetId);
                        })
                        .map(e -> Long.valueOf((String) e.getKey()))
                        .collect(Collectors.toList());
                removeCartItems(userId, cartItemIds);
            }
        } catch (Exception e) {
            log.error("按商品ID清理购物车缓存失败, productId={}", productId, e);
        }
    }

    private Long extractUserId(String key) {
        if (!key.startsWith(CART_KEY_PREFIX)) {
            return null;
        }
        try {
            return Long.valueOf(key.substring(CART_KEY_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private ShoppingCart parseItem(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return JSONUtil.toBean(json, ShoppingCart.class);
        } catch (Exception e) {
            log.error("解析购物车缓存项失败, json={}", json, e);
            return null;
        }
    }
}
