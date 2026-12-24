package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.user.entity.SysUserPref;
import com.example.ht.user.enums.PreviewStyleEnum;
import com.example.ht.user.mapper.SysUserPrefMapper;
import com.example.ht.user.service.SysUserPrefService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserPrefServiceImpl implements SysUserPrefService {

    private static final String GOOD_DETAIL_STYLE_KEY = "user:pref:goodDetailStyle:";
    private static final String PREVIEW_STYLE_KEY = "user:pref:previewStyle:";
    private static final long TTL_SECONDS = 30 * 60L;

    private final SysUserPrefMapper mapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public String getViewMode(Long userId) {
        SysUserPref pref = selectByUserId(userId);
        return pref == null ? "buy" : pref.getViewMode();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setViewMode(Long userId, String mode) {
        SysUserPref pref = new SysUserPref();
        pref.setUserId(userId);
        pref.setViewMode("sell".equalsIgnoreCase(mode) ? "sell" : "buy");
        saveOrUpdate(pref);
    }

    @Override
    public String getCategorySheetStyle(Long userId) {
        SysUserPref pref = selectByUserId(userId);
        return pref != null && "style2".equals(pref.getCategorySheetStyle()) ? "style2" : "style1";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setCategorySheetStyle(Long userId, String style) {
        SysUserPref pref = new SysUserPref();
        pref.setUserId(userId);
        pref.setCategorySheetStyle("style2".equalsIgnoreCase(style) ? "style2" : "style1");
        saveOrUpdate(pref);
    }

    @Override
    public String getGoodDetailStyle(Long userId) {
        if (userId == null) {
            return "style1";
        }
        String cacheKey = GOOD_DETAIL_STYLE_KEY + userId;
        try {
            String cached = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取商品详情风格缓存失败, userId={}", userId, e);
        }
        SysUserPref pref = selectByUserId(userId);
        String style = pref != null && "style2".equals(pref.getGoodDetailStyle()) ? "style2" : "style1";
        writeCache(cacheKey, style);
        return style;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setGoodDetailStyle(Long userId, String style) {
        String normalized = "style2".equalsIgnoreCase(style) ? "style2" : "style1";
        saveOrUpdate(userId, pref -> pref.setGoodDetailStyle(normalized));
        writeCache(GOOD_DETAIL_STYLE_KEY + userId, normalized);
    }

    @Override
    public String getPreviewStyle(Long userId) {
        if (userId == null) {
            return PreviewStyleEnum.from(null).getValue();
        }
        String cacheKey = PREVIEW_STYLE_KEY + userId;
        try {
            String cached = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取商品预览风格缓存失败, userId={}", userId, e);
        }
        SysUserPref pref = selectByUserId(userId);
        String style = pref == null ? null : pref.getPreviewStyle();
        String normalized = PreviewStyleEnum.from(style).getValue();
        writeCache(cacheKey, normalized);
        return normalized;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setPreviewStyle(Long userId, String style) {
        saveOrUpdate(userId, pref -> pref.setPreviewStyle(PreviewStyleEnum.from(style).getValue()));
        evictCache(PREVIEW_STYLE_KEY + userId);
    }

    /**
     * 写缓存，失败仅降级（不影响主流程），TTL 30 分钟
     */
    private void writeCache(String key, String value) {
        try {
            stringRedisTemplate.opsForValue().set(key, value, TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入偏好缓存失败, key={}", key, e);
        }
    }

    /**
     * 删缓存，下次读取时回表重建，保证与 DB 实时一致
     */
    private void evictCache(String key) {
        try {
            stringRedisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("删除偏好缓存失败, key={}", key, e);
        }
    }

    private SysUserPref selectByUserId(Long userId) {
        return mapper.selectOne(new QueryWrapper<SysUserPref>().eq("user_id", userId).last("limit 1"));
    }

    /**
     * 手写 saveOrUpdate：按 user_id 查询，存在则更新、不存在则插入。
     * 依赖 sys_user_pref.user_id 唯一索引，同一用户仅一条偏好记录。
     *
     * @param pref 已设置 user_id 及业务字段的新实体（id 可为空）
     */
    private void saveOrUpdate(SysUserPref pref) {
        if (pref.getId() != null) {
            mapper.updateById(pref);
            return;
        }
        SysUserPref exist = selectByUserId(pref.getUserId());
        if (exist != null) {
            pref.setId(exist.getId());
            mapper.updateById(pref);
        } else {
            mapper.insert(pref);
        }
    }

    /**
     * saveOrUpdate 的便捷重载：构造实体并填充业务字段后保存。
     */
    private void saveOrUpdate(Long userId, Consumer<SysUserPref> setter) {
        SysUserPref pref = new SysUserPref();
        pref.setUserId(userId);
        setter.accept(pref);
        saveOrUpdate(pref);
    }
}
