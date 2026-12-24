package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.shop.entity.ShopDomainDeployTask;
import com.example.ht.shop.entity.ShopDomainOperationLog;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopDomainDeployTaskMapper;
import com.example.ht.shop.mapper.ShopDomainOperationLogMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.util.UserAvatarResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * 管理端「操作历史（绑定/解绑/更换域名）」列表读取 + 展示字段组装。
 *
 * <p>甲方需求：历史列表要显示<b>用户昵称/头像</b>「历史列表用户昵称 头像显示出来」，
 * 以及<b>管理员审核状态 + 部署状态</b>「历史记录显示管理员审核状态 部署状态」。</p>
 *
 * <p>设计取舍：<b>不给 shop_domain_operation_log 加列</b>，全部用关联查询组装。</p>
 * <ul>
 *   <li>昵称 / 头像 → {@code sys_user}（头像按「sys_doc 文档 URL &gt; avatar_url &gt; avatar_name」解析成可访问地址）</li>
 *   <li>审核状态 / 审核说明 → {@code shop_info.custom_domain_audit_status / custom_domain_audit_reason}</li>
 *   <li>部署状态 → {@code shop_domain_deploy_task}（按 店铺+域名 取最新一条），
 *       该域名没有任何部署任务时回退到 {@code shop_info.custom_domain_deploy_status}</li>
 * </ul>
 *
 * <p>健壮性：本类只做「附加信息」，任何一步取数失败都只把对应字段留空并记 warn，
 * <b>绝不</b>让 {@code GET /admin/shop-link-domains/operation-log} 整体失败 ——
 * 老字段（id/shopId/userId/action/domainName/operator/remark/createTime）的返回值与改动前完全一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopDomainOperationLogQueryService {

    /** 一次最多返回的历史条数（与改动前一致，避免管理端一次拉爆） */
    private static final int MAX_ROWS = 500;

    /** 商家端「域名变更记录」每页上限（防止前端传超大 size 把库/网络拖垮） */
    private static final int MAX_PAGE_SIZE = 50;

    /** 商家端「域名变更记录」每页默认条数（与页面"每页 5 条"一致） */
    private static final int DEFAULT_PAGE_SIZE = 5;

    /** 部署状态对外词表（前端只认这 5 个值） */
    private static final String DEPLOY_STATUS_DEPLOYING = "DEPLOYING";
    private static final String DEPLOY_STATUS_SUCCESS = "SUCCESS";
    private static final String DEPLOY_STATUS_FAILED = "FAILED";
    private static final String DEPLOY_STATUS_CANCELLED = "CANCELLED";
    private static final String DEPLOY_STATUS_NOT_DEPLOYED = "NOT_DEPLOYED";

    /** 审核状态词表（与「域名审核」Tab 同源：shop_info.custom_domain_audit_status） */
    private static final String AUDIT_STATUS_PENDING = "PENDING";
    private static final String AUDIT_STATUS_APPROVED = "APPROVED";
    private static final String AUDIT_STATUS_REJECTED = "REJECTED";

    /** 审核状态中文（与前端「域名审核」Tab 的 auditStatusText 文案一字不差） */
    private static final Map<String, String> AUDIT_STATUS_TEXT = buildAuditStatusText();

    /** 部署状态中文 */
    private static final Map<String, String> DEPLOY_STATUS_TEXT = buildDeployStatusText();

    /** shop_info.custom_domain_deploy_status 的三个取值（见 V20260915 迁移注释） */
    private static final String SHOP_DEPLOY_PENDING = "PENDING_DEPLOY";
    private static final String SHOP_DEPLOY_ACTIVE = "ACTIVE";
    private static final String SHOP_DEPLOY_FAILED = "DEPLOY_FAILED";
    /** 驳回/解绑时由 ShopDomainDeployTaskServiceImpl.cancelDeployForRejection 写入（甲方第 2 条） */
    private static final String SHOP_DEPLOY_CANCELLED = "CANCELLED";

    /** 变更类型中文（甲方第 8 条历史列表展示） */
    private static final Map<String, String> CHANGE_TYPE_TEXT = buildChangeTypeText();

    /** remark 里 "A -> B" 形态（新旧地址） */
    private static final java.util.regex.Pattern ARROW_PATTERN =
            java.util.regex.Pattern.compile("([^\\s:：>]+)\\s*->\\s*([^\\s]+)");

    /** remark 里 "…: http://a.com" 单地址形态（绑定/解绑） */
    private static final java.util.regex.Pattern SINGLE_ADDRESS_PATTERN =
            java.util.regex.Pattern.compile("(https?://[^\\s]+)");

    private final ShopDomainOperationLogMapper domainOperationLogMapper;
    private final ShopInfoMapper shopInfoMapper;
    private final ShopDomainDeployTaskMapper deployTaskMapper;
    private final UserMapper userMapper;
    private final UserAvatarResolver userAvatarResolver;

    /**
     * 查询操作历史（筛选条件与排序、上限都与改动前完全一致），并补齐展示字段。
     */
    public List<ShopDomainOperationLog> list(Long userId, Long shopId, String action) {
        LambdaQueryWrapper<ShopDomainOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(ShopDomainOperationLog::getUserId, userId);
        }
        if (shopId != null) {
            wrapper.eq(ShopDomainOperationLog::getShopId, shopId);
        }
        if (StringUtils.hasText(action)) {
            wrapper.eq(ShopDomainOperationLog::getAction, action.trim().toUpperCase());
        }
        wrapper.orderByDesc(ShopDomainOperationLog::getId).last("LIMIT " + MAX_ROWS);
        List<ShopDomainOperationLog> rows = domainOperationLogMapper.selectList(wrapper);
        enrich(rows);
        return rows;
    }

    /**
     * 分页查询操作历史（2026-10-31：商家端「域名变更记录」改成服务端分页）。
     *
     * <p>背景：商家端页面是"固定高度区域 + 每页 5 条"。原来接口一次性返回（最多 500 条），
     * 前端本地切片翻页，导致"共 n 条"其实是"已取到的条数"，历史超过上限时数字不准，
     * 也拿不到更早的记录。这里补一个真分页：每页只取 size 条，同时返回 total 供前端算页数。</p>
     *
     * <p>约束与边界：</p>
     * <ul>
     *   <li>page/size 为空或非法时回落默认值（page=1、size=5），保证老调用方行为可预期；</li>
     *   <li>size 上限 {@link #MAX_PAGE_SIZE}，防止一次拉太多；</li>
     *   <li>只做只读查询：不写库、不改审核/部署状态；</li>
     *   <li>排序与 {@link #list} 保持一致（id 倒序＝最新在前），展示字段同样走 {@link #enrich} 补齐，
     *       避免两个入口出现两套口径。</li>
     * </ul>
     *
     * @param userId 店主用户ID（商家端固定传当前登录用户，防越权）
     * @param shopId 店铺ID
     * @param page   页码，从 1 开始
     * @param size   每页条数
     * @return 分页结果（含总条数），永不返回 null
     */
    public PageResult page(Long userId, Long shopId, Integer page, Integer size) {
        int safeSize = (size == null || size <= 0) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        int safePage = (page == null || page <= 0) ? 1 : page;

        // 总数与当页数据各用**独立**的 wrapper：MyBatis-Plus 的 wrapper 是有状态的，
        // 同一个实例先 selectCount 再追加 order by/limit 复用到 selectList，
        // 依赖实现细节（不同版本对 select 子句/lastSql 的处理不一致），分开构造最稳。
        Long total = domainOperationLogMapper.selectCount(buildFilter(userId, shopId));
        long safeTotal = total == null ? 0L : total;
        if (safeTotal == 0L) {
            return new PageResult(Collections.emptyList(), 0L, safePage, safeSize);
        }
        LambdaQueryWrapper<ShopDomainOperationLog> pageWrapper = buildFilter(userId, shopId)
                .orderByDesc(ShopDomainOperationLog::getId)
                // offset 用 long 计算，避免 page 很大时 int 溢出；safeSize/safePage 已限幅，无注入风险
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<ShopDomainOperationLog> rows = domainOperationLogMapper.selectList(pageWrapper);
        enrich(rows);
        return new PageResult(rows, safeTotal, safePage, safeSize);
    }

    /**
     * 构造操作历史的过滤条件（userId/shopId 可为空，表示不限制）。
     * 抽出来是为了让"计数"和"取当页数据"用各自独立的 wrapper，避免状态互相影响。
     */
    private LambdaQueryWrapper<ShopDomainOperationLog> buildFilter(Long userId, Long shopId) {
        LambdaQueryWrapper<ShopDomainOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(ShopDomainOperationLog::getUserId, userId);
        }
        if (shopId != null) {
            wrapper.eq(ShopDomainOperationLog::getShopId, shopId);
        }
        return wrapper;
    }

    /**
     * 分页结果容器（只给接口层用，避免为 4 个字段再建一个 DTO 文件）。
     * rows 已由 {@link #enrich} 补齐展示字段；total 是过滤条件下的总条数（不是本次返回条数）。
     */
    public static class PageResult {
        private final List<ShopDomainOperationLog> rows;
        private final Long total;
        private final Integer page;
        private final Integer size;

        public PageResult(List<ShopDomainOperationLog> rows, Long total, Integer page, Integer size) {
            this.rows = rows;
            this.total = total;
            this.page = page;
            this.size = size;
        }

        public List<ShopDomainOperationLog> getRows() {
            return rows;
        }

        public Long getTotal() {
            return total;
        }

        public Integer getPage() {
            return page;
        }

        public Integer getSize() {
            return size;
        }
    }

    // ==================== 组装 ====================

    private void enrich(List<ShopDomainOperationLog> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Map<Long, User> users = loadUsers(rows);
        Map<Long, String> avatarUrls = resolveAvatarUrls(users.values());
        Map<Long, ShopInfo> shops = loadShops(rows);
        Map<String, ShopDomainDeployTask> latestTaskByKey = loadDeployTasks(rows, null);
        Map<String, ShopDomainDeployTask> latestDeployTaskByKey =
                loadDeployTasks(rows, ShopDomainDeployTaskService.ACTION_DEPLOY);

        for (ShopDomainOperationLog row : rows) {
            if (row == null) {
                continue;
            }
            applyUser(row, users, avatarUrls);
            applyChangeDetail(row);
            ShopInfo shop = row.getShopId() == null ? null : shops.get(row.getShopId());
            applyAuditStatus(row, shop, latestDeployTaskByKey);
            applyDeployStatus(row, shop, latestTaskByKey);
        }
    }

    /**
     * 甲方第 8 条：把「http 换 https / 换域名」这次变更的<b>旧值 → 新值、变更类型</b>解析出来。
     *
     * <p>写入口径（{@code ShopServiceImpl#recordDomainOperation} 的 remark，2026-09-22 起）：
     * <ul>
     *   <li>绑定：{@code 商家绑定自定义域名: http://a.com}</li>
     *   <li>更换：{@code 更换自定义域名: http://a.com -> https://b.com}</li>
     *   <li>协议：{@code 更换自定义域名（协议变更 http -> https）: http://a.com -> https://a.com}</li>
     *   <li>证书：{@code 更换自定义域名（HTTPS 证书/私钥变更）: https://a.com -> https://a.com}</li>
     *   <li>解绑：{@code 商家解绑自定义域名: http://a.com}</li>
     * </ul>
     * 老记录（本格式之前写的、以及线上既有的
     * {@code 更换自定义域名: a.com -> a.com} 裸域名形态）解析结果为：
     * old/new 取解析到的值，取不到 new 时回落到 {@code domainName}；
     * {@link #changeType} 仍按 action 判定，因此至少能看出"绑定/解绑/更换"。</p>
     */
    private void applyChangeDetail(ShopDomainOperationLog row) {
        String action = row.getAction() == null ? "" : row.getAction().trim().toUpperCase();
        String remark = row.getRemark() == null ? "" : row.getRemark();
        String oldValue = null;
        String newValue = null;
        Matcher arrow = ARROW_PATTERN.matcher(remark);
        if (arrow.find()) {
            oldValue = normalizeAddress(arrow.group(1));
            newValue = normalizeAddress(arrow.group(2));
        } else {
            Matcher single = SINGLE_ADDRESS_PATTERN.matcher(remark);
            if (single.find()) {
                // 绑定/解绑：remark 里只有一个地址
                newValue = normalizeAddress(single.group(1));
            }
        }
        if (!StringUtils.hasText(newValue)) {
            newValue = normalizeAddress(row.getDomainName());
        }
        if (!StringUtils.hasText(oldValue)) {
            oldValue = null;
        }
        row.setOldValue(oldValue);
        row.setNewValue("UNBIND".equals(action) ? null : newValue);

        String changeType;
        if ("BIND".equals(action)) {
            changeType = "BIND";
        } else if ("UNBIND".equals(action)) {
            changeType = "UNBIND";
        } else if (remark.contains("协议变更")) {
            changeType = "CHANGE_PROTOCOL";
        } else if (remark.contains("证书")) {
            changeType = "CHANGE_CERT";
        } else if (oldValue != null && newValue != null && oldValue.equalsIgnoreCase(newValue)) {
            // 老记录：域名相同但确实记了一次 CHANGE（多为只换协议/换证书，历史文案无法区分）
            changeType = "CHANGE_PROTOCOL";
        } else if (oldValue != null && newValue != null) {
            changeType = "CHANGE_DOMAIN";
        } else {
            changeType = "UNKNOWN";
        }
        row.setChangeType(changeType);
        row.setChangeTypeText(CHANGE_TYPE_TEXT.get(changeType));
    }

    /** 去掉箭头两侧的空白/引号，空串归一成 null */
    private static String normalizeAddress(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim().replaceAll("^[\"'“”]|[\"'“”]$", "").trim();
        return text.isEmpty() ? null : text;
    }

    /** 批量取用户（含昵称、头像字段）；失败只记 warn，不让接口挂掉 */
    private Map<Long, User> loadUsers(List<ShopDomainOperationLog> rows) {
        Set<Long> userIds = rows.stream()
                .filter(Objects::nonNull)
                .map(ShopDomainOperationLog::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            List<User> users = userMapper.selectBatchIds(userIds);
            if (users == null || users.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<Long, User> result = new HashMap<>();
            for (User user : users) {
                if (user != null && user.getId() != null) {
                    result.put(user.getId(), user);
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("操作历史：批量查询用户失败，昵称/头像留空: userIds={}, error={}", userIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** 头像统一走 UserAvatarResolver（文档 URL > avatarUrl > avatarName）→ 保证是可访问地址 */
    private Map<Long, String> resolveAvatarUrls(Collection<User> users) {
        if (users == null || users.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            Map<Long, String> urls = userAvatarResolver.resolveByUserId(users);
            return urls == null ? Collections.emptyMap() : urls;
        } catch (Exception e) {
            log.warn("操作历史：解析用户头像失败，头像留空: error={}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** 批量取店铺（审核状态 / 审核说明 / 当前部署状态都在 shop_info 上） */
    private Map<Long, ShopInfo> loadShops(List<ShopDomainOperationLog> rows) {
        Set<Long> shopIds = rows.stream()
                .filter(Objects::nonNull)
                .map(ShopDomainOperationLog::getShopId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (shopIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            List<ShopInfo> shops = shopInfoMapper.selectBatchIds(shopIds);
            if (shops == null || shops.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<Long, ShopInfo> result = new HashMap<>();
            for (ShopInfo shop : shops) {
                if (shop != null && shop.getId() != null) {
                    result.put(shop.getId(), shop);
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("操作历史：批量查询店铺失败，审核状态/部署状态留空: shopIds={}, error={}", shopIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 批量取部署任务，按「店铺ID|域名」保留最新一条（一次查询，避免 N+1）。
     *
     * @param actionFilter null=不限动作（取最新任务，用于部署状态）；
     *                     DEPLOY=只要部署动作（用于反推「曾审核通过」）
     */
    private Map<String, ShopDomainDeployTask> loadDeployTasks(List<ShopDomainOperationLog> rows, String actionFilter) {
        Set<Long> shopIds = rows.stream()
                .filter(Objects::nonNull)
                .map(ShopDomainOperationLog::getShopId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (shopIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            LambdaQueryWrapper<ShopDomainDeployTask> wrapper = new LambdaQueryWrapper<ShopDomainDeployTask>()
                    .in(ShopDomainDeployTask::getShopId, shopIds);
            if (StringUtils.hasText(actionFilter)) {
                wrapper.eq(ShopDomainDeployTask::getAction, actionFilter);
            }
            wrapper.orderByDesc(ShopDomainDeployTask::getId);
            List<ShopDomainDeployTask> tasks = deployTaskMapper.selectList(wrapper);
            if (tasks == null || tasks.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<String, ShopDomainDeployTask> result = new HashMap<>();
            for (ShopDomainDeployTask task : tasks) {
                if (task == null) {
                    continue;
                }
                String key = deployKey(task.getShopId(), task.getDomain());
                if (key == null) {
                    continue;
                }
                // 已按 id 倒序，第一次出现的就是最新那条
                result.putIfAbsent(key, task);
            }
            return result;
        } catch (Exception e) {
            // 最典型：目标库没有 shop_domain_deploy_task 表（见 V20260915 迁移注释）。
            // 这种情况下部署状态回退成 shop_info.custom_domain_deploy_status，接口照常返回。
            log.warn("操作历史：查询域名部署任务失败，部署状态回退店铺当前状态: {}",
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            return Collections.emptyMap();
        }
    }

    // ==================== 单行赋值 ====================

    private void applyUser(ShopDomainOperationLog row, Map<Long, User> users, Map<Long, String> avatarUrls) {
        if (row.getUserId() == null) {
            return;
        }
        row.setUserAvatar(avatarUrls.get(row.getUserId()));
        User user = users.get(row.getUserId());
        if (user == null) {
            return;
        }
        String nickname = null;
        if (StringUtils.hasText(user.getNickname())) {
            nickname = user.getNickname().trim();
        } else if (StringUtils.hasText(user.getUsername())) {
            // 没设昵称时回退用户名，避免这一列整片空白
            nickname = user.getUsername().trim();
        }
        row.setUserNickname(nickname);
    }

    /**
     * 管理员审核状态。取数优先级：
     * <ol>
     *   <li>历史行域名 == 店铺<b>当前</b>自定义域名 → 直接用 shop_info 上的审核状态 + 审核说明（最准，含驳回原因）</li>
     *   <li>否则只要该域名有 <b>DEPLOY</b> 部署任务 → 判为「已通过」：
     *       {@code enqueueDeploy} 只在审核通过后调用（自动审核通过 / 管理员点通过 / 管理端部署按钮，
     *       后者也有 APPROVED 前置校验），因此存在部署任务即证明它曾审核通过</li>
     *   <li>都取不到 → 留空（前端显示 “-”）</li>
     * </ol>
     * 注意：解绑时 {@code ShopServiceImpl}（约 967-972 行）会把 shop_info 的审核字段整体清空，
     * 所以解绑行永远不会命中 1)，实际由 2) 兜底；从未审核通过就被解绑的域名，旧数据里确实无法还原。
     */
    private void applyAuditStatus(ShopDomainOperationLog row, ShopInfo shop,
                                  Map<String, ShopDomainDeployTask> latestDeployTaskByKey) {
        String rowDomain = normalizeDomain(row.getDomainName());
        if (shop != null && rowDomain != null && rowDomain.equals(normalizeDomain(shop.getCustomDomain()))) {
            String status = shop.getCustomDomainAuditStatus();
            row.setAuditStatus(status);
            row.setAuditStatusText(AUDIT_STATUS_TEXT.get(status));
            row.setAuditReason(shop.getCustomDomainAuditReason());
            return;
        }
        if (latestDeployTaskByKey.containsKey(deployKey(row.getShopId(), row.getDomainName()))) {
            row.setAuditStatus(AUDIT_STATUS_APPROVED);
            row.setAuditStatusText(AUDIT_STATUS_TEXT.get(AUDIT_STATUS_APPROVED));
        }
    }

    /**
     * 部署状态（归一化：部署中/成功/失败/已取消/未部署）。
     * 取该「店铺+域名」最新一条部署任务（含 REMOVE 解绑任务），没有任务时回退
     * shop_info.custom_domain_deploy_status（且要求该域名正是店铺当前域名，避免张冠李戴）。
     */
    private void applyDeployStatus(ShopDomainOperationLog row, ShopInfo shop,
                                   Map<String, ShopDomainDeployTask> latestTaskByKey) {
        ShopDomainDeployTask task = latestTaskByKey.get(deployKey(row.getShopId(), row.getDomainName()));
        String status = task == null ? null : normalizeTaskStatus(task.getStatus());
        if (status == null && shop != null
                && normalizeDomain(row.getDomainName()) != null
                && normalizeDomain(row.getDomainName()).equals(normalizeDomain(shop.getCustomDomain()))) {
            status = normalizeShopDeployStatus(shop.getCustomDomainDeployStatus());
        }
        if (status == null) {
            status = DEPLOY_STATUS_NOT_DEPLOYED;
        }
        row.setDeployStatus(status);
        row.setDeployStatusText(DEPLOY_STATUS_TEXT.get(status));
    }

    // ==================== 小工具 ====================

    private static String normalizeTaskStatus(String taskStatus) {
        if (!StringUtils.hasText(taskStatus)) {
            return null;
        }
        switch (taskStatus.trim().toUpperCase()) {
            case ShopDomainDeployTaskService.STATUS_PENDING:
            case ShopDomainDeployTaskService.STATUS_PROCESSING:
                return DEPLOY_STATUS_DEPLOYING;
            case ShopDomainDeployTaskService.STATUS_SUCCESS:
                return DEPLOY_STATUS_SUCCESS;
            case ShopDomainDeployTaskService.STATUS_FAILED:
                return DEPLOY_STATUS_FAILED;
            case ShopDomainDeployTaskService.STATUS_CANCELLED:
                return DEPLOY_STATUS_CANCELLED;
            default:
                return null;
        }
    }

    private static String normalizeShopDeployStatus(String shopDeployStatus) {
        if (!StringUtils.hasText(shopDeployStatus)) {
            return null;
        }
        switch (shopDeployStatus.trim().toUpperCase()) {
            case SHOP_DEPLOY_PENDING:
                return DEPLOY_STATUS_DEPLOYING;
            case SHOP_DEPLOY_ACTIVE:
                return DEPLOY_STATUS_SUCCESS;
            case SHOP_DEPLOY_FAILED:
                return DEPLOY_STATUS_FAILED;
            case SHOP_DEPLOY_CANCELLED:
                // 甲方第 2 条：审核驳回/商家解绑后部署被撤销
                return DEPLOY_STATUS_CANCELLED;
            default:
                return null;
        }
    }

    /** 域名归一化：去空白/小写/去掉协议前缀与末尾斜杠，用于跨表比对 */
    private static String normalizeDomain(String domain) {
        if (!StringUtils.hasText(domain)) {
            return null;
        }
        String normalized = domain.trim().toLowerCase();
        if (normalized.startsWith("http://")) {
            normalized = normalized.substring(7);
        } else if (normalized.startsWith("https://")) {
            normalized = normalized.substring(8);
        }
        normalized = normalized.replaceAll("/+$", "");
        return normalized.isEmpty() ? null : normalized;
    }

    private static String deployKey(Long shopId, String domain) {
        String normalized = normalizeDomain(domain);
        if (shopId == null || normalized == null) {
            return null;
        }
        return shopId + "|" + normalized;
    }

    private static Map<String, String> buildAuditStatusText() {
        Map<String, String> map = new HashMap<>();
        map.put(AUDIT_STATUS_PENDING, "待审核");
        map.put(AUDIT_STATUS_APPROVED, "已通过");
        map.put(AUDIT_STATUS_REJECTED, "未通过");
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> buildDeployStatusText() {
        Map<String, String> map = new HashMap<>();
        map.put(DEPLOY_STATUS_DEPLOYING, "部署中");
        map.put(DEPLOY_STATUS_SUCCESS, "成功");
        map.put(DEPLOY_STATUS_FAILED, "失败");
        map.put(DEPLOY_STATUS_CANCELLED, "已取消");
        map.put(DEPLOY_STATUS_NOT_DEPLOYED, "未部署");
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> buildChangeTypeText() {
        Map<String, String> map = new HashMap<>();
        map.put("BIND", "绑定域名");
        map.put("UNBIND", "解绑域名");
        map.put("CHANGE_DOMAIN", "更换域名");
        map.put("CHANGE_PROTOCOL", "协议变更(http↔https)");
        map.put("CHANGE_CERT", "证书变更");
        map.put("UNKNOWN", "变更");
        return Collections.unmodifiableMap(map);
    }
}
