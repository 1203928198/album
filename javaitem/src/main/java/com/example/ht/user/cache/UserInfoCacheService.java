package com.example.ht.user.cache;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 用户信息 Redis 缓存服务
 * <p>
 * 产品列表查询（getProductslistWithEs 等）需要回表 sys_user 补齐卖家昵称/手机号/头像/VIP/代理商标识，
 * 高流量下批量回表开销大。本服务将列表展示所需用户字段缓存到 Redis：
 * key: user:info:{userId}，value: UserInfoCacheValue 的 JSON，TTL 30 分钟。
 * <p>
 * 读取：批量 mget，未命中回表并写回；
 * 修改：用户编辑资料/管理后台修改用户后调用 {@link #evict(Long)} 删除缓存，保证实时一致。
 *
 * @author ht
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserInfoCacheService {

    private static final String KEY_PREFIX = "user:info:v2:";
    private static final long TTL_SECONDS = 30 * 60L;

    private final StringRedisTemplate stringRedisTemplate;
    private final UserMapper userMapper;

    /**
     * 批量获取用户信息：缓存命中直接返回，未命中回表 sys_user 并写回缓存。
     *
     * @param userIds 用户ID集合
     * @return key=userId，value=仅含列表展示字段的 User（不含密码等敏感字段）
     */
    public Map<Long, User> batchGetUsers(Collection<Long> userIds) {
        Map<Long, User> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        List<Long> idList = userIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (idList.isEmpty()) {
            return result;
        }

        // 1. 批量读缓存（multiGet 与 key 列表顺序一一对应）
        List<String> keys = idList.stream().map(this::keyOf).collect(Collectors.toList());
        List<String> cachedJsons = stringRedisTemplate.opsForValue().multiGet(keys);

        List<Long> missingIds = new ArrayList<>();
        if (cachedJsons == null) {
            missingIds.addAll(idList);
        } else {
            for (int i = 0; i < idList.size(); i++) {
                Long id = idList.get(i);
                String json = cachedJsons.get(i);
                if (StrUtil.isNotBlank(json)) {
                    try {
                        UserInfoCacheValue cached = JSONUtil.toBean(json, UserInfoCacheValue.class);
                        if (cached != null && cached.getId() != null) {
                            result.put(id, cached.toUser());
                            continue;
                        }
                    } catch (Exception e) {
                        log.warn("解析用户缓存失败, userId={}, json={}", id, json, e);
                    }
                }
                missingIds.add(id);
            }
        }

        // 2. 未命中回表并写回缓存
        if (!missingIds.isEmpty()) {
            try {
                List<User> dbUsers = userMapper.selectBatchIds(missingIds);
                if (dbUsers != null && !dbUsers.isEmpty()) {
                    Map<String, String> toWrite = new HashMap<>();
                    for (User u : dbUsers) {
                        if (u == null || u.getId() == null) {
                            continue;
                        }
                        result.put(u.getId(), u);
                        toWrite.put(keyOf(u.getId()), JSONUtil.toJsonStr(UserInfoCacheValue.from(u)));
                    }
                    if (!toWrite.isEmpty()) {
                        stringRedisTemplate.opsForValue().multiSet(toWrite);
                        // multiSet 不带 TTL，逐 key 补设（未命中数量通常较少）
                        toWrite.keySet().forEach(k -> stringRedisTemplate.expire(k, TTL_SECONDS, TimeUnit.SECONDS));
                    }
                }
            } catch (Exception e) {
                log.warn("批量回表用户信息失败, userIds={}", missingIds, e);
            }
        }
        return result;
    }

    /**
     * 删除用户缓存，用户资料变更后调用
     */
    public void evict(Long userId) {
        if (userId != null) {
            stringRedisTemplate.delete(keyOf(userId));
        }
    }

    private String keyOf(Long userId) {
        return KEY_PREFIX + userId;
    }
}
