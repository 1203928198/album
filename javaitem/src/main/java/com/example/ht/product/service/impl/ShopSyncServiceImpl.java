package com.example.ht.product.service.impl;

import com.example.ht.textregex.TextRegexConfigService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.dto.ShopSyncRuleDTO;
import com.example.ht.product.dto.TextAppendRuleDTO;
import com.example.ht.product.dto.TextReplaceRuleDTO;
import com.example.ht.product.dto.WholesaleSettingsDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.Product.AutoUpdateConfig;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.ShopSyncLog;
import com.example.ht.product.entity.ShopSyncRule;
import com.example.ht.product.event.ProductCreatedEvent;
import com.example.ht.product.event.ProductUpdatedEvent;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.mapper.ShopSyncLogMapper;
import com.example.ht.product.mapper.ShopSyncRuleMapper;
import com.example.ht.product.processor.ProductTransferProcessor;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.service.ShopSyncService;
import com.example.ht.product.service.ShopSyncTransactionRunner;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import com.example.ht.product.util.PriceRuleUtils;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopSyncServiceImpl extends ServiceImpl<ShopSyncRuleMapper, ShopSyncRule>
        implements ShopSyncService {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private java.util.List<java.util.regex.Pattern> textPatterns(String group, java.util.List<java.util.regex.Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

    /**
     * 批量处理数量限制
     */
    private final int processBatchLimit = 100;

    private final ShopSyncRuleMapper syncRuleMapper;
    private final ShopSyncLogMapper syncLogMapper;
    private final ProductMapper productMapper;
    private final com.example.ht.customertag.mapper.CustomerTagMapper customerTagMapper;
    private final com.example.ht.product.service.TransferCategoryService transferCategoryService;
    private final com.example.ht.ocr.service.TransferOcrProcessingService transferOcrProcessingService;
    private final ProductSpecMapper productSpecMapper;
    private final UserMapper userMapper;
    private final ProductService productService;
    private final ProductTransferProcessor productTransferProcessor;
    private final CustomerTagMemberMapper customerTagMemberMapper;
    private final ProductPriceService productPriceService;
    private final ShopSyncTransactionRunner shopSyncTransactionRunner;
    private final com.example.ht.product.change.ShopSyncConfirmationResult confirmationResult;
    private final ApplicationEventPublisher eventPublisher;
    private final com.example.ht.imagesearch.service.ImageSearchProductRebuildTaskService imageSearchProductRebuildTaskService;
    private final SqlSessionTemplate sqlSessionTemplate;
    private final SystemConfigService systemConfigService;

    /**
     * 商品 ES 文档写入服务（2026-10-26 新增）。
     *
     * <p>自动转存的新商品落库后必须补写 ES：相册列表接口已统一改为只读 ES，
     * 本地又没有 Canal 做 MySQL→ES 的兜底同步，不写就会出现「转存成功但相册看不到」。
     * 具体原因与失败策略见 {@link #syncTransferredProductToEs(Product)} 的注释。</p>
     */
    private final ProductEsService productEsService;

    /**
     * 商品文档索引服务（搜图链路的唯一入口）。
     *
     * <p>自动转存（店铺同步）也是「直接 productMapper.insert 建商品」的链路：
     * 它既不走 ProductServiceImpl 的建索引逻辑，原有的
     * {@code imageSearchProductRebuildTaskService.enqueue(...)} 又受
     * {@code image-search.product-rebuild-task-enabled}（默认 false）控制，未开启时是空操作。
     * 结果就是 source_type=4 的商品在 {@code sys_product_doc_index} 里一行都没有，
     * 搜图链路（索引行 → image_search_sync_task → image_search_image_fact → ES → Qdrant）
     * 完全看不到它。因此在事务提交后直接补一次索引行，不依赖上述开关。</p>
     */
    private final ProductDocIndexService productDocIndexService;

    @Override
    public List<ShopSyncRuleDTO> getUserSyncRules(Long userId) {
        LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ShopSyncRule::getUserId, userId)
                .orderByDesc(ShopSyncRule::getUpdateTime);

        List<ShopSyncRule> rules = syncRuleMapper.selectList(queryWrapper);

        return rules.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public ShopSyncRuleDTO getShopSyncRule(Long userId, Long sourceShopId) {
        LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ShopSyncRule::getUserId, userId)
                .eq(ShopSyncRule::getSourceShopId, sourceShopId);

        ShopSyncRule rule = syncRuleMapper.selectOne(queryWrapper);
        if (rule == null) {
            return null;
        }

        return convertToDTO(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveOrUpdateSyncRule(Long userId, ShopSyncRuleDTO ruleDTO) {
        try {
            // 验证源店铺是否存在
            User sourceShopUser = userMapper.selectById(ruleDTO.getSourceShopId());
            if (sourceShopUser == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "源店铺不存在");
            }

            // 检查是否在设置自己的店铺
            if (userId.equals(ruleDTO.getSourceShopId())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "不能同步自己的店铺");
            }

            // 查找现有规则
            LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ShopSyncRule::getUserId, userId)
                    .eq(ShopSyncRule::getSourceShopId, ruleDTO.getSourceShopId());

            ShopSyncRule existingRule = syncRuleMapper.selectOne(queryWrapper);

            ShopSyncRule rule;
            if (existingRule != null) {
                // 更新现有规则
                rule = existingRule;
                updateRuleFromDTO(rule, ruleDTO);
            } else {
                // 创建新规则
                rule = new ShopSyncRule();
                rule.setUserId(userId);
                rule.setSourceShopId(ruleDTO.getSourceShopId());
                rule.setSourceShopName(sourceShopUser.getNickname());
                updateRuleFromDTO(rule, ruleDTO);
                rule.setSyncStatus(1); // 默认启用
                rule.setCreateTime(LocalDateTime.now());
            }

            rule.setUpdateTime(LocalDateTime.now());

            if (existingRule != null) {
                syncRuleMapper.updateById(rule);
            } else {
                syncRuleMapper.insert(rule);
            }

            log.info("保存同步规则成功 - 用户ID: {}, 源店铺ID: {}, 规则ID: {}",
                    userId, ruleDTO.getSourceShopId(), rule.getId());

            return rule.getId();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("保存同步规则失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "保存同步规则失败: " + e.getMessage());
        }
    }

    @Override
    public boolean deleteSyncRule(Long userId, Long ruleId) {
        try {
            ShopSyncRule rule = syncRuleMapper.selectById(ruleId);
            if (rule == null || !rule.getUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "规则不存在或无权限删除");
            }

            int result = syncRuleMapper.deleteById(ruleId);
            return result > 0;

        } catch (Exception e) {
            log.error("删除同步规则失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "删除失败");
        }
    }

    @Override
    public boolean toggleSyncRuleStatus(Long userId, Long ruleId, Boolean enabled) {
        try {
            ShopSyncRule rule = syncRuleMapper.selectById(ruleId);
            if (rule == null || !rule.getUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "规则不存在或无权限操作");
            }

            rule.setSyncStatus(enabled ? 1 : 0);
            rule.setUpdateTime(LocalDateTime.now());

            int result = syncRuleMapper.updateById(rule);
            return result > 0;

        } catch (Exception e) {
            log.error("切换同步规则状态失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "操作失败");
        }
    }

    @Override
    public Map<String, Object> getSyncLogs(Long userId, Integer page, Integer size,
                                           Integer syncType, Integer status,
                                           String startDate, String endDate) {
        try {
            Page<ShopSyncLog> pageParam = new Page<>(page, size);

            LambdaQueryWrapper<ShopSyncLog> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.inSql(ShopSyncLog::getRuleId,
                    "SELECT id FROM shop_sync_rule WHERE user_id = " + userId);

            if (syncType != null) {
                queryWrapper.eq(ShopSyncLog::getSyncType, syncType);
            }
            if (status != null) {
                queryWrapper.eq(ShopSyncLog::getStatus, status);
            }
            if (startDate != null) {
                queryWrapper.ge(ShopSyncLog::getCreateTime, startDate);
            }
            if (endDate != null) {
                queryWrapper.le(ShopSyncLog::getCreateTime, endDate);
            }

            queryWrapper.orderByDesc(ShopSyncLog::getCreateTime);

            Page<ShopSyncLog> result = syncLogMapper.selectPage(pageParam, queryWrapper);

            Map<String, Object> response = new HashMap<>();
            response.put("items", result.getRecords());
            response.put("total", result.getTotal());
            response.put("page", page);
            response.put("size", size);

            return response;

        } catch (Exception e) {
            log.error("获取同步日志失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "获取日志失败");
        }
    }

    @Override
    public boolean confirmSyncOperation(Long userId, Long logId, Boolean confirm) {
        return confirmationResult.locked(logId, () -> confirmLocked(userId, logId, confirm));
    }

    private boolean confirmLocked(Long userId, Long logId, Boolean confirm) {
        try {
            ShopSyncLog syncLog = syncLogMapper.selectById(logId);
            if (syncLog == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "日志不存在");
            }

            // 验证权限
            ShopSyncRule rule = syncRuleMapper.selectById(syncLog.getRuleId());
            if (rule == null || !rule.getUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "无权限操作");
            }

            if (!Integer.valueOf(4).equals(syncLog.getStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该同步确认已处理或正在处理");
            }
            if (!Integer.valueOf(1).equals(rule.getSyncStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同步规则已停用");
            }
            if (confirm) {
                syncLog.setConfirmStatus(1);
                syncLog.setConfirmTime(LocalDateTime.now());
                syncLog.setStatus(1);
                syncLog.setErrorMsg(null);

                try {
                    if (syncLog.getSyncType() == 1) { // 上新同步
                        Product sourceProduct = productMapper.selectById(syncLog.getSourceProductId());
                        if (sourceProduct != null && sourceListContainsShopId(sourceProduct.getSourceList(), rule.getUserId())) {
                            throw new BusinessException(ErrorCode.BAD_REQUEST, "检测到回流闭环，已阻止同步");
                        }
                        executeSyncOperation(syncLog, rule);
                    } else if (syncLog.getSyncType() == 3) { // 下架同步
                        shopSyncTransactionRunner.run(() -> {
                            boolean changed = executeUnpublishOperation(syncLog, rule);
                            syncLog.setStatus(changed ? 2 : 5);
                            if (!changed) syncLog.setErrorMsg("目标商品已不存在，无需删除");
                            syncLog.setCompleteTime(LocalDateTime.now());
                            syncLogMapper.updateById(syncLog);
                            confirmationResult.complete(syncLog);
                        });
                    } else {
                        throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的同步确认类型");
                    }
                } catch (Exception e) {
                    syncLog.setStatus(3);
                    syncLog.setErrorMsg(e.getMessage());
                    syncLog.setCompleteTime(LocalDateTime.now());
                    shopSyncTransactionRunner.run(() -> {
                        syncLogMapper.updateById(syncLog);
                        confirmationResult.complete(syncLog);
                    });
                }

            } else {
                syncLog.setConfirmStatus(2);
                syncLog.setConfirmTime(LocalDateTime.now());
                syncLog.setStatus(3);
                syncLog.setErrorMsg("用户已拒绝");
            }

            if (!confirm) {
                syncLog.setCompleteTime(LocalDateTime.now());
                shopSyncTransactionRunner.run(() -> {
                    syncLogMapper.updateById(syncLog);
                    confirmationResult.complete(syncLog);
                });
            }

            return true;

        } catch (Exception e) {
            log.error("确认同步操作失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "确认失败");
        }
    }

    @Override
    public Boolean triggerSyncCheck(Long userId, Long sourceShopId) {
        try {
            log.info("[手动触发同步检查] 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);

            // 直接查询数据库获取规则实体
            LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ShopSyncRule::getUserId, userId)
                    .eq(ShopSyncRule::getSourceShopId, sourceShopId);

            ShopSyncRule rule = syncRuleMapper.selectOne(queryWrapper);

            if (rule == null) {
                log.warn("[手动触发同步检查] 未找到同步规则 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);
                return false;
            }

            // 检查是否启用上新同步
            if (!Boolean.TRUE.equals(rule.getEnableNewProductSync())) {
                log.warn("[手动触发同步检查] 上新同步未启用 - 规则ID: {}", rule.getId());
                return false;
            }

            // 检查同步状态
            if (rule.getSyncStatus() != 1) {
                log.warn("[手动触发同步检查] 同步规则已停用 - 规则ID: {}", rule.getId());
                return false;
            }

            log.info("[手动触发同步检查] 开始执行同步 - 规则ID: {}, 用户ID: {}, 源店铺ID: {}",
                    rule.getId(), userId, sourceShopId);

            // 执行同步检查
            checkAndSyncNewProducts(userId, sourceShopId, rule, null);

            log.info("[手动触发同步检查] 完成 - 规则ID: {}", rule.getId());
            return true;

        } catch (BusinessException e) {
            log.error("[手动触发同步检查] 业务异常 - 用户ID: {}, 源店铺ID: {}, 错误: {}",
                    userId, sourceShopId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("[手动触发同步检查] 系统异常 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "触发同步检查失败");
        }
    }

    /**
     * 新商品发布后的「自动转存」入口（由 {@code ShopSyncOnProductCreatedListener} 在商品主事务
     * 提交后异步调用，见 {@code ProductCreatedEvent}）。
     *
     * <p><b>历史与本次恢复（2026-10-26）</b>：本方法此前的实现被整段注释，配套的定时任务
     * {@code autoSyncScheduledTask} 也停用了（注释给出的原因是「商品自动同步已迁移到
     * gitee.com/wwyxc/synchronize-products」）。但该独立服务在本地/测试环境并未部署，
     * 实际后果是：即便 {@code shop_sync_rule} 里的「上新同步」开关全部配置正确，
     * 源店铺发布新商品后也永远不会生成转存商品，订阅方相册里什么都看不到（已实测：
     * shop_sync_log 零记录、订阅方名下无 source_type=4 的商品）。
     * 为了让「没有独立服务」的部署形态也能实现自动转存，这里恢复原有实现。</p>
     *
     * <p><b>为什么恢复是安全的</b>：</p>
     * <ul>
     *   <li><b>幂等</b>：{@link #syncSingleNewProduct} 会先按 ruleId + sourceProductId 查
     *       {@code shop_sync_log}（status=1/2/4），命中即跳过，重复发布或事件重投不会重复建商品；</li>
     *   <li><b>回流保护</b>：{@link #syncSingleNewProduct} 用 {@code sourceListContainsShopId}
     *       检测 A→B→A 的转存闭环，命中写 skip 日志；</li>
     *   <li><b>范围收敛</b>：只处理已发布（status=1）的商品，且只处理
     *       {@code syncStatus=1 且 enableNewProductSync=true} 的规则，并跳过「自己转自己」。</li>
     * </ul>
     *
     * <p><b>何时需要再次关掉</b>：将来若真正部署了 {@code synchronize-products} 独立服务，
     * 必须停用本方法或该服务其中之一，避免两边各转一次（日志去重能兜住重复建商品，
     * 但会产生无意义的重复扫描）。</p>
     *
     * <p><b>副作用</b>：本方法运行在 @Async 线程池中，异常只记录日志，不影响源店铺的发布主流程。</p>
     *
     * @param sourceShopId    源店铺的用户 ID（即发布该商品的账号）
     * @param sourceProductId 源商品 ID
     */
    @Override
    public void triggerNewProductSyncOnProductCreated(Long sourceShopId, Long sourceProductId) {
        if (sourceShopId == null || sourceProductId == null) {
            return;
        }
        try {
            Product sourceProduct = productMapper.selectById(sourceProductId);
            if (sourceProduct == null) {
                return;
            }
            // 事件里的 sourceShopId 必须是该商品真正的作者，避免上游传错参数导致越权转存
            if (!Objects.equals(sourceProduct.getCreateUserId(), sourceShopId)) {
                return;
            }
            // 只有已发布商品才做自动转存；草稿（status=0）不处理
            if (!Objects.equals(sourceProduct.getStatus(), 1)) {
                return;
            }

            LambdaQueryWrapper<ShopSyncRule> ruleQuery = new LambdaQueryWrapper<>();
            ruleQuery.eq(ShopSyncRule::getSourceShopId, sourceShopId)
                    .eq(ShopSyncRule::getSyncStatus, 1)
                    .eq(ShopSyncRule::getEnableNewProductSync, true);
            List<ShopSyncRule> rules = syncRuleMapper.selectList(ruleQuery);
            if (rules == null || rules.isEmpty()) {
                return;
            }

            for (ShopSyncRule rule : rules) {
                if (rule == null || rule.getId() == null) {
                    continue;
                }
                // 自己订阅自己的店铺没有意义，直接跳过
                if (Objects.equals(rule.getUserId(), sourceShopId)) {
                    continue;
                }
                syncSingleNewProduct(rule, sourceProduct);
            }
        } catch (Exception e) {
            log.error("[自动转存-事件触发] 处理失败 - sourceShopId={}, productId={}", sourceShopId, sourceProductId, e);
        }
    }

    private void syncSingleNewProduct(ShopSyncRule rule, Product sourceProduct) {
        if (rule == null || sourceProduct == null || sourceProduct.getId() == null) {
            return;
        }
        try {
            LambdaQueryWrapper<ShopSyncLog> logQuery = new LambdaQueryWrapper<>();
            logQuery.eq(ShopSyncLog::getRuleId, rule.getId())
                    .eq(ShopSyncLog::getSourceProductId, sourceProduct.getId())
                    .in(ShopSyncLog::getStatus, Arrays.asList(1, 2, 4));
            Long count = syncLogMapper.selectCount(logQuery);
            if (count != null && count > 0) {
                return;
            }

            if (sourceListContainsShopId(sourceProduct.getSourceList(), rule.getUserId())) {
                createSkipLog(rule.getId(), sourceProduct.getId(), sourceProduct.getName(), "检测到回流闭环，已跳过同步");
                return;
            }

            ShopSyncLog syncLog = new ShopSyncLog();
            syncLog.setRuleId(rule.getId());
            syncLog.setSyncType(1);
            syncLog.setSourceProductId(sourceProduct.getId());
            syncLog.setProductName(sourceProduct.getName());
            syncLog.setCreateTime(LocalDateTime.now());

//            if (Boolean.TRUE.equals(rule.getSyncConfirmRequired())) {
//                syncLog.setStatus(4);
//                syncLog.setConfirmStatus(0);
//            } else {
                syncLog.setStatus(1);
                executeSyncOperation(syncLog, rule);
//            }

        } catch (Exception e) {
            log.error("[自动转存-事件触发] 单商品处理失败 - ruleId={}, sourceProductId={}", rule.getId(), sourceProduct.getId(), e);
            createErrorLog(rule.getId(), sourceProduct.getId(), sourceProduct.getName(), "同步失败: " + e.getMessage());
        }
    }

    /**
     * 已弃用 
     * 商品自动同步迁移到
     * https://gitee.com/wwyxc/synchronize-products.git
     * 
     * 定时任务：每1分钟检查一次同步规则
     */
    // @Scheduled(fixedDelay = 60000) // 1分钟
    public void autoSyncScheduledTask() {
        log.info("[自动同步] 开始执行定时同步检查");

        try {
            // 获取所有启用的同步规则
            LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ShopSyncRule::getSyncStatus, 1)
                    .and(w -> w.eq(ShopSyncRule::getEnableNewProductSync, true)
                            .or().eq(ShopSyncRule::getEnableAutoUpdate, true)
                            .or().eq(ShopSyncRule::getEnableDeleteSync, true));

            List<ShopSyncRule> rules = syncRuleMapper.selectList(queryWrapper);

            LocalDateTime newLastSyncTime = LocalDateTime.now();
            for (ShopSyncRule rule : rules) {
                try {
                    if (Boolean.TRUE.equals(rule.getEnableNewProductSync())) {
                        checkAndSyncNewProducts(rule.getUserId(), rule.getSourceShopId(), rule, newLastSyncTime);
                    }
                    if (Boolean.TRUE.equals(rule.getEnableAutoUpdate()) && 
                        StrUtil.isNotBlank(rule.getAutoUpdateConfig()) && 
                        !"{}".equals(rule.getAutoUpdateConfig())
                    ) {
                        checkAndSyncUpdatedProducts(rule, newLastSyncTime);
                    }
                    if (Boolean.TRUE.equals(rule.getEnableDeleteSync())) {
                        checkAndSyncUnpublishedProducts(rule, newLastSyncTime);
                    }

                    // 更新最后同步时间
                    rule.setLastSyncTime(newLastSyncTime);
                    syncRuleMapper.updateById(rule);
                } catch (Exception e) {
                    log.error("[自动同步] 处理规则失败 - 规则ID: {}", rule.getId(), e);
                }
            }

            log.info("[自动同步] 定时同步检查完成，处理规则数: {}", rules.size());

        } catch (Exception e) {
            log.error("[自动同步] 定时任务执行失败", e);
        }
    }

    /**
     * 检查并同步新商品
     */
    /**
 * 检查并同步源店铺的新商品，按批次查询自上次同步时间以来新增的已发布商品并进行同步处理
 * @param userId 用户ID
 * @param sourceShopId 源店铺ID
 * @param rule 店铺同步规则，包含上次同步时间及同步配置信息
 * @param endTime 同步截止时间 防止重复处理
 * @throws Exception 同步过程中发生异常时抛出
 */
private void checkAndSyncNewProducts(Long userId, Long sourceShopId, ShopSyncRule rule, LocalDateTime endTime) {
        try {
            // 获取源店铺的最新商品（比如最近24小时内发布的）
            LocalDateTime lastSyncTime = rule.getLastSyncTime();
            LocalDateTime createTime = rule.getCreateTime();
            LocalDateTime startTime = lastSyncTime;
            if (startTime == null) {
                if (createTime != null) {
                    startTime = createTime;
                } else {
                    startTime = LocalDateTime.now().minusHours(3);  
                }
            }

            int totalProcessed = 0;

            // 游标分页：使用 (rela_create_time, id) 作为游标，避免 OFFSET 深度分页性能问题
            LocalDateTime cursorTime = startTime;
            Long cursorId = 0L;

            log.info("[自动同步] 开始分批查询新商品 - 用户ID: {}, 源店铺ID: {}, 起始时间: {}",
                    userId, sourceShopId, startTime);

            while (true) {

                // 游标分页查询：WHERE (rela_create_time > cursorTime) OR (rela_create_time = cursorTime AND id > cursorId)
                LambdaQueryWrapper<Product> productQuery = new LambdaQueryWrapper<>();
                {
                    final LocalDateTime finalCursorTime = cursorTime;
                    final Long finalCursorId = cursorId;
                    productQuery.select(Product::getId, Product::getName, Product::getSourceList, Product::getRelaCreateTime)
                            .eq(Product::getCreateUserId, sourceShopId)
                            .eq(Product::getStatus, 1) // 已发布的商品
                            .eq(Product::getDeleted, 0)
                            .and(w -> w.gt(Product::getRelaCreateTime, finalCursorTime)
                                       .or(q -> q.eq(Product::getRelaCreateTime, finalCursorTime).gt(Product::getId, finalCursorId)))
                            .orderByAsc(Product::getRelaCreateTime, Product::getId)
                            .last("LIMIT " + processBatchLimit);
                }

                if (endTime != null) {
                    productQuery.le(Product::getRelaCreateTime, endTime);
                }

                List<Product> batchProducts = productMapper.selectList(productQuery);

                if (batchProducts == null || batchProducts.isEmpty()) {
                    log.info("[自动同步] 本批次无数据，结束处理 - 已处理总数: {}", totalProcessed);
                    break;
                }

                log.info("[自动同步] 发现 {} 个新商品需要同步 - 游标时间: {}, 游标ID: {}, 累计处理数: {}",
                        batchProducts.size(), cursorTime, cursorId, totalProcessed);

                // 处理当前批次
                int processedCount = processProductBatch(batchProducts, rule);
                totalProcessed += processedCount;

                // 判断是否还有更多数据，同时更新游标
                if (batchProducts.size() < processBatchLimit) {
                    log.info("[自动同步] 本批次数据量小于批量大小，已是最后一批");
                    break;
                }

                // 更新游标到本批次最后一条记录
                Product lastProduct = batchProducts.get(batchProducts.size() - 1);
                cursorTime = lastProduct.getRelaCreateTime();
                cursorId = lastProduct.getId();

                //  从 SystemConfig 读取 性能配置 high/medium/low
                String performanceLevel = systemConfigService.getConfigValueByKey("auto_sync_performance_level");
                
                // 等待  降低运行负载
                try {
                    int sleepLength = 200;

                    if ("medium".equals(performanceLevel)) {
                        sleepLength = 600;
                    } else if ("low".equals(performanceLevel)) {
                        sleepLength = 1000;
                    }

                    Thread.sleep(sleepLength);
                } catch (InterruptedException ignored) {
                }
            }

            log.info("[自动同步] 新商品同步完成 - 用户ID: {}, 源店铺ID: {}, 总处理数: {}",
                    userId, sourceShopId, totalProcessed);

        } catch (Exception e) {
            log.error("[自动同步] 检查新商品失败", e);
            throw e;
        }
    }

    /**
     * 处理单个批次的商品同步
     * 
     * @param products 商品列表
     * @param rule 同步规则
     * @return 实际处理的商品数量
     */
    public int processProductBatch(List<Product> products, ShopSyncRule rule) {
        if (products == null || products.isEmpty()) return 0;
        int successCount = 0;
        List<ProductTransferProcessor.SourceUserMappingContext> mappings = new ArrayList<>();
        for (Product sourceProduct : products) {
            try {
                if (sourceListContainsShopId(sourceProduct.getSourceList(), rule.getUserId())) {
                    log.info("[自动同步] 检测到回流闭环，已跳过同步 - 商品ID: {}", sourceProduct.getId());
                    continue;
                }
                LambdaQueryWrapper<ShopSyncLog> query = new LambdaQueryWrapper<>();
                query.select(ShopSyncLog::getId).eq(ShopSyncLog::getRuleId, rule.getId())
                        .eq(ShopSyncLog::getSourceProductId, sourceProduct.getId())
                        .in(ShopSyncLog::getStatus, Arrays.asList(1, 2, 4)).last("LIMIT 1");
                if (syncLogMapper.selectOne(query) != null) {
                    log.info("[自动同步] 商品已同步过，跳过 - 商品ID: {}", sourceProduct.getId());
                    continue;
                }
                ShopSyncLog syncLog = new ShopSyncLog();
                syncLog.setRuleId(rule.getId()); syncLog.setSyncType(1);
                syncLog.setSourceProductId(sourceProduct.getId()); syncLog.setProductName(sourceProduct.getName());
                syncLog.setCreateTime(LocalDateTime.now()); syncLog.setStatus(1);
                Product target = executeSyncOperation(syncLog, rule);
                mappings.add(new ProductTransferProcessor.SourceUserMappingContext(
                        target.getId(), target.getCreateUserId(), sourceProduct.getCreateUserId()));
                successCount++;
            } catch (Exception error) {
                log.error("[自动同步] 处理单个商品失败 - 商品ID: {}", sourceProduct.getId(), error);
                createErrorLog(rule.getId(), sourceProduct.getId(), sourceProduct.getName(), "同步失败: " + error.getMessage());
            }
        }
        try {
            productTransferProcessor.saveSourceUserMappings(mappings);
            log.info("[自动同步] 批量保存商品来源用户映射完成 - size={}", mappings.size());
        }
        catch (Exception error) { log.error("[自动同步] 批量保存商品来源用户映射失败", error); }
        log.info("[自动同步] 批量处理完成 - 成功数量: {}", successCount);
        return successCount;
    }

    /**
     * 执行同步操作
     * @return 新商品对象
     */
    private Product executeSyncOperation(ShopSyncLog syncLog, ShopSyncRule rule) {
        try {
            Product sourceProduct = productMapper.selectById(syncLog.getSourceProductId());
            if (sourceProduct == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "源商品不存在");
            }

            if (sourceListContainsShopId(sourceProduct.getSourceList(), rule.getUserId())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "检测到回流闭环，已阻止同步");
            }

            // 创建新商品对象
            Product newProduct = new Product();
            // 复制基本信息
            BeanUtils.copyProperties(sourceProduct, newProduct,
                    "id", "createUserId", "createTime", "updateTime", "price", "priceNum", "price1", "price1Num", "price2", "price2Num", "price3", "price3Num", "price4", "price4Num");

            LocalDateTime now = LocalDateTime.now();

            // 重置关键字段
            newProduct.setId(null);
            newProduct.setCreateUserId(rule.getUserId());
            newProduct.setRelaCreateTime(now);
            newProduct.setCreateTime(now);
            newProduct.setUpdateTime(now);
            newProduct.setStatus(1); // 上架状态

            // 应用价格策略
            applyPriceStrategy(newProduct, rule, sourceProduct);

            // 应用可见性策略
            applyVisibilityStrategy(newProduct, rule, sourceProduct);

            // 应用规格策略
            applySpecStrategy(newProduct, sourceProduct, rule);

            // 应用文案替换规则
            applyNameStrategy(newProduct.getName(), newProduct, rule);
            applyDescriptionStrategy(newProduct.getDescription(), newProduct, rule);

            newProduct.setSourceList(mergeSourceList(sourceProduct.getSourceList(), rule.getSourceShopId(), sourceProduct.getId()));
            newProduct.setSourceType(4);
            newProduct.setSourceProductId(String.valueOf(sourceProduct.getId()));
            // 【2026-10-29 新增｜主图优先图片】自动同步是整行复制（BeanUtils.copyProperties），
            // 源商品的 mainImage/mainImageDocId 会原样带过来。若源商品图库是"视频 + 图片"混排、
            // 主图仍指向视频（历史数据，或同步发生在本轮修复之前），复制件就会表现为
            // "列表缩略图显示视频、图片显示不出来/识别不到"。
            // 这里在落库前按统一口径纠正：只要有图片就把主图改成第一张图片；纯内存操作，无 IO。
            com.example.ht.util.ProductMediaSupport.preferImageMain(newProduct);

            // 网络识别在任何商品/规格写入之前完成；事务只覆盖单商品落库。
            com.example.ht.ocr.service.TransferOcrProcessingService.PreparedOcr prepared =
                    transferOcrProcessingService.prepare(sourceProduct, newProduct, rule.getUserId(), true, true);
            // 2026-10-26 变更：事务内只负责落库，返回值先接住，ES 写入放到事务提交之后。
            // 原因：若在事务内写 ES，事务随后回滚的话，ES 里会留下一个库里并不存在的商品文档，
            // 而列表接口只读 ES，页面上就会出现「幽灵商品」。
            Product createdProduct = shopSyncTransactionRunner.get(() -> {
                applyCategoryStrategy(newProduct, sourceProduct, rule);
                if (productMapper.insert(newProduct) != 1) throw new IllegalStateException("转存商品保存失败");
                // 来源用户映射改为 processProductBatch 批量 Upsert，此处不再单条写入
                eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                        rule.getUserId(), newProduct.getId(), 1L, 1L, true));

                productTransferProcessor.copyProductSpecsWithRules(
                        sourceProduct.getId(),
                        newProduct.getId(),
                        buildSpecTransferContext(rule)
                );

                imageSearchProductRebuildTaskService.enqueue(newProduct.getId());
                // eventPublisher.publishEvent(new ProductCreatedEvent(newProduct.getId(), rule.getUserId()));

                transferOcrProcessingService.applyPrepared(sourceProduct, newProduct, rule.getUserId(), "auto_transfer", prepared);
                if (productMapper.update(newProduct, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Product>()
                        .eq(Product::getId,newProduct.getId())
                        .set(newProduct.getMainImage()==null,Product::getMainImage,null)
                        .set(newProduct.getMainImageDocId()==null,Product::getMainImageDocId,null)) != 1) throw new IllegalStateException("转存OCR结果保存失败");

                // 更新日志
                syncLog.setNewProductId(newProduct.getId());

                Map<String, Object> syncResult = new HashMap<>();
                syncResult.put("newProductId", newProduct.getId());
                syncResult.put("newProductName", newProduct.getName());
                syncResult.put("newPrice", newProduct.getPrice());
                syncLog.setSyncResult(JSONUtil.toJsonStr(syncResult));
                saveSuccessLog(syncLog);

                log.info("[自动同步] 同步成功 - 原商品ID: {}, 新商品ID: {}",
                        sourceProduct.getId(), newProduct.getId());

                return newProduct;
            });
            // 2026-10-26 新增：事务已提交，把转存产物补写进 ES。
            // 不做这一步的后果是「转存成功但相册看不到」，详见 syncTransferredProductToEs 的注释。
            syncTransferredProductToEs(createdProduct);
            // 2026-11-02 新增：事务已提交，补写商品文档索引（搜图链路入口）。
            // 与上面的 ES 补写同一个位置、同一条理由：自动转存的产物此前只进了 sys_product，
            // sys_product_doc_index 里没有行，管理端「商品图片明细」和向量库都查不到它。
            fillMissingProductDocIndex(createdProduct);
            return createdProduct;
        } catch (Exception e) {
            log.error("[自动同步] 执行同步操作失败", e);
            throw e;
        }
    }

    /**
     * 把自动转存生成的新商品写入 ES 商品索引（2026-10-26 新增）。
     *
     * <p><b>为什么必须有这一步</b>：相册列表接口 {@code GET /product/user/{userId}} 现已统一
     * 改为只读 ES（MySQL 降级逻辑按需求被注释停用，见
     * {@code ProductServiceImpl#getNewProductsWithEs}）。线上/测试环境靠 Canal 把 MySQL 变更
     * 异步同步进 ES，但本地没有 Canal（application-local.yml 里 {@code canal.enabled=false}），
     * 本地也关掉了商品索引重建队列（{@code product-rebuild-task-enabled=false}，
     * 因此上面那行 {@code imageSearchProductRebuildTaskService.enqueue(...)} 实际是空操作）。
     * 实测结论：转存产物在 sys_product 里完全正常（status=1、source_type=4、图片齐全），
     * 但 ES 查不到对应文档，相册里就是不显示。手动发布会走
     * {@code ProductServiceImpl#syncProductToEsAfterCommit} 写 ES，自动转存这条链路此前缺了
     * 同样的动作，这里补齐，使两条链路口径一致。</p>
     *
     * <p><b>为什么重新读库</b>：事务内最后那次 {@code productMapper.update(...)} 会按条件把
     * mainImage / mainImageDocId 置空（OCR 结果回填），内存里的 newProduct 未必反映最终值，
     * 因此按 id 重新查一次，保证写进 ES 的文档与库中数据一致
     * （与 {@code ProductServiceImpl#syncProductToEs} 同口径）。</p>
     *
     * <p><b>失败策略</b>：ES 写入异常只记录日志、不向上抛出。此时商品已成功落库，
     * 抛出异常会让调用方误判为「转存失败」并写错误日志；漏写的文档可通过
     * {@code POST /product/es-sync/sync-by-user/{userId}} 或全量 {@code /product/es-sync/sync-all}
     * 补齐，不会丢数据。</p>
     *
     * @param product 事务内创建的新商品；为 null 或没有 id 时直接返回
     */
    private void syncTransferredProductToEs(Product product) {
        if (product == null || product.getId() == null) {
            return;
        }
        try {
            Product latest = productMapper.selectById(product.getId());
            if (latest == null) {
                log.warn("[自动同步] 转存商品写ES跳过：库中查不到该商品 - productId={}", product.getId());
                return;
            }
            productEsService.syncProduct(latest);
            log.info("[自动同步] 转存商品已写入ES - productId={}, ownerId={}",
                    latest.getId(), latest.getCreateUserId());
        } catch (Exception e) {
            log.error("[自动同步] 转存商品写入ES失败（不影响转存结果，可用 es-sync 接口补齐） - productId={}",
                    product.getId(), e);
        }
    }

    /**
     * 事务提交后补写"自动转存"新商品的文档索引行（搜图链路入口）。
     *
     * <p><b>为什么需要</b>：自动转存走 {@code productMapper.insert} 直接建商品，不经
     * {@link ProductServiceImpl} 的 {@code rebuildProductDocIndexAfterCommit}；而本类原有的
     * {@code imageSearchProductRebuildTaskService.enqueue(...)} 受
     * {@code image-search.product-rebuild-task-enabled}（默认 false）控制，未开启时直接 return。
     * 于是 source_type=4 的商品在 {@code sys_product_doc_index} 里没有任何索引行：
     * 索引行 → image_search_sync_task → image_search_image_fact → ES search_stat → Qdrant
     * 整条链路都看不到它（本地实测 8 个 source_type=4 商品索引行为 0，管理端明细也查不到）。</p>
     *
     * <p><b>为什么用 fillMissingByProduct</b>：只补不删，规避 {@code sys_product} 两代商品
     * 共用 id 空间时误删同号旧代索引行的风险；该方法内部会顺带投递向量同步任务。
     * 与 {@code product-rebuild-task-enabled=true} 时的"删了重建"链路并不冲突：
     * 这里只保证"先有索引行、能进队列"，重复执行幂等。</p>
     *
     * <p><b>执行时机</b>：调用点位于 {@code shopSyncTransactionRunner} 提交之后；若外层仍有事务
     * （例如被更大的事务包住），这里会挂到 afterCommit，避免索引写入混进商品事务造成交叉锁，
     * 也避免外层回滚后留下孤立的索引行。</p>
     *
     * <p><b>失败策略</b>：只记日志、不抛异常。商品已经转存成功，索引补写失败最多是这批图片
     * 暂时不进搜图，可后续由 {@code ProductDocIndexGapSweeper}（开启时）或人工补数兜底；
     * 绝不能因为索引问题把自动转存标记成失败。</p>
     *
     * @param product 事务内创建的新商品；为 null 或没有 id 时直接返回
     */
    private void fillMissingProductDocIndex(Product product) {
        if (product == null || product.getId() == null) {
            return;
        }
        Long productId = product.getId();
        Runnable task = () -> {
            try {
                // 重新读库：事务内最后一次 update 会按条件把 mainImage / mainImageDocId 置空（OCR 回填），
                // 索引行必须按最终落库数据生成，否则会把已清空的图重新建进索引。
                Product latest = productMapper.selectById(productId);
                if (latest == null) {
                    return;
                }
                int rows = productDocIndexService.fillMissingByProduct(latest);
                if (rows > 0) {
                    log.info("[自动同步] 已补齐商品文档索引 - productId={}, 新增索引行={}, status={}",
                            productId, rows, latest.getStatus());
                }
            } catch (Exception e) {
                log.error("[自动同步] 补写商品文档索引失败（不影响转存结果） - productId={}", productId, e);
            }
        };
        // 外层还有事务时挂到 afterCommit；正常路径（runner 已提交）会直接执行。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        task.run();
    }

    private TransferContext buildSpecTransferContext(ShopSyncRule rule) {
        TransferContext context = new TransferContext();
        if (rule == null) {
            return context;
        }
        context.setUserId(rule.getUserId());
        context.setMultiPriceRules(rule.getMultiPriceRules());

        Map<String, Object> priceRules = new HashMap<>();
        if (rule.getPriceMarkupType() != null) {
            priceRules.put("markupType", rule.getPriceMarkupType());
        }
        if (rule.getPriceMarkupValue() != null) {
            priceRules.put("markupValue", rule.getPriceMarkupValue());
            if (rule.getPriceMarkupValue().compareTo(BigDecimal.ZERO) < 0) {
                priceRules.put("priceMethod", "subtract");
                priceRules.put("markupValue", rule.getPriceMarkupValue().abs());
            }
        }
        if (rule.getUniformPriceValue() != null) {
            priceRules.put("uniformPrice", rule.getUniformPriceValue());
            priceRules.put("uniformPriceValue", rule.getUniformPriceValue());
        }
        if (rule.getRoundToTwoDecimal() != null) {
            priceRules.put("roundToTwoDecimal", rule.getRoundToTwoDecimal());
        }
        if (rule.getRemoveOriginalPrice() != null) {
            priceRules.put("removeOriginalPrice", rule.getRemoveOriginalPrice());
        }
        if (rule.getRemoveOfficialPrice() != null) {
            priceRules.put("removeOfficialPrice", rule.getRemoveOfficialPrice());
        }
        if (!priceRules.isEmpty()) {
            context.setPriceRules(priceRules);
        }

        Map<String, Object> otherConfig = new HashMap<>();
        otherConfig.put("copySpecs", true);
        otherConfig.put("syncOtherPricesToSalePrice", false);
        context.setOtherConfig(otherConfig);
        return context;
    }

    private void syncOtherPricesToSalePriceWithVisibility(Product targetProduct, Product sourceProduct, Long currentUserId) {
        if (targetProduct == null) {
            return;
        }
        String saleStr = targetProduct.getPrice();
        BigDecimal saleNum = targetProduct.getPriceNum();
        boolean hasSale = saleStr != null && !saleStr.trim().isEmpty();
        if (hasSale && (saleNum == null || saleNum.compareTo(BigDecimal.ZERO) == 0)) {
            saleNum = calculateNumericPrice(saleStr);
            targetProduct.setPriceNum(saleNum);
        }

        boolean keepPrice1 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice1Type(), sourceProduct.getPrice1Users(), currentUserId);
        boolean keepPrice2 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice2Type(), sourceProduct.getPrice2Users(), currentUserId);
        boolean keepPrice3 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice3Type(), sourceProduct.getPrice3Users(), currentUserId);
        boolean keepPrice4 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice4Type(), sourceProduct.getPrice4Users(), currentUserId);

        if (!keepPrice1) {
            if (!hasSale) {
                targetProduct.setPrice1("");
                targetProduct.setPrice1Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice1(saleStr);
                targetProduct.setPrice1Num(saleNum);
            }
        }
        if (!keepPrice2) {
            if (!hasSale) {
                targetProduct.setPrice2("");
                targetProduct.setPrice2Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice2(saleStr);
                targetProduct.setPrice2Num(saleNum);
            }
        }
        if (!keepPrice3) {
            if (!hasSale) {
                targetProduct.setPrice3("");
                targetProduct.setPrice3Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice3(saleStr);
                targetProduct.setPrice3Num(saleNum);
            }
        }
        if (!keepPrice4) {
            if (!hasSale) {
                targetProduct.setPrice4("");
                targetProduct.setPrice4Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice4(saleStr);
                targetProduct.setPrice4Num(saleNum);
            }
        }

        if (keepPrice1 && sourceProduct != null && (targetProduct.getPrice1() == null || targetProduct.getPrice1().trim().isEmpty())) {
            targetProduct.setPrice1(sourceProduct.getPrice1());
            targetProduct.setPrice1Num(sourceProduct.getPrice1Num());
        }
        if (keepPrice2 && sourceProduct != null && (targetProduct.getPrice2() == null || targetProduct.getPrice2().trim().isEmpty())) {
            targetProduct.setPrice2(sourceProduct.getPrice2());
            targetProduct.setPrice2Num(sourceProduct.getPrice2Num());
        }
        if (keepPrice3 && sourceProduct != null && (targetProduct.getPrice3() == null || targetProduct.getPrice3().trim().isEmpty())) {
            targetProduct.setPrice3(sourceProduct.getPrice3());
            targetProduct.setPrice3Num(sourceProduct.getPrice3Num());
        }
        if (keepPrice4 && sourceProduct != null && (targetProduct.getPrice4() == null || targetProduct.getPrice4().trim().isEmpty())) {
            targetProduct.setPrice4(sourceProduct.getPrice4());
            targetProduct.setPrice4Num(sourceProduct.getPrice4Num());
        }
    }

    private boolean isPartialVisibleToUser(Integer priceType, String priceUsersJson, Long currentUserId) {
        if (currentUserId == null) {
            return false;
        }
        if (priceType == null || priceType != 3) {
            return false;
        }
        if (priceUsersJson == null || priceUsersJson.trim().isEmpty()) {
            return false;
        }
        try {
            List<Long> tagIds = JSONUtil.toList(priceUsersJson, Long.class);
            if (tagIds == null || tagIds.isEmpty()) {
                return false;
            }
            return customerTagMemberMapper.countCustomerInTags(currentUserId, tagIds) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查并同步已同步商品的改价/库存更新
     * 通过比较源商品 updateTime 与目标商品 updateTime 判断是否需要更新，避免重复同步。
     */
    private void saveSuccessLog(ShopSyncLog syncLog) {
        syncLog.setStatus(2);
        syncLog.setCompleteTime(LocalDateTime.now());
        int rows = syncLog.getId() == null ? syncLogMapper.insert(syncLog) : syncLogMapper.updateById(syncLog);
        if (rows != 1) throw new IllegalStateException("转存成功日志保存失败");
        // 2026-11-02 修复：只有「确认同步」流程（存在 shop_sync_item 待确认明细）才需要回写明细状态。
        // 源店铺上新事件 / 批量检查这两条自动转存路径只建 shop_sync_log、没有 item，
        // 之前无条件调用 complete() 会让 UPDATE 影响 0 行、抛「同步确认对应商品明细未保存」，
        // 结果连已经创建好的商品一起回滚 —— 自动转存彻底不生效（2026-10-28 引入确认机制后如此）。
        if (confirmationResult.hasItem(syncLog.getId())) {
            confirmationResult.complete(syncLog);
        }
    }

    /**
     * 检查并同步下架（将已同步商品下架）
     * 由于逻辑删除数据默认查询不可见，此处以“源商品 status!=1”作为下架触发条件。
     */
    private Map<Long, Long> getSyncedProductMapping(Long ruleId, List<Long> sourceProductIds) {
        if (ruleId == null || sourceProductIds == null || sourceProductIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Long> mapping = new HashMap<>();
        final int batchSize = 500;
        for (int i = 0; i < sourceProductIds.size(); i += batchSize) {
            List<Long> batch = sourceProductIds.subList(i, Math.min(i + batchSize, sourceProductIds.size()));
            LambdaQueryWrapper<ShopSyncLog> q = new LambdaQueryWrapper<>();
            q.select(ShopSyncLog::getSourceProductId, ShopSyncLog::getNewProductId)
                    .eq(ShopSyncLog::getRuleId, ruleId)
                    .eq(ShopSyncLog::getSyncType, 1)
                    .eq(ShopSyncLog::getStatus, 2)
                    .isNotNull(ShopSyncLog::getNewProductId)
                    .in(ShopSyncLog::getSourceProductId, batch);
            List<ShopSyncLog> logs = syncLogMapper.selectList(q);
            for (ShopSyncLog logItem : logs) {
                if (logItem.getSourceProductId() != null && logItem.getNewProductId() != null) {
                    mapping.put(logItem.getSourceProductId(), logItem.getNewProductId());
                }
            }
        }

        return mapping;
    }

    private boolean syncSpecAttributes(Product target, Product source, ShopSyncRule rule,
            boolean structure, boolean price, boolean stock, boolean weight) {
        return syncSpecAttributes(target, source, rule, structure, price, stock, weight, false);
    }

    private boolean syncSpecAttributes(Product target, Product source, ShopSyncRule rule,
            boolean structure, boolean price, boolean stock, boolean weight, boolean preview) {
        if (!structure && !price && !stock && !weight) return false;
        // Explicit structure sync still rebuilds persisted details, as before.
        if (preview && structure) return true;
        List<ProductSpec> sourceSpecs = productSpecMapper.selectByProductId(source.getId());
        List<ProductSpec> targetSpecs = productSpecMapper.selectByProductId(target.getId());
        if (sourceSpecs == null) sourceSpecs = Collections.emptyList();
        if (targetSpecs == null) targetSpecs = Collections.emptyList();
        Map<String, ProductSpec> existing = new HashMap<>();
        for (ProductSpec row : targetSpecs) existing.put(specIdentity(row), row);
        List<ProductSpec> updated = new ArrayList<>();
        boolean changed = structure;
        if (structure) {
            productSpecMapper.deleteByProductId(target.getId());
            // An explicit empty array clears persisted details under NOT_NULL updates.
            target.setSpecDetailList(sourceSpecs.isEmpty() ? "[]" : source.getSpecDetailList());
        }
        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule.getMultiPriceRules());
        for (ProductSpec sourceSpec : sourceSpecs) {
            ProductSpec old = existing.get(specIdentity(sourceSpec));
            if (!structure && old == null) continue;
            ProductSpec row = old;
            if (preview && old != null) {
                row = new ProductSpec();
                BeanUtils.copyProperties(old, row);
            }
            if (structure) {
                row = new ProductSpec();
                BeanUtils.copyProperties(sourceSpec, row, "id", "productId", "createTime", "updateTime");
                row.setProductId(target.getId()); row.setCreateTime(LocalDateTime.now());
                if (old != null) {
                    if (!price) copySpecPrices(old, row);
                    if (!stock) row.setStock(old.getStock());
                    if (!weight) row.setWeight(old.getWeight());
                }
            }
            String before = JSONUtil.toJsonStr(row);
            if (price || (structure && old == null)) applySpecPriceStrategy(row, sourceSpec, rule, multiPriceRule);
            if (stock) row.setStock(sourceSpec.getStock());
            if (weight) row.setWeight(sourceSpec.getWeight());
            if (structure || !before.equals(JSONUtil.toJsonStr(row))) {
                if (preview) return true;
                row.setUpdateTime(LocalDateTime.now());
                if (structure) {
                    if (productSpecMapper.insert(row) != 1) throw new IllegalStateException("规格新增失败");
                } else if (productSpecMapper.updateById(row) != 1) throw new IllegalStateException("规格更新失败");
                changed = true;
            }
            updated.add(row);
        }
        if (changed) {
            String details = updateSpecDetailListPrices(target.getSpecDetailList(), updated);
            if (details != null) target.setSpecDetailList(details);
        }
        return changed;
    }

    private String specIdentity(ProductSpec row) {
        return String.valueOf(row.getSpecValue()) + "||" + String.valueOf(row.getSubSpecValue());
    }

    private void copySpecPrices(ProductSpec source, ProductSpec target) {
        target.setPrice(source.getPrice()); target.setPrice1(source.getPrice1());
        target.setPrice2(source.getPrice2()); target.setPrice3(source.getPrice3()); target.setPrice4(source.getPrice4());
    }

    private void syncInventoryAndSpecs(Product target, Product source, ShopSyncRule rule) {
        if (target == null || target.getId() == null || source == null || source.getId() == null) {
            return;
        }
        target.setInventory(source.getInventory());
        target.setSpecList(source.getSpecList());
        target.setSpecDetailList(source.getSpecDetailList());

        productSpecMapper.deleteByProductId(target.getId());
        List<ProductSpec> sourceSpecs = productSpecMapper.selectByProductId(source.getId());
        if (sourceSpecs == null || sourceSpecs.isEmpty()) {
            return;
        }

        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule == null ? null : rule.getMultiPriceRules());

        List<ProductSpec> inserted = new ArrayList<>();
        for (ProductSpec sourceSpec : sourceSpecs) {
            ProductSpec newSpec = new ProductSpec();
            BeanUtils.copyProperties(sourceSpec, newSpec, "id", "productId", "createTime", "updateTime");
            newSpec.setId(null);
            newSpec.setProductId(target.getId());
            newSpec.setCreateTime(LocalDateTime.now());
            newSpec.setUpdateTime(LocalDateTime.now());

            if (Boolean.TRUE.equals(rule.getAutoUpdatePrice())) {
                applySpecPriceStrategy(newSpec, sourceSpec, rule, multiPriceRule);
            }

            productSpecMapper.insert(newSpec);
            inserted.add(newSpec);
        }

        String updated = updateSpecDetailListPrices(target.getSpecDetailList(), inserted);
        if (updated != null) {
            target.setSpecDetailList(updated);
        }
    }

    private String updateSpecDetailListPrices(String specDetailListJson, List<ProductSpec> insertedSpecs) {
        if (specDetailListJson == null || specDetailListJson.trim().isEmpty() || insertedSpecs == null || insertedSpecs.isEmpty()) {
            return null;
        }
        try {
            Map<String, ProductSpec> specMap = new HashMap<>();
            for (ProductSpec spec : insertedSpecs) {
                String key = (spec.getSpecValue() == null ? "" : spec.getSpecValue())
                        + "||" + (spec.getSubSpecValue() == null ? "" : spec.getSubSpecValue());
                specMap.put(key, spec);
            }

            List<ProductRequest.SpecDetailInfo> list = JSONUtil.toList(specDetailListJson, ProductRequest.SpecDetailInfo.class);
            if (list == null) {
                return null;
            }
            for (ProductRequest.SpecDetailInfo info : list) {
                if (info == null) continue;
                String key = (info.getSpecValue() == null ? "" : info.getSpecValue())
                        + "||" + (info.getSubSpecValue() == null ? "" : info.getSubSpecValue());
                ProductSpec spec = specMap.get(key);
                if (spec == null) continue;
                info.setPrice(spec.getPrice());
                info.setPrice1(spec.getPrice1());
                info.setPrice2(spec.getPrice2());
                info.setPrice3(spec.getPrice3());
                info.setPrice4(spec.getPrice4());
                info.setStock(spec.getStock());
                info.setWeight(spec.getWeight());
            }
            return JSONUtil.toJsonStr(list);
        } catch (Exception e) {
            return null;
        }
    }

    private void applySpecPriceStrategy(ProductSpec target, ProductSpec source, ShopSyncRule rule, MultiPriceRuleDTO multiPriceRule) {
        if (target == null || source == null || rule == null) {
            return;
        }

        if (multiPriceRule != null) {
            boolean applied = PriceRuleUtils.applyMultiPriceRuleToSpec(source, target, multiPriceRule);
            if (applied) {
                return;
            }
        }

        // 只处理主售价，保留源商品的好友可见价格(price1-4)不做加价
        target.setPrice(roundPrice(applyMarkup(source.getPrice(), rule), rule));
        target.setPrice1(source.getPrice1());
        target.setPrice2(source.getPrice2());
        target.setPrice3(source.getPrice3());
        target.setPrice4(source.getPrice4());
    }

    private void applyMultiPriceToSpecField(ProductSpec target, ProductSpec source, MultiPriceRuleDTO multiPriceRule) {
        target.setPrice(parseBigDecimal(processSinglePriceWithMultiRule(toPlain(source.getPrice()), multiPriceRule), source.getPrice()));
        target.setPrice1(parseBigDecimal(processSinglePriceWithMultiRule(toPlain(source.getPrice1()), multiPriceRule), source.getPrice1()));
        target.setPrice2(parseBigDecimal(processSinglePriceWithMultiRule(toPlain(source.getPrice2()), multiPriceRule), source.getPrice2()));
        target.setPrice3(parseBigDecimal(processSinglePriceWithMultiRule(toPlain(source.getPrice3()), multiPriceRule), source.getPrice3()));
        target.setPrice4(parseBigDecimal(processSinglePriceWithMultiRule(toPlain(source.getPrice4()), multiPriceRule), source.getPrice4()));
    }

    private String toPlain(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private BigDecimal parseBigDecimal(String value, BigDecimal fallback) {
        if (value == null || value.trim().isEmpty()) return fallback;
        try {
            return new BigDecimal(value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private BigDecimal roundPrice(BigDecimal value, ShopSyncRule rule) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            return value;
        }
        boolean keep2 = rule.getRoundToTwoDecimal() == null || Boolean.TRUE.equals(rule.getRoundToTwoDecimal());
        if (keep2) {
            return value.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(0, RoundingMode.DOWN);
    }

    private boolean executeUnpublishOperation(ShopSyncLog syncLog, ShopSyncRule rule) {
        if (syncLog == null || syncLog.getNewProductId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少目标商品");
        }
        Product target = productMapper.selectById(syncLog.getNewProductId());
        if (target == null) return false;
        if (!rule.getUserId().equals(target.getCreateUserId())
                || !String.valueOf(syncLog.getSourceProductId()).equals(target.getSourceProductId())) {
            throw new IllegalStateException("转存商品来源不匹配，拒绝删除");
        }
        if (!productService.deleteProduct(target.getId(), rule.getUserId())) {
            throw new IllegalStateException("删除转存商品失败");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("action", "delete");
        result.put("newProductId", target.getId());
        syncLog.setSyncResult(JSONUtil.toJsonStr(result));
        return true;
    }

    /**
     * 应用价格策略（支持范围价格和多价格规则）
     */
    private void applyPriceStrategy(Product product, ShopSyncRule rule, Product sourceProduct) {
//        String originalPriceStr = sourceProduct.getPrice();
        ProductPriceService.PriceDisplayInfo priceInfo = productPriceService.calculateDisplayPriceForList(sourceProduct, rule.getUserId());
        String originalPriceStr = priceInfo.getDisplayPrice();
        if (rule.getRemoveOriginalPrice() || originalPriceStr == null || originalPriceStr.trim().isEmpty()) {
            return;
        }

        //copyPriceFieldsFromSource(product, sourceProduct);
        product.setPrice(originalPriceStr);
        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule.getMultiPriceRules());
        if (multiPriceRule != null) {
            PriceRuleUtils.applyMultiPriceRule(product, sourceProduct, multiPriceRule);
            // 不再将price1-4覆盖为售价，保留源商品的好友可见价格等
            return;
        }

        // 处理普通价格策略（只处理主售价，不覆盖price1-4）
        String newPriceStr = processPriceWithStrategy(originalPriceStr, rule);
        product.setPrice(newPriceStr);

        // 同时更新数值价格（用于排序）
        BigDecimal newPriceNum = calculateNumericPrice(newPriceStr);
        product.setPriceNum(newPriceNum);

        // 不再调用syncOtherPricesToSalePriceWithVisibility，保留源商品的好友可见价格(price1-4)

        // 如果需要自动填充拿货价
        if (Boolean.TRUE.equals(rule.getAutoFillPrice1()) && product.getPrice1() == null) {
            // 可以设置默认的拿货价逻辑，比如设置为成本价的80%
        }
    }

    private void copyPriceFieldsFromSource(Product target, Product source) {
        if (target == null || source == null) {
            return;
        }
        target.setPrice(source.getPrice());
        target.setPriceNum(source.getPriceNum());
        target.setPrice1(source.getPrice1());
        target.setPrice1Num(source.getPrice1Num());
        target.setPrice2(source.getPrice2());
        target.setPrice2Num(source.getPrice2Num());
        target.setPrice3(source.getPrice3());
        target.setPrice3Num(source.getPrice3Num());
        target.setPrice4(source.getPrice4());
        target.setPrice4Num(source.getPrice4Num());
    }

    /**
     * 应用多价格规则
     */
    private void applyMultiPriceRule(Product newProduct, Product sourceProduct, MultiPriceRuleDTO multiPriceRule) {
        // 根据priceMode处理
        if ("remove".equals(multiPriceRule.getPriceMode())) {
            // 去掉原价模式
            if (Boolean.TRUE.equals(multiPriceRule.getRemoveOriginalPrice())) {
                // 去掉好友已填价格
                newProduct.setPrice("");
                newProduct.setPriceNum(BigDecimal.ZERO);
            }
            if (Boolean.TRUE.equals(multiPriceRule.getRemoveOfficialPrice())) {
                // 去掉好友文案原价（在文案中处理）
            }
        } else if ("keep".equals(multiPriceRule.getPriceMode())) {
            // 保留原样
            newProduct.setPrice(sourceProduct.getPrice());
            newProduct.setPriceNum(sourceProduct.getPriceNum());
        } else if ("change".equals(multiPriceRule.getPriceMode())) {
            // 改价模式
            if ("uniform".equals(multiPriceRule.getPriceType()) && multiPriceRule.getAmount() != null) {
                // 统一价
                newProduct.setPrice(multiPriceRule.getAmount().toString());
                newProduct.setPriceNum(multiPriceRule.getAmount());
            } else if ("multi".equals(multiPriceRule.getPriceType()) && multiPriceRule.getMultiPriceConfig() != null) {
                // 多价格配置
                applyMultiPriceConfig(newProduct, sourceProduct, multiPriceRule);
            } else {
                // 普通加价
                String newPriceStr = processSinglePriceWithMultiRule(sourceProduct.getPrice(), multiPriceRule);
                newProduct.setPrice(newPriceStr);
                newProduct.setPriceNum(calculateNumericPrice(newPriceStr));
            }
        }
    }

    /**
     * 应用多价格配置
     */
    private void applyMultiPriceConfig(Product newProduct, Product sourceProduct, MultiPriceRuleDTO multiPriceRule) {
        // 这里需要根据实际业务逻辑处理多价格
        // 简化处理：直接使用源商品价格
        newProduct.setPrice(sourceProduct.getPrice());
        newProduct.setPriceNum(sourceProduct.getPriceNum());

        // TODO: 实际业务中需要根据multiPriceConfig.calculations计算各个价格
    }

    /**
     * 处理单值价格（使用多价格规则）
     */
    private String processSinglePriceWithMultiRule(String priceStr, MultiPriceRuleDTO multiPriceRule) {
        try {
            BigDecimal price = new BigDecimal(priceStr.trim());
            BigDecimal newPrice = applyMarkupWithMultiRule(price, multiPriceRule);

            // 处理小数点
            boolean keep2 = multiPriceRule.getRoundToTwo() == null || Boolean.TRUE.equals(multiPriceRule.getRoundToTwo());
            if (keep2) {
                newPrice = newPrice.setScale(2, RoundingMode.HALF_UP);
            } else {
                newPrice = newPrice.setScale(0, RoundingMode.DOWN);
            }

            return newPrice.toPlainString();
        } catch (Exception e) {
            return priceStr;
        }
    }

    /**
     * 应用加价策略（使用多价格规则）
     */
    private BigDecimal applyMarkupWithMultiRule(BigDecimal price, MultiPriceRuleDTO multiPriceRule) {
        if (price == null) {
            return null;
        }

        BigDecimal amount = multiPriceRule.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) == 0) {
            return price;
        }

        if ("add".equals(multiPriceRule.getPriceMethod())) {
            return price.add(amount);
        } else if ("subtract".equals(multiPriceRule.getPriceMethod())) {
            BigDecimal result = price.subtract(amount);
            return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
        } else {
            return price;
        }
    }

    /**
     * 处理价格（支持范围）
     */
    private String processPriceWithStrategy(String priceStr, ShopSyncRule rule) {
        if (priceStr == null || rule.getPriceMarkupType() == null) {
            return priceStr;
        }

        try {
            // 判断是否为范围价格
            boolean isRange = priceStr.contains("~") || priceStr.contains("-");

            if (isRange) {
                // 处理范围价格
                return processRangePrice(priceStr, rule);
            } else {
                // 处理单值价格
                return processSinglePrice(priceStr, rule);
            }
        } catch (Exception e) {
            log.error("处理价格失败: {}", priceStr, e);
            return priceStr; // 失败时返回原价格
        }
    }

    /**
     * 处理单值价格
     */
    private String processSinglePrice(String singlePriceStr, ShopSyncRule rule) {
        try {
            BigDecimal price = new BigDecimal(singlePriceStr.trim());
            BigDecimal newPrice = applyMarkup(price, rule);

            // 处理小数点
            boolean keep2 = rule.getRoundToTwoDecimal() == null || Boolean.TRUE.equals(rule.getRoundToTwoDecimal());
            if (keep2) {
                newPrice = newPrice.setScale(2, RoundingMode.HALF_UP);
            } else {
                newPrice = newPrice.setScale(0, RoundingMode.DOWN);
            }

            return newPrice.toPlainString();
        } catch (Exception e) {
            return singlePriceStr;
        }
    }

    /**
     * 处理范围价格
     */
    private String processRangePrice(String rangePriceStr, ShopSyncRule rule) {
        try {
            String[] parts = rangePriceStr.split("[~\\-]");
            if (parts.length >= 2) {
                BigDecimal minPrice = new BigDecimal(parts[0].trim());
                BigDecimal maxPrice = new BigDecimal(parts[1].trim());

                BigDecimal newMinPrice = applyMarkup(minPrice, rule);
                BigDecimal newMaxPrice = applyMarkup(maxPrice, rule);

                // 处理小数点
                boolean keep2 = rule.getRoundToTwoDecimal() == null || Boolean.TRUE.equals(rule.getRoundToTwoDecimal());
                if (keep2) {
                    newMinPrice = newMinPrice.setScale(2, RoundingMode.HALF_UP);
                    newMaxPrice = newMaxPrice.setScale(2, RoundingMode.HALF_UP);
                } else {
                    newMinPrice = newMinPrice.setScale(0, RoundingMode.DOWN);
                    newMaxPrice = newMaxPrice.setScale(0, RoundingMode.DOWN);
                }

                return newMinPrice.toPlainString() + "~" + newMaxPrice.toPlainString();
            }
            return rangePriceStr;
        } catch (Exception e) {
            return rangePriceStr;
        }
    }

    /**
     * 应用加价策略
     */
    private BigDecimal applyMarkup(BigDecimal price, ShopSyncRule rule) {
        if (price == null) {
            return null;
        }

        BigDecimal markupValue = rule.getPriceMarkupValue();
        if (markupValue == null) {
            markupValue = BigDecimal.ZERO;
        }

        if ("fixed".equals(rule.getPriceMarkupType())) {
            // 固定加价
            return price.add(markupValue);
        } else if ("ratio".equals(rule.getPriceMarkupType())) {
            // 比例加价
            BigDecimal ratio = markupValue.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
            BigDecimal increase = price.multiply(ratio);
            return price.add(increase);
        } else if ("uniform".equals(rule.getPriceMarkupType())) {
            // 统一价
            BigDecimal uniformPrice = rule.getUniformPriceValue();
            return uniformPrice != null ? uniformPrice : price;
        } else {
            return price; // 无策略
        }
    }

    /**
     * 计算数值价格（用于排序）
     */
    private BigDecimal calculateNumericPrice(String priceStr) {
        if (priceStr == null || priceStr.trim().isEmpty()) {
            return BigDecimal.ZERO;
        }

        try {
            // 如果是范围价格，取最低值
            if (priceStr.contains("~")) {
                String[] parts = priceStr.split("~");
                if (parts.length > 0) {
                    return new BigDecimal(parts[0].trim());
                }
            }
            // 单值价格
            return new BigDecimal(priceStr.trim());
        } catch (Exception e) {
            log.warn("计算数值价格失败: {}", priceStr, e);
            return BigDecimal.ZERO;
        }
    }

    /**
     * 应用可见性策略
     */
    private void applyVisibilityStrategy(Product product, ShopSyncRule rule, Product sourceProduct) {
        // 价格可见性随原商品同步，不使用转存规则覆盖。
        com.example.ht.product.util.PriceVisibilityGroups.copy(sourceProduct, product);

        // 设置谁可以看
        if (rule.getViewerStrategy() != null) {
            product.setViewer(rule.getViewerStrategy());
        }
    }

    /**
     * 应用分类策略
     */
    private void applyCategoryStrategy(Product newProduct, Product sourceProduct, ShopSyncRule rule) {
        if (newProduct == null || sourceProduct == null || rule == null) {
            return;
        }

        newProduct.setCategoryList(transferCategoryService.copy(sourceProduct.getCategoryList(),
                sourceProduct.getCreateUserId(), rule.getUserId(), rule.getCategoryStrategy(), rule.getCustomCategoryList()));
    }

    /**
     * 应用规格策略
     */
    private void applySpecStrategy(Product newProduct, Product sourceProduct, ShopSyncRule rule) {
        if (newProduct == null || sourceProduct == null || rule == null) {
            return;
        }

        String specStrategy = normalizeStrategy(rule.getSpecStrategy());
        if ("copy".equals(specStrategy)) {
            newProduct.setSpecList(sourceProduct.getSpecList());
        } else if ("custom".equals(specStrategy)) {
            newProduct.setSpecList(normalizeJsonArray(rule.getCustomSpecList()));
        } else if ("merge".equals(specStrategy)) {
            newProduct.setSpecList(mergeJsonArrays(sourceProduct.getSpecList(), rule.getCustomSpecList()));
        }
    }

    private String normalizeStrategy(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "copy";
        }
        String s = raw.trim();
        if ("copy".equalsIgnoreCase(s)) return "copy";
        if ("custom".equalsIgnoreCase(s) || "clear".equalsIgnoreCase(s)) return "custom";
        if ("merge".equalsIgnoreCase(s)) return "merge";
        if ("复制好友标签".equals(s) || "复制好友分类".equals(s) || "复制好友规格".equals(s)) return "copy";
        if ("自定义标签".equals(s) || "自定义分类".equals(s) || "自定义规格".equals(s)) return "custom";
        if ("复制好友标签和自定义标签".equals(s) || "复制好友分类和自定义分类".equals(s) || "复制好友规格和自定义规格".equals(s)) return "merge";
        return "copy";
    }

    private String normalizeJsonArray(String json) {
        if (!StringUtils.hasText(json)) {
            return "[]";
        }
        String s = json.trim();
        if (!StringUtils.hasText(s) || "{}".equals(s) || "\"{}\"".equals(s) || "null".equalsIgnoreCase(s) || "undefined".equalsIgnoreCase(s)) {
            return "[]";
        }
        if ("[]".equals(s) || "\"[]\"".equals(s)) {
            return "[]";
        }
        try {
            return JSONUtil.toJsonStr(JSONUtil.parseArray(s));
        } catch (Exception e) {
            return "[]";
        }
    }

    private String mergeJsonArrays(String a, String b) {
        List<Object> merged = new ArrayList<>();
        try {
            if (StringUtils.hasText(a)) {
                merged.addAll(JSONUtil.parseArray(a).toList(Object.class));
            }
        } catch (Exception ignored) {
        }
        try {
            if (StringUtils.hasText(b)) {
                merged.addAll(JSONUtil.parseArray(b).toList(Object.class));
            }
        } catch (Exception ignored) {
        }
        if (merged.isEmpty()) {
            return "[]";
        }
        return JSONUtil.toJsonStr(merged);
    }

    /**
     * 应用文案替换规则
     */
    private void applyTextReplaceRulesLegacy(Product product, ShopSyncRule rule) {
        if (product.getName() == null) {
            product.setName("");
        }
        if (product.getDescription() == null) {
            product.setDescription("");
        }

        String name = product.getName();
        String description = product.getDescription();

        // 应用文本替换规则
        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            try {
                List<TextReplaceRuleDTO> replaceRules = JSONUtil.toList(
                        rule.getTextReplaceRules(), TextReplaceRuleDTO.class);

                for (TextReplaceRuleDTO ruleDTO : replaceRules) {
                    if (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled()) {
                        continue; // 跳过禁用的规则
                    }
                    if (ruleDTO.getOriginalText() != null && ruleDTO.getReplaceText() != null) {
                        description = description.replace(
                                ruleDTO.getOriginalText(), ruleDTO.getReplaceText());
                    }
                }
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }

        // 应用追加规则
        if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
            try {
                TextAppendRuleDTO appendRule = JSONUtil.toBean(
                        rule.getTextAppendRules(), TextAppendRuleDTO.class);

                if (appendRule != null && appendRule.getEnabled() != null && appendRule.getEnabled()
                        && appendRule.getAppendText() != null) {
                    if ("begin".equals(appendRule.getPosition())) {
                        description = appendRule.getAppendText() + "\n" + description;
                    } else {
                        description = description + "\n" + appendRule.getAppendText();
                    }
                }
            } catch (Exception e) {
                log.error("解析文本追加规则失败", e);
            }
        }

        // 过滤联系方式
        if (Boolean.TRUE.equals(rule.getFilterContactInfo())) {
            description = filterContactInfo(description);
        }

        // 自动提取描述价格填充售价（在屏蔽价格之前提取）
        if (Boolean.TRUE.equals(rule.getAutoFillPrice())) {
            autoFillPriceFromDesc(product, description);
        }

        // 屏蔽描述中的价格信息
        if (Boolean.TRUE.equals(rule.getHideDescPrice())) {
            description = filterDescPrice(description);
        }

        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule.getMultiPriceRules());
        if (Boolean.TRUE.equals(rule.getRemoveOfficialPrice())
                || (multiPriceRule != null && Boolean.TRUE.equals(multiPriceRule.getRemoveOfficialPrice()))) {
            description = removeOfficialPriceFromDescription(description);
        }

        product.setDescription(description);
    }

    private void applyTextReplaceRules(Product product, ShopSyncRule rule) {
        if (product.getName() == null) {
            product.setName("");
        }
        if (product.getDescription() == null) {
            product.setDescription("");
        }

        String name = product.getName();
        String description = product.getDescription();
        List<TextReplaceRuleDTO> replaceRules = null;

        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            try {
                replaceRules = JSONUtil.toList(rule.getTextReplaceRules(), TextReplaceRuleDTO.class);
                name = applyTextReplaceRuleList(name, replaceRules, true);
                description = applyTextReplaceRuleList(description, replaceRules, false);
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }

        if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
            try {
                TextAppendRuleDTO appendRule = JSONUtil.toBean(rule.getTextAppendRules(), TextAppendRuleDTO.class);
                description = applyTextAppendRuleValue(description, appendRule);
            } catch (Exception e) {
                log.error("解析文本追加规则失败", e);
            }
        }

        if (Boolean.TRUE.equals(rule.getFilterContactInfo())) {
            description = filterContactInfo(description);
        }

        if (Boolean.TRUE.equals(rule.getAutoFillPrice())) {
            autoFillPriceFromDesc(product, description);
        }

        if (Boolean.TRUE.equals(rule.getHideDescPrice())) {
            description = filterDescPrice(description);
        }

        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule.getMultiPriceRules());
        if (Boolean.TRUE.equals(rule.getRemoveOfficialPrice())
                || (multiPriceRule != null && Boolean.TRUE.equals(multiPriceRule.getRemoveOfficialPrice()))) {
            description = removeOfficialPriceFromDescription(description);
        }

        product.setName(name);
        product.setDescription(description);
    }

    private void applyDescriptionStrategy(String description, Product product, ShopSyncRule rule) {
        if (description == null) {
            description = null;
        }

        List<TextReplaceRuleDTO> replaceRules = null;

        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            try {
                replaceRules = JSONUtil.toList(rule.getTextReplaceRules(), TextReplaceRuleDTO.class);
                description = applyTextReplaceRuleList(description, replaceRules, false);
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }

        if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
            try {
                TextAppendRuleDTO appendRule = JSONUtil.toBean(rule.getTextAppendRules(), TextAppendRuleDTO.class);
                description = applyTextAppendRuleValue(description, appendRule);
            } catch (Exception e) {
                log.error("解析文本追加规则失败", e);
            }
        }

        if (Boolean.TRUE.equals(rule.getFilterContactInfo())) {
            description = filterContactInfo(description);
        }

        if (Boolean.TRUE.equals(rule.getAutoFillPrice())) {
            autoFillPriceFromDesc(product, description);
        }

        if (Boolean.TRUE.equals(rule.getHideDescPrice())) {
            description = filterDescPrice(description);
        }

        MultiPriceRuleDTO multiPriceRule = PriceRuleUtils.parseMultiPriceRule(rule.getMultiPriceRules());
        if (Boolean.TRUE.equals(rule.getRemoveOfficialPrice())
                || (multiPriceRule != null && Boolean.TRUE.equals(multiPriceRule.getRemoveOfficialPrice()))) {
            description = removeOfficialPriceFromDescription(description);
        }
        product.setDescription(description);
    }

    private void applyNameStrategy(String name, Product product, ShopSyncRule rule) {
        if (name == null) {
            name = "";
        }

        List<TextReplaceRuleDTO> replaceRules = null;

        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            try {
                replaceRules = JSONUtil.toList(rule.getTextReplaceRules(), TextReplaceRuleDTO.class);
                name = applyTextReplaceRuleList(name, replaceRules, true);
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }
        product.setName(name);
    }

    private String applyTextReplaceRuleList(String text, List<TextReplaceRuleDTO> replaceRules, boolean skipFullReplace) {
        String result = text == null ? "" : text;
        if (replaceRules == null || replaceRules.isEmpty()) {
            return result;
        }

        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            String originalText = ruleDTO.getOriginalText();
            String replaceText = ruleDTO.getReplaceText();
            if (originalText == null || replaceText == null) {
                continue;
            }
            if (".*".equals(originalText) || "全文替换".equals(originalText)
                    || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                if (skipFullReplace) {
                    continue;
                }
                return replaceText;
            }
            result = result.replace(originalText, replaceText);
        }
        return result;
    }

    private boolean hasFullReplaceRule(List<TextReplaceRuleDTO> replaceRules) {
        if (replaceRules == null || replaceRules.isEmpty()) {
            return false;
        }
        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            String originalText = ruleDTO.getOriginalText();
            if (".*".equals(originalText) || "鍏ㄦ枃鏇挎崲".equals(originalText)
                    || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFullReplaceRuleSafe(List<TextReplaceRuleDTO> replaceRules) {
        if (replaceRules == null || replaceRules.isEmpty()) {
            return false;
        }
        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            if (".*".equals(ruleDTO.getOriginalText()) || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                return true;
            }
        }
        return false;
    }

    private String applyTextAppendRuleValue(String text, TextAppendRuleDTO appendRule) {
        String result = text == null ? "" : text;
        if (appendRule == null
                || (appendRule.getEnabled() != null && !appendRule.getEnabled())
                || !StringUtils.hasText(appendRule.getAppendText())) {
            return result;
        }

        if ("begin".equals(appendRule.getPosition())) {
            return appendRule.getAppendText() + result;
        }
        return result + appendRule.getAppendText();
    }

    private String removeOfficialPriceFromDescription(String description) {
        if (description == null || description.trim().isEmpty()) {
            return description;
        }
        String[] lines = description.split("\\r?\\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (line == null || line.trim().isEmpty()) {
                continue;
            }

            for (Pattern pattern : textPatterns("priceMask", BaseTransferStrategy.removeOfficialPricePatterns)) {
                line = pattern.matcher(line).replaceAll("");
            }
            sb.append(line).append("\n");
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "" : result;
    }

    /**
     * 从描述中提取价格填充到商品售价（仅当售价为空时）
     */
    private void autoFillPriceFromDesc(Product product, String description) {
        if (product == null || description == null || description.trim().isEmpty()) {
            return;
        }
        // 仅当售价为空时自动填充
        boolean hasSalePrice = product.getPrice() != null && !product.getPrice().trim().isEmpty()
                && product.getPriceNum() != null && product.getPriceNum().compareTo(BigDecimal.ZERO) > 0;
        if (hasSalePrice) {
            return;
        }
        String[][] patterns = {
                {"(?:售价|价格|零售价|吊牌价|标价|报价|单价)[：:\\s]*[¥￥$]?\\s*(\\d+(?:\\.\\d{1,2})?)", "1"},
                {"[¥￥]\\s*(\\d+(?:\\.\\d{1,2})?)", "1"},
                {"(\\d+(?:\\.\\d{1,2})?)\\s*元", "1"},
                {"(?i)price[：:\\s]*(\\d+(?:\\.\\d{1,2})?)", "1"}
        };
        java.util.List<java.util.regex.Pattern> defaults = new java.util.ArrayList<>();
        for (String[] p : patterns) defaults.add(java.util.regex.Pattern.compile(p[0]));
        for (java.util.regex.Pattern pattern : textPatterns("priceExtract", defaults)) {
            java.util.regex.Matcher m = pattern.matcher(description);
            if (m.find()) {
                try {
                    BigDecimal val = new BigDecimal(m.group(1));
                    if (val.compareTo(BigDecimal.ZERO) > 0 && val.compareTo(new BigDecimal("100000")) < 0) {
                        product.setPrice(val.toPlainString());
                        product.setPriceNum(val);
                        log.info("[自动转存] 从描述提取价格: {}", val);
                        return;
                    }
                } catch (NumberFormatException e) {
                    // ignore
                }
            }
        }
    }

    /**
     * 屏蔽描述中的价格信息
     */
    private String filterDescPrice(String text) {
        if (text == null || text.trim().isEmpty()) {
            return text;
        }
        String r = text;
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("(?:售价|价格|零售价|吊牌价|标价|报价|单价|拿货价|批发价|出厂价|成本价|代发价)[：:\\s]*[¥￥$]?\\s*\\d+(?:\\.\\d{1,2})?\\s*元?"),
                java.util.regex.Pattern.compile("[¥￥]\\s*\\d+(?:\\.\\d{1,2})?"),
                java.util.regex.Pattern.compile("\\d+(?:\\.\\d{1,2})?\\s*元"));
        for (java.util.regex.Pattern pattern : textPatterns("priceMask", defaults)) {
            r = pattern.matcher(r).replaceAll("");
        }

        r = r.replaceAll("\\n{3,}", "\n\n");
        return r.trim();
    }

    /**
     * 过滤联系方式（手机号、微信号、二维码）
     */
    private String filterContactInfo(String text) {
        if (text == null) {
            return "";
        }

        // 保留本路径原有联系方式格式与替换方式。
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("1[3-9]\\d{9}"),
                java.util.regex.Pattern.compile("(?i)(微信号|wx[：:]?)\\s*[a-zA-Z0-9_-]{6,20}"),
                java.util.regex.Pattern.compile("(?i)二维码[：:].*?(\\n|$)"));
        for (java.util.regex.Pattern pattern : textPatterns("contactMask", defaults)) {
            // 原有二维码提示整段删除，其余规则沿用屏蔽替换符。
            text = pattern.matcher(text).replaceAll(pattern == defaults.get(2) ? "" : "***");
        }

        return text;
    }

    /**
     * 创建错误日志
     */
    private void createErrorLog(Long ruleId, Long productId, String productName, String errorMsg) {
        ShopSyncLog errorLog = new ShopSyncLog();
        errorLog.setRuleId(ruleId);
        errorLog.setSyncType(1);
        errorLog.setSourceProductId(productId);
        errorLog.setProductName(productName);
        errorLog.setStatus(3); // 失败
        errorLog.setErrorMsg(errorMsg);
        errorLog.setCreateTime(LocalDateTime.now());

        syncLogMapper.insert(errorLog);
    }

    private void createSkipLog(Long ruleId, Long productId, String productName, String reason) {
        ShopSyncLog skipLog = new ShopSyncLog();
        skipLog.setRuleId(ruleId);
        skipLog.setSyncType(1);
        skipLog.setSourceProductId(productId);
        skipLog.setProductName(productName);
        skipLog.setStatus(2);
        skipLog.setSyncResult(JSONUtil.toJsonStr(Collections.singletonMap("skippedReason", reason)));
        skipLog.setCreateTime(LocalDateTime.now());
        syncLogMapper.insert(skipLog);
    }

    private boolean sourceListContainsShopId(String sourceListJson, Long shopId) {
        if (shopId == null || sourceListJson == null) {
            return false;
        }
        String trimmed = sourceListJson.trim();
        if (trimmed.isEmpty() || !JSONUtil.isTypeJSONArray(trimmed)) {
            return false;
        }
        try {
            JSONArray array = JSONUtil.parseArray(trimmed);
            for (Object item : array) {
                if (!(item instanceof JSONObject)) {
                    continue;
                }
                JSONObject obj = (JSONObject) item;
                Long itemShopId = obj.getLong("shopId");
                if (shopId.equals(itemShopId)) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private String mergeSourceList(String sourceListJson, Long sourceShopId, Long sourceProductId) {
        List<JSONObject> merged = new ArrayList<>();
        if (sourceListJson != null) {
            String trimmed = sourceListJson.trim();
            if (!trimmed.isEmpty() && JSONUtil.isTypeJSONArray(trimmed)) {
                try {
                    JSONArray array = JSONUtil.parseArray(trimmed);
                    for (Object item : array) {
                        if (item instanceof JSONObject) {
                            merged.add((JSONObject) item);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }

        if (sourceShopId != null && sourceProductId != null) {
            boolean exists = false;
            for (JSONObject item : merged) {
                Long itemShopId = item.getLong("shopId");
                Long itemProductId = item.getLong("productId");
                if (sourceShopId.equals(itemShopId) && sourceProductId.equals(itemProductId)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                JSONObject node = new JSONObject();
                node.set("shopId", sourceShopId);
                node.set("productId", sourceProductId);
                node.set("type", "shopsync");
                node.set("time", LocalDateTime.now().toString());
                merged.add(node);
            }
        }

        return JSONUtil.toJsonStr(merged);
    }

    /**
     * 转换实体为DTO
     */
    private ShopSyncRuleDTO convertToDTO(ShopSyncRule rule) {
        ShopSyncRuleDTO dto = new ShopSyncRuleDTO();

        // 使用 BeanUtils 复制基本属性
        BeanUtils.copyProperties(rule, dto);

        // 设置所有基础字段
        dto.setSourceShopId(rule.getSourceShopId());
        dto.setSourceShopName(rule.getSourceShopName());
        dto.setEnableNewProductSync(rule.getEnableNewProductSync());
        dto.setEnableDeleteSync(rule.getEnableDeleteSync());
        dto.setSyncConfirmRequired(rule.getSyncConfirmRequired());
        dto.setDeleteConfirmRequired(rule.getDeleteConfirmRequired());
        dto.setPriceMarkupType(rule.getPriceMarkupType());
        dto.setPriceMarkupValue(rule.getPriceMarkupValue());
        dto.setUniformPriceValue(rule.getUniformPriceValue());
        dto.setFilterContactInfo(rule.getFilterContactInfo());
        dto.setHideDescPrice(rule.getHideDescPrice());
        dto.setAutoFillPrice(rule.getAutoFillPrice());
        dto.setAutoUpdatePrice(rule.getAutoUpdatePrice());
        dto.setAutoUpdateStock(rule.getAutoUpdateStock());
        dto.setAutoFillPrice1(rule.getAutoFillPrice1());
        dto.setEnableAutoUpdate(rule.getEnableAutoUpdate());
        dto.setAutoUpdateConfig(rule.getAutoUpdateConfig());
        dto.setRemoveOriginalPrice(rule.getRemoveOriginalPrice());
        dto.setRemoveOfficialPrice(rule.getRemoveOfficialPrice());
        dto.setRoundToTwoDecimal(rule.getRoundToTwoDecimal());
        dto.setCategoryStrategy(rule.getCategoryStrategy());
        dto.setSpecStrategy(rule.getSpecStrategy());
        dto.setViewerStrategy(rule.getViewerStrategy());
        dto.setCustomCategoryList(rule.getCustomCategoryList() == null ? "[]" : rule.getCustomCategoryList());
        dto.setCustomSpecList(rule.getCustomSpecList() == null ? "[]" : rule.getCustomSpecList());
        dto.setSyncStatus(rule.getSyncStatus());

        // 关键修改：直接设置JSON字符串，不进行转换
        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            dto.setTextReplaceRules(rule.getTextReplaceRules());
        } else {
            dto.setTextReplaceRules("[]");
        }

        if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
            dto.setTextAppendRules(rule.getTextAppendRules());
        } else {
            dto.setTextAppendRules("{}");
        }

        if (rule.getMultiPriceRules() != null && !rule.getMultiPriceRules().isEmpty()) {
            dto.setMultiPriceRules(rule.getMultiPriceRules());
        } else {
            dto.setMultiPriceRules("{}");
        }



        // 设置批发设置
        WholesaleSettingsDTO wholesaleSettings = new WholesaleSettingsDTO();
        wholesaleSettings.setUnit(rule.getWholesaleUnit());
        wholesaleSettings.setUnitQuantity(rule.getWholesaleUnitQuantity());
        wholesaleSettings.setMinQuantity(rule.getWholesaleMinQuantity());
        wholesaleSettings.setPurchaseType(rule.getWholesalePurchaseType());
        dto.setWholesaleSettings(wholesaleSettings);

        log.debug("转换DTO完成 - ID: {}, textReplaceRules: {}",
                rule.getId(), dto.getTextReplaceRules());

        return dto;
    }

    /**
     * 从DTO更新实体
     */
    private void updateRuleFromDTO(ShopSyncRule rule, ShopSyncRuleDTO dto) {
        // 基础设置
        rule.setEnableNewProductSync(dto.getEnableNewProductSync());
        rule.setEnableDeleteSync(dto.getEnableDeleteSync());
        rule.setSyncConfirmRequired(dto.getSyncConfirmRequired());
        rule.setDeleteConfirmRequired(dto.getDeleteConfirmRequired());

        // 价格设置
        rule.setPriceMarkupType(dto.getPriceMarkupType());
        rule.setPriceMarkupValue(dto.getPriceMarkupValue());
        rule.setUniformPriceValue(dto.getUniformPriceValue());
        rule.setFilterContactInfo(dto.getFilterContactInfo());
        rule.setHideDescPrice(dto.getHideDescPrice());
        rule.setAutoFillPrice(dto.getAutoFillPrice());
        rule.setAutoUpdatePrice(dto.getAutoUpdatePrice());
        rule.setAutoUpdateStock(dto.getAutoUpdateStock());
        rule.setAutoFillPrice1(dto.getAutoFillPrice1());
        rule.setEnableAutoUpdate(dto.getEnableAutoUpdate());
        rule.setAutoUpdateConfig(dto.getAutoUpdateConfig());

        // 新增价格选项
        rule.setRemoveOriginalPrice(dto.getRemoveOriginalPrice());
        rule.setRemoveOfficialPrice(dto.getRemoveOfficialPrice());
        rule.setRoundToTwoDecimal(dto.getRoundToTwoDecimal());



        // 批发设置
        if (dto.getWholesaleSettings() != null) {
            rule.setWholesaleUnit(dto.getWholesaleSettings().getUnit());
            rule.setWholesaleUnitQuantity(dto.getWholesaleSettings().getUnitQuantity());
            rule.setWholesaleMinQuantity(dto.getWholesaleSettings().getMinQuantity());
            rule.setWholesalePurchaseType(dto.getWholesaleSettings().getPurchaseType());
        }

        // 分类和规格策略
        rule.setCategoryStrategy(dto.getCategoryStrategy());
        rule.setSpecStrategy(dto.getSpecStrategy());
        rule.setViewerStrategy(dto.getViewerStrategy());
        rule.setCustomCategoryList(StringUtils.hasText(dto.getCustomCategoryList()) ? dto.getCustomCategoryList() : "[]");
        rule.setCustomSpecList(StringUtils.hasText(dto.getCustomSpecList()) ? dto.getCustomSpecList() : "[]");

        // 关键修改：直接使用字符串，不做JSON转换
        if (dto.getTextReplaceRules() != null && !dto.getTextReplaceRules().isEmpty()) {
            rule.setTextReplaceRules(dto.getTextReplaceRules());
        } else {
            rule.setTextReplaceRules("[]");
        }

        if (dto.getTextAppendRules() != null && !dto.getTextAppendRules().isEmpty()) {
            rule.setTextAppendRules(dto.getTextAppendRules());
        } else {
            rule.setTextAppendRules("{}");
        }

        if (dto.getMultiPriceRules() != null && !dto.getMultiPriceRules().trim().isEmpty()
                && !"{}".equals(dto.getMultiPriceRules().trim())
                && !"\"{}\"".equals(dto.getMultiPriceRules().trim())) {
            rule.setMultiPriceRules(dto.getMultiPriceRules());
        } else {
            rule.setMultiPriceRules("{}");
        }

    }

    @Override
    public ShopSyncRuleDTO getRule(Long userId, Long sourceShopId) {
        try {
            log.info("[获取同步规则] 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);

            // 查询同步规则
            LambdaQueryWrapper<ShopSyncRule> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ShopSyncRule::getUserId, userId)
                    .eq(ShopSyncRule::getSourceShopId, sourceShopId)
                    .last("LIMIT 1");

            ShopSyncRule rule = syncRuleMapper.selectOne(queryWrapper);

            if (rule == null) {
                log.info("[获取同步规则] 未找到规则 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);
                return null;
            }

            // 转换为DTO
            ShopSyncRuleDTO dto = convertToDTO(rule);
            log.info("[获取同步规则] 找到规则 - 规则ID: {}, 用户ID: {}", rule.getId(), userId);

            return dto;

        } catch (Exception e) {
            log.error("[获取同步规则] 失败 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取同步规则失败");
        }
    }

    /**
     * 比较两个字符串是否相等
     * 对于空字符串 和 null 进行模糊处理
     * 
     * @param str1
     * @param str2
     * @return
     */
    private boolean strEquals(String str1, String str2) {
        if (StrUtil.isBlank(str1) && StrUtil.isBlank(str2)) {
            return true;
        }
        return StrUtil.equals(str1, str2);
    }

    /**
     * 比较两个字符串是否相等
     * 对于 null 进行模糊处理
     * 
     * @param int1
     * @param int2
     * @return
     */
    private boolean intEquals(Integer int1, Integer int2) {
        if (int1 == null) {
            int1 = 0;
        }
        if (int2 == null) {
            int2 = 0;
        }
        return int1.intValue() == int2.intValue();
    }

    /**
     * 比较两个字符串是否相等
     * 对于空字符串 和 null 进行模糊处理
     * 
     * @param b1
     * @param b2
     * @return
     */
    private boolean bigDecimalEquals(BigDecimal b1, BigDecimal b2) {

        if (b1 == null || b1.compareTo(BigDecimal.ZERO) == 0) {
            b1 = BigDecimal.ZERO;
        }
        if (b2 == null || b2.compareTo(BigDecimal.ZERO) == 0) {
            b2 = BigDecimal.ZERO;
        }

        return b1.compareTo(b2) == 0;
    }

    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】本方法由 genter/1.0.0 侧新增（9.10websock 删除了整段自动转存），
     * 三方合并时本段代码被整体丢弃，导致 autoSyncScheduledTask 调用处「找不到符号」；
     * 这里按 ours 侧原样补回，保证「自动转存（上新/更新/下架检查）」功能不缺失。
     */
    private void checkAndSyncUpdatedProducts(ShopSyncRule rule, LocalDateTime endTime) {
        LocalDateTime lastSyncTime = rule.getLastSyncTime();
        LocalDateTime createTime = rule.getCreateTime();
        LocalDateTime startTime = lastSyncTime;
        if (startTime == null) {
            if (createTime != null) {
                startTime = createTime;
            } else {
                startTime = LocalDateTime.now().minusHours(3);  
            }
        }

        String autoUpdateConfigStr = rule.getAutoUpdateConfig();
        if (StrUtil.isBlank(autoUpdateConfigStr) || "{}".equals(autoUpdateConfigStr)) {
            return;
        }

        AutoUpdateConfig autoUpdateConfig = new AutoUpdateConfig();
        try {
            autoUpdateConfig = JSONUtil.toBean(autoUpdateConfigStr, AutoUpdateConfig.class);
        } catch (Exception e) {
            log.error("解析自动更新配置失败: " + rule, e);
            return;
        }

        // 加载规则配置 配置为 true 时 同步开启
        autoUpdateConfig.setPrice(Boolean.TRUE.equals(autoUpdateConfig.getPrice()));
        autoUpdateConfig.setBarcode(Boolean.TRUE.equals(autoUpdateConfig.getBarcode()));
        autoUpdateConfig.setCategoryList(Boolean.TRUE.equals(autoUpdateConfig.getCategoryList()));
        autoUpdateConfig.setDescription(Boolean.TRUE.equals(autoUpdateConfig.getDescription()));
        autoUpdateConfig.setInventory(Boolean.TRUE.equals(autoUpdateConfig.getInventory()));
        autoUpdateConfig.setName(Boolean.TRUE.equals(autoUpdateConfig.getName()));
        autoUpdateConfig.setProductCode(Boolean.TRUE.equals(autoUpdateConfig.getProductCode()));
        autoUpdateConfig.setSpecList(Boolean.TRUE.equals(autoUpdateConfig.getSpecList()));
        autoUpdateConfig.setWeight(Boolean.TRUE.equals(autoUpdateConfig.getWeight()));
        autoUpdateConfig.setDetailList(Boolean.TRUE.equals(autoUpdateConfig.getDetailList()));
        autoUpdateConfig.setImageList(Boolean.TRUE.equals(autoUpdateConfig.getImageList()));

        // 全部为 false 时 跳过
        if (!autoUpdateConfig.getPrice()
             && !autoUpdateConfig.getBarcode()
             && !autoUpdateConfig.getCategoryList()
             && !autoUpdateConfig.getDescription()
             && !autoUpdateConfig.getInventory()
             && !autoUpdateConfig.getName()
             && !autoUpdateConfig.getProductCode()
             && !autoUpdateConfig.getSpecList()
             && !autoUpdateConfig.getWeight()
             && !autoUpdateConfig.getDetailList()
             && !autoUpdateConfig.getImageList()
        ) {
            return;
        }

        // 游标分页：使用 (update_time, id) 作为游标，避免 OFFSET 深度分页性能问题
        LocalDateTime cursorTime = startTime;
        Long cursorId = 0L;

        while (true) {
            // 游标分页查询：WHERE (update_time > cursorTime) OR (update_time = cursorTime AND id > cursorId)
            final LocalDateTime finalCursorTime = cursorTime;
            final Long finalCursorId = cursorId;
            LambdaQueryWrapper<Product> productQuery = new LambdaQueryWrapper<>();
            productQuery
                    .eq(Product::getCreateUserId, rule.getSourceShopId())
                    .eq(Product::getStatus, 1)
                    .and(w -> w.gt(Product::getUpdateTime, finalCursorTime)
                               .or(q -> q.eq(Product::getUpdateTime, finalCursorTime).gt(Product::getId, finalCursorId)))
                    .le(Product::getUpdateTime, endTime)
                    .orderByAsc(Product::getUpdateTime, Product::getId)
                    .last("LIMIT " + processBatchLimit);

            List<Product> updatedProducts = productMapper.selectList(productQuery);
            if (updatedProducts == null || updatedProducts.isEmpty()) {
                break;
            }

            Map<Long, Long> sourceToNew = getSyncedProductMapping(rule.getId(),
                    updatedProducts.stream().map(Product::getId).filter(Objects::nonNull).collect(Collectors.toList()));
            if (sourceToNew.isEmpty()) {
                // 更新游标到本批次最后一条记录
                Product lastProduct = updatedProducts.get(updatedProducts.size() - 1);
                cursorTime = lastProduct.getUpdateTime();
                cursorId = lastProduct.getId();
                continue;
            }

            // 处理当前批次的商品更新同步
            processUpdateBatch(sourceToNew, updatedProducts, rule, autoUpdateConfig);

            // 判断是否还有更多记录需要处理
            if (updatedProducts.size() < processBatchLimit) {
                break;
            }

            // 更新游标到本批次最后一条记录
            Product lastProduct = updatedProducts.get(updatedProducts.size() - 1);
            cursorTime = lastProduct.getUpdateTime();
            cursorId = lastProduct.getId();
        }
    }


    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】本方法由 genter/1.0.0 侧新增（9.10websock 删除了整段自动转存），
     * 三方合并时本段代码被整体丢弃，导致 autoSyncScheduledTask 调用处「找不到符号」；
     * 这里按 ours 侧原样补回，保证「自动转存（上新/更新/下架检查）」功能不缺失。
     */
    private void checkAndSyncUnpublishedProducts(ShopSyncRule rule, LocalDateTime endTime) {
        LocalDateTime lastSyncTime = rule.getLastSyncTime();
        LocalDateTime createTime = rule.getCreateTime();
        LocalDateTime startTime = lastSyncTime;
        if (startTime == null) {
            if (createTime != null) {
                startTime = createTime;
            } else {
                startTime = LocalDateTime.now().minusHours(3);  
            }
        }

        LambdaQueryWrapper<Product> productQuery = new LambdaQueryWrapper<>();
        productQuery.eq(Product::getCreateUserId, rule.getSourceShopId())
                .ne(Product::getStatus, 1)
                .ge(Product::getUpdateTime, startTime)
                .le(Product::getUpdateTime, endTime)
                .orderByDesc(Product::getUpdateTime);

        List<Product> unpublished = productMapper.selectList(productQuery);
        if (unpublished == null || unpublished.isEmpty()) {
            return;
        }

        Map<Long, Long> sourceToNew = getSyncedProductMapping(rule.getId(),
                unpublished.stream().map(Product::getId).filter(Objects::nonNull).collect(Collectors.toList()));
        if (sourceToNew.isEmpty()) {
            return;
        }

        for (Product sourceProduct : unpublished) {
            Long sourceId = sourceProduct.getId();
            Long newProductId = sourceToNew.get(sourceId);
            if (newProductId == null) continue;

            Product target = productMapper.selectById(newProductId);
            if (target == null) continue;

            boolean hasProcessing = hasProcessingLog(rule.getId(), 3, sourceId);
            if (hasProcessing) continue;

            ShopSyncLog syncLog = new ShopSyncLog();
            syncLog.setRuleId(rule.getId());
            syncLog.setSyncType(3);
            syncLog.setSourceProductId(sourceId);
            syncLog.setNewProductId(newProductId);
            syncLog.setProductName(sourceProduct.getName());
            syncLog.setCreateTime(LocalDateTime.now());

            if (Boolean.TRUE.equals(rule.getDeleteConfirmRequired())) {
                syncLog.setStatus(4);
                syncLog.setConfirmStatus(0);
                syncLogMapper.insert(syncLog);
                continue;
            }

            try {
                shopSyncTransactionRunner.run(() -> executeUnpublishOperation(syncLog, rule));
                syncLog.setStatus(2);
            } catch (Exception e) {
                syncLog.setStatus(3);
                syncLog.setErrorMsg(e.getMessage());
            } finally {
                syncLog.setCompleteTime(LocalDateTime.now());
                syncLogMapper.insert(syncLog);
            }
        }
    }


    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】genter/1.0.0 侧的方法，三方合并时被整体丢弃，
     * 已导致编译期「找不到符号」；按 ours 侧原样补回，保证自动转存/批量处理链路功能不缺失。
     */
    public void processUpdateBatch(Map<Long, Long> sourceToNew, List<Product> updatedProducts, ShopSyncRule rule, AutoUpdateConfig autoUpdateConfig) {
        
        for (Product sourceProduct : updatedProducts) {
            Long sourceId = sourceProduct.getId();
            Long newProductId = sourceToNew.get(sourceId);
            if (newProductId == null) continue;

            Product target = productMapper.selectById(newProductId);
            if (target == null) continue;
            final LocalDateTime expectedUpdateTime = target.getUpdateTime();

            LocalDateTime sourceUpdate = sourceProduct.getUpdateTime();
            LocalDateTime targetUpdate = target.getUpdateTime() != null ? target.getUpdateTime() : target.getCreateTime();
            if (sourceUpdate != null && targetUpdate != null && !sourceUpdate.isAfter(targetUpdate)) {
                continue;
            }

            boolean hasProcessing = hasProcessingLog(rule.getId(), 2, sourceId);
            if (hasProcessing) continue;

            // 加载商品配置 配置为 true 或 null 时 可以同步 字段编辑过之后不进行同步
            boolean targetUpdatePriceConfig = true;
            boolean targetUpdateBarcodeConfig = true;
            boolean targetUpdateCategoryListConfig = true;
            boolean targetUpdateDescriptionConfig = true;
            boolean targetUpdateInventoryConfig = true;
            boolean targetUpdateNameConfig = true;
            boolean targetUpdateProductCodeConfig = true;
            boolean targetUpdateSpecListConfig = true;
            boolean targetUpdateWeightConfig = true;
            boolean targetUpdateDetailListConfig = true;
            boolean targetUpdateImageListConfig = true;

            String targetAutoUpdateConfigStr = target.getAutoUpdateConfig();
            AutoUpdateConfig targetAutoUpdateConfig = new AutoUpdateConfig();
            if (StrUtil.isNotBlank(targetAutoUpdateConfigStr) || !"{}".equals(targetAutoUpdateConfigStr)) {

                try {
                    targetAutoUpdateConfig = JSONUtil.toBean(targetAutoUpdateConfigStr, AutoUpdateConfig.class);
                    targetUpdatePriceConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getPrice());
                    targetUpdateBarcodeConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getBarcode());
                    targetUpdateCategoryListConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getCategoryList());
                    targetUpdateDescriptionConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getDescription());
                    targetUpdateInventoryConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getInventory());
                    targetUpdateNameConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getName());
                    targetUpdateProductCodeConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getProductCode());
                    targetUpdateSpecListConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getSpecList());
                    targetUpdateWeightConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getWeight());
                    targetUpdateDetailListConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getDetailList());
                    targetUpdateImageListConfig = !Boolean.FALSE.equals(targetAutoUpdateConfig.getImageList());

                    // 全部为 false 时 跳过
                    if (!targetUpdatePriceConfig &&
                        !targetUpdateBarcodeConfig &&
                        !targetUpdateCategoryListConfig &&
                        !targetUpdateDescriptionConfig &&
                        !targetUpdateInventoryConfig &&
                        !targetUpdateNameConfig &&
                        !targetUpdateProductCodeConfig &&
                        !targetUpdateSpecListConfig &&
                        !targetUpdateWeightConfig &&
                        !targetUpdateDetailListConfig &&
                        !targetUpdateImageListConfig
                    ) {
                        continue;
                    }

                } catch (Exception e) {
                }
            }

            ShopSyncLog syncLog = new ShopSyncLog();
            syncLog.setRuleId(rule.getId());
            syncLog.setSyncType(2);
            syncLog.setSourceProductId(sourceId);
            syncLog.setNewProductId(newProductId);
            syncLog.setProductName(sourceProduct.getName());
            syncLog.setStatus(1);
            syncLog.setCreateTime(LocalDateTime.now());

            String beforePrice = target.getPrice();
            String beforeName = target.getName();
            String beforeDescription = target.getDescription();
            String beforeSpecList = target.getSpecList();
            String beforeCategoryList = target.getCategoryList();
            Integer beforeInventory = target.getInventory();
            String beforeBarcode = target.getBarcode();
            String beforeProductCode = target.getProductCode();
            BigDecimal beforeWeight = target.getWeight();
            String beforeImageDocIds = target.getImageDocIds();
            String beforeImageList = target.getImageList();
            String beforeDetailDocIds = target.getDetailDocIds();
            String beforeDetailList = target.getDetailList();

            boolean hasChange = false;

            try {

                Map<String, Object> syncResult = new HashMap<>();
                syncResult.put("sourceUpdateTime", sourceProduct.getUpdateTime());

                // price
                if (Boolean.TRUE.equals(autoUpdateConfig.getPrice()) && targetUpdatePriceConfig) {
                    applyPriceStrategy(target, rule, sourceProduct);
                    applyVisibilityStrategy(target, rule, sourceProduct);
                    hasChange = true;
                    if (!strEquals(target.getPrice(), beforePrice)) {
                        hasChange = true;
                        syncResult.put("beforePrice", beforePrice);
                        syncResult.put("afterPrice", target.getPrice());
                    }
                }

                // name
                if (Boolean.TRUE.equals(autoUpdateConfig.getName()) && targetUpdateNameConfig) {
                    applyNameStrategy(sourceProduct.getName(), target, rule);
                    if (!strEquals(target.getName(), beforeName)) {
                        hasChange = true;
                        syncResult.put("beforeName", beforeName);
                        syncResult.put("afterName", target.getName());
                    }
                }
                
                // description
                if (Boolean.TRUE.equals(autoUpdateConfig.getDescription()) && targetUpdateDescriptionConfig) {
                    applyDescriptionStrategy(sourceProduct.getDescription(), target, rule);
                    if (!strEquals(target.getDescription(), beforeDescription)) {
                        hasChange = true;
                        syncResult.put("beforeDescription", beforeDescription);
                        syncResult.put("afterDescription", target.getDescription());
                    }
                }
                
                // specList
                if (Boolean.TRUE.equals(autoUpdateConfig.getSpecList()) && targetUpdateSpecListConfig) {
                    applySpecStrategy(target, sourceProduct, rule);
                    if (!strEquals(target.getSpecList(), beforeSpecList)) {
                        hasChange = true;
                        syncResult.put("beforeSpecList", beforeSpecList);
                        syncResult.put("afterSpecList", target.getSpecList());
                    }
                }
                
                // categoryList
                final boolean syncCategories = Boolean.TRUE.equals(autoUpdateConfig.getCategoryList()) && targetUpdateCategoryListConfig;
                
                // inventory
                if (Boolean.TRUE.equals(autoUpdateConfig.getInventory()) && targetUpdateInventoryConfig) {
                    if (!intEquals(target.getInventory(), sourceProduct.getInventory())) {
                        target.setInventory(sourceProduct.getInventory());
                        hasChange = true;
                        syncResult.put("beforeInventory", beforeInventory);
                        syncResult.put("afterInventory", target.getInventory());
                    }
                }
                
                // barcode
                if (Boolean.TRUE.equals(autoUpdateConfig.getBarcode()) && targetUpdateBarcodeConfig) {
                    if (!strEquals(target.getBarcode(), sourceProduct.getBarcode())) {
                        target.setBarcode(sourceProduct.getBarcode());
                        hasChange = true;
                        syncResult.put("beforeBarcode", beforeBarcode);
                        syncResult.put("afterBarcode", target.getBarcode());
                    }
                }
                
                // productCode
                if (Boolean.TRUE.equals(autoUpdateConfig.getProductCode()) && targetUpdateProductCodeConfig) {
                    if (!strEquals(target.getProductCode(), sourceProduct.getProductCode())) {
                        target.setProductCode(sourceProduct.getProductCode());
                        hasChange = true;
                        syncResult.put("beforeProductCode", beforeProductCode);
                        syncResult.put("afterProductCode", target.getProductCode());
                    }
                }
                
                // weight
                if (Boolean.TRUE.equals(autoUpdateConfig.getWeight()) && targetUpdateWeightConfig) {
                    if (!bigDecimalEquals(target.getWeight(), sourceProduct.getWeight())) {
                        target.setWeight(sourceProduct.getWeight());
                        hasChange = true;
                        syncResult.put("beforeWeight", beforeWeight);
                        syncResult.put("afterWeight", target.getWeight());
                    }
                }

                // imageList imageDocIdss
                if (Boolean.TRUE.equals(autoUpdateConfig.getImageList()) && targetUpdateImageListConfig) {
                    if (!strEquals(target.getImageList(), sourceProduct.getImageList())
                        || !strEquals(target.getImageDocIds(), sourceProduct.getImageDocIds())
                    ) {
                        target.setImageList(sourceProduct.getImageList());
                        target.setImageDocIds(sourceProduct.getImageDocIds());
                        hasChange = true;
                        syncResult.put("beforeImageDocIds", beforeImageDocIds);
                        syncResult.put("afterImageDocIds", target.getImageDocIds());
                        syncResult.put("beforeImageList", beforeImageList);
                        syncResult.put("afterImageList", target.getImageList());
                    }
                }

                // detailList detailDocIds
                if (Boolean.TRUE.equals(autoUpdateConfig.getDetailList()) && targetUpdateDetailListConfig) {
                    if (!strEquals(target.getDetailList(), sourceProduct.getDetailList())
                        || !strEquals(target.getDetailDocIds(), sourceProduct.getDetailDocIds())
                    ) {
                        target.setDetailList(sourceProduct.getDetailList());
                        target.setDetailDocIds(sourceProduct.getDetailDocIds());
                        hasChange = true;
                        syncResult.put("beforeDetailDocIds", beforeDetailDocIds);
                        syncResult.put("afterDetailDocIds", target.getDetailDocIds());
                        syncResult.put("beforeDetailList", beforeDetailList);
                        syncResult.put("afterDetailList", target.getDetailList());
                    }
                }

                final boolean structure = Boolean.TRUE.equals(autoUpdateConfig.getSpecList()) && targetUpdateSpecListConfig;
                final boolean price = Boolean.TRUE.equals(autoUpdateConfig.getPrice()) && targetUpdatePriceConfig;
                final boolean stock = Boolean.TRUE.equals(autoUpdateConfig.getInventory()) && targetUpdateInventoryConfig;
                final boolean weight = Boolean.TRUE.equals(autoUpdateConfig.getWeight()) && targetUpdateWeightConfig;
                final boolean syncImageList = Boolean.TRUE.equals(autoUpdateConfig.getImageList()) && targetUpdateImageListConfig;
                final boolean syncDetailList = Boolean.TRUE.equals(autoUpdateConfig.getDetailList()) && targetUpdateDetailListConfig;
                final boolean runOcr = (Boolean.TRUE.equals(autoUpdateConfig.getDescription()) && targetUpdateDescriptionConfig)
                        || (Boolean.TRUE.equals(autoUpdateConfig.getImageList()) && targetUpdateImageListConfig)
                        || (Boolean.TRUE.equals(autoUpdateConfig.getDetailList()) && targetUpdateDetailListConfig);
                com.example.ht.ocr.service.TransferOcrProcessingService.PreparedOcr imagePolicy = runOcr
                        ? transferOcrProcessingService.planImages(sourceProduct, target, rule.getUserId(), syncImageList, syncDetailList) : null;
                hasChange |= !strEquals(beforeImageList,target.getImageList()) || !strEquals(beforeImageDocIds,target.getImageDocIds())
                        || !strEquals(beforeDetailList,target.getDetailList()) || !strEquals(beforeDetailDocIds,target.getDetailDocIds());
                final boolean fieldsChanged = hasChange;
                // Only reads precede OCR; category/spec writes remain atomic with the product.
                final boolean categoriesChanged = syncCategories && transferCategoryService.wouldChange(
                        beforeCategoryList, sourceProduct.getCategoryList(), sourceProduct.getCreateUserId(),
                        rule.getUserId(), rule.getCategoryStrategy(), rule.getCustomCategoryList());
                if (!fieldsChanged && !categoriesChanged && !syncSpecAttributes(
                        target, sourceProduct, rule, structure, price, stock, weight, true)) continue;
                com.example.ht.ocr.service.TransferOcrProcessingService.PreparedOcr prepared = runOcr
                        ? transferOcrProcessingService.prepare(target, imagePolicy) : null;
                shopSyncTransactionRunner.run(() -> {
                    boolean changed = fieldsChanged;
                    if (syncCategories) {
                        applyCategoryStrategy(target, sourceProduct, rule);
                        if (!strEquals(target.getCategoryList(), beforeCategoryList)) {
                            changed = true;
                            syncResult.put("beforeCategoryList", beforeCategoryList);
                            syncResult.put("afterCategoryList", target.getCategoryList());
                        }
                    }
                    changed |= syncSpecAttributes(target, sourceProduct, rule, structure, price, stock, weight);
                    if (!changed) return;
                    if (prepared != null) transferOcrProcessingService.applyPrepared(
                            sourceProduct, target, rule.getUserId(), "auto_transfer", prepared);
                    target.setUpdateTime(LocalDateTime.now());
                    // OCR 在事务外耗时执行，防止把期间已经修改的商品覆盖为旧快照。
                    com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Product> unchanged =
                            new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Product>()
                                    .eq(Product::getId, target.getId());
                    if (syncImageList) {
                        unchanged.set(target.getMainImage()==null,Product::getMainImage,null);
                        unchanged.set(target.getMainImageDocId()==null,Product::getMainImageDocId,null);
                    }
                    if (expectedUpdateTime == null) unchanged.isNull(Product::getUpdateTime);
                    else unchanged.eq(Product::getUpdateTime, expectedUpdateTime);
                    if (productMapper.update(target, unchanged) != 1) {
                        throw new IllegalStateException("商品已变化或更新失败，本次转存更新已回滚");
                    }
                    imageSearchProductRebuildTaskService.enqueue(target.getId());
                    eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                            rule.getUserId(), target.getId(), 0L, 0L, Integer.valueOf(1).equals(target.getStatus())));
                    eventPublisher.publishEvent(new ProductUpdatedEvent(target.getId(), rule.getUserId()));
                    syncLog.setSyncResult(JSONUtil.toJsonStr(syncResult));
                    saveSuccessLog(syncLog);
                });
            } catch (Exception e) {
                syncLog.setStatus(3);
                syncLog.setErrorMsg(e.getMessage());
            } finally {
                // 成功日志随商品提交；失败日志在回滚后单独保留。
                if (Integer.valueOf(3).equals(syncLog.getStatus())) {
                    syncLog.setId(null);
                    syncLog.setCompleteTime(LocalDateTime.now());
                    syncLogMapper.insert(syncLog);
                }
            }
        }
    }


    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】genter/1.0.0 侧的方法，三方合并时被整体丢弃，
     * 已导致编译期「找不到符号」；按 ours 侧原样补回，保证自动转存/批量处理链路功能不缺失。
     */
    private LocalDateTime getLastSyncLogTime(Long ruleId, Integer syncType) {
        if (ruleId == null || syncType == null) return null;
        LambdaQueryWrapper<ShopSyncLog> q = new LambdaQueryWrapper<>();
        q.eq(ShopSyncLog::getRuleId, ruleId)
                .eq(ShopSyncLog::getSyncType, syncType)
                .orderByDesc(ShopSyncLog::getCreateTime)
                .last("LIMIT 1")
                .select(ShopSyncLog::getCreateTime);
        ShopSyncLog last = syncLogMapper.selectOne(q);
        return last != null ? last.getCreateTime() : null;
    }


    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】genter/1.0.0 侧的方法，三方合并时被整体丢弃，
     * 已导致编译期「找不到符号」；按 ours 侧原样补回，保证自动转存/批量处理链路功能不缺失。
     */
    private boolean hasProcessingLog(Long ruleId, Integer syncType, Long sourceProductId) {
        LambdaQueryWrapper<ShopSyncLog> q = new LambdaQueryWrapper<>();
        q.eq(ShopSyncLog::getRuleId, ruleId)
                .eq(ShopSyncLog::getSyncType, syncType)
                .eq(ShopSyncLog::getSourceProductId, sourceProductId)
                .in(ShopSyncLog::getStatus, syncType != null && syncType == 3 ? Arrays.asList(1, 4) : Collections.singletonList(1));
        return syncLogMapper.selectCount(q) > 0;
    }


    /**
     * 【2026-10-30 合并冲突解决｜兼容双方】genter/1.0.0 侧的方法，三方合并时被整体丢弃，
     * 已导致编译期「找不到符号」；按 ours 侧原样补回，保证自动转存/批量处理链路功能不缺失。
     */
    public void triggerPriceUpdateOnProductChanged(Long sourceShopId, Long sourceProductId) {
        if (sourceShopId == null || sourceProductId == null) {
            return;
        }
        try {
            Product sourceProduct = productMapper.selectById(sourceProductId);
            if (sourceProduct == null || !Objects.equals(sourceProduct.getCreateUserId(), sourceShopId)) {
                return;
            }
            if (!Objects.equals(sourceProduct.getStatus(), 1)) {
                return;
            }

            LambdaQueryWrapper<ShopSyncRule> ruleQuery = new LambdaQueryWrapper<>();
            ruleQuery.eq(ShopSyncRule::getSourceShopId, sourceShopId)
                    .eq(ShopSyncRule::getSyncStatus, 1)
                    .eq(ShopSyncRule::getAutoUpdatePrice, true);
            List<ShopSyncRule> rules = syncRuleMapper.selectList(ruleQuery);
            if (rules == null || rules.isEmpty()) {
                return;
            }

            for (ShopSyncRule rule : rules) {
                if (rule == null || Objects.equals(rule.getUserId(), sourceShopId)) {
                    continue;
                }
                try {
                    Map<Long, Long> mapping = getSyncedProductMapping(rule.getId(),
                            Collections.singletonList(sourceProductId));
                    Long targetProductId = mapping.get(sourceProductId);
                    if (targetProductId == null) {
                        continue;
                    }

                    Product target = productMapper.selectById(targetProductId);
                    if (target == null) {
                        continue;
                    }

                    shopSyncTransactionRunner.run(() -> {
                        applyPriceStrategy(target, rule, sourceProduct);

                        if (Boolean.TRUE.equals(rule.getAutoUpdateStock())) {
                            syncInventoryAndSpecs(target, sourceProduct, rule);
                        }

                        target.setUpdateTime(LocalDateTime.now());
                        productMapper.updateById(target);
                        imageSearchProductRebuildTaskService.enqueue(target.getId());
                        eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                                rule.getUserId(), target.getId(), 0L, 0L,
                                Integer.valueOf(1).equals(target.getStatus())));

                        ShopSyncLog syncLog = new ShopSyncLog();
                        syncLog.setRuleId(rule.getId());
                        syncLog.setSyncType(2);
                        syncLog.setSourceProductId(sourceProductId);
                        syncLog.setNewProductId(targetProductId);
                        syncLog.setProductName(sourceProduct.getName());
                        syncLog.setStatus(2);
                        syncLog.setCreateTime(LocalDateTime.now());
                        syncLog.setCompleteTime(LocalDateTime.now());

                        Map<String, Object> syncResult = new HashMap<>();
                        syncResult.put("trigger", "event");
                        syncResult.put("afterPrice", target.getPrice());
                        syncLog.setSyncResult(JSONUtil.toJsonStr(syncResult));
                        syncLogMapper.insert(syncLog);
                    });

                    log.info("[自动转存-改价事件] 同步成功 - ruleId={}, sourceId={}, targetId={}",
                            rule.getId(), sourceProductId, targetProductId);
                } catch (Exception e) {
                    log.error("[自动转存-改价事件] 单规则处理失败 - ruleId={}, sourceId={}",
                            rule.getId(), sourceProductId, e);
                }
            }
        } catch (Exception e) {
            log.error("[自动转存-改价事件] 处理失败 - sourceShopId={}, productId={}",
                    sourceShopId, sourceProductId, e);
        }
    }

}
