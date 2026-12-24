package com.example.ht.imagesearch.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 商品文档索引补漏巡检（gap sweeper）：把「新上架商品 → sys_product_doc_index」这段断链兜住。
 *
 * <p><b>为什么需要</b>：`sys_product_doc_index` 是「这个商品有哪些图片」的唯一来源，
 * 但它有两个写入方，其中一个不在本进程：</p>
 * <ul>
 *   <li>本服务（ht-backend）：手动发布 {@code ProductServiceImpl.addProduct}、
 *       搬家 {@code MoveService} 会同步写索引行 —— 正常；</li>
 *   <li><b>外部商品同步服务（ht-sync-products，独立进程 / 独立 jar）</b>：
 *       {@code ShopSyncServiceImpl.executeSyncOperation} 只 {@code productMapper.insert}，
 *       全类不含 {@code sys_product_doc_index} / {@code ProductDocIndex} 的任何引用
 *       （对部署包的 {@code strings} 取证），因此它创建的商品（{@code source_type=4}，
 *       一键转发/自动同步，占全库约 89%）在自己名下<b>永远没有索引行</b>。</li>
 * </ul>
 *
 * <p>后果就是甲方看到的「新上架的数据都没有」：新商品在
 * 「搜图服务→查看→同步状态」里要么候选图/明细为空，要么因为 id 空间与上一代
 * 商品重叠而挂到别人的旧索引行上（明细里全是 6 月的、document 已不存在的图）。</p>
 *
 * <p><b>本巡检做什么</b>：定期找出「名下没有任何一条 {@code create_time >= 自身 create_time}
 * 的索引行」的在架商品（新商品的索引行不可能早于商品行本身，因此这个判据可以
 * 精确识别出「自己的索引行缺失」），按商品当前的
 * {@code main_image_doc_id} / {@code image_doc_ids} / {@code detail_doc_ids}
 * <b>补齐</b>索引行并投递向量同步任务。</p>
 *
 * <p><b>只补不删</b>：既有行（包括 id 撞号的上一代行）一律不动。历史孤儿行/错位行的
 * 批量清理是数据修复动作，需单独确认后执行，不在本巡检职责内。</p>
 *
 * <p><b>开关</b>：默认关闭（{@code image-search.product-index-sweeper-enabled=false}），
 * 避免在未确认的部署上自动批量写数据。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductDocIndexGapSweeper {

    private final JdbcTemplate jdbcTemplate;
    private final ProductMapper productMapper;
    private final ProductDocIndexService productDocIndexService;
    private final ImageSearchClientConfig config;

    /** 同一商品的最小重试间隔，防止「无法补齐」的商品占满每轮批次（不落库，纯内存节流）。 */
    private static final long RETRY_GUARD_MS = 10L * 60L * 1000L;

    /**
     * 判断「索引行是否属于本商品」时允许的时间容差（秒）。
     *
     * <p>商品行 create_time 由 Java 写入、索引行由 MySQL {@code NOW()} 写入，
     * 两列都是无小数秒的 {@code datetime}（四舍五入到秒），因此插入顺序正确时
     * 也可能出现索引行比商品行早 1 秒。留 5 秒容差避免把已建好索引的商品误判为缺行。</p>
     */
    private static final int CREATE_TIME_TOLERANCE_SECONDS = 5;

    private final Map<Long, Long> lastAttemptAt = new ConcurrentHashMap<>();

    @Scheduled(fixedDelayString = "${image-search.product-index-sweeper-interval-ms:10000}")
    public void scheduledSweep() {
        if (!Boolean.TRUE.equals(config.getProductIndexSweeperEnabled())) {
            return;
        }
        try {
            sweepOnce();
        } catch (Exception e) {
            log.error("商品文档索引补漏巡检失败", e);
        }
    }

    /**
     * 跑一轮巡检。
     *
     * @return 本轮实际补齐了索引行的商品数
     */
    public int sweepOnce() {
        long start = System.currentTimeMillis();
        List<Long> candidates = findGapProductIds();
        if (candidates.isEmpty()) {
            return 0;
        }
        int repaired = 0;
        int inserted = 0;
        for (Long productId : candidates) {
            Long last = lastAttemptAt.get(productId);
            long now = System.currentTimeMillis();
            if (last != null && now - last < RETRY_GUARD_MS) {
                continue;
            }
            lastAttemptAt.put(productId, now);
            try {
                Product product = productMapper.selectById(productId);
                if (product == null) {
                    continue;
                }
                int rows = productDocIndexService.fillMissingByProduct(product);
                if (rows > 0) {
                    repaired++;
                    inserted += rows;
                    log.info("商品文档索引补漏: productId={}, 新增索引行={}, 商品创建时间={}",
                            productId, rows, product.getCreateTime());
                }
            } catch (Exception e) {
                log.error("商品文档索引补漏失败: productId={}", productId, e);
            }
        }
        if (repaired > 0) {
            log.info("商品文档索引补漏巡检完成: 候选={}, 补齐商品={}, 新增行={}, 耗时={}ms",
                    candidates.size(), repaired, inserted, System.currentTimeMillis() - start);
        }
        pruneRetryGuard();
        return repaired;
    }

    /**
     * 找出「自己的索引行缺失」的在架商品（最新的优先）。
     *
     * <p>判据：存在图片文档，且 {@code sys_product_doc_index} 里没有任何一条
     * {@code create_time >= p.create_time} 的行。商品行之后才可能产生它自己的索引行，
     * 因此「全部行都早于商品行」= 这些行必然属于同号的其它代商品（或根本没有行）。</p>
     *
     * <p>容差 {@link #CREATE_TIME_TOLERANCE_SECONDS} 秒：两边的时间来源不同
     * （商品行是 Java {@code LocalDateTime.now()}，索引行是 MySQL {@code NOW()}），
     * 且两者都是无小数秒的 {@code datetime}，插入顺序正常时也可能出现索引行比商品行
     * "早 1 秒"（实测 32015：商品 create_time=22:11:20，索引行=22:11:19）。
     * 不留容差会把已正确建索引的商品误判为缺行。</p>
     */
    private List<Long> findGapProductIds() {
        int lookbackHours = resolveLookbackHours();
        long minProductId = resolveMinProductId();
        int batchSize = resolveBatchSize();
        try {
            return jdbcTemplate.queryForList(
                    "SELECT p.id FROM sys_product p "
                            + "WHERE p.deleted = 0 AND p.id >= ? "
                            + "AND p.create_time >= DATE_SUB(NOW(), INTERVAL ? HOUR) "
                            + "AND (p.main_image_doc_id IS NOT NULL "
                            + "     OR (p.image_doc_ids IS NOT NULL AND p.image_doc_ids NOT IN ('', '[]'))) "
                            + "AND NOT EXISTS (SELECT 1 FROM sys_product_doc_index i "
                            + "                WHERE i.product_id = p.id AND i.create_time >= "
                            + "                      DATE_SUB(p.create_time, INTERVAL " + CREATE_TIME_TOLERANCE_SECONDS + " SECOND)) "
                            + "ORDER BY p.id DESC LIMIT ?",
                    Long.class, minProductId, lookbackHours, batchSize);
        } catch (Exception e) {
            log.error("查询缺索引行商品失败", e);
            return new ArrayList<>();
        }
    }

    private void pruneRetryGuard() {
        long now = System.currentTimeMillis();
        lastAttemptAt.entrySet().removeIf(entry -> now - entry.getValue() > RETRY_GUARD_MS);
    }

    private int resolveBatchSize() {
        Integer value = config.getProductIndexSweeperBatchSize();
        return value == null ? 200 : Math.max(1, Math.min(value, 2000));
    }

    private int resolveLookbackHours() {
        Integer value = config.getProductIndexSweeperLookbackHours();
        return value == null ? 72 : Math.max(1, Math.min(value, 24 * 365));
    }

    private long resolveMinProductId() {
        Long value = config.getProductIndexSweeperMinProductId();
        return value == null || value < 0L ? 0L : value;
    }
}
