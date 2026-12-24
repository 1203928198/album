package com.example.ht.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.mapper.ProductScheduleMapper;
import com.example.ht.product.util.TransferPostOptions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductUnpublishScheduler {
    private final ProductScheduleMapper mapper;

    /** Called inside the product save transaction; no new persistence structure. */
    public void save(Long productId, Long userId, Boolean changed, String executeTime) {
        saveAction(productId, userId, changed, executeTime, ProductSchedule.ACTION_UNPUBLISH);
    }

    public void savePublic(Long productId, Long userId, Boolean changed, String executeTime, String viewer) {
        if ("0".equals(viewer)) {
            if (Boolean.TRUE.equals(changed) && executeTime != null && !executeTime.trim().isEmpty())
                throw new BusinessException(400, "公开商品无需设置定时公开");
            saveAction(productId, userId, true, null, ProductSchedule.ACTION_MAKE_PUBLIC);
        } else saveAction(productId, userId, changed, executeTime, ProductSchedule.ACTION_MAKE_PUBLIC);
    }

    private void saveAction(Long productId, Long userId, Boolean changed, String executeTime, int action) {
        if (!Boolean.TRUE.equals(changed)) return;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime target = TransferPostOptions.unpublishAt(Collections.singletonMap("unpublishAt", executeTime), now);
        List<ProductSchedule> tasks = mapper.selectList(new LambdaQueryWrapper<ProductSchedule>()
                .eq(ProductSchedule::getProductId, productId).eq(ProductSchedule::getUserId, userId)
                .eq(ProductSchedule::getAction, action)
                .in(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING, ProductSchedule.STATUS_RUNNING));
        if (tasks.stream().anyMatch(t -> Integer.valueOf(ProductSchedule.STATUS_RUNNING).equals(t.getStatus())))
            throw new BusinessException(409, "定时任务正在执行，请稍后刷新");
        for (ProductSchedule task : tasks) {
            int changedRows = mapper.update(null, new LambdaUpdateWrapper<ProductSchedule>()
                    .eq(ProductSchedule::getId, task.getId()).eq(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING)
                    .set(ProductSchedule::getStatus, ProductSchedule.STATUS_CANCELED)
                    .set(ProductSchedule::getUpdateTime, now));
            if (changedRows != 1) throw new BusinessException(409, "定时任务状态已变化，请刷新重试");
        }
        if (target == null) return;
        ProductSchedule task = new ProductSchedule();
        task.setProductId(productId); task.setUserId(userId);
        task.setAction(action); task.setStatus(ProductSchedule.STATUS_PENDING);
        task.setExecuteTime(target); task.setCreateTime(now); task.setUpdateTime(now);
        mapper.insert(task);
    }
}
