package com.example.ht.service.impl;

import com.example.ht.textregex.TextRegexConfigService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageResult;
import com.example.ht.config.RabbitMQConfig;
import com.example.ht.dto.moveProducts.*;
import com.example.ht.entity.SysProduct;
import com.example.ht.mapper.SysProductMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.product.entity.AdminTaskRecord;
import com.example.ht.product.entity.MoveConfig;
import com.example.ht.product.dto.MoveTaskQueueOverviewVO;
import com.example.ht.product.mapper.AdminTaskRecordMapper;
import com.example.ht.product.mapper.MoveConfigMapper;
import com.example.ht.service.BatchMoveService;

import com.example.ht.service.impl.move.MoveService;
import com.example.ht.service.impl.move.MoveTaskQueue;
import com.example.ht.service.impl.move.ProductService;
import com.example.ht.user.dto.ProductSettingsDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.storage.service.UserStorageService;
import com.example.ht.user.service.UserSettingsService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;


/**
 * @ClassName BatchMoveServiceImpl
 * @Description TODO
 * @Author xiaguqian
 * @Date 2026/4/10 23:38
 * @Version 1.0
 */
@Service
@Primary
@Slf4j
public class BatchMoveServiceImpl extends ServiceImpl<SysProductMapper, SysProduct> implements BatchMoveService {
    @Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private List<Pattern> textPatterns(String group, List<Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

    @Autowired
    private MoveConfigMapper moveConfigMapper;
    @Autowired
    private AdminTaskRecordMapper adminTaskRecordMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private ProductService productService;
    @Autowired
    private MoveService moveService;
    @Autowired
    private UserSettingsService userSettingsService;
    @Autowired
    private MoveTaskQueue moveTaskQueue;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private UserStorageService userStorageService;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final ExecutorService AUTO_MOVE_IMMEDIATE_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            r -> {
                Thread t = new Thread(r, "auto-move-immediate");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );
    private final ConcurrentHashMap<String, Future<?>> autoMoveImmediateFutures = new ConcurrentHashMap<>();
    private static final String AUTO_IMMEDIATE_CANCEL_PREFIX = "move:auto:immediate:cancel:";

    private static final Integer MOVE_CONFIG_TYPE_DEFAULT = 0;
    private static final String OPR_TYPE_AUTO = "1";
    private static final String OPR_TYPE_ONE_KEY = "2";
    private static final long CANCEL_COOLDOWN_SECONDS = 180L;
    private static final long TASK_META_CACHE_TTL_HOURS = 168L;
    private static final String CANCEL_STATUS_NONE = "none";
    private static final String CANCEL_STATUS_PENDING = "pending";
    private static final String CANCEL_STATUS_COMPLETED = "completed";
    private static final String MSG_CANCEL_ACCEPTED = "\u53d6\u6d88\u8bf7\u6c42\u5df2\u53d7\u7406";
    private static final String MSG_TASK_CANCELED = "\u4efb\u52a1\u5df2\u53d6\u6d88";
    private static final String MSG_TASK_WAITING = "\u4efb\u52a1\u6392\u961f\u4e2d";
    private static final String MSG_TASK_RUNNING = "\u4efb\u52a1\u6267\u884c\u4e2d";
    private static final String MSG_TASK_FINISHED = "\u4efb\u52a1\u5df2\u5b8c\u6210";
    private static final String MSG_QUERY_SUCCESS = "\u67e5\u8be2\u6210\u529f";
    private static final String MSG_NO_TASK = "\u5f53\u524d\u65e0\u4e00\u952e\u642c\u5bb6\u4efb\u52a1";

    /** 搬家任务缓存 key */
    private String buildTaskKey(Long userId, String resourceUrl) {
        return userId + "::" + resourceUrl;
    }

    private String buildProgressKey(Long userId, String resourceUrl) {
        return "oneKeyMove:" + buildTaskKey(userId, resourceUrl);
    }

    private String buildCancelKey(Long userId, String resourceUrl) {
        return buildProgressKey(userId, resourceUrl) + "_close";
    }

    private String buildOneKeyTaskIdCacheKey(Long userId, String resourceUrl) {
        return "moveBatch:normal:taskId:" + buildTaskKey(userId, resourceUrl);
    }

    private String buildOneKeyTerminalStatusCacheKey(Long userId, String resourceUrl) {
        return "moveBatch:normal:terminalStatus:" + buildTaskKey(userId, resourceUrl);
    }

    private String buildAutoTaskCacheKey(Long userId, String resourceUrl) {
        return "moveBatch:normal:auto:" + buildTaskKey(userId, resourceUrl);
    }

    private void throwIfMoveCancelled(MoveRequest moveRequest) {
        String taskKey = buildTaskKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
        if (Thread.currentThread().isInterrupted()
                || moveTaskQueue.isTaskCancelled(taskKey)
                || Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(moveRequest.getUserId(), moveRequest.getResourceUrl())))) {
            throw new MoveTaskCancelledException();
        }
    }

    private void clearOneKeyMoveState(Long userId, String resourceUrl) {
        stringRedisTemplate.delete(buildProgressKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildCancelKey(userId, resourceUrl));
    }

    private void clearAllTaskState(Long userId, String resourceUrl) {
        stringRedisTemplate.delete(buildProgressKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildCancelKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildOneKeyTaskIdCacheKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildOneKeyTerminalStatusCacheKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildAutoTaskCacheKey(userId, resourceUrl));
    }
    private boolean isCancellationRequested(Long userId, String resourceUrl) {
        if (userId == null || !hasText(resourceUrl)) {
            return false;
        }
        String taskKey = buildTaskKey(userId, resourceUrl);
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)))
                || moveTaskQueue.isTaskCancelled(taskKey);
    }

    private void cacheOneKeyTaskId(Long userId, String resourceUrl, String taskId) {
        if (!hasText(taskId)) {
            return;
        }
        stringRedisTemplate.opsForValue().set(
                buildOneKeyTaskIdCacheKey(userId, resourceUrl),
                taskId,
                TASK_META_CACHE_TTL_HOURS,
                TimeUnit.HOURS);
    }

    private String getCachedOneKeyTaskId(Long userId, String resourceUrl) {
        return stringRedisTemplate.opsForValue().get(buildOneKeyTaskIdCacheKey(userId, resourceUrl));
    }

    private void clearOneKeyTerminalStatus(Long userId, String resourceUrl) {
        stringRedisTemplate.delete(buildOneKeyTerminalStatusCacheKey(userId, resourceUrl));
    }

    private void cacheOneKeyTerminalStatus(Long userId, String resourceUrl, String taskStatus) {
        if (!hasText(taskStatus)) {
            return;
        }
        stringRedisTemplate.opsForValue().set(
                buildOneKeyTerminalStatusCacheKey(userId, resourceUrl),
                taskStatus,
                TASK_META_CACHE_TTL_HOURS,
                TimeUnit.HOURS);
    }

    private String getCachedOneKeyTerminalStatus(Long userId, String resourceUrl) {
        return stringRedisTemplate.opsForValue().get(buildOneKeyTerminalStatusCacheKey(userId, resourceUrl));
    }

    private void cacheAutoTaskActive(Long userId, String resourceUrl) {
        stringRedisTemplate.opsForValue().set(
                buildAutoTaskCacheKey(userId, resourceUrl),
                "1",
                TASK_META_CACHE_TTL_HOURS,
                TimeUnit.HOURS);
    }

    private void clearAutoTaskActive(Long userId, String resourceUrl) {
        stringRedisTemplate.delete(buildAutoTaskCacheKey(userId, resourceUrl));
    }

    private boolean hasCachedAutoTask(Long userId, String resourceUrl) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildAutoTaskCacheKey(userId, resourceUrl)));
    }

    private void markOneKeyTaskStatus(Long userId, String resourceUrl, String taskStatus, Integer taskTotal) {
        markOneKeyTaskStatus(userId, resourceUrl, taskStatus, taskTotal, null);
    }

    private void markOneKeyTaskStatus(Long userId,
                                      String resourceUrl,
                                      String taskStatus,
                                      Integer taskTotal,
                                      Integer processedCount) {
        String normalizedStatus = normalizeTaskStatus(taskStatus);
        if ("finished".equals(normalizedStatus) && isCancellationRequested(userId, resourceUrl)) {
            taskStatus = "4";
            normalizedStatus = "canceled";
        }
        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setTaskStatus(taskStatus);
        adminTaskRecord.setEndTime(LocalDateTime.now());
        if (taskTotal != null) {
            adminTaskRecord.setTaskTotal(taskTotal);
        }
        Integer resolvedProcessedCount = resolveTaskProcessedCount(normalizedStatus, taskTotal, processedCount);
        if (resolvedProcessedCount != null) {
            adminTaskRecord.setProcessedCount(resolvedProcessedCount);
        }
        adminTaskRecordMapper.update(adminTaskRecord, new QueryWrapper<AdminTaskRecord>()
                .eq("task_url", resourceUrl)
                .eq("user_id", userId)
                .eq("opr_type", "2")
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1")));
        if ("finished".equals(normalizedStatus) || "canceled".equals(normalizedStatus)) {
            cacheOneKeyTerminalStatus(userId, resourceUrl, normalizedStatus);
        }
    }

    private Integer resolveTaskProcessedCount(String normalizedStatus, Integer taskTotal, Integer processedCount) {
        if (processedCount != null && processedCount >= 0) {
            return processedCount;
        }
        if ("finished".equals(normalizedStatus) && taskTotal != null && taskTotal >= 0) {
            return taskTotal;
        }
        return null;
    }

    private Integer resolveSubmittedTaskTotal(MoveRequest moveRequest) {
        if (moveRequest == null || moveRequest.getProducts() == null || moveRequest.getProducts().isEmpty()) {
            return null;
        }
        return moveRequest.getProducts().size();
    }

    private void updateOneKeyTaskTotal(Long userId, String resourceUrl, Integer taskTotal) {
        if (taskTotal == null || taskTotal <= 0) {
            return;
        }
        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setTaskTotal(taskTotal);
        adminTaskRecord.setLatestProDate(LocalDateTime.now());
        adminTaskRecordMapper.update(adminTaskRecord, new QueryWrapper<AdminTaskRecord>()
                .eq("task_url", resourceUrl)
                .eq("user_id", userId)
                .eq("opr_type", "2")
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1")));
    }

    private void updateOneKeyTaskProgress(Long userId, String resourceUrl, Integer processedCount) {
        if (processedCount == null || processedCount < 0) {
            return;
        }
        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setProcessedCount(processedCount);
        adminTaskRecord.setLatestProDate(LocalDateTime.now());
        adminTaskRecordMapper.update(adminTaskRecord, new QueryWrapper<AdminTaskRecord>()
                .eq("task_url", resourceUrl)
                .eq("user_id", userId)
                .eq("opr_type", "2")
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1")));
    }

    private Integer resolvePersistedProcessedCount(AdminTaskRecord taskRecord, String progress, String taskStatus) {
        Integer progressFinishedCount = parseProgressFinishedCount(progress);
        Integer recordProcessedCount = taskRecord != null ? taskRecord.getProcessedCount() : null;
        Integer taskTotal = taskRecord != null ? taskRecord.getTaskTotal() : parseProgressTotal(progress);
        if (progressFinishedCount != null && progressFinishedCount >= 0) {
            if (recordProcessedCount == null || recordProcessedCount < 0 || progressFinishedCount >= recordProcessedCount) {
                return progressFinishedCount;
            }
        }
        if (recordProcessedCount != null && recordProcessedCount >= 0) {
            return recordProcessedCount;
        }
        return resolveTaskProcessedCount(taskStatus, taskTotal, recordProcessedCount);
    }

    private void upsertProductsInBatches(List<Product> products,
                                         MoveRequest request,
                                         Long userId,
                                         Boolean hideContactWay,
                                         Boolean hideDescPrice,
                                         Boolean autoFillPrice,
                                         Map<Long, Long> tagIdToDbId,
                                         Map<Long, String> tagIdToName,
                                         String fixedCategoryListJson,
                                         Long fixedCategoryId,
                                         int totalCount,
                                         int alreadyDone) throws Exception {
        if (products == null || products.isEmpty()) {
            return;
        }
        Map<Long, Long> safeTagIdToDbId = tagIdToDbId == null ? Collections.emptyMap() : tagIdToDbId;
        Map<Long, String> safeTagIdToName = tagIdToName == null ? Collections.emptyMap() : tagIdToName;
        int batchSize = Math.max(1, moveTaskQueue.getBatchSize());
        long batchSleepMs = Math.max(0L, moveTaskQueue.getBatchSleepMs());
        String progressKey = buildProgressKey(userId, request.getResourceUrl());
        boolean effectiveHideContact = Boolean.TRUE.equals(request.getHideContact());
        boolean effectiveHideContactImage = Boolean.TRUE.equals(request.getHideContactImage());

        for (int i = 0; i < products.size(); i += batchSize) {
            throwIfMoveCancelled(request);
            int end = Math.min(i + batchSize, products.size());
            List<Product> subProducts = products.subList(i, end);

            // 1. 解析默认配置 URL
            Map<String, Long> urlToDocId = moveService.batchCreateDocIds(subProducts, userId);

            // 2. 加载商品基础信息
            List<SysProduct> sysProducts = new ArrayList<>(end - i);
            String autoUpdateConfigJson = objectMapper.writeValueAsString(
                    request.getAutoUpdateConfig() == null ? buildDefaultAutoUpdateConfig() : request.getAutoUpdateConfig());
            for (int j = 0; j < subProducts.size(); j++) {
                throwIfMoveCancelled(request);
                Product copy = processPriceAndRemark(subProducts.get(j).copy(), request, hideDescPrice, autoFillPrice);
                SysProduct sp = moveService.buildSysProductWithDocIds(copy, safeTagIdToDbId, safeTagIdToName, userId, effectiveHideContact,effectiveHideContactImage, urlToDocId);

                if (fixedCategoryListJson != null) {
                    sp.setCategoryList(fixedCategoryListJson);
                    sp.setCategoryId(fixedCategoryId);
                }
                sp.setAutoUpdateConfig(autoUpdateConfigJson);
                applyInventory(sp, copy, request);
                sysProducts.add(sp);
            }
            throwIfMoveCancelled(request);
            moveService.upsertBatch(sysProducts, userId);

            // 补充默认分类配置
            int finishedCount = alreadyDone + end;
            stringRedisTemplate.opsForValue().set(progressKey, finishedCount + "/" + totalCount, 60 * 60 * 24, TimeUnit.SECONDS);
            Integer submittedTaskTotal = resolveSubmittedTaskTotal(request);
            updateOneKeyTaskProgress(userId, request.getResourceUrl(), finishedCount);

            if (batchSleepMs > 0 && end < products.size()) {
                try {
                    Thread.sleep(batchSleepMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new MoveTaskCancelledException();
                }
            }
        }
    }

    private static final class MoveTaskCancelledException extends RuntimeException {
    }
    private void applyInventory(SysProduct sp, Product product, MoveRequest request) {
        if (hasText(request.getCustomInventory())) {
            try {
                sp.setInventory(Integer.parseInt(request.getCustomInventory().trim()));
            } catch (NumberFormatException e) {
                log.warn("[批量搬家] 自定义库存格式异常, value={}", request.getCustomInventory());
            }
        } else {
            boolean syncInventory = request.getAutoUpdateConfig() != null
                    && Boolean.TRUE.equals(request.getAutoUpdateConfig().getInventory());
            if (syncInventory && product.getInventory() != null && product.getInventory() > 0) {
                sp.setInventory(product.getInventory());
            }
        }
    }
    @Override
    public MoveRequest selectConfig(String resourceUrl, Long userId) throws JsonProcessingException {
        log.info("[批量搬家] 查询用户资源配置，userId={}", userId);
        QueryWrapper<MoveConfig> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId);
        queryWrapper.eq("resource_url", resourceUrl);
        queryWrapper.eq("config_type", MOVE_CONFIG_TYPE_DEFAULT);
        MoveConfig moveConfig = moveConfigMapper.selectOne(queryWrapper);
        MoveRequest moveRequest = new MoveRequest();
        if (moveConfig != null) {
            String jsonStr=moveConfig.getJsonConfig() ;
            // jsonStr 为空时直接返回默认配置
            if (jsonStr==null||jsonStr.isEmpty()){
                return moveRequest;
            }
            moveRequest= objectMapper.readValue(jsonStr, new TypeReference<MoveRequest>(){});
        }
        normalizeAutoUpdateConfig(moveRequest);
        return moveRequest;
    }

    @Override
    public void saveConfig(MoveRequest moveRequest) throws JsonProcessingException {
        normalizeAutoUpdateConfig(moveRequest);
        MoveConfig moveConfig = new MoveConfig();
        moveConfig.setUserId(moveRequest.getUserId());
        moveConfig.setResourceUrl(moveRequest.getResourceUrl());
        moveConfig.setJsonConfig(objectMapper.writeValueAsString(moveRequest));
        moveConfig.setConfigType(MOVE_CONFIG_TYPE_DEFAULT);
        QueryWrapper<MoveConfig> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", moveRequest.getUserId());
        queryWrapper.eq("resource_url", moveRequest.getResourceUrl());
        queryWrapper.eq("config_type", MOVE_CONFIG_TYPE_DEFAULT);
        int updated = moveConfigMapper.update(moveConfig, queryWrapper);
        if (updated > 0) {
            return;
        }
        try {
            moveConfigMapper.insert(moveConfig);
        } catch (DuplicateKeyException e) {
            moveConfigMapper.update(moveConfig, queryWrapper);
        }
    }

    private void normalizeAutoUpdateConfig(MoveRequest moveRequest) {
        if (moveRequest == null) {
            return;
        }
        MoveRequest.AutoUpdateConfig config = moveRequest.getAutoUpdateConfig();
        if (config == null) {
            config = new MoveRequest.AutoUpdateConfig();
        }
        config.setPrice(defaultTrue(config.getPrice()));
        config.setImageList(defaultTrue(config.getImageList()));
        config.setDetailList(defaultTrue(config.getDetailList()));
        config.setDescription(defaultTrue(config.getDescription()));
        config.setCategoryList(defaultTrue(config.getCategoryList()));
        config.setSpecList(defaultTrue(config.getSpecList()));
        config.setName(defaultTrue(config.getName()));
        config.setInventory(defaultTrue(config.getInventory()));
        config.setWeight(defaultTrue(config.getWeight()));
        config.setBarcode(defaultTrue(config.getBarcode()));
        config.setProductCode(defaultTrue(config.getProductCode()));
        moveRequest.setAutoUpdateConfig(config);
    }

    private Boolean defaultTrue(Boolean value) {
        return value == null ? Boolean.TRUE : value;
    }

    private MoveRequest.AutoUpdateConfig buildDefaultAutoUpdateConfig() {
        MoveRequest.AutoUpdateConfig config = new MoveRequest.AutoUpdateConfig();
        config.setPrice(true);
        config.setImageList(true);
        config.setDetailList(true);
        config.setDescription(true);
        config.setCategoryList(true);
        config.setSpecList(true);
        config.setName(true);
        config.setInventory(true);
        config.setWeight(true);
        config.setBarcode(true);
        config.setProductCode(true);
        return config;
    }

    @Override
    public void checkMoveTask(MoveRequest moveRequest, String auto) {
        // 检查是否存在进行中的自动搬家任务
        AdminTaskRecord adminTaskRecord=adminTaskRecordMapper.selectOne(new QueryWrapper<AdminTaskRecord>()
                .eq("user_id", moveRequest.getUserId())
                .eq("task_url", moveRequest.getResourceUrl())
                .eq("opr_type", auto)
                .and(queryWrapper -> queryWrapper.eq("task_status", "1").or().eq("task_status", "0")));
        if (adminTaskRecord != null) {
            log.info("[批量搬家] 自动搬家任务已存在，taskUrl={}", adminTaskRecord.getTaskUrl());
            throw new RuntimeException("[批量搬家] 自动搬家任务已存在");
        }
    }

    @Override
    public void registerMoveTask(MoveRequest moveRequest, String auto) {
        // 登记任务
        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setUserId(moveRequest.getUserId());
        adminTaskRecord.setOprType(auto);
        adminTaskRecord.setTaskStatus("0");
        adminTaskRecord.setOprDate(LocalDate.now());
        adminTaskRecord.setTaskUrl(moveRequest.getResourceUrl());
        adminTaskRecord.setLatestProDate(LocalDateTime.now());
        adminTaskRecordMapper.insert(adminTaskRecord);
        if (OPR_TYPE_AUTO.equals(auto)) {
            cacheAutoTaskActive(moveRequest.getUserId(), moveRequest.getResourceUrl());
            String taskKey = buildTaskKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
            stringRedisTemplate.delete(AUTO_IMMEDIATE_CANCEL_PREFIX + taskKey);
            Future<?> future = AUTO_MOVE_IMMEDIATE_EXECUTOR.submit(() -> {
                try {
                    processAutoMoveImmediate(moveRequest);
                } catch (AutoMoveImmediateCancelledException e) {
                    log.info("[自动搬家] 立即处理被中止, userId={}, url={}",
                            moveRequest.getUserId(), moveRequest.getResourceUrl());
                } catch (Exception e) {
                    log.warn("[自动搬家] 登记时立即处理失败，将由定时任务兜底, userId={}, url={}",
                            moveRequest.getUserId(), moveRequest.getResourceUrl(), e);
                } finally {
                    autoMoveImmediateFutures.remove(taskKey);
                }
            });
            autoMoveImmediateFutures.put(taskKey, future);
        }
    }
    private static class AutoMoveImmediateCancelledException extends RuntimeException {
    }
    private void throwIfAutoMoveImmediateCancelled(Long userId, String resourceUrl) {
        String taskKey = buildTaskKey(userId, resourceUrl);
        String cancelKey = AUTO_IMMEDIATE_CANCEL_PREFIX + taskKey;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(cancelKey))) {
            throw new AutoMoveImmediateCancelledException();
        }
    }
    private void processAutoMoveImmediate(MoveRequest moveRequest) {
        Long userId = moveRequest.getUserId();
        String resourceUrl = moveRequest.getResourceUrl();

        throwIfAutoMoveImmediateCancelled(userId, resourceUrl);

        String albumId;
        try {
            albumId = productService.resolveStoreAlbumId(resourceUrl);
        } catch (Exception e) {
            log.warn("[自动搬家] 解析albumId失败, url={}", resourceUrl, e);
            return;
        }
        if (!hasText(albumId)) {
            log.warn("[自动搬家] albumId为空, url={}", resourceUrl);
            return;
        }

        throwIfAutoMoveImmediateCancelled(userId, resourceUrl);

        Boolean hasMore = true;
        Long cursor = null;
        while(hasMore){
            List<Product> products;
            try {
                ProductService.ParseResult parsed = productService.fetchProducts(albumId, cursor, null, false);
                products = parsed.items();
                cursor = parsed.nextCursor();
                hasMore = parsed.isLoadMore();
            } catch (Exception e) {
                log.warn("[自动搬家] 拉取商品失败, url={}", resourceUrl, e);
                return;
            }
            if (products == null || products.isEmpty()) {
                log.info("[自动搬家] 源店铺无商品, url={}", resourceUrl);
                return;
            }

            throwIfAutoMoveImmediateCancelled(userId, resourceUrl);

            List<String> productOldIds = products.stream()
                    .map(Product::getId)
                    .filter(id -> id != null && !id.isEmpty())
                    .collect(Collectors.toList());
            Set<String> migratedOldIds = moveService.findMigratedProductOldIds(productOldIds, userId);

            List<Product> toAttrSync = new ArrayList<>();
            for (Product p : products) {
                if (p.getId() != null && !p.getId().isEmpty() && migratedOldIds.contains(p.getId())) {
                    toAttrSync.add(p);
                }
            }

            throwIfAutoMoveImmediateCancelled(userId, resourceUrl);

            if (!toAttrSync.isEmpty()) {
                for (Product product : toAttrSync) {
                    throwIfAutoMoveImmediateCancelled(userId, resourceUrl);
                    try {
                        String productJson = objectMapper.writeValueAsString(product);
                        AttrSyncMessage message = AttrSyncMessage.builder()
                                .messageId(UUID.randomUUID().toString())
                                .userId(userId)
                                .productOldId(product.getId())
                                .resourceUrl(resourceUrl)
                                .albumId(albumId)
                                .sourceProductJson(productJson)
                                .build();
                        rabbitTemplate.convertAndSend(
                                RabbitMQConfig.ATTR_SYNC_EXCHANGE,
                                RabbitMQConfig.ATTR_SYNC_ROUTING_KEY,
                                message);
                    } catch (AutoMoveImmediateCancelledException e) {
                        throw e;
                    } catch (Exception e) {
                        log.error("[自动搬家] 属性同步消息投递失败, userId={}, productOldId={}",
                                userId, product.getId(), e);
                    }
                }
                log.info("[自动搬家] 登记时立即投递属性同步消息, userId={}, count={}", userId, toAttrSync.size());
            }
        }

    }
    @Override
    public boolean checkMoveTaskByCache(MoveRequest moveRequest, String oneKey) {
        String taskKey = buildTaskKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
        if (moveTaskQueue.getTaskStatus(taskKey) != null) {
            return true;
        }
        String cachedProgress = stringRedisTemplate.opsForValue().get("oneKeyMove:" + taskKey);
        if (cachedProgress != null && !cachedProgress.isEmpty() && !isFinishedProgress(cachedProgress)) {
            return true;
        }
        return findActiveOneKeyTaskRecord(moveRequest.getUserId(), moveRequest.getResourceUrl()) != null;
    }

    private boolean isFinishedProgress(String progress) {
        int slash = progress.indexOf('/');
        if (slash <= 0) return false;
        try {
            String done = progress.substring(0, slash);
            String total = progress.substring(slash + 1);
            return done.equals(total) && Integer.parseInt(total) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
    @Override
    public boolean checkMoveTaskLimit(MoveRequest moveRequest) {
        moveTaskQueue.refreshConfigFromSystemConfig();
        int maxParallelTasks = Math.max(1, moveTaskQueue.getMaxParallelTasks());
        int runningCount = moveTaskQueue.getRunningCount();
        if (runningCount >= maxParallelTasks) {
            log.info("[批量搬家] 当前并行任务已达上限，新增任务将进入队列等待, userId={}, runningCount={}, maxParallelTasks={}",
                    moveRequest != null ? moveRequest.getUserId() : null, runningCount, maxParallelTasks);
        }
        return false;
    }

    @Override
    public Map<String, Object> queryTask(Long userId, String resourceUrl) {
        String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(userId, resourceUrl));
        boolean cancelling = Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)));
        String taskKey = buildTaskKey(userId, resourceUrl);
        MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
        AdminTaskRecord activeTask = findActiveOneKeyTaskRecord(userId, resourceUrl);

        if (shouldFinalizeCanceledTask(activeTask, queueStatus, progress, cancelling)) {
            return finalizeCanceledTaskSnapshot(userId, resourceUrl, activeTask, progress, true, MSG_TASK_CANCELED);
        }

        if (queueStatus == null && activeTask != null) {
            String activeStatus = normalizeTaskStatus(activeTask.getTaskStatus());
            if ("running".equals(activeStatus) || "waiting".equals(activeStatus)) {
                return recoverStaleOneKeyTaskSnapshot(userId, resourceUrl, activeTask, progress);
            }
        }

        if (queueStatus == null && activeTask == null) {
            String terminalStatus = getCachedOneKeyTerminalStatus(userId, resourceUrl);
            if (hasText(terminalStatus)) {
                if (cancelling) {
                    stringRedisTemplate.delete(buildCancelKey(userId, resourceUrl));
                }
                AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
                if (latestTask != null) {
                    Map<String, Object> snapshot = buildTerminalSnapshot(latestTask,
                            "finished".equals(terminalStatus) ? MSG_TASK_FINISHED : MSG_TASK_CANCELED,
                            progress);
                    snapshot.put("taskStatus", terminalStatus);
                    snapshot.put("queue_status", terminalStatus);
                    return snapshot;
                }
                return buildTerminalSnapshot(null, terminalStatus,
                        "finished".equals(terminalStatus) ? MSG_TASK_FINISHED : MSG_TASK_CANCELED, progress);
            }
            if (!hasText(progress)) {
                if (cancelling) {
                    stringRedisTemplate.delete(buildCancelKey(userId, resourceUrl));
                }
                return null;
            }
        }

        return buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, cancelling, false);
    }

    @Override
    public Map<String, Object> oneKeyMove(MoveRequest moveRequest) {
        if (!userStorageService.checkStorageQuota(moveRequest.getUserId(), 1)) {
            throw new BusinessException(ErrorCode.STORAGE_QUOTA_EXCEEDED);
        }
        String taskKey = buildTaskKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
        MoveTaskQueue.MoveTaskStatus existingStatus = moveTaskQueue.getTaskStatus(taskKey);
        if (existingStatus != null) {
            return buildSubmitResult(existingStatus);
        }

        AdminTaskRecord activeTask = findActiveOneKeyTaskRecord(moveRequest.getUserId(), moveRequest.getResourceUrl());
        if (activeTask != null) {
            String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(moveRequest.getUserId(), moveRequest.getResourceUrl()));
            String activeStatus = resolveTaskStatus(null, activeTask, progress, false);
            MoveTaskQueue.MoveTaskStatus syntheticStatus = new MoveTaskQueue.MoveTaskStatus();
            syntheticStatus.setStatus(activeStatus);
            syntheticStatus.setQueuePosition(0);
            syntheticStatus.setEstimatedWaitSeconds(0L);
            return buildSubmitResult(syntheticStatus);
        }

        clearOneKeyMoveState(moveRequest.getUserId(), moveRequest.getResourceUrl());
        clearOneKeyTerminalStatus(moveRequest.getUserId(), moveRequest.getResourceUrl());

        Integer submittedTaskTotal = resolveSubmittedTaskTotal(moveRequest);
        int estimatedProductCount = resolveInitialEstimatedProductCount(moveRequest);
        AdminTaskRecord taskRecord = buildOneKeyTaskRecord(moveRequest,
                submittedTaskTotal != null && submittedTaskTotal > 0 ? submittedTaskTotal : null);
        adminTaskRecordMapper.insert(taskRecord);
        cacheOneKeyTaskId(moveRequest.getUserId(), moveRequest.getResourceUrl(), taskRecord.getTaskId());

        MoveTaskQueue.MoveTask task = moveTaskQueue.submit(taskKey, () -> {
            try {
                executeOneKeyMove(moveRequest);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, estimatedProductCount);
        if (task == null) {
            adminTaskRecordMapper.deleteById(taskRecord.getTaskId());
            MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
            if (queueStatus != null) {
                return buildSubmitResult(queueStatus);
            }
            throw new RuntimeException("one-key move submit failed");
        }

        MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
        if (queueStatus != null) {
            return buildSubmitResult(queueStatus);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("queue_status", task.getStatus());
        result.put("queue_position", 0);
        result.put("people_ahead", 0);
        result.put("estimated_wait_seconds", 0L);
        return result;
    }

    private int resolveInitialEstimatedProductCount(MoveRequest moveRequest) {
        if (moveRequest == null || !hasText(moveRequest.getResourceUrl())) {
            return 0;
        }

        Integer submittedTaskTotal = resolveSubmittedTaskTotal(moveRequest);
        if (submittedTaskTotal != null && submittedTaskTotal > 0) {
            return submittedTaskTotal;
        }

        try {
            ProductService.StoreInfo storeInfo = productService.resolveStoreInfo(moveRequest.getResourceUrl());
            if (storeInfo != null) {
                if (!hasText(moveRequest.getAlbumId())) {
                    moveRequest.setAlbumId(storeInfo.getAlbumId());
                }
                if (!hasText(moveRequest.getStoreName())) {
                    moveRequest.setStoreName(storeInfo.getStoreName());
                }
                if (!hasText(moveRequest.getStoreAvatar())) {
                    moveRequest.setStoreAvatar(storeInfo.getStoreAvatar());
                }
                Integer totalItemCount = storeInfo.getTotalItemCount();
                if (totalItemCount != null && totalItemCount > 0) {
                    return totalItemCount;
                }
            }
        } catch (Exception e) {
            log.warn("[批量搬家] 解析默认分类失败，userId={}, resourceUrl={}, error={}", moveRequest.getUserId(), moveRequest.getResourceUrl(), e.getMessage());
        }

        return 0;
    }

    private AdminTaskRecord buildOneKeyTaskRecord(MoveRequest moveRequest, Integer taskTotal) {
        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setUserId(moveRequest.getUserId());
        adminTaskRecord.setOprType(OPR_TYPE_ONE_KEY);
        adminTaskRecord.setTaskStatus("0");
        adminTaskRecord.setOprDate(LocalDate.now());
        adminTaskRecord.setTaskUrl(moveRequest.getResourceUrl());
        if (taskTotal != null && taskTotal > 0) {
            adminTaskRecord.setTaskTotal(taskTotal);
        }
        adminTaskRecord.setLatestProDate(LocalDateTime.now());
        return adminTaskRecord;
    }

    private Map<String, Object> buildSubmitResult(MoveTaskQueue.MoveTaskStatus status) {
        Map<String, Object> result = new HashMap<>();
        result.put("queue_status", status.getStatus());
        if ("waiting".equals(status.getStatus())) {
            result.put("queue_position", status.getQueuePosition() + 1);
            result.put("people_ahead", status.getQueuePosition());
        } else {
            result.put("queue_position", 0);
            result.put("people_ahead", 0);
        }
        result.put("estimated_wait_seconds", status.getEstimatedWaitSeconds());
        return result;
    }

    private void executeOneKeyMove(MoveRequest moveRequest) throws IOException {
        log.info("[批量搬家] 一键搬家开始，request={}", moveRequest);
        String progressKey = buildProgressKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
        String cancelKey = buildCancelKey(moveRequest.getUserId(), moveRequest.getResourceUrl());
        stringRedisTemplate.opsForValue().set(progressKey, "0/0", 60 * 60 * 24, TimeUnit.SECONDS);

        AdminTaskRecord adminTaskRecord = new AdminTaskRecord();
        adminTaskRecord.setTaskStatus("1");
        adminTaskRecord.setStartTime(LocalDateTime.now());
        adminTaskRecord.setOprDate(LocalDate.now());
        adminTaskRecordMapper.update(adminTaskRecord, new QueryWrapper<AdminTaskRecord>()
                .eq("task_url", moveRequest.getResourceUrl())
                .eq("user_id", moveRequest.getUserId())
                .eq("opr_type", "2")
                .eq("task_status", "0"));

        boolean success = false;
        Integer finalTaskTotal = null;
        Integer submittedTaskTotal = resolveSubmittedTaskTotal(moveRequest);
        String latestProgress = "0/0";
        try {
            throwIfMoveCancelled(moveRequest);
            String albumId = productService.resolveStoreAlbumId(moveRequest.getResourceUrl());
            if (albumId == null || albumId.isEmpty()) {
                log.warn("[批量搬家] 拉取商品失败，request={}", moveRequest);
                return;
            }

            ProductSettingsDTO productSettings = userSettingsService.getProductSettings(moveRequest.getUserId());
            ProductSettingsDTO priceSettings = userSettingsService.getPriceSettings(moveRequest.getUserId());
            Boolean hideContactWay = productSettings != null && Boolean.TRUE.equals(productSettings.getHideContactWay());
            Boolean hideDescPrice = isHideDescPriceEnabled(priceSettings);
            Boolean autoFillPrice = isAutoFillPriceEnabled(priceSettings);
            boolean flag = true;
            Long cursor = null;
            List<Product> products = new ArrayList<>();
            int totalCount = 0;
            int alreadyDone = 0;
            int flushThreshold = Math.max(1, moveTaskQueue.getBatchSize());
            String taskKey = buildTaskKey(moveRequest.getUserId(), moveRequest.getResourceUrl());

            while (flag) {
                throwIfMoveCancelled(moveRequest);

                ProductService.ParseResult parsed;
                try {
                    parsed = productService.fetchProducts(albumId, cursor, null);
                } catch (Exception e) {
                    if (Thread.currentThread().isInterrupted()
                            || Boolean.TRUE.equals(stringRedisTemplate.hasKey(cancelKey))) {
                        throw new MoveTaskCancelledException();
                    }
                    log.error("[批量搬家] 一键搬家解析出错：{}", e.getMessage(), e);
                    continue;
                }

                throwIfMoveCancelled(moveRequest);
                if (parsed.items() != null) {
                    products.addAll(parsed.items());
                }

                if (cursor == null && parsed.getStoreInfo() != null
                        && parsed.getStoreInfo().getTotalItemCount() != null
                        && parsed.getStoreInfo().getTotalItemCount() > 0) {
                    Integer totalItemCount = parsed.getStoreInfo().getTotalItemCount();
                    moveTaskQueue.updateTaskProductCount(taskKey, totalItemCount);
                    if (submittedTaskTotal == null || submittedTaskTotal <= 0) {
                        updateOneKeyTaskTotal(moveRequest.getUserId(), moveRequest.getResourceUrl(), totalItemCount);
                    }
                }

                if (parsed.items() == null || parsed.items().isEmpty() || !parsed.isLoadMore()) {
                    flag = false;
                } else {
                    cursor = parsed.nextCursor();
                }

                if (products.size() >= flushThreshold) {
                    totalCount += products.size();
                    log.info("[批量搬家] 已解析 {} 件商品，开始同步入库", products.size());
                    syncMove(moveRequest, products, moveRequest.getUserId(), hideContactWay, hideDescPrice, autoFillPrice, albumId, totalCount, alreadyDone);
                    alreadyDone = totalCount;
                    products = new ArrayList<>();
                }
            }

            if (!products.isEmpty()) {
                totalCount += products.size();
                log.info("[批量搬家] 最后一批 {} 件商品，开始同步入库", products.size());
                latestProgress = alreadyDone + "/" + totalCount;
                stringRedisTemplate.opsForValue().set(progressKey, latestProgress, 60 * 60 * 24, TimeUnit.SECONDS);
                syncMove(moveRequest, products, moveRequest.getUserId(), hideContactWay, hideDescPrice, autoFillPrice, albumId, totalCount, alreadyDone);
                alreadyDone = totalCount;
            }

            latestProgress = totalCount + "/" + totalCount;
            stringRedisTemplate.opsForValue().set(progressKey, latestProgress, 60, TimeUnit.SECONDS);
            if (isCancellationRequested(moveRequest.getUserId(), moveRequest.getResourceUrl())) {
                throw new MoveTaskCancelledException();
            }
            stringRedisTemplate.delete(cancelKey);
            int persistedTaskTotal = submittedTaskTotal != null && submittedTaskTotal > 0 ? submittedTaskTotal : totalCount;
            markOneKeyTaskStatus(moveRequest.getUserId(), moveRequest.getResourceUrl(), "2", persistedTaskTotal, totalCount);
            cacheOneKeyTerminalStatus(moveRequest.getUserId(), moveRequest.getResourceUrl(), "finished");
            // 一键搬家走私有 syncMove（内部 upsertBatch 无统计事件），整批落库后补发精确重建，
            // 否则目标店铺 shop_stat 的商品/动态计数会停留在旧值直到手动 rebuild-all。
            moveService.publishShopStatRebuildAfterMove(moveRequest.getUserId());
            success = true;
            finalTaskTotal = persistedTaskTotal;
        } catch (MoveTaskCancelledException e) {
            Thread.interrupted();
            log.info("开始执行一键搬家任务，request={}", moveRequest);
        } catch (Exception e) {
            log.error("一键搬家提交失败，request={}", moveRequest, e);
        } finally {
            if (success) {
                int finishedTotal = finalTaskTotal == null ? 0 : finalTaskTotal;
                latestProgress = finishedTotal + "/" + finishedTotal;
                stringRedisTemplate.opsForValue().set(progressKey, latestProgress, 60, TimeUnit.SECONDS);
                stringRedisTemplate.delete(cancelKey);
            } else {
                markOneKeyTaskStatus(moveRequest.getUserId(), moveRequest.getResourceUrl(), "4", finalTaskTotal,
                        resolvePersistedProcessedCount(findLatestOneKeyTaskRecord(moveRequest.getUserId(), moveRequest.getResourceUrl()),
                                latestProgress, "canceled"));
                cacheOneKeyTerminalStatus(moveRequest.getUserId(), moveRequest.getResourceUrl(), "canceled");
                clearOneKeyMoveState(moveRequest.getUserId(), moveRequest.getResourceUrl());
            }
        }
    }

    @Override
    public Map<String, Object> stopTask(Long userId, String resourceUrl, String oprType) {
        if (stringRedisTemplate != null) {
            return stopTaskInternal(userId, resourceUrl, oprType);
        }
        if (System.currentTimeMillis() >= 0L) {
            if (OPR_TYPE_AUTO.equals(oprType)) {
                adminTaskRecordMapper.delete(new QueryWrapper<AdminTaskRecord>()
                        .eq("task_url", resourceUrl)
                        .eq("user_id", userId)
                        .eq("opr_type", OPR_TYPE_AUTO));
                clearAutoTaskActive(userId, resourceUrl);
            }

            AdminTaskRecord activeTask = findActiveOneKeyTaskRecord(userId, resourceUrl);
            String taskKey = buildTaskKey(userId, resourceUrl);
            MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
            String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(userId, resourceUrl));
            boolean cancelling = Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)));
            String currentStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);

            if (currentStatus == null) {
                AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
                if (latestTask == null) {
                    return null;
                }
                return buildTerminalSnapshot(latestTask, MSG_NO_TASK, progress);
            }

            if (shouldFinalizeCanceledTask(activeTask, queueStatus, progress, cancelling)
                    || (queueStatus == null && activeTask != null)) {
                return finalizeCanceledTaskSnapshot(userId, resourceUrl, activeTask, progress, true, MSG_TASK_CANCELED);
            }

            if ("canceling".equals(currentStatus)) {
                markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                        resolvePersistedProcessedCount(activeTask, progress, "canceled"));
                Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
                snapshot.put("message", MSG_CANCEL_ACCEPTED);
                return snapshot;
            }

            boolean cancelAccepted = moveTaskQueue.cancelTask(taskKey);
            if ("waiting".equals(currentStatus)) {
                return finalizeCanceledTaskSnapshot(userId, resourceUrl, activeTask, progress, cancelAccepted || activeTask != null, MSG_TASK_CANCELED);
            }

            stringRedisTemplate.opsForValue().set(buildCancelKey(userId, resourceUrl), "1", 60 * 60 * 24, TimeUnit.SECONDS);
            markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                    resolvePersistedProcessedCount(activeTask, progress, "canceled"));
            Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
            snapshot.put("cancelAccepted", cancelAccepted || activeTask != null || hasText(progress));
            snapshot.put("message", MSG_CANCEL_ACCEPTED);
            return snapshot;
        }
        if (stringRedisTemplate != null) {
            if (OPR_TYPE_AUTO.equals(oprType)) {
                adminTaskRecordMapper.delete(new QueryWrapper<AdminTaskRecord>()
                        .eq("task_url", resourceUrl)
                        .eq("user_id", userId)
                        .eq("opr_type", OPR_TYPE_AUTO));
                clearAutoTaskActive(userId, resourceUrl);
            }

            String taskKey = buildTaskKey(userId, resourceUrl);
            MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
            String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(userId, resourceUrl));
            boolean cancelling = Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)));
            AdminTaskRecord activeTask = null;
            String taskId = getCachedOneKeyTaskId(userId, resourceUrl);
            if (queueStatus == null && !hasText(progress)) {
                activeTask = findActiveOneKeyTaskRecord(userId, resourceUrl);
                taskId = resolveTaskId(userId, resourceUrl, taskId, activeTask);
            }
            String currentStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);

            if (currentStatus == null) {
                String terminalStatus = getCachedOneKeyTerminalStatus(userId, resourceUrl);
                if (hasText(taskId) && hasText(terminalStatus)) {
                    clearAllTaskState(userId, resourceUrl);
                    return buildTerminalSnapshot(taskId, terminalStatus, MSG_NO_TASK, progress);
                }
                AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
                if (latestTask == null) {
                    clearAllTaskState(userId, resourceUrl);
                    return null;
                }
                clearAllTaskState(userId, resourceUrl);
                return buildTerminalSnapshot(latestTask, MSG_NO_TASK);
            }

            if ("canceling".equals(currentStatus)) {
                markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                        resolvePersistedProcessedCount(activeTask, progress, "canceled"));
                clearAllTaskState(userId, resourceUrl);
                Map<String, Object> snapshot = buildTaskSnapshot(taskId, hasCachedAutoTask(userId, resourceUrl), activeTask, queueStatus, progress, true, true);
                snapshot.put("message", MSG_CANCEL_ACCEPTED);
                return snapshot;
            }

            boolean cancelAccepted = moveTaskQueue.cancelTask(taskKey);
            if ("waiting".equals(currentStatus)) {
                clearAllTaskState(userId, resourceUrl);
                clearOneKeyMoveState(userId, resourceUrl);
                if (cancelAccepted) {
                    markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress), 0);
                }
                Map<String, Object> snapshot = buildTerminalSnapshot(taskId, "canceled", MSG_TASK_CANCELED, progress);
                snapshot.put("cancelAccepted", cancelAccepted);
                snapshot.put("cancelStatus", CANCEL_STATUS_COMPLETED);
                snapshot.put("queue_status", "canceled");
                snapshot.put("taskStatus", "canceled");
                snapshot.put("cooldownSeconds", CANCEL_COOLDOWN_SECONDS);
                return snapshot;
            }

            stringRedisTemplate.opsForValue().set(buildCancelKey(userId, resourceUrl), "1", 60 * 60 * 24, TimeUnit.SECONDS);
            markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                    resolvePersistedProcessedCount(activeTask, progress, "canceled"));
            clearAllTaskState(userId, resourceUrl);
            Map<String, Object> snapshot = buildTaskSnapshot(taskId, hasCachedAutoTask(userId, resourceUrl), activeTask, queueStatus, progress, true, true);
            snapshot.put("cancelAccepted", cancelAccepted || activeTask != null || hasText(progress));
            snapshot.put("message", MSG_CANCEL_ACCEPTED);
            return snapshot;
        }
        if (OPR_TYPE_AUTO.equals(oprType)){
            adminTaskRecordMapper.delete(new QueryWrapper<AdminTaskRecord>()
                    .eq("task_url", resourceUrl)
                    .eq("user_id", userId)
                    .eq("opr_type", OPR_TYPE_AUTO)
                    );
        }
        AdminTaskRecord activeTask = findActiveOneKeyTaskRecord(userId, resourceUrl);
        String taskKey = buildTaskKey(userId, resourceUrl);
        MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
        String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(userId, resourceUrl));
        boolean cancelling = Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)));
        String currentStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);

        if (currentStatus == null) {
            AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
            if (latestTask == null) {
                return null;
            }
            return buildTerminalSnapshot(latestTask, MSG_NO_TASK);
        }

        if ("canceling".equals(currentStatus)) {
            Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
            snapshot.put("message", MSG_CANCEL_ACCEPTED);
            return snapshot;
        }

        boolean cancelAccepted = moveTaskQueue.cancelTask(taskKey);
        if ("waiting".equals(currentStatus)) {
            clearOneKeyMoveState(userId, resourceUrl);
            if (cancelAccepted) {
                    markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress), 0);
            }
            AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
            Map<String, Object> snapshot = buildTerminalSnapshot(latestTask, MSG_TASK_CANCELED);
            snapshot.put("cancelAccepted", cancelAccepted);
            snapshot.put("cancelStatus", CANCEL_STATUS_COMPLETED);
            snapshot.put("queue_status", "canceled");
            snapshot.put("taskStatus", "canceled");
            snapshot.put("cooldownSeconds", CANCEL_COOLDOWN_SECONDS);
            return snapshot;
        }

        stringRedisTemplate.opsForValue().set(buildCancelKey(userId, resourceUrl), "1", 60 * 60 * 24, TimeUnit.SECONDS);
        Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
        snapshot.put("cancelAccepted", cancelAccepted || activeTask != null || hasText(progress));
        snapshot.put("message", MSG_CANCEL_ACCEPTED);
        return snapshot;
    }
    private void cancelAutoMoveImmediate(Long userId, String resourceUrl) {
        String taskKey = buildTaskKey(userId, resourceUrl);
        String cancelKey = AUTO_IMMEDIATE_CANCEL_PREFIX + taskKey;
        stringRedisTemplate.opsForValue().set(cancelKey, "1", 10, TimeUnit.MINUTES);
        Future<?> future = autoMoveImmediateFutures.remove(taskKey);
        if (future != null) {
            future.cancel(true);
            log.info("[自动搬家] 已中止立即处理任务, userId={}, url={}", userId, resourceUrl);
        }
    }

    private Map<String, Object> stopTaskInternal(Long userId, String resourceUrl, String oprType) {
        if (OPR_TYPE_AUTO.equals(oprType)) {
            cancelAutoMoveImmediate(userId, resourceUrl);
            adminTaskRecordMapper.delete(new QueryWrapper<AdminTaskRecord>()
                    .eq("task_url", resourceUrl)
                    .eq("user_id", userId)
                    .eq("opr_type", OPR_TYPE_AUTO));
            clearAutoTaskActive(userId, resourceUrl);
        }

        String taskKey = buildTaskKey(userId, resourceUrl);
        MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
        if (queueStatus != null) {
            moveTaskQueue.cancelTask(taskKey);
        }

        adminTaskRecordMapper.update(buildCanceledRecord(), new QueryWrapper<AdminTaskRecord>()
                .eq("task_url", resourceUrl)
                .eq("user_id", userId)
                .eq("opr_type", OPR_TYPE_ONE_KEY)
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1")));

        AdminTaskRecord activeTask = findActiveOneKeyTaskRecord(userId, resourceUrl);
        String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(userId, resourceUrl));
        boolean cancelling = Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCancelKey(userId, resourceUrl)));
        String currentStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);

        if (currentStatus == null) {
            AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
            if (latestTask == null) {
                clearAllTaskState(userId, resourceUrl);
                return null;
            }
            clearAllTaskState(userId, resourceUrl);
            return buildTerminalSnapshot(latestTask, MSG_NO_TASK);
        }

        if (shouldFinalizeCanceledTask(activeTask, queueStatus, progress, cancelling)
                || (queueStatus == null && activeTask != null)) {
            return finalizeCanceledTaskSnapshot(userId, resourceUrl, activeTask, progress, true, MSG_TASK_CANCELED);
        }

        if ("canceling".equals(currentStatus)) {
            markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                    resolvePersistedProcessedCount(activeTask, progress, "canceled"));
            clearAllTaskState(userId, resourceUrl);
            Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
            snapshot.put("message", MSG_CANCEL_ACCEPTED);
            return snapshot;
        }

        boolean cancelAccepted = moveTaskQueue.cancelTask(taskKey);
        if ("waiting".equals(currentStatus)) {
            return finalizeCanceledTaskSnapshot(userId, resourceUrl, activeTask, progress, cancelAccepted || activeTask != null, MSG_TASK_CANCELED);
        }

        stringRedisTemplate.opsForValue().set(buildCancelKey(userId, resourceUrl), "1", 60 * 60 * 24, TimeUnit.SECONDS);
        markOneKeyTaskStatus(userId, resourceUrl, "4", resolveCancelTaskTotal(activeTask, progress),
                resolvePersistedProcessedCount(activeTask, progress, "canceled"));
        Map<String, Object> snapshot = buildTaskSnapshot(userId, resourceUrl, activeTask, queueStatus, progress, true, true);
        snapshot.put("cancelAccepted", cancelAccepted || activeTask != null || hasText(progress));
        snapshot.put("message", MSG_CANCEL_ACCEPTED);
        return snapshot;
    }

    private AdminTaskRecord buildCanceledRecord() {
        AdminTaskRecord record = new AdminTaskRecord();
        record.setTaskStatus("4");
        record.setEndTime(LocalDateTime.now());
        return record;
    }

    @Override
    public MoveTaskQueueOverviewVO getMoveTaskQueueOverview(Long userId, String userName) {
        List<AdminTaskRecord> taskRecords = adminTaskRecordMapper.selectList(new QueryWrapper<AdminTaskRecord>()
                .eq("opr_type", "2")
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1"))
                .orderByDesc("latest_pro_date")
                .orderByDesc("create_time"));

        Set<Long> userIds = new HashSet<>();
        for (AdminTaskRecord taskRecord : taskRecords) {
            if (taskRecord.getUserId() != null) {
                userIds.add(taskRecord.getUserId());
            }
        }
        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User user : users) {
                userMap.put(user.getId(), user);
            }
        }

        Set<Long> runningUsers = new HashSet<>();
        Set<Long> waitingUsers = new HashSet<>();
        List<MoveTaskQueueOverviewVO.MoveTaskItemVO> taskList = new ArrayList<>(taskRecords.size());

        for (AdminTaskRecord record : taskRecords) {
            if (userId != null && !userId.equals(record.getUserId())) {
                continue;
            }
            User user = userMap.get(record.getUserId());
            String displayUserName = buildDisplayUserName(user);
            if (userName != null && !userName.trim().isEmpty()) {
                String keyword = userName.trim().toLowerCase();
                if (displayUserName == null || !displayUserName.toLowerCase().contains(keyword)) {
                    continue;
                }
            }

            String taskKey = buildTaskKey(record.getUserId(), record.getTaskUrl());
            MoveTaskQueue.MoveTaskStatus queueStatus = moveTaskQueue.getTaskStatus(taskKey);
            String queueStatusText = queueStatus != null ? queueStatus.getStatus() : normalizeTaskStatus(record.getTaskStatus());
            String progress = stringRedisTemplate.opsForValue().get(buildProgressKey(record.getUserId(), record.getTaskUrl()));

            if ("running".equals(queueStatusText)) {
                runningUsers.add(record.getUserId());
            } else if ("waiting".equals(queueStatusText)) {
                waitingUsers.add(record.getUserId());
            }

            taskList.add(MoveTaskQueueOverviewVO.MoveTaskItemVO.builder()
                    .taskId(record.getTaskId())
                    .userId(record.getUserId())
                    .userName(displayUserName)
                    .oprDate(record.getOprDate())
                    .oprType(record.getOprType())
                    .taskUrl(record.getTaskUrl())
                    .taskStatus(record.getTaskStatus())
                    .albumId(record.getAlbumId())
                    .taskTotal(record.getTaskTotal())
                    .moveProductCount(resolveMoveProductCount(record, progress))
                    .finishedCount(resolveFinishedCount(record, progress, queueStatusText))
                    .startTime(record.getStartTime())
                    .endTime(record.getEndTime())
                    .createTime(record.getCreateTime())
                    .updateTime(record.getUpdateTime())
                    .latestProDate(record.getLatestProDate())
                    .queueStatus(queueStatusText)
                    .queuePosition(queueStatus != null && "waiting".equals(queueStatusText)
                            ? queueStatus.getQueuePosition() + 1
                            : null)
                    .estimatedWaitSeconds(queueStatus != null ? queueStatus.getEstimatedWaitSeconds() : 0L)
                    .build());
        }

        return MoveTaskQueueOverviewVO.builder()
                .maxParallelTasks(moveTaskQueue.getMaxParallelTasks())
                .batchSize(moveTaskQueue.getBatchSize())
                .batchSleepMs(moveTaskQueue.getBatchSleepMs())
                .queueSize(moveTaskQueue.getQueueSize())
                .runningCount(moveTaskQueue.getRunningCount())
                .runningUserCount((long) runningUsers.size())
                .waitingCount(moveTaskQueue.getQueueSize())
                .waitingUserCount((long) waitingUsers.size())
                .taskList(taskList)
                .build();
    }

    @Override
    public PageResult<MoveTaskQueueOverviewVO.MoveTaskItemVO> getMoveTaskHistory(Integer page,
                                                                                 Integer pageSize,
                                                                                 Long userId,
                                                                                 String userName,
                                                                                 String taskStatus) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int currentPageSize = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);

        QueryWrapper<AdminTaskRecord> queryWrapper = new QueryWrapper<AdminTaskRecord>()
                .eq("opr_type", OPR_TYPE_ONE_KEY)
                .orderByDesc("create_time");
        if (userId != null) {
            queryWrapper.eq("user_id", userId);
        }
        applyTaskHistoryStatusFilter(queryWrapper, taskStatus);

        Map<Long, User> userMap = new HashMap<>();
        if (hasText(userName)) {
            List<User> users = userMapper.selectList(new QueryWrapper<User>()
                    .like("nickname", userName.trim())
                    .or()
                    .like("username", userName.trim()));
            if (users.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0L, currentPage, currentPageSize);
            }
            List<Long> matchedUserIds = new ArrayList<>(users.size());
            for (User user : users) {
                matchedUserIds.add(user.getId());
                userMap.put(user.getId(), user);
            }
            queryWrapper.in("user_id", matchedUserIds);
        }

        IPage<AdminTaskRecord> pageResult = adminTaskRecordMapper.selectPage(
                new Page<>(currentPage, currentPageSize), queryWrapper);
        List<AdminTaskRecord> records = pageResult.getRecords();

        Set<Long> userIds = new HashSet<>();
        for (AdminTaskRecord record : records) {
            if (record.getUserId() != null && !userMap.containsKey(record.getUserId())) {
                userIds.add(record.getUserId());
            }
        }
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User user : users) {
                userMap.put(user.getId(), user);
            }
        }

        List<MoveTaskQueueOverviewVO.MoveTaskItemVO> taskList = new ArrayList<>(records.size());
        for (AdminTaskRecord record : records) {
            String queueStatusText = normalizeTaskStatus(record.getTaskStatus());
            taskList.add(MoveTaskQueueOverviewVO.MoveTaskItemVO.builder()
                    .taskId(record.getTaskId())
                    .userId(record.getUserId())
                    .userName(buildDisplayUserName(userMap.get(record.getUserId())))
                    .oprDate(record.getOprDate())
                    .oprType(record.getOprType())
                    .taskUrl(record.getTaskUrl())
                    .taskStatus(record.getTaskStatus())
                    .albumId(record.getAlbumId())
                    .taskTotal(record.getTaskTotal())
                    .moveProductCount(resolveMoveProductCount(record, null))
                    .finishedCount(resolveFinishedCount(record, null, queueStatusText))
                    .startTime(record.getStartTime())
                    .endTime(record.getEndTime())
                    .createTime(record.getCreateTime())
                    .updateTime(record.getUpdateTime())
                    .latestProDate(record.getLatestProDate())
                    .queueStatus(queueStatusText)
                    .queuePosition(null)
                    .estimatedWaitSeconds(0L)
                    .build());
        }

        return new PageResult<>(taskList, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void syncMove(MoveRequest request, List<Product> products, Long userId, Boolean hideContactWay, String albumId) throws IOException {
        try {
            ProductSettingsDTO priceSettings = userSettingsService.getPriceSettings(userId);
            boolean hideDescPrice = isHideDescPriceEnabled(priceSettings);
            boolean autoFillPrice = isAutoFillPriceEnabled(priceSettings);
            syncMove(request, products, userId, hideContactWay, hideDescPrice, autoFillPrice, albumId, products.size(), 0);
            if (products != null && !products.isEmpty()) {
                moveService.publishShopStatRebuildAfterMove(userId);
            }
        } catch (Exception e) {
            if (e instanceof MoveTaskCancelledException) {
                throw (MoveTaskCancelledException) e;
            }
            throw e;
        }
    }

    private void syncMove(MoveRequest request,
                          List<Product> products,
                          Long userId,
                          Boolean hideContactWay,
                          Boolean hideDescPrice,
                          Boolean autoFillPrice,
                          String albumId,
                          int totalCount,
                          int alreadyDone) throws IOException {
        try {
            List<MoveRequest.CategoryItem> categories = request.getCategories();
            String fixedCategoryListJson = null;
            Long fixedCategoryId = null;
            Map<Long, Long> tagIdToDbId = new LinkedHashMap<>();
            Map<Long, String> tagIdToName = new LinkedHashMap<>();

            if ("custom".equals(request.getCategoryMode())
                    && request.getCustomCategoryIds() != null
                    && !request.getCustomCategoryIds().isEmpty()) {
                List<Long> catIds = request.getCustomCategoryIds();
                log.info("自定义分类ID列表：{}", catIds);
                log.info("当前待同步商品数={}", products.size());

                List<String> catNames = request.getCustomCategoryNames();
                List<Map<String, Object>> catList = new ArrayList<>();
                for (int i = 0; i < catIds.size(); i++) {
                    throwIfMoveCancelled(request);
                    Long catId = catIds.get(i);
                    String catName = (catNames != null && i < catNames.size()) ? catNames.get(i) : "";
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", catId);
                    entry.put("tagName", catName);
                    catList.add(entry);
                }
                fixedCategoryListJson = objectMapper.writeValueAsString(catList);
                fixedCategoryId = catIds.get(0);

                upsertProductsInBatches(products, request, userId, hideContactWay, hideDescPrice, autoFillPrice,
                        Collections.emptyMap(), Collections.emptyMap(), fixedCategoryListJson, fixedCategoryId, totalCount, alreadyDone);
                log.info("自定义分类模式同步完成，商品数={}", products.size());
                log.info("[批量搬家] 批量插入/更新商品完成，共 {} 条", products.size());
                log.info("========== 同步完成（自定义分类）==========");
                return;
            }

            if ("productOnly".equals(request.getCategoryMode())) {
                log.info("只复制商品模式，不同步分类，商品数={}", products.size());
                upsertProductsInBatches(products, request, userId, hideContactWay, hideDescPrice, autoFillPrice,
                        Collections.emptyMap(), Collections.emptyMap(), null, null, totalCount, alreadyDone);
                log.info("只复制商品模式同步完成，商品数={}", products.size());
                log.info("[批量搬家] 批量插入/更新商品完成，共 {} 条", products.size());
                log.info("========== 同步完成（只复制商品） ==========");
                return;
            }

            if (categories == null || categories.isEmpty()) {
                throwIfMoveCancelled(request);
                ProductService.TagResult tagResult = productService.fetchTags(albumId);
                if ("copyFriendLevel".equals(request.getCategoryMode())) {
                    categories = buildCategoriesForLevel(products, tagResult.getGroups(), tagResult.getTags());
                } else {
                    categories = buildCategories(products, tagResult.getGroups(), tagResult.getTags());
                }
            }

            if (categories == null || categories.isEmpty()) {
                log.info("无分类，直接插入商品");
                upsertProductsInBatches(products, request, userId, hideContactWay, hideDescPrice, autoFillPrice,
                        Collections.emptyMap(), Collections.emptyMap(), null, null, totalCount, alreadyDone);
                log.info("无分类同步完成，商品数={}", products.size());
                log.info("[批量搬家] 批量插入/更新商品完成，共 {} 条", products.size());
                log.info("========== 同步完成（无分类）==========");
                return;
            }

            log.info("========== 搬家分类信息（共 {} 个一级分类）==========", categories.size());
            if ("copyFriend".equals(request.getCategoryMode())) {
                Map<String, Long> categoryCache = new HashMap<>();
                for (MoveRequest.CategoryItem level1 : categories) {
                    throwIfMoveCancelled(request);
                    if (level1.getChildren() == null) {
                        continue;
                    }
                    for (MoveRequest.CategoryItem level2 : level1.getChildren()) {
                        throwIfMoveCancelled(request);
                        Long dbId = moveService.getOrCreateCategoryCached(userId, level2.getCategoryName(),
                                level2.getCategoryIcon(), 0L, 2, categoryCache);
                        if (level2.getTagId() != null) {
                            tagIdToDbId.put(level2.getTagId(), dbId);
                            tagIdToName.put(level2.getTagId(), level2.getCategoryName());
                            log.info("copyFriend 分类(无父): tagId={} → DB id={}, name={}", level2.getTagId(), dbId, level2.getCategoryName());
                            log.info("copyFriend 分类（无父级）: tagId={} -> DB id={}, name={}", level2.getTagId(), dbId, level2.getCategoryName());
                        }
                    }
                }
            } else {
                Map<String, Long> categoryCache = new HashMap<>();
                Map<Long, Long> groupIdToDbId = new LinkedHashMap<>();
                for (MoveRequest.CategoryItem level1 : categories) {
                    throwIfMoveCancelled(request);
                    Long dbId = moveService.getOrCreateCategoryCached(userId, level1.getCategoryName(),
                            level1.getCategoryIcon(), 0L, 1, categoryCache);
                    if (level1.getGroupId() != null) {
                        groupIdToDbId.put(level1.getGroupId(), dbId);
                        log.info("一级分类(group): groupId={} → DB id={}, name={}", level1.getGroupId(), dbId, level1.getCategoryName());
                        log.info("一级分类(group): groupId={} -> DB id={}, name={}", level1.getGroupId(), dbId, level1.getCategoryName());
                    }
                    if (level1.getTagId() != null) {
                        tagIdToDbId.put(level1.getTagId(), dbId);
                        tagIdToName.put(level1.getTagId(), level1.getCategoryName());
                        log.info("一级分类(孤立tag): tagId={} → DB id={}, name={}", level1.getTagId(), dbId, level1.getCategoryName());
                        log.info("一级分类(孤立tag): tagId={} -> DB id={}, name={}", level1.getTagId(), dbId, level1.getCategoryName());
                    }
                }

                for (MoveRequest.CategoryItem level1 : categories) {
                    throwIfMoveCancelled(request);
                    if (level1.getChildren() == null) {
                        continue;
                    }
                    Long parentDbId = level1.getGroupId() != null ? groupIdToDbId.getOrDefault(level1.getGroupId(), 0L) : 0L;
                    for (MoveRequest.CategoryItem level2 : level1.getChildren()) {
                        throwIfMoveCancelled(request);
                        Long dbId = moveService.getOrCreateCategoryCached(userId, level2.getCategoryName(),
                                level2.getCategoryIcon(), parentDbId, 2, categoryCache);
                        if (level2.getTagId() != null) {
                            tagIdToDbId.put(level2.getTagId(), dbId);
                            tagIdToName.put(level2.getTagId(), level2.getCategoryName());
                            log.info("二级分类: tagId={} → DB id={}, name={}", level2.getTagId(), dbId, level2.getCategoryName());
                            log.info("二级分类: tagId={} -> DB id={}, name={}", level2.getTagId(), dbId, level2.getCategoryName());
                        }
                    }
                }
            }

            log.info("========== 搬家商品信息（共 {} 条）==========", products.size());
            upsertProductsInBatches(products, request, userId, hideContactWay, hideDescPrice, autoFillPrice,
                    tagIdToDbId, tagIdToName, fixedCategoryListJson, fixedCategoryId, totalCount, alreadyDone);
            log.info("商品同步完成，商品数={}", products.size());
            log.info("[批量搬家] 批量插入/更新商品完成，共 {} 条", products.size());
            log.info("========== 同步完成 ==========");
        } catch (Exception e) {
            if (e instanceof MoveTaskCancelledException) {
                throw (MoveTaskCancelledException) e;
            }
            log.error("同步商品时发生异常", e);
            throw new RuntimeException("同步商品失败: " + e.getMessage(), e);
        }
    }

    public List<MoveRequest.CategoryItem> buildCategoriesForLevel(List<Product> selectedProducts, List<TagGroup> groups, List<Tag> tags) {
        Map<Long, String> tagMap = new LinkedHashMap<>();
        for (Product product : selectedProducts) {
            if (product.getTags() != null) {
                for (Map<String, Object> tag : product.getTags()) {
                    if (tag != null && tag.containsKey("tagId") && tag.get("tagId") != null) {
                        tagMap.put((Long) tag.get("tagId"), tag.get("tagName") != null ? (String) tag.get("tagName") : "");
                    }
                }
            }
        }

        if (tagMap.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, TagGroup> tagToGroup = new LinkedHashMap<>();
        if (groups != null) {
            for (TagGroup group : groups) {
                if (group == null || group.getChildrenTag() == null) {
                    continue;
                }
                for (Long tagId : group.getChildrenTag()) {
                    tagToGroup.put(tagId, group);
                }
            }
        }

        List<MoveRequest.CategoryItem> result = new ArrayList<>();
        Map<Long, MoveRequest.CategoryItem> groupEntryMap = new LinkedHashMap<>();

        for (Map.Entry<Long, String> entry : tagMap.entrySet()) {
            Long tagId = entry.getKey();
            String tagName = entry.getValue();
            TagGroup group = tagToGroup.get(tagId);

            if (group != null) {
                MoveRequest.CategoryItem groupEntry = groupEntryMap.get(group.getGroupId());
                if (groupEntry == null) {
                    groupEntry = new MoveRequest.CategoryItem();
                    groupEntry.setLevel(1);
                    groupEntry.setGroupId(group.getGroupId());
                    groupEntry.setCategoryName(group.getGroupName());
                    groupEntry.setCategoryIcon(null);
                    groupEntry.setChildren(new ArrayList<>());
                    result.add(groupEntry);
                    groupEntryMap.put(group.getGroupId(), groupEntry);
                }

                String tagIcon = null;
                for (Tag tag : tags) {
                    if (Objects.equals(tag.getTagId(), tagId)) {
                        tagIcon = tag.getTagImage();
                        break;
                    }
                }

                MoveRequest.CategoryItem childEntry = new MoveRequest.CategoryItem();
                childEntry.setLevel(2);
                childEntry.setTagId(tagId);
                childEntry.setCategoryName(tagName);
                childEntry.setCategoryIcon(tagIcon);
                childEntry.setParentGroupId(group.getGroupId());
                childEntry.setChildren(null);
                groupEntry.getChildren().add(childEntry);
            } else {
                MoveRequest.CategoryItem orphanEntry = new MoveRequest.CategoryItem();
                orphanEntry.setLevel(1);
                orphanEntry.setGroupId(null);
                orphanEntry.setTagId(tagId);
                orphanEntry.setCategoryName(tagName);
                orphanEntry.setCategoryIcon(null);
                orphanEntry.setChildren(null);
                result.add(orphanEntry);
            }
        }

        return result;
    }

    public List<MoveRequest.CategoryItem> buildCategories(List<Product> selectedProducts, List<TagGroup> groups, List<Tag> tags) {
        Map<Long, String> tagMap = new LinkedHashMap<>();
        for (Product product : selectedProducts) {
            if (product.getTags() != null) {
                for (Map<String, Object> tag : product.getTags()) {
                    if (tag != null && tag.containsKey("tagId") && tag.get("tagId") != null) {
                        tagMap.put((Long) tag.get("tagId"), tag.get("tagName") != null ? (String) tag.get("tagName") : "");
                    }
                }
            }
        }

        if (tagMap.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 构建二级分类列表
        List<MoveRequest.CategoryItem> children = new ArrayList<>();
        for (Map.Entry<Long, String> entry : tagMap.entrySet()) {
            Long tagId = entry.getKey();
            String tagName = entry.getValue();

            // 从 tags 中查找标签对象以获取图标
            String tagIcon = null;
            for (Tag tag : tags) {
                if (Objects.equals(tag.getTagId(), tagId)) {
                    tagIcon = tag.getTagImage();
                    break;
                }
            }

            MoveRequest.CategoryItem child = new MoveRequest.CategoryItem();
            child.setLevel(2);
            child.setTagId(tagId);
            child.setCategoryName(tagName);
            child.setCategoryIcon(tagIcon);
            child.setParentGroupId(null);
            child.setChildren(null);
            children.add(child);
        }

        // 3. 构建固定的一级分类
        MoveRequest.CategoryItem root = new MoveRequest.CategoryItem();
        root.setLevel(1);
        root.setGroupId(null);
        root.setCategoryName("标签分类");
        root.setCategoryIcon(null);
        root.setChildren(children);
        root.setTagId(null);          // 一级分类无 tagId

        return Collections.singletonList(root);
    }
    // 静态字段映射表
    private final List<Pattern> patterns = Arrays.asList(
            // 货币符号在前：￥100、¥100、$200.50、💰100
            Pattern.compile("(?:💰|[¥￥$€£])\\s*(\\d+(?:\\.\\d{1,2})?)"),

            // 货币符号在后：100￥、200$、100💰
            Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*(?:💰|[¥￥$€£])"),

            // 文字单位在后：100元、200块、200人民币、100💰
            Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块|人民币|RMB|💰)"),

            // 文字单位在前：元200、价格200、售价200、现价200
            Pattern.compile("(?:元|块|价格|售价|现价)[：:]\\s*(\\d+(?:\\.\\d{1,2})?)"),

            // 价格关键字：价格200、售价200.5、活动价199、促销价188
            Pattern.compile("(?:价格|售价|现价|活动价|促销价)[：:]\\s*(\\d+(?:\\.\\d{1,2})?)")
    );

    private static final Map<String, String> FIELD_MAP = new HashMap<>();
    static {
        FIELD_MAP.put("purchase", "purchasePrice");
        FIELD_MAP.put("sale", "price");
        FIELD_MAP.put("wholesale", "wholesalePrice");
        FIELD_MAP.put("bundle", "bundlePrice");
        FIELD_MAP.put("dropship", "dropshipPrice");
    }

    // 价格字段映射
    private Product processPriceAndRemark(Product product, MoveRequest request, Boolean hideDescPrice, Boolean autoFillPrice) {
//        applyAutoFillPrice(product, autoFillPrice);
        // 提取价格使用用户选择的配置
        applyDescPriceExtract(product, request);
        if (request.getPriceConfig() != null) {
            switch (request.getPriceConfig().getMode()) {
                case "change":
                    StringBuffer newPrice = new StringBuffer();
                    if (!hasText(product.getPrice())) {
                        newPrice.append("0");
                    } else {
                        Matcher matcher = Pattern.compile("\\d+").matcher(product.getPrice());
                        while (matcher.find()) {
                            newPrice.append(matcher.group());
                        }
                    }
                    String newPriceStr = "";
                    if (!"multiple".equals(request.getPriceConfig().getChangeType())) {
                        BigDecimal price = new BigDecimal(newPrice.toString());
                        BigDecimal changeValue = new BigDecimal(request.getPriceConfig().getValue());
                        if ("amount".equals(request.getPriceConfig().getChangeType())) {
                            newPriceStr = "add".equals(request.getPriceConfig().getDirection())
                                    ? price.add(changeValue).toString()
                                    : price.subtract(changeValue).toString();
                        } else if ("ratio".equals(request.getPriceConfig().getChangeType())) {
                            BigDecimal multiValue = new BigDecimal(request.getPriceConfig().getValue()).divide(new BigDecimal("100"));
                            multiValue = "add".equals(request.getPriceConfig().getDirection())
                                    ? new BigDecimal("1").add(multiValue)
                                    : new BigDecimal("1").subtract(multiValue);
                            newPriceStr = price.multiply(multiValue).toString();
                        } else if ("unified".equals(request.getPriceConfig().getChangeType())) {
                            newPriceStr = String.valueOf(request.getPriceConfig().getValue());
                        }
                        // 如果 newPriceStr 为负数，则金额置为 0
                        if (new BigDecimal(newPriceStr).compareTo(BigDecimal.ZERO) < 0) {
                            newPriceStr = "0";
                        } else {
                            // 统一保留两位小数
                            newPriceStr = new BigDecimal(newPriceStr).setScale(2, RoundingMode.HALF_UP).toString();
                        }
                        product.setPrice(newPriceStr);
                    } else {
                        List<MoveRequest.PriceConfig.MultiPrice> multiPrices = request.getPriceConfig().getMultiPrices();
                        BigDecimal price = new BigDecimal(newPrice.toString());
                        for (MoveRequest.PriceConfig.MultiPrice multiPrice : multiPrices) {
                            // 跳过非正数调整
                            if (multiPrice.getValue() != null && multiPrice.getValue().compareTo(BigDecimal.ZERO) > 0) {
                                if ("amount".equals(request.getPriceConfig().getMultiPriceMode())) {
                                    newPriceStr = "add".equals(multiPrice.getDirection())
                                            ? price.add(multiPrice.getValue()).toString()
                                            : price.subtract(multiPrice.getValue()).toString();
                                } else {
                                    BigDecimal multiValueTemp = multiPrice.getValue() != null
                                            ? multiPrice.getValue().divide(new BigDecimal("100"))
                                            : new BigDecimal("0");
                                    BigDecimal multiValue = "add".equals(multiPrice.getDirection())
                                            ? new BigDecimal("1").add(multiValueTemp)
                                            : new BigDecimal("1").subtract(multiValueTemp);
                                    newPriceStr = price.multiply(multiValue).toString();
                                }
                                // 取整到整数
                                if (request.getPriceConfig().getRemoveDecimal()) {
                                    newPriceStr = new BigDecimal(newPriceStr).setScale(0, RoundingMode.DOWN).toString();
                                }
                                if (new BigDecimal(newPriceStr).compareTo(BigDecimal.ZERO) < 0) {
                                    newPriceStr = "0";
                                }
                                // 保留原始价格字段
                                String fieldName = FIELD_MAP.get(multiPrice.getKey());
                                try {
                                    Field field = Product.class.getDeclaredField(fieldName);
                                    field.setAccessible(true);
                                    field.set(product, newPriceStr);
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                            }
                        }
                    }
                    break;
                case "remove":
                    // 从标题中移除价格片段
                    if (request.getPriceConfig().getRemoveTextPrice()) {
                        String newTitle = product.getTitle();
                        for (Pattern pattern : textPatterns("priceMask", patterns)) {
                            newTitle = pattern.matcher(newTitle).replaceAll("");
                        }
                        product.setTitle(newTitle);
                    }
                    // 清空价格字段
                    if (request.getPriceConfig().getRemovePrice()) {
                        product.setPrice("");
                    }
                    break;
                default:
                    break;
            }
        }
        if (request.getRemarkConfig() != null) {
            switch (request.getRemarkConfig().getMode()) {
                case "keyword":
                    // 关键词替换规则
                    for (MoveRequest.RemarkConfig.KeyWordRule keywordRule : request.getRemarkConfig().getKeywordRules()) {
                        if (keywordRule.getFrom() != null && !keywordRule.getFrom().trim().isEmpty()) {
                            product.setTitle(product.getTitle().replaceAll(keywordRule.getFrom(), keywordRule.getTo()));
                        }
                    }
                    break;
                case "fullReplace":
                    if (request.getRemarkConfig().getFullText() != null && !request.getRemarkConfig().getFullText().trim().isEmpty()) {
                        product.setTitle(request.getRemarkConfig().getFullText());
                    }
                    break;
                case "append":
                    if (request.getRemarkConfig().getAppendText() != null && !request.getRemarkConfig().getAppendText().trim().isEmpty()) {
                        product.setTitle("prefix".equals(request.getRemarkConfig().getAppendPosition())
                                ? request.getRemarkConfig().getAppendText() + product.getTitle()
                                : product.getTitle() + request.getRemarkConfig().getAppendText());
                    }
                    break;
                default:
                    break;
            }
        }
//        applyHideDescPrice(product, hideDescPrice);
        // 价格屏蔽也用用户选择的配置
        applyDescPriceShield(product, request);
        return product;
    }

    private boolean isAutoFillPriceEnabled(ProductSettingsDTO priceSettings) {
        return priceSettings != null
                && (Boolean.TRUE.equals(priceSettings.getAutoFillPrice())
                || Boolean.TRUE.equals(priceSettings.getPriceExtraction()));
    }

    private boolean isHideDescPriceEnabled(ProductSettingsDTO priceSettings) {
        return priceSettings != null
                && (Boolean.TRUE.equals(priceSettings.getHideDescPrice())
                || Boolean.TRUE.equals(priceSettings.getPriceShielding()));
    }

    private void applyAutoFillPrice(Product product, Boolean autoFillPrice) {
        if (product == null || !Boolean.TRUE.equals(autoFillPrice) || hasText(product.getPrice())) {
            return;
        }
        BigDecimal extractedPrice = extractPriceFromText(product.getTitle());
        if (extractedPrice != null && extractedPrice.compareTo(BigDecimal.ZERO) > 0) {
            product.setPrice(extractedPrice.stripTrailingZeros().toPlainString());
        }
    }

    private void applyHideDescPrice(Product product, Boolean hideDescPrice) {
        if (product == null || !Boolean.TRUE.equals(hideDescPrice) || product.getTitle() == null) {
            return;
        }
        String newTitle = product.getTitle();
        for (Pattern pattern : textPatterns("priceMask", patterns)) {
            newTitle = pattern.matcher(newTitle).replaceAll("");
        }
        product.setTitle(newTitle.trim());
    }
    private void applyDescPriceExtract(Product product, MoveRequest request) {
        if (product == null || request.getPriceConfig() == null
                || !Boolean.TRUE.equals(request.getPriceConfig().getDescPriceExtract())) {
            return;
        }
        BigDecimal extracted = extractPriceFromText(product.getTitle());
        if (extracted != null && extracted.compareTo(BigDecimal.ZERO) > 0) {
            product.setPrice(extracted.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        }
    }

    private void applyDescPriceShield(Product product, MoveRequest request) {
        if (product == null || request.getPriceConfig() == null
                || !Boolean.TRUE.equals(request.getPriceConfig().getDescPriceShield())
                || product.getTitle() == null) {
            return;
        }
        String masked = product.getTitle();
        for (Pattern pattern : textPatterns("priceMask", patterns)) {
            masked = pattern.matcher(masked).replaceAll("***");
        }
        product.setTitle(masked);
    }
    private BigDecimal extractPriceFromText(String text) {
        if (!hasText(text)) {
            return null;
        }
        List<Pattern> configured = textPatterns("priceExtract", patterns);
        try {
            for (Pattern pattern : configured) {
                Matcher matcher = pattern.matcher(text);
                if (matcher.find()) {
                    BigDecimal price = new BigDecimal(matcher.group(1));
                    if (price.compareTo(BigDecimal.ZERO) > 0) {
                        return price;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[批量搬家] 同步商品异常，error={}", e.getMessage());
        }
        return null;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private Integer resolveMoveProductCount(AdminTaskRecord record, String progress) {
        if (record != null && record.getTaskTotal() != null) {
            return record.getTaskTotal();
        }
        return parseProgressTotal(progress);
    }

    private Integer resolveFinishedCount(AdminTaskRecord record, String progress, String queueStatusText) {
        Integer finishedCount = parseProgressFinishedCount(progress);
        Integer processedCount = record != null ? record.getProcessedCount() : null;
        if (processedCount != null && processedCount > 0) {
            if (finishedCount == null || finishedCount <= 0 || processedCount > finishedCount) {
                return processedCount;
            }
        }
        if (finishedCount != null) {
            return finishedCount;
        }
        if (processedCount != null) {
            return processedCount;
        }
        if (record != null && "finished".equals(queueStatusText)) {
            return record.getTaskTotal();
        }
        return 0;
    }

    private void appendTaskProgressFields(Map<String, Object> snapshot,
                                          AdminTaskRecord record,
                                          String progress,
                                          String taskStatus) {
        Integer moveProductCount = resolveMoveProductCount(record, progress);
        Integer finishedCount = resolveFinishedCount(record, progress, taskStatus);
        snapshot.put("moveProductCount", moveProductCount != null ? moveProductCount : 0);
        snapshot.put("finishedCount", finishedCount != null ? finishedCount : 0);
        persistTaskProgressCounts(record, moveProductCount, finishedCount);
    }

    private void persistTaskProgressCounts(AdminTaskRecord record, Integer taskTotal, Integer processedCount) {
        if (record == null || !hasText(record.getTaskId())) {
            return;
        }
        boolean needUpdate = false;
        AdminTaskRecord update = new AdminTaskRecord();
        if (taskTotal != null && !Objects.equals(record.getTaskTotal(), taskTotal)) {
            update.setTaskTotal(taskTotal);
            needUpdate = true;
        }
        if (processedCount != null && !Objects.equals(record.getProcessedCount(), processedCount)) {
            update.setProcessedCount(processedCount);
            needUpdate = true;
        }
        if (!needUpdate) {
            return;
        }
        update.setLatestProDate(LocalDateTime.now());
        adminTaskRecordMapper.update(update, new QueryWrapper<AdminTaskRecord>()
                .eq("task_id", record.getTaskId()));
    }

    private Integer parseProgressFinishedCount(String progress) {
        String progressValue = extractProgressPart(progress, true);
        return parseNonNegativeInteger(progressValue);
    }

    private Integer parseProgressTotal(String progress) {
        String progressValue = extractProgressPart(progress, false);
        return parseNonNegativeInteger(progressValue);
    }

    private String extractProgressPart(String progress, boolean finishedPart) {
        if (!hasText(progress)) {
            return null;
        }
        String value = progress.trim();
        int separatorIndex = value.indexOf('/');
        if (separatorIndex < 0) {
            return finishedPart ? value : null;
        }
        return finishedPart ? value.substring(0, separatorIndex) : value.substring(separatorIndex + 1);
    }

    private Integer parseNonNegativeInteger(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            int parsedValue = Integer.parseInt(value.trim());
            return parsedValue < 0 ? 0 : parsedValue;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private AdminTaskRecord findActiveOneKeyTaskRecord(Long userId, String resourceUrl) {
        return adminTaskRecordMapper.selectOne(new QueryWrapper<AdminTaskRecord>()
                .eq("user_id", userId)
                .eq("task_url", resourceUrl)
                .eq("opr_type", OPR_TYPE_ONE_KEY)
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1"))
                .orderByDesc("create_time")
                .last("limit 1"));
    }

    private AdminTaskRecord findLatestOneKeyTaskRecord(Long userId, String resourceUrl) {
        return adminTaskRecordMapper.selectOne(new QueryWrapper<AdminTaskRecord>()
                .eq("user_id", userId)
                .eq("task_url", resourceUrl)
                .eq("opr_type", OPR_TYPE_ONE_KEY)
                .orderByDesc("create_time")
                .last("limit 1"));
    }

    private Integer findLatestOneKeyTaskTotal(Long userId, String resourceUrl) {
        AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
        if (latestTask == null || latestTask.getTaskTotal() == null || latestTask.getTaskTotal() <= 0) {
            return null;
        }
        return latestTask.getTaskTotal();
    }

    private boolean hasActiveAutoTask(Long userId, String resourceUrl) {
        return adminTaskRecordMapper.selectCount(new QueryWrapper<AdminTaskRecord>()
                .eq("user_id", userId)
                .eq("task_url", resourceUrl)
                .eq("opr_type", OPR_TYPE_AUTO)
                .and(wrapper -> wrapper.eq("task_status", "0").or().eq("task_status", "1"))) > 0;
    }

    private String resolveTaskId(Long userId,
                                 String resourceUrl,
                                 String cachedTaskId,
                                 AdminTaskRecord activeTask) {
        if (hasText(cachedTaskId)) {
            return cachedTaskId;
        }
        if (activeTask != null && hasText(activeTask.getTaskId())) {
            cacheOneKeyTaskId(userId, resourceUrl, activeTask.getTaskId());
            return activeTask.getTaskId();
        }
        return null;
    }

    private Map<String, Object> recoverStaleOneKeyTaskSnapshot(Long userId,
                                                               String resourceUrl,
                                                               AdminTaskRecord activeTask,
                                                               String progress) {
        Integer taskTotal = resolveCancelTaskTotal(activeTask, progress);
        String taskStatus;
        if (isProgressComplete(progress)) {
            taskStatus = "finished";
            if (taskTotal != null && taskTotal > 0) {
                updateOneKeyTaskProgress(userId, resourceUrl, taskTotal);
                stringRedisTemplate.opsForValue().set(buildProgressKey(userId, resourceUrl), taskTotal + "/" + taskTotal, 60, TimeUnit.SECONDS);
            }
            markOneKeyTaskStatus(userId, resourceUrl, "2", taskTotal,
                    resolvePersistedProcessedCount(activeTask, progress, "finished"));
            cacheOneKeyTerminalStatus(userId, resourceUrl, "finished");
            stringRedisTemplate.delete(buildCancelKey(userId, resourceUrl));
        } else {
            taskStatus = "canceled";
            clearOneKeyMoveState(userId, resourceUrl);
            markOneKeyTaskStatus(userId, resourceUrl, "4", taskTotal,
                    resolvePersistedProcessedCount(activeTask, progress, "canceled"));
            cacheOneKeyTerminalStatus(userId, resourceUrl, "canceled");
        }

        AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
        Map<String, Object> snapshot = buildTerminalSnapshot(latestTask,
                "finished".equals(taskStatus) ? MSG_TASK_FINISHED : MSG_TASK_CANCELED, progress);
        snapshot.put("queue_status", taskStatus);
        snapshot.put("taskStatus", taskStatus);
        return snapshot;
    }

    private boolean shouldFinalizeCanceledTask(AdminTaskRecord activeTask,
                                               MoveTaskQueue.MoveTaskStatus queueStatus,
                                               String progress,
                                               boolean cancelling) {
        if (!cancelling || queueStatus != null) {
            return false;
        }
        return activeTask != null || hasText(progress);
    }

    private Map<String, Object> finalizeCanceledTaskSnapshot(Long userId,
                                                             String resourceUrl,
                                                             AdminTaskRecord activeTask,
                                                             String progress,
                                                             boolean cancelAccepted,
                                                             String message) {
        Integer taskTotal = resolveCancelTaskTotal(activeTask, progress);
        if (activeTask != null) {
            markOneKeyTaskStatus(userId, resourceUrl, "4", taskTotal,
                    resolvePersistedProcessedCount(activeTask, progress, "canceled"));
        } else if (taskTotal != null) {
            updateOneKeyTaskTotal(userId, resourceUrl, taskTotal);
            cacheOneKeyTerminalStatus(userId, resourceUrl, "canceled");
        } else {
            cacheOneKeyTerminalStatus(userId, resourceUrl, "canceled");
        }
        clearOneKeyMoveState(userId, resourceUrl);
        stringRedisTemplate.delete(buildOneKeyTaskIdCacheKey(userId, resourceUrl));
        stringRedisTemplate.delete(buildOneKeyTerminalStatusCacheKey(userId, resourceUrl));

        AdminTaskRecord latestTask = findLatestOneKeyTaskRecord(userId, resourceUrl);
        Map<String, Object> snapshot = buildTerminalSnapshot(latestTask, message, progress);
        snapshot.put("cancelAccepted", cancelAccepted);
        snapshot.put("cancelStatus", CANCEL_STATUS_COMPLETED);
        snapshot.put("queue_status", "canceled");
        snapshot.put("taskStatus", "canceled");
        snapshot.put("cooldownSeconds", CANCEL_COOLDOWN_SECONDS);
        return snapshot;
    }

    private Integer resolveCancelTaskTotal(AdminTaskRecord activeTask, String progress) {
        if (activeTask != null && activeTask.getTaskTotal() != null && activeTask.getTaskTotal() > 0) {
            return activeTask.getTaskTotal();
        }
        Integer progressTotal = parseProgressTotal(progress);
        if (progressTotal != null && progressTotal > 0) {
            return progressTotal;
        }
        return null;
    }

    private Map<String, Object> buildTaskSnapshot(String taskId,
                                                  boolean autoTaskActive,
                                                  AdminTaskRecord activeTask,
                                                  MoveTaskQueue.MoveTaskStatus queueStatus,
                                                  String progress,
                                                  boolean cancelling,
                                                  boolean includeCancelAccepted) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("one_key", "0");
        if (autoTaskActive) {
            snapshot.put("auto_key", "0");
        }
        if (hasText(taskId)) {
            snapshot.put("taskId", taskId);
        }

        String taskStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);
        snapshot.put("taskStatus", taskStatus);
        snapshot.put("queue_status", taskStatus);
        snapshot.put("cancelStatus", cancelling ? CANCEL_STATUS_PENDING : CANCEL_STATUS_NONE);
        if (includeCancelAccepted) {
            snapshot.put("cancelAccepted", Boolean.TRUE);
            snapshot.put("cooldownSeconds", CANCEL_COOLDOWN_SECONDS);
        }

        if (hasText(progress) && !"0/0".equals(progress)) {
            snapshot.put("progress", progress);
        }
        appendTaskProgressFields(snapshot, activeTask, progress, taskStatus);

        if ("waiting".equals(taskStatus) && queueStatus != null) {
            snapshot.put("queue_position", queueStatus.getQueuePosition() + 1);
            snapshot.put("people_ahead", queueStatus.getQueuePosition());
            snapshot.put("estimated_wait_seconds", queueStatus.getEstimatedWaitSeconds());
        } else if ("running".equals(taskStatus) && queueStatus != null) {
            snapshot.put("queue_position", 0);
            snapshot.put("people_ahead", 0);
            snapshot.put("estimated_wait_seconds", queueStatus.getEstimatedWaitSeconds());
        } else {
            snapshot.put("queue_position", 0);
            snapshot.put("people_ahead", 0);
            snapshot.put("estimated_wait_seconds", 0L);
        }

        snapshot.put("message", resolveReadableSnapshotMessageSafe(taskStatus, cancelling));
        return snapshot;
    }

    private String resolveReadableSnapshotMessageSafe(String taskStatus, boolean cancelling) {
        if ("canceling".equals(taskStatus) || cancelling) {
            return MSG_CANCEL_ACCEPTED;
        }
        if ("waiting".equals(taskStatus)) {
            return MSG_TASK_WAITING;
        }
        if ("running".equals(taskStatus)) {
            return MSG_TASK_RUNNING;
        }
        if ("canceled".equals(taskStatus)) {
            return MSG_TASK_CANCELED;
        }
        if ("finished".equals(taskStatus)) {
            return MSG_TASK_FINISHED;
        }
        return MSG_QUERY_SUCCESS;
    }

    private Map<String, Object> buildTerminalSnapshot(String taskId, String taskStatus, String message) {
        return buildTerminalSnapshot(taskId, taskStatus, message, null);
    }

    private Map<String, Object> buildTerminalSnapshot(String taskId, String taskStatus, String message, String progress) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        if (hasText(taskId)) {
            snapshot.put("taskId", taskId);
        }
        snapshot.put("taskStatus", taskStatus);
        snapshot.put("queue_status", taskStatus);
        snapshot.put("queue_position", 0);
        snapshot.put("people_ahead", 0);
        snapshot.put("estimated_wait_seconds", 0L);
        snapshot.put("cancelStatus", "canceled".equals(taskStatus) ? CANCEL_STATUS_COMPLETED : CANCEL_STATUS_NONE);
        if (hasText(progress) && !"0/0".equals(progress)) {
            snapshot.put("progress", progress);
        }
        appendTaskProgressFields(snapshot, null, progress, taskStatus);
        snapshot.put("message", message);
        return snapshot;
    }

    private String resolveReadableSnapshotMessage(String taskStatus, boolean cancelling) {
        if ("canceling".equals(taskStatus) || cancelling) {
            return MSG_CANCEL_ACCEPTED;
        }
        if ("waiting".equals(taskStatus)) {
            return MSG_TASK_WAITING;
        }
        if ("running".equals(taskStatus)) {
            return MSG_TASK_RUNNING;
        }
        if ("canceled".equals(taskStatus)) {
            return MSG_TASK_CANCELED;
        }
        if ("finished".equals(taskStatus)) {
            return MSG_TASK_FINISHED;
        }
        return MSG_QUERY_SUCCESS;
    }

    private Map<String, Object> buildTaskSnapshot(Long userId,
                                                  String resourceUrl,
                                                  AdminTaskRecord activeTask,
                                                  MoveTaskQueue.MoveTaskStatus queueStatus,
                                                  String progress,
                                                  boolean cancelling,
                                                  boolean includeCancelAccepted) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("one_key", "0");
        if (hasActiveAutoTask(userId, resourceUrl)) {
            snapshot.put("auto_key", "0");
        }
        if (activeTask != null && hasText(activeTask.getTaskId())) {
            snapshot.put("taskId", activeTask.getTaskId());
        }

        String taskStatus = resolveTaskStatus(queueStatus, activeTask, progress, cancelling);
        snapshot.put("taskStatus", taskStatus);
        snapshot.put("queue_status", taskStatus);
        snapshot.put("cancelStatus", cancelling ? CANCEL_STATUS_PENDING : CANCEL_STATUS_NONE);
        if (includeCancelAccepted) {
            snapshot.put("cancelAccepted", Boolean.TRUE);
            snapshot.put("cooldownSeconds", CANCEL_COOLDOWN_SECONDS);
        }

        if (hasText(progress) && !"0/0".equals(progress)) {
            snapshot.put("progress", progress);
        }
        appendTaskProgressFields(snapshot, activeTask, progress, taskStatus);

        if ("waiting".equals(taskStatus) && queueStatus != null) {
            snapshot.put("queue_position", queueStatus.getQueuePosition() + 1);
            snapshot.put("people_ahead", queueStatus.getQueuePosition());
            snapshot.put("estimated_wait_seconds", queueStatus.getEstimatedWaitSeconds());
        } else if ("running".equals(taskStatus) && queueStatus != null) {
            snapshot.put("queue_position", 0);
            snapshot.put("people_ahead", 0);
            snapshot.put("estimated_wait_seconds", queueStatus.getEstimatedWaitSeconds());
        } else {
            snapshot.put("queue_position", 0);
            snapshot.put("people_ahead", 0);
            snapshot.put("estimated_wait_seconds", 0L);
        }

        snapshot.put("message", resolveSnapshotMessage(taskStatus, cancelling));
        return snapshot;
    }

    private Map<String, Object> buildTerminalSnapshot(AdminTaskRecord taskRecord, String message) {
        return buildTerminalSnapshot(taskRecord, message, null);
    }

    private Map<String, Object> buildTerminalSnapshot(AdminTaskRecord taskRecord, String message, String progress) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        if (taskRecord != null && hasText(taskRecord.getTaskId())) {
            snapshot.put("taskId", taskRecord.getTaskId());
        }
        String taskStatus = taskRecord == null ? "canceled" : normalizeTaskStatus(taskRecord.getTaskStatus());
        snapshot.put("taskStatus", taskStatus);
        snapshot.put("queue_status", taskStatus);
        snapshot.put("queue_position", 0);
        snapshot.put("people_ahead", 0);
        snapshot.put("estimated_wait_seconds", 0L);
        snapshot.put("cancelStatus", "canceled".equals(taskStatus) ? CANCEL_STATUS_COMPLETED : CANCEL_STATUS_NONE);
        if (hasText(progress) && !"0/0".equals(progress)) {
            snapshot.put("progress", progress);
        }
        appendTaskProgressFields(snapshot, taskRecord, progress, taskStatus);
        snapshot.put("message", message);
        return snapshot;
    }

    private String resolveTaskStatus(MoveTaskQueue.MoveTaskStatus queueStatus,
                                     AdminTaskRecord activeTask,
                                     String progress,
                                     boolean cancelling) {
        String baseStatus = null;
        if (queueStatus != null) {
            baseStatus = normalizeQueueStatus(queueStatus.getStatus());
        } else if (activeTask != null) {
            baseStatus = normalizeTaskStatus(activeTask.getTaskStatus());
        } else if (hasText(progress)) {
            // progress 格式为 done/total，done >= total 表示完成
            baseStatus = isProgressComplete(progress) ? "finished" : "running";
        }

        if (cancelling && ("waiting".equals(baseStatus) || "running".equals(baseStatus))) {
            return "canceling";
        }
        return baseStatus;
    }

    private String resolveSnapshotMessage(String taskStatus, boolean cancelling) {
        if ("canceling".equals(taskStatus) || cancelling) {
            return MSG_CANCEL_ACCEPTED;
        }
        if ("waiting".equals(taskStatus)) {
            return MSG_TASK_WAITING;
        }
        if ("running".equals(taskStatus)) {
            return MSG_TASK_RUNNING;
        }
        if ("canceled".equals(taskStatus)) {
            return MSG_TASK_CANCELED;
        }
        if ("finished".equals(taskStatus)) {
            return MSG_TASK_FINISHED;
        }
        return MSG_QUERY_SUCCESS;
    }

    /** 判断进度是否完成。 */
    private boolean isProgressComplete(String progress) {
        if (progress == null || !progress.contains("/")) {
            return false;
        }
        try {
            String[] parts = progress.split("/");
            long done = Long.parseLong(parts[0]);
            long total = Long.parseLong(parts[1]);
            return total > 0 && done >= total;
        } catch (Exception e) {
            return false;
        }
    }

    private String normalizeQueueStatus(String status) {
        if ("completed".equals(status)) {
            return "finished";
        }
        if ("cancelled".equals(status)) {
            return "canceled";
        }
        return status;
    }

    private String normalizeTaskStatus(String taskStatus) {
        if ("1".equals(taskStatus)) {
            return "running";
        }
        if ("0".equals(taskStatus)) {
            return "waiting";
        }
        if ("2".equals(taskStatus)) {
            return "finished";
        }
        if ("4".equals(taskStatus)) {
            return "canceled";
        }
        return "unknown";
    }

    private void applyTaskHistoryStatusFilter(QueryWrapper<AdminTaskRecord> queryWrapper, String taskStatus) {
        String normalized = normalizeTaskStatusFilter(taskStatus);
        if (!hasText(normalized)) {
            queryWrapper.notIn("task_status", "0", "1");
            return;
        }
        queryWrapper.eq("task_status", normalized);
    }

    private String normalizeTaskStatusFilter(String taskStatus) {
        String value = taskStatus == null ? "" : taskStatus.trim().toLowerCase();
        if ("all".equals(value) || "any".equals(value)) {
            return "";
        }
        if ("waiting".equals(value)) {
            return "0";
        }
        if ("running".equals(value)) {
            return "1";
        }
        if ("finished".equals(value) || "completed".equals(value)) {
            return "2";
        }
        if ("canceled".equals(value) || "cancelled".equals(value)) {
            return "4";
        }
        return taskStatus == null ? "" : taskStatus.trim();
    }

    private String buildDisplayUserName(User user) {
        if (user == null) {
            return null;
        }
        if (user.getNickname() != null && !user.getNickname().trim().isEmpty()) {
            return user.getNickname().trim();
        }
        return null;
    }
    // 与 resourceUrl 相关的缓存 key
    public void deleteConfig(Long userId,String resourceUrl){
        // 查询任务快照
        if (resourceUrl==null||resourceUrl.isEmpty()){
            moveConfigMapper.delete(new QueryWrapper<MoveConfig>()
                    .eq("user_id",userId)
                    .eq("config_type", MOVE_CONFIG_TYPE_DEFAULT));
        }else {
            moveConfigMapper.delete(new QueryWrapper<MoveConfig>()
                    .eq("user_id",userId)
                    .eq("resource_url",resourceUrl)
                    .eq("config_type", MOVE_CONFIG_TYPE_DEFAULT));
        }
    };
    public List<MoveConfig> queryUrlList(Long userId){
        return moveConfigMapper.selectList(new QueryWrapper<MoveConfig>()
                .eq("user_id",userId)
                .eq("config_type", MOVE_CONFIG_TYPE_DEFAULT));
    };
    @Override
    public AdminTaskRecord findLatestCompletedOneKeyTask(Long userId, String resourceUrl) {
        return adminTaskRecordMapper.selectOne(new QueryWrapper<AdminTaskRecord>()
                .eq("user_id", userId)
                .eq("opr_type", OPR_TYPE_ONE_KEY)
                .eq("task_url", resourceUrl)
                .eq("task_status", "2")
                .orderByDesc("end_time")
                .last("LIMIT 1"));
    }
    @Override
    public Product applyPriceAndRemarkConfig(Product sourceProduct, MoveRequest config) {
        if (sourceProduct == null || config == null) {
            return sourceProduct;
        }
        Boolean hideDescPrice = isHideDescPriceEnabled(
                userSettingsService.getPriceSettings(config.getUserId()));
        Boolean autoFillPrice = isAutoFillPriceEnabled(
                userSettingsService.getPriceSettings(config.getUserId()));
        return processPriceAndRemark(sourceProduct.copy(), config, hideDescPrice, autoFillPrice);
    }
}
