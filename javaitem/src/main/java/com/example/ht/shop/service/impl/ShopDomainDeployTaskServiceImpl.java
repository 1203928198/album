package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.shop.dto.DomainDeployTaskDTO;
import com.example.ht.shop.entity.ShopDomainDeployTask;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopDomainDeployTaskMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopDomainDeployTaskServiceImpl implements ShopDomainDeployTaskService {

    private final ShopDomainDeployTaskMapper taskMapper;
    private final ShopInfoMapper shopInfoMapper;

    /**
     * 文案列宽上限，与库表对齐：
     * {@code shop_info.custom_domain_deploy_reason} 与 {@code shop_domain_deploy_task.error_message}
     * 都是 varchar(1000)（严格模式下超长会直接抛 "Data too long"）。
     * 【2026-10-31 自查加固】抽成常量：拼接"上次部署失败原因"时需要先按它算剩余预算，
     * 避免把最该保留的 openssl 报错截掉，也避免两处硬编码 1000 各自漂移。
     */
    private static final int DEPLOY_REASON_MAX_LEN = 1000;

    /**
     * 建 DEPLOY 部署任务。
     *
     * <p><b>审核门禁（甲方第 6 条：绑定必须经管理端审核通过才生效）</b>：
     * 入口统一卡在 {@code custom_domain_audit_status = APPROVED}。
     * 任何模式（人工审核 / 自动审核）都必须先落 APPROVED 才允许走到这里，
     * 未审核（PENDING）、被驳回（REJECTED）、换域名后重新进入待审的，一律拒绝部署。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopDomainDeployTask enqueueDeploy(ShopInfo shop) {
        if (shop == null || !StringUtils.hasText(shop.getCustomDomain())) {
            throw new IllegalArgumentException("自有域名不存在");
        }
        // 审核门禁：状态从库里重读，避免调用方拿着内存里的旧对象绕过判定
        ShopInfo current = shop.getId() == null ? null : shopInfoMapper.selectById(shop.getId());
        String auditStatus = current != null ? current.getCustomDomainAuditStatus() : shop.getCustomDomainAuditStatus();
        if (!"APPROVED".equals(auditStatus)) {
            throw new IllegalStateException("自有域名尚未审核通过，不能部署（当前审核状态：" + auditStatus + "）");
        }
        cancelPending(shop.getId());
        ShopDomainDeployTask task = buildTask(shop, ACTION_DEPLOY);
        taskMapper.insert(task);
        markPending(shop, "等待证书部署器处理");
        return task;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopDomainDeployTask enqueueRemoval(ShopInfo shop) {
        if (shop == null || !StringUtils.hasText(shop.getCustomDomain())) {
            return null;
        }
        cancelPending(shop.getId());
        ShopDomainDeployTask task = buildTask(shop, ACTION_REMOVE);
        task.setCertDocId(null);
        task.setPrivateKeyDocId(null);
        taskMapper.insert(task);
        return task;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DomainDeployTaskDTO claimNext(String workerId) {
        String normalizedWorkerId = StringUtils.hasText(workerId) ? workerId.trim() : "default-worker";
        for (int i = 0; i < 5; i++) {
            ShopDomainDeployTask task = taskMapper.selectOne(new LambdaQueryWrapper<ShopDomainDeployTask>()
                    .eq(ShopDomainDeployTask::getStatus, STATUS_PENDING)
                    .orderByAsc(ShopDomainDeployTask::getId)
                    .last("limit 1"));
            if (task == null) {
                return null;
            }
            LocalDateTime now = LocalDateTime.now();
            int updated = taskMapper.update(null, new LambdaUpdateWrapper<ShopDomainDeployTask>()
                    .eq(ShopDomainDeployTask::getId, task.getId())
                    .eq(ShopDomainDeployTask::getStatus, STATUS_PENDING)
                    .set(ShopDomainDeployTask::getStatus, STATUS_PROCESSING)
                    .set(ShopDomainDeployTask::getWorkerId, normalizedWorkerId)
                    .set(ShopDomainDeployTask::getClaimedTime, now)
                    .set(ShopDomainDeployTask::getUpdateTime, now));
            if (updated == 1) {
                task.setStatus(STATUS_PROCESSING);
                task.setWorkerId(normalizedWorkerId);
                return toDTO(task);
            }
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long taskId, boolean success, String configVersion, String errorMessage) {
        ShopDomainDeployTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("部署任务不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(success ? STATUS_SUCCESS : STATUS_FAILED);
        task.setConfigVersion(configVersion);
        task.setErrorMessage(trimError(errorMessage));
        task.setFinishedTime(now);
        task.setUpdateTime(now);
        if (!success) {
            task.setRetryCount((task.getRetryCount() == null ? 0 : task.getRetryCount()) + 1);
        }
        taskMapper.updateById(task);

        ShopInfo shop = shopInfoMapper.selectById(task.getShopId());
        if (shop != null && ACTION_DEPLOY.equals(task.getAction())
                && task.getDomain().equalsIgnoreCase(String.valueOf(shop.getCustomDomain()))) {
            // 甲方第 2/6 条：部署器回调不能无条件写 ACTIVE。
            // 任务被领取（PROCESSING）之后，管理员可能已驳回、或商家已解绑/换了域名；
            // 这种情况下配置虽然写进了 nginx，也**不得**把店铺标成"已生效"（假状态），
            // 并且要补一条 REMOVE 任务把入口拆掉（"未审核/被驳回不得替换访问入口"）。
            boolean auditStillApproved = "APPROVED".equals(shop.getCustomDomainAuditStatus());
            if (success && !auditStillApproved) {
                shop.setCustomDomainDeployStatus(STATUS_CANCELLED);
                shop.setCustomDomainDeployReason("审核状态已变更为未通过，本次部署结果已撤销（部署任务 #"
                        + task.getId() + "）");
                shop.setCustomDomainDeployTime(now);
                shopInfoMapper.updateById(shop);
                try {
                    cancelPending(shop.getId());
                    ShopDomainDeployTask removal = buildTask(shop, ACTION_REMOVE);
                    removal.setCertDocId(null);
                    removal.setPrivateKeyDocId(null);
                    taskMapper.insert(removal);
                } catch (Exception e) {
                    // 拆卸失败只记日志：不能因为回调里的补偿动作把部署器回调整体打成失败
                    log.warn("审核未通过状态下撤销域名入口失败，需人工确认: shopId={}, domain={}, error={}",
                            shop.getId(), shop.getCustomDomain(), e.getMessage());
                }
                return;
            }
            shop.setCustomDomainDeployStatus(success ? "ACTIVE" : "DEPLOY_FAILED");
            shop.setCustomDomainDeployReason(success ? "域名配置已生效" : trimError(errorMessage));
            shop.setCustomDomainDeployTime(now);
            shopInfoMapper.updateById(shop);
        }
    }

    /**
     * 审核驳回 / 商家解绑时撤销部署（甲方第 2 条）。
     *
     * <p>三件事：1) 取消已排队（PENDING）与待重试（FAILED）的部署任务；
     * 2) 若此前已经排队或已生效，补一条 REMOVE 任务让部署器拆掉 nginx server 块，
     * 域名不再是可用入口；3) 店铺部署状态置 {@code CANCELLED}（不是 null、也不是留着 ACTIVE）。</p>
     *
     * <p>已经处于 PENDING_DEPLOY/ACTIVE 之外（未部署、已取消、失败）时只做第 1、3 步，
     * 不产生多余的 REMOVE 任务。</p>
     *
     * <p><b>【2026-10-31 需求「开发账号绑定https域名会卡住」：保留部署失败的原始原因】</b></p>
     * <p>原来做什么：这里直接用新的 {@code reason}（"自动审核未通过，部署已取消：<检测结论>"
     * 或"商家解绑…"）整体覆盖 {@code custom_domain_deploy_reason}。</p>
     * <p>为什么要改：部署器回调失败时 {@code complete(success=false)} 已经把真实原因写进去了
     * （例如 {@code openssl pkey failed: Could not read key from /tmp/.../private.key}，
     * 即"私钥框里放的是证书"），随后自动/人工审核不通过或商家重传又会走到本方法，
     * 那句关键原因被覆盖成一句笼统的"部署已取消"，商家界面上再也看不到为什么失败，
     * 只能反复重传同一个错文件 —— 实测测试库有 9 条 https 部署就是这个形态
     * （{@code shop_domain_deploy_task.error_message} 里有 openssl 原因，而店铺行只剩"已取消"）。</p>
     * <p>改成什么：若进入本方法前部署状态是 {@code DEPLOY_FAILED} 且原有原因非空，
     * 把原原因拼在新原因后面一起保存（列宽 1000 字符，超长按 {@link #trimError} 截断），
     * 商家与管理端都能同时看到"这次为什么被取消"和"上次部署为什么失败"。</p>
     * <p>预期行为：状态语义不变（仍然是 {@code CANCELLED} + "部署已取消"），只是不再丢信息。
     * 副作用：{@code custom_domain_deploy_reason} 文案变长（≤1000），前端是该字段原样展示，
     * 不需要改接口。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelDeployForRejection(ShopInfo shop, String reason) {
        if (shop == null || shop.getId() == null) {
            return false;
        }
        String previous = shop.getCustomDomainDeployStatus();
        // 进入本方法前是否处于"部署器已回调失败"状态：是的话原原因里有 openssl 等关键信息，不能丢
        boolean previousDeployFailed = "DEPLOY_FAILED".equalsIgnoreCase(previous);
        String previousReason = shop.getCustomDomainDeployReason();
        boolean needTeardown = "PENDING_DEPLOY".equalsIgnoreCase(previous) || "ACTIVE".equalsIgnoreCase(previous);
        boolean createdRemoval = false;
        if (needTeardown && StringUtils.hasText(shop.getCustomDomain())) {
            // enqueueRemoval 内部先 cancelPending，再插入 REMOVE 任务
            enqueueRemoval(shop);
            createdRemoval = true;
        } else {
            cancelPending(shop.getId());
        }
        String nextReason = StringUtils.hasText(reason)
                ? reason
                : "审核未通过/已解绑，部署已取消";
        if (previousDeployFailed && StringUtils.hasText(previousReason)) {
            // 【2026-10-31 自查加固】拼接时把原原因放在尾部，而 trimError 是从头截断到 1000 字符 ——
            // 文案一旦超长，先被砍掉的正好是最该保留的 openssl 报错。这里改成"先给原原因留位，
            // 只对新原因做压缩"，保证部署器给出的失败原因永远完整可读。
            String extra = "；上次部署失败原因：" + previousReason.trim();
            int budget = DEPLOY_REASON_MAX_LEN - extra.length();
            if (budget < 0) {
                // 极端的超长原原因：整体按列宽截断，仍有 trimError 兜底
                budget = 0;
            }
            String head = nextReason.length() > budget
                    ? nextReason.substring(0, Math.max(0, budget - 1)) + "…"
                    : nextReason;
            nextReason = head + extra;
            log.warn("部署已取消但保留上次失败原因: shopId={}, domain={}, reason={}",
                    shop.getId(), shop.getCustomDomain(), nextReason);
        }
        shop.setCustomDomainDeployStatus(STATUS_CANCELLED);
        shop.setCustomDomainDeployReason(trimError(nextReason));
        shop.setCustomDomainDeployTime(LocalDateTime.now());
        shopInfoMapper.updateById(shop);
        return createdRemoval;
    }

    private ShopDomainDeployTask buildTask(ShopInfo shop, String action) {
        LocalDateTime now = LocalDateTime.now();
        ShopDomainDeployTask task = new ShopDomainDeployTask();
        task.setShopId(shop.getId());
        task.setUserId(shop.getUserId());
        task.setAction(action);
        task.setDomain(shop.getCustomDomain());
        task.setProtocol("http".equalsIgnoreCase(shop.getCustomDomainProtocol()) ? "http" : "https");
        task.setCertDocId(shop.getCustomDomainCertDocId());
        task.setPrivateKeyDocId(shop.getCustomDomainPrivateKeyDocId());
        task.setStatus(STATUS_PENDING);
        task.setRetryCount(0);
        task.setConfigVersion(now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        task.setCreateTime(now);
        task.setUpdateTime(now);
        return task;
    }

    @Override
    public void cancelPending(Long shopId) {
        if (shopId == null) {
            return;
        }
        taskMapper.update(null, new LambdaUpdateWrapper<ShopDomainDeployTask>()
                .eq(ShopDomainDeployTask::getShopId, shopId)
                .in(ShopDomainDeployTask::getStatus, STATUS_PENDING, STATUS_FAILED)
                .set(ShopDomainDeployTask::getStatus, STATUS_CANCELLED)
                .set(ShopDomainDeployTask::getUpdateTime, LocalDateTime.now()));
    }

    private void markPending(ShopInfo shop, String reason) {
        shop.setCustomDomainDeployStatus("PENDING_DEPLOY");
        shop.setCustomDomainDeployReason(reason);
        shop.setCustomDomainDeployTime(null);
        shopInfoMapper.updateById(shop);
    }

    private DomainDeployTaskDTO toDTO(ShopDomainDeployTask task) {
        DomainDeployTaskDTO dto = new DomainDeployTaskDTO();
        dto.setId(task.getId());
        dto.setShopId(task.getShopId());
        dto.setAction(task.getAction());
        dto.setDomain(task.getDomain());
        dto.setProtocol(task.getProtocol());
        dto.setCertDocId(task.getCertDocId());
        dto.setPrivateKeyDocId(task.getPrivateKeyDocId());
        dto.setConfigVersion(task.getConfigVersion());
        return dto;
    }

    private String trimError(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        // 列宽常量见类头 DEPLOY_REASON_MAX_LEN（varchar(1000)），原来这里写死 1000
        return text.length() > DEPLOY_REASON_MAX_LEN ? text.substring(0, DEPLOY_REASON_MAX_LEN) : text;
    }
}
