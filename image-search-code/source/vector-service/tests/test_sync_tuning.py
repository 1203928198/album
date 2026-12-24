"""限速/认领批次/认领顺序/流水线重叠推导的纯函数断言（不连接 Qdrant/MySQL/ES）。

覆盖：
* 缺省（``SYNC_TASK_CLAIM_SECONDS=0``）必须与改动前完全一致；
* 限速关闭（``SYNC_IMAGES_PER_SECOND<=0``）时不做速率推导；
* 按机器规格调大限速后批次联动，并被"半个租约"与上限封顶；
* 令牌桶 burst 至少覆盖一次推理批；
* ``SYNC_CLAIM_ORDER`` 默认 fifo（= 改动前行为）、方向是闭集白名单、非法值回落 fifo；
* ``SYNC_PIPELINE_*`` 默认关闭、深度/线程数有上界（内存与核数约束）。
"""

import math

from app.sync_tuning import (
    CLAIM_ORDER_FIFO,
    CLAIM_ORDER_NEWEST,
    DEFAULT_CLAIM_BATCH_MAX,
    DEFAULT_SYNC_CLAIM_ORDER,
    DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS,
    DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED,
    DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH,
    MAX_SYNC_PIPELINE_DOWNLOAD_WORKERS,
    MAX_SYNC_PIPELINE_INFLIGHT_IMAGES,
    MAX_SYNC_PIPELINE_PREFETCH_DEPTH,
    claim_order_sql_direction,
    coerce_sync_claim_order,
    coerce_sync_pipeline_overlap_enabled,
    resolve_burst_capacity,
    resolve_claim_batch_size,
    resolve_sync_pipeline_download_workers,
    resolve_sync_pipeline_prefetch_depth,
)


def test_claim_batch_is_unchanged_when_derivation_is_disabled():
    # 2026-09-20 起模板现值：prod 限速 8、test 限速 12；这里用"推导关闭"的旧值组合
    # （rate=2/batch=10、rate=5/batch=1）断言"关了推导就原样返回显式批次"，
    # 这正是改动前的行为，与模板现值无关。
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=0.0,
            sync_images_per_second=2.0,
            lease_seconds=180,
        )
        == 10
    )
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=1,
            sync_task_claim_seconds=0.0,
            sync_images_per_second=5.0,
            lease_seconds=180,
        )
        == 1
    )


def test_claim_batch_is_not_derived_when_rate_limiter_is_off():
    # rate<=0 表示限速关闭（吞吐由 CPU 决定），此时不能用速率推导，保持显式值。
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=64,
            sync_task_claim_seconds=15.0,
            sync_images_per_second=0.0,
            lease_seconds=180,
        )
        == 64
    )


def test_claim_batch_scales_with_rate_per_machine():
    # 15 秒工作量：rate=2 → 30；rate=8 → 120；rate=20 → 300
    for rate, expected in ((2.0, 30), (8.0, 120), (20.0, 300)):
        assert (
            resolve_claim_batch_size(
                explicit_batch_size=10,
                sync_task_claim_seconds=15.0,
                sync_images_per_second=rate,
                lease_seconds=180,
            )
            == expected
        ), rate


def test_claim_batch_rounds_up_so_small_rates_still_claim_work():
    # rate=0.5、15 秒 → ceil(7.5)=8（不能因取整变成 7 而少吃令牌）
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=1,
            sync_task_claim_seconds=15.0,
            sync_images_per_second=0.5,
            lease_seconds=180,
        )
        == 8
    )
    # 极低速率也要至少认领 1 条，否则 Worker 会空转。
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=1.0,
            sync_images_per_second=0.05,
            lease_seconds=180,
        )
        == 1
    )


def test_claim_batch_is_capped_by_half_a_lease():
    # rate=200、claim_seconds=60 → 目标 12000 条，但"半个租约"只允许 200*60/2=6000 条，
    # 再被 maximum=5000 收口；避免一轮认领超过租约可处理量而集体过期重试。
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=60.0,
            sync_images_per_second=200.0,
            lease_seconds=60,
        )
        == 5000
    )
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=60.0,
            sync_images_per_second=100.0,
            lease_seconds=60,
            maximum=10_000,
        )
        == 3000
    )
    # 短租约 + 低速率：rate=2、lease=10 → 半个租约 10 条，目标 30 被夹到 10。
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=15.0,
            sync_images_per_second=2.0,
            lease_seconds=10,
        )
        == 10
    )


def test_claim_batch_never_exceeds_maximum_or_drops_below_one():
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=3600.0,
            sync_images_per_second=1000.0,
            lease_seconds=180,
            maximum=1,
        )
        == 1
    )
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=3600.0,
            sync_images_per_second=1000.0,
            lease_seconds=180,
        )
        == DEFAULT_CLAIM_BATCH_MAX
    )
    # 非法/零值入参一律归一
    assert (
        resolve_claim_batch_size(
            explicit_batch_size=0,
            sync_task_claim_seconds=15.0,
            sync_images_per_second=2.0,
            lease_seconds=180,
        )
        == 30
    )


def test_burst_capacity_covers_one_embedding_batch():
    # 生产：EMBEDDING_BATCH_SIZE=4、rate=2 → burst=4（一次 embed 批不被拆成多段等待）
    assert resolve_burst_capacity(2.0, 4) == 4
    # rate 较高时 burst 跟到 1 秒的令牌量
    assert resolve_burst_capacity(20.0, 4) == 20
    # 限速关闭仍返回 1，不会出现 0 容量死锁
    assert resolve_burst_capacity(0.0, 1) == 1
    assert resolve_burst_capacity(-5.0, 8) == 8


def test_derived_claim_batch_stays_within_parameter_budget():
    # 解析结果不用作 SQL 占位符数量上限，但必须有限，避免一次性把整表读进内存。
    for rate in (0.5, 2.0, 8.0, 20.0, 100.0, 1000.0):
        resolved = resolve_claim_batch_size(
            explicit_batch_size=10,
            sync_task_claim_seconds=15.0,
            sync_images_per_second=rate,
            lease_seconds=180,
        )
        assert 1 <= resolved <= DEFAULT_CLAIM_BATCH_MAX
        if rate * 15 <= DEFAULT_CLAIM_BATCH_MAX:
            assert resolved == math.ceil(rate * 15)


# ---------------------------------------------------------------------------
# 认领顺序（SYNC_CLAIM_ORDER）
# ---------------------------------------------------------------------------
def test_claim_order_defaults_to_fifo_so_default_behaviour_is_unchanged():
    assert DEFAULT_SYNC_CLAIM_ORDER == CLAIM_ORDER_FIFO == "fifo"
    # fifo -> ASC = 队列里 id 最小（最老）的任务先被认领 = 改动前的先到先得。
    assert claim_order_sql_direction(CLAIM_ORDER_FIFO) == "ASC"
    assert claim_order_sql_direction(CLAIM_ORDER_NEWEST) == "DESC"
    # 缺省/空值必须回落默认（fifo），不能默默切成 newest。
    assert coerce_sync_claim_order(None) == CLAIM_ORDER_FIFO
    assert coerce_sync_claim_order("") == CLAIM_ORDER_FIFO
    assert coerce_sync_claim_order("  ") == CLAIM_ORDER_FIFO


def test_claim_order_accepts_case_and_whitespace_variants():
    for raw in ("newest", "NEWEST", " Newest ", "newest\n"):
        assert coerce_sync_claim_order(raw) == CLAIM_ORDER_NEWEST
    for raw in ("fifo", "FIFO", " Fifo "):
        assert coerce_sync_claim_order(raw) == CLAIM_ORDER_FIFO


def test_claim_order_falls_back_to_fifo_and_warns_on_invalid_values(caplog):
    # 非法值不抛异常；回落 fifo（安全方向）而不是 newest（可能饿死老任务）。
    for bogus in ("asc", "desc", "oldest", "lifo", "newest ", "1", "true", "0", None, 42):
        # 注意 "newest " 之类的写法会先被 strip，属合法值；这里逐个核对。
        normalized = str(bogus or "").strip().lower()
        expected = (
            CLAIM_ORDER_NEWEST
            if normalized == CLAIM_ORDER_NEWEST
            else CLAIM_ORDER_FIFO
        )
        assert coerce_sync_claim_order(bogus) == expected, bogus
    assert "falling back to 'fifo'" in caplog.text


def test_claim_order_direction_is_a_closed_whitelist():
    # ORDER BY 的 ASC/DESC 是语法关键字，不能被绑定参数替代；方向只能来自闭集映射，
    # 任何非法/注入式输入都收敛到默认方向，绝不回显输入本身。
    for bogus in (
        "ASC",
        "DESC",
        "desc",
        "oldest",
        "newest; DROP TABLE image_search_sync_task",
        "t.id DESC",
        None,
        "",
        0,
        [],
    ):
        assert claim_order_sql_direction(bogus) == "ASC", bogus
    assert claim_order_sql_direction("NEWEST") == "DESC"


# ---------------------------------------------------------------------------
# 取图/推理流水线重叠（SYNC_PIPELINE_*）
# ---------------------------------------------------------------------------
def test_pipeline_overlap_is_disabled_by_default():
    assert DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED is False
    # 无法解析/空值同样回落 false —— 配错时保持改动前行为。
    assert coerce_sync_pipeline_overlap_enabled(None) is False
    assert coerce_sync_pipeline_overlap_enabled("") is False
    assert coerce_sync_pipeline_overlap_enabled("maybe") is False
    assert coerce_sync_pipeline_overlap_enabled(False) is False
    assert coerce_sync_pipeline_overlap_enabled("false") is False


def test_pipeline_overlap_switch_parses_common_true_spellings():
    for raw in (True, "true", "TRUE", " True ", "1", "yes", "on", 1):
        assert coerce_sync_pipeline_overlap_enabled(raw) is True, raw


def test_pipeline_prefetch_depth_defaults_and_clamps():
    assert DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH == 2
    # 生产窗口 = max(IMAGE_DOWNLOAD_CONCURRENCY, EMBEDDING_BATCH_SIZE) = max(2, 4) = 4：
    # 32 张在飞图预算 -> 深度上界 8，与硬上限 8 相同。
    assert resolve_sync_pipeline_prefetch_depth(2, window_size=4) == 2
    assert resolve_sync_pipeline_prefetch_depth(99, window_size=4) == (
        MAX_SYNC_PIPELINE_PREFETCH_DEPTH
    )
    # 窗口更大时深度自动收紧（内存保护）：窗口 16 -> 32//16 = 2。
    assert resolve_sync_pipeline_prefetch_depth(8, window_size=16) == 2
    # 窗口超过预算时仍至少允许 1 窗领先（否则重叠退化成串行）。
    assert resolve_sync_pipeline_prefetch_depth(8, window_size=64) == 1
    # 非法/<=0 回落默认值，而不是 1（1 也是可用的，但会白白少一层缓冲）。
    for bogus in (None, "", "abc", 0, -3, True):
        assert resolve_sync_pipeline_prefetch_depth(bogus, window_size=4) == (
            DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH
        ), bogus


def test_pipeline_prefetch_depth_never_exceeds_inflight_image_budget():
    # 关键内存不变量：深度 × 窗口不超过"在飞解码图"预算（4 核 4G / 2560MiB 容器）。
    for window in (1, 2, 4, 8, 16, 32):
        depth = resolve_sync_pipeline_prefetch_depth(
            MAX_SYNC_PIPELINE_PREFETCH_DEPTH, window_size=window
        )
        assert depth >= 1
        assert depth * window <= MAX_SYNC_PIPELINE_INFLIGHT_IMAGES or depth == 1


def test_pipeline_download_workers_fall_back_to_configured_concurrency():
    assert DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS == 0
    # 0（默认）= 沿用 IMAGE_DOWNLOAD_CONCURRENCY，即开启重叠也不改变下载线程数。
    assert resolve_sync_pipeline_download_workers(0, fallback=2) == 2
    assert resolve_sync_pipeline_download_workers(None, fallback=4) == 4
    assert resolve_sync_pipeline_download_workers("abc", fallback=4) == 4
    # 显式值被夹到 [1, 8]：解码（PIL）是 CPU 工作，线程多了会和 CLIP 抢核。
    assert resolve_sync_pipeline_download_workers(3, fallback=2) == 3
    assert resolve_sync_pipeline_download_workers(64, fallback=2) == (
        MAX_SYNC_PIPELINE_DOWNLOAD_WORKERS
    )
    assert resolve_sync_pipeline_download_workers(1, fallback=2) == 1
    assert resolve_sync_pipeline_download_workers(0, fallback=0) == 1
