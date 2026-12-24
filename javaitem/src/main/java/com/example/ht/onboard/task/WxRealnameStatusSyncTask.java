package com.example.ht.onboard.task;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.onboard.constant.MerchantOnboardWxConfigConstants;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.onboard.service.MerchantOnboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

/**
 * 商户进件状态定时同步
 * 1. 微信实名认证状态同步：针对 WAITTING_FOR_AUDIT / EDITTING / FREEZED 等待处理状态，每5分钟主动拉取汇付最新状态
 * 2. 业务开通中状态同步：针对进件已通过但协议未签署/渠道未返回的商户，每5分钟主动查询汇付最新状态推动流程
 * 3. 微信商户绑定（wxConfig）兜底：TRIGGERING 卡死回滚 + INIT 卡死重新触发/写终态
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WxRealnameStatusSyncTask {

    private static final long TRIGGERING_STALE_THRESHOLD_MS = 5 * 60 * 1000L;
    private static final long BUSI_QUERY_COOLDOWN_MS = 5 * 60 * 1000L;
    /** 微信商户绑定卡死阈值与最大重试次数：与业务判定共用同一常量（历史上两处不一致导致终态分支不可达） */
    private static final long WX_CONFIG_TRIGGERING_STALE_THRESHOLD_MS =
            MerchantOnboardWxConfigConstants.WX_CONFIG_STALE_THRESHOLD_MS;
    private static final int WX_CONFIG_MAX_RETRY_COUNT =
            MerchantOnboardWxConfigConstants.WX_CONFIG_MAX_RETRY_COUNT;

    private final MerchantOnboardService onboardService;
    private final MerchantOnboardMapper onboardMapper;

    /**
     * 每5分钟扫描处于微信实名处理中/待处理状态的商户，主动拉取最新状态
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void syncWxRealnameAuditingStatus() {
        List<MerchantOnboard> list = onboardMapper.selectList(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getWxStatus, "R")
                .in(MerchantOnboard::getWxApplymentStat,
                    "APPLYMENT_STATE_WAITTING_FOR_AUDIT",
                    "APPLYMENT_STATE_EDITTING",
                    "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT",
                    "APPLYMENT_STATE_FREEZED",
                    "APPLYMENT_STATE_PASSED")
                .eq(MerchantOnboard::getAgreementStatus, "Y")
        );

        log.info("[微信实名同步] 扫描到 {} 条待处理记录", list.size());

        for (MerchantOnboard mo : list) {
            try {
                onboardService.queryAndSyncWxRealNameAuthStatus(mo.getHuifuId());
                // 避免瞬时并发，每条间隔1秒
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("[微信实名同步] 线程中断");
                break;
            } catch (Exception e) {
                log.warn("[微信实名同步] 同步失败: huifuId={}, error={}",
                    mo.getHuifuId(), e.getMessage());
            }
        }
    }

    /**
     * 每5分钟扫描处于 TRIGGERING 且长时间未推进的微信实名记录，主动解除锁定并重查状态。
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void recoverStaleWxApplymentTriggering() {
        Date threshold = new Date(System.currentTimeMillis() - TRIGGERING_STALE_THRESHOLD_MS);
        List<MerchantOnboard> list = onboardMapper.selectList(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                .lt(MerchantOnboard::getUpdateTime, threshold)
        );

        if (list.isEmpty()) {
            return;
        }
        log.warn("[TRIGGERING 兜底-实名] 扫描到 {} 条卡死记录", list.size());

        for (MerchantOnboard mo : list) {
            try {
                log.warn("[TRIGGERING 兜底-实名] 发现卡死: applyNo={}, huifuId={}, updateTime={}",
                    mo.getApplyNo(), mo.getHuifuId(), mo.getUpdateTime());
                int rolled = onboardMapper.update(null,
                    new LambdaUpdateWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getId, mo.getId())
                        .eq(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                        .set(MerchantOnboard::getWxApplymentStat, null)
                        .set(MerchantOnboard::getUpdateTime, new Date())
                );
                if (rolled == 0) {
                    continue;
                }
                onboardService.queryAndSyncWxRealNameAuthStatus(mo.getHuifuId());
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("[TRIGGERING 兜底-实名] 恢复失败: huifuId={}, error={}", mo.getHuifuId(), e.getMessage());
            }
        }
    }

    /**
     * 每5分钟扫描处于 TRIGGERING 且长时间未推进的微信商户绑定记录，回滚为可人工重试状态。
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void recoverStaleWxConfigTriggering() {
        Date threshold = new Date(System.currentTimeMillis() - WX_CONFIG_TRIGGERING_STALE_THRESHOLD_MS);
        List<MerchantOnboard> list = onboardMapper.selectList(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                .and(w -> w
                    .lt(MerchantOnboard::getWxConfigTriggerTime, threshold)
                    .or()
                    .isNull(MerchantOnboard::getWxConfigTriggerTime)
                )
        );

        if (list.isEmpty()) {
            return;
        }
        log.warn("[TRIGGERING 兜底-wxConfig] 扫描到 {} 条卡死记录", list.size());

        for (MerchantOnboard mo : list) {
            try {
                log.warn("[TRIGGERING 兜底-wxConfig] 发现卡死: applyNo={}, huifuId={}, triggerTime={}, retryCount={}",
                    mo.getApplyNo(), mo.getHuifuId(), mo.getWxConfigTriggerTime(), mo.getWxConfigRetryCount());

                int retryCount = mo.getWxConfigRetryCount() == null ? 0 : mo.getWxConfigRetryCount();
                boolean exhausted = retryCount >= WX_CONFIG_MAX_RETRY_COUNT;

                LambdaUpdateWrapper<MerchantOnboard> uw = new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, mo.getId())
                    .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                    .set(MerchantOnboard::getUpdateTime, new Date());

                if (exhausted) {
                    // 跑满：打终态，前端出"重新绑定"按钮
                    uw.set(MerchantOnboard::getWxStatus, "N")
                      .set(MerchantOnboard::getWxConfigStatus, "FAILED")
                      .set(MerchantOnboard::getWxConfigError, "微信商户绑定超时，请重新开通")
                      .set(MerchantOnboard::getBusiOpenError, "微信商户绑定超时，请重新开通");
                } else {
                    // 未跑满：回滚到可继续推进的状态，wxStatus 不动保持 R
                    uw.set(MerchantOnboard::getWxConfigStatus, "INIT")
                      .set(MerchantOnboard::getWxConfigError, null)
                      .set(MerchantOnboard::getBusiOpenError, null);
                }
                onboardMapper.update(null, uw);
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("[TRIGGERING 兜底-wxConfig] 恢复失败: huifuId={}, error={}", mo.getHuifuId(), e.getMessage());
            }
        }
    }

    /**
     * 每5分钟扫描“绑定未推进”的微信商户绑定记录（wx_config_status 为空 / INIT）并重新推进。
     *
     * <p>为什么需要：{@link #recoverStaleWxConfigTriggering()} 会把超时/跑满的 TRIGGERING 回滚成 INIT，
     * 而原实现只扫描 TRIGGERING，回滚后的记录再也不会被任何任务处理——这正是“绑定一直卡在绑定中”的另一半原因。</p>
     *
     * <p>扫描条件：wxStatus=R（等绑定）+ 协议已签(Y) + 已授权成功(1) + 曾触发过绑定
     * （wx_config_trigger_time 非空，排除从未触发过的新记录）+ 更新已超过卡死阈值。</p>
     *
     * <p>处理策略（保守、幂等、收敛）：重试次数已跑满 → 写 FAILED/N 终态（该状态不再匹配本任务与 TRIGGERING 兜底，
     * 只能由用户人工重绑，人工重绑会清零计数）；未跑满 → 走正常查询链路重新触发绑定，
     * 触发成功会使 retry_count +1，因此最多再兜 MAX 轮即进入终态，不会无限重试。
     * 本方法不会触碰正在正常 TRIGGERING 的记录。</p>
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void recoverStaleWxConfigInit() {
        Date threshold = new Date(System.currentTimeMillis() - WX_CONFIG_TRIGGERING_STALE_THRESHOLD_MS);
        List<MerchantOnboard> list = onboardMapper.selectList(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getWxStatus, "R")
                .eq(MerchantOnboard::getAgreementStatus, "Y")
                .eq(MerchantOnboard::getWxAuthorizeStat, "1")
                .isNotNull(MerchantOnboard::getWxConfigTriggerTime)
                .and(w -> w
                    .isNull(MerchantOnboard::getWxConfigStatus)
                    .or().eq(MerchantOnboard::getWxConfigStatus, "")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "INIT")
                )
                .lt(MerchantOnboard::getUpdateTime, threshold)
        );

        if (list.isEmpty()) {
            return;
        }
        log.warn("[WX_CONFIG 兜底-INIT] 扫描到 {} 条绑定未推进记录", list.size());

        for (MerchantOnboard mo : list) {
            try {
                int retryCount = mo.getWxConfigRetryCount() == null ? 0 : mo.getWxConfigRetryCount();
                log.warn("[WX_CONFIG 兜底-INIT] 卡死记录: applyNo={}, huifuId={}, wxConfigStatus={}, retryCount={}, triggerTime={}",
                    mo.getApplyNo(), mo.getHuifuId(), mo.getWxConfigStatus(), retryCount, mo.getWxConfigTriggerTime());

                if (retryCount >= WX_CONFIG_MAX_RETRY_COUNT) {
                    // 跑满：写终态（wxStatus=N + wxConfigStatus=FAILED）。该状态不再匹配本方法（只扫 INIT）
                    // 与 recoverStaleWxConfigTriggering（只扫 TRIGGERING），因此不会被反复扫描；
                    // 前端据 wxStatus=N + wxConfigStatus=FAILED 展示“重新绑定”，由人工重试重新开始。
                    int finished = onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, mo.getId())
                            .eq(MerchantOnboard::getWxStatus, "R")
                            .and(w -> w
                                .isNull(MerchantOnboard::getWxConfigStatus)
                                .or().eq(MerchantOnboard::getWxConfigStatus, "")
                                .or().eq(MerchantOnboard::getWxConfigStatus, "INIT")
                            )
                            .set(MerchantOnboard::getWxStatus, "N")
                            .set(MerchantOnboard::getWxConfigStatus, "FAILED")
                            .set(MerchantOnboard::getWxConfigError, "微信商户绑定超时，请重新绑定")
                            .set(MerchantOnboard::getBusiOpenError, "微信商户绑定超时，请重新绑定")
                            .set(MerchantOnboard::getUpdateTime, new Date())
                    );
                    log.warn("[WX_CONFIG 兜底-INIT] 重试已跑满，写终态: applyNo={}, huifuId={}, affected={}, retryCount={}",
                        mo.getApplyNo(), mo.getHuifuId(), finished, retryCount);
                    continue;
                }

                // 未跑满：走正常链路重新推进。内部只有满足 shouldTriggerWxConfig 时才会真正触发绑定调用，
                // 触发成功即 wx_config_retry_count +1，因此最多再兜 MAX 轮就会落到上面的终态分支。
                onboardService.queryAndSyncWxRealNameAuthStatus(mo.getHuifuId());
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("[WX_CONFIG 兜底-INIT] 重新推进失败: huifuId={}, error={}", mo.getHuifuId(), e.getMessage());
            }
        }
    }

    /**
     * 每30分钟扫描业务开通中但协议未签署/渠道未返回的商户，主动查询汇付最新状态推动流程
     *
     * 扫描条件：进件已通过(APPROVED) + 有huifuId + 协议未签署(非Y) + 业务开通中(PROCESSING)
     *
     * 执行链路：
     * queryAndSyncMerchantBasicdata(huifuId)
     *   → 同步渠道状态（wxStatus: null → R）
     *   → 同步协议状态（agreementStatus: null → Y）
     *   → 发现 wxStatus=R → 自动调 queryAndSyncWxRealNameAuthStatus
     *     → 实名认证通过后自动触发 wxMerchantConfig
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void syncBusiProcessingStatus() {
        Date cooldownBefore = new Date(System.currentTimeMillis() - BUSI_QUERY_COOLDOWN_MS);
        List<MerchantOnboard> list = onboardMapper.selectList(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getStatus, "APPROVED")
                .isNotNull(MerchantOnboard::getHuifuId)
                .ne(MerchantOnboard::getHuifuId, "")
                .eq(MerchantOnboard::getBusiOpenStatus, "PROCESSING")
                .and(w -> w
                    .isNull(MerchantOnboard::getLastQueryTime)
                    .or()
                    .lt(MerchantOnboard::getLastQueryTime, cooldownBefore)
                )
        );

        log.info("[业务开通同步] 扫描到 {} 条 PROCESSING 商户", list.size());

        for (MerchantOnboard mo : list) {
            try {
                log.info("[业务开通同步] 开始同步: applyNo={}, huifuId={}, agreementStatus={}, lastQueryTime={}",
                    mo.getApplyNo(), mo.getHuifuId(), mo.getAgreementStatus(), mo.getLastQueryTime());
                try {
                    onboardService.queryAndSyncMerchantBasicdata(mo.getHuifuId());
                } finally {
                    onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, mo.getId())
                            .set(MerchantOnboard::getLastQueryTime, new Date())
                    );
                }
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("[业务开通同步] 线程中断");
                break;
            } catch (Exception e) {
                log.warn("[业务开通同步] 同步失败: huifuId={}, error={}",
                    mo.getHuifuId(), e.getMessage());
            }
        }
    }
}
