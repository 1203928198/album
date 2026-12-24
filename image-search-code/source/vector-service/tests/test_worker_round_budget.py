"""每轮预算拆分（2026-09-30）：播种预算 / 处理预算 / 辅助任务限频。

背景（甲方反馈「管理端 worker 同步：下发任务和写入向量未修复，一小时只有一千多」）
--------------------------------------------------------------------------------
管理端 `/sync/workers` 实测活跃节点（new-test-117）：

    syncBatchSize=20   syncIntervalSeconds=5   downloadP95≈1.06s   embeddingP95≈0.75s
    processedPerHour=1183   vectorsPerHour=168

每轮只处理 20 张，却要花约 60 秒 —— 取图+推理只占几秒，其余被**每轮都跑**的辅助任务
（失败重试扫描、统计 rollup 回填）吃掉；同时播种上限也是 `max(batch, claim)=20`，
于是 54.8 万条待同步 fact 行里绝大多数**根本没有任务行**（实测最新 5 万条中 49,639 条，
99.3%），"下发任务"看起来没动。

本文件锁三件事：
1. 播种预算独立（`sync_seed_batch_size`），且**只在队列见底时**补种；
2. 未配置（`<=0`）时回落到改动前的 `max(batch, claim)` 口径，行为不变；
3. 辅助任务按时间间隔触发（`<=0` = 每轮都跑），并验证辅助任务抛异常不影响本轮同步。
"""

from __future__ import annotations

import time

from app.sync_worker import SyncWorker


class FakeMysql:
    """只记录"播种 / 认领"两次调用，够 `_run_canonical_once` 走到 `not tasks` 提前返回。"""

    def __init__(self, claim_result):
        self.claim_result = list(claim_result)
        self.seed_limits: list[int] = []
        self.claim_limits: list[int] = []

    def enqueue_pending_index_tasks(self, limit, order=None):  # noqa: D401 - 与 repo 同签名
        self.seed_limits.append(int(limit))
        return 0

    def claim_sync_tasks(self, limit, lease_seconds):  # noqa: D401
        self.claim_limits.append(int(limit))
        return list(self.claim_result)


def build_worker(mysql, *, seed_batch_size, claim_batch=20, last_claim_filled=False):
    worker = object.__new__(SyncWorker)
    worker._mysql = mysql
    worker._historical_backfill_enabled = False
    worker._recovery_task_seed_enabled = True
    worker._seed_batch_size = seed_batch_size
    worker._last_claim_filled = last_claim_filled
    worker._sync_task_claim_batch_size = claim_batch
    worker._embedding_claim_lease_seconds = 600
    return worker


def test_seed_budget_is_used_when_the_queue_runs_dry():
    mysql = FakeMysql(claim_result=[])  # 队列空 → 应该按播种预算补种
    worker = build_worker(mysql, seed_batch_size=5000)

    processed, advanced = worker._run_canonical_once(batch_size=20)

    assert (processed, advanced) == (0, 0)
    assert mysql.seed_limits == [5000], "队列见底时按 SYNC_SEED_BATCH 补种，而不是 max(batch, claim)"
    assert mysql.claim_limits == [20], "处理预算不受播种预算影响"


def test_seed_is_skipped_while_the_queue_is_still_full():
    mysql = FakeMysql(claim_result=[])
    worker = build_worker(mysql, seed_batch_size=5000, last_claim_filled=True)

    worker._run_canonical_once(batch_size=20)

    assert mysql.seed_limits == [], "上一轮把认领批次认满 = 队列还有货，不必再播种"


def test_seed_shortfall_marks_the_queue_as_dry_for_the_next_round():
    # 认领少于上限 → 说明队列见底 → 下一轮必须补种
    mysql = FakeMysql(claim_result=[object()])
    worker = build_worker(mysql, seed_batch_size=5000)

    try:
        worker._run_canonical_once(batch_size=20)
    except Exception:
        # 1 条假任务不足以走完取图/推理，这里只关心播种与标记位
        pass

    assert worker._last_claim_filled is False
    assert mysql.seed_limits == [5000]


def test_claim_batch_is_reported_as_filled_when_it_is_full():
    # 认领到满批 → 队列还有货 → 下一轮不播种
    mysql = FakeMysql(claim_result=[object() for _ in range(20)])
    worker = build_worker(mysql, seed_batch_size=5000)

    # 满批会继续往下走（取图/推理），这里只验证标记位：用短路的 repo 替身触发异常前的赋值
    try:
        worker._run_canonical_once(batch_size=20)
    except Exception:
        pass

    assert worker._last_claim_filled is True


def test_legacy_seed_budget_when_not_configured():
    mysql = FakeMysql(claim_result=[])
    worker = build_worker(mysql, seed_batch_size=0, claim_batch=200)

    worker._run_canonical_once(batch_size=20)

    assert mysql.seed_limits == [200], "未配置拆分时保持改动前 max(batch, claim) 口径"


# ---------------------------------------------------------------------------
# 辅助任务限频
# ---------------------------------------------------------------------------


def build_aux_worker(*, retry_interval, rollup_interval):
    worker = object.__new__(SyncWorker)
    worker._retry_failed_interval_seconds = retry_interval
    worker._last_retry_failed_at = 0.0
    worker._stats_rollup_backfill_interval_seconds = rollup_interval
    worker._last_stats_rollup_backfill_at = 0.0
    worker.retry_calls = []
    worker.rollup_calls = 0

    def fake_retry(batch_size):
        worker.retry_calls.append(batch_size)
        return 0, 0

    def fake_rollup():
        worker.rollup_calls += 1

    worker.retry_failed_once = fake_retry
    worker._backfill_stats_rollup_once = fake_rollup
    return worker


def test_retry_failed_is_interval_gated():
    worker = build_aux_worker(retry_interval=60.0, rollup_interval=300.0)

    worker._retry_failed_if_due(batch_size=20)
    worker._retry_failed_if_due(batch_size=20)  # 同一秒内第二次：被限频
    assert worker.retry_calls == [20], "一个间隔内只跑一次失败重试"

    worker._last_retry_failed_at = time.monotonic() - 61
    worker._retry_failed_if_due(batch_size=20)
    assert worker.retry_calls == [20, 20], "过了间隔应该再跑一次"


def test_stats_rollup_backfill_is_interval_gated():
    worker = build_aux_worker(retry_interval=60.0, rollup_interval=300.0)

    worker._backfill_stats_rollup_if_due()
    worker._backfill_stats_rollup_if_due()
    assert worker.rollup_calls == 1

    worker._last_stats_rollup_backfill_at = time.monotonic() - 301
    worker._backfill_stats_rollup_if_due()
    assert worker.rollup_calls == 2


def test_zero_interval_keeps_the_old_every_round_behaviour():
    worker = build_aux_worker(retry_interval=0.0, rollup_interval=0.0)

    worker._retry_failed_if_due(batch_size=20)
    worker._retry_failed_if_due(batch_size=20)
    worker._backfill_stats_rollup_if_due()
    worker._backfill_stats_rollup_if_due()

    assert worker.retry_calls == [20, 20], "0 = 每轮都跑（改动前行为）"
    assert worker.rollup_calls == 2


def test_retry_failed_failure_does_not_break_the_round():
    worker = build_aux_worker(retry_interval=60.0, rollup_interval=300.0)

    def boom(batch_size):
        raise RuntimeError("failed-row scan exploded")

    worker.retry_failed_once = boom
    # 辅助任务炸了不能把本轮的处理一起带走（原来由外层 try 吞掉，会跳过 run_once）
    worker._retry_failed_if_due(batch_size=20)
