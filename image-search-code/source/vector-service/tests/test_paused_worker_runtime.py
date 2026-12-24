import time
from pathlib import Path
from threading import Event, Lock
from types import SimpleNamespace
from datetime import datetime, timezone
from unittest.mock import MagicMock

import pytest

from app.sync_worker import (
    CanonicalDeferredTask,
    CanonicalPreparedItem,
    LeaseRenewalGuard,
    StageLatencyMetrics,
    SyncWorker,
)


def _worker_for_role(role: str, historical_backfill_enabled: bool = True) -> SyncWorker:
    return SyncWorker(
        mysql_repo=MagicMock(),
        qdrant_repo=MagicMock(),
        embedder=MagicMock(),
        auto_label_enabled=False,
        auto_label_candidates=[],
        image_base_url="http://files.test",
        image_path_prefix="/api/files/",
        connect_timeout=1,
        read_timeout=1,
        max_retries=1,
        max_item_failures=1,
        embed_batch_size=1,
        worker_node_id=f"{role}-test",
        worker_role=role,
        historical_backfill_enabled=historical_backfill_enabled,
    )


def test_only_primary_worker_can_enable_historical_backfill_feeder():
    assert _worker_for_role("primary")._historical_backfill_enabled is True
    assert _worker_for_role("secondary")._historical_backfill_enabled is False


def test_worker_hourly_counters_roll_to_the_next_utc_hour():
    worker = object.__new__(SyncWorker)
    worker._worker_stats_history_enabled = True
    worker._worker_node_id = "secondary-test"
    worker._worker_node_ip = "175.178.57.33"
    worker._worker_role = "secondary"
    worker._worker_instance_id = "instance-1"
    worker._worker_hour_bucket = datetime(2026, 8, 21, 10, tzinfo=timezone.utc)
    worker._worker_hour_processed_count = 0
    worker._worker_hour_advanced_count = 0
    worker._worker_hour_vector_completed_count = 0
    worker._worker_hour_failure_count = 0
    worker._worker_hour_loop_error_count = 0
    worker._pending_worker_hour_documents = []

    worker._record_worker_hourly(
        processed=20,
        advanced=18,
        vectors=7,
        failures=1,
        now=datetime(2026, 8, 21, 10, 15, tzinfo=timezone.utc),
    )
    worker._record_worker_hourly(
        processed=5,
        advanced=4,
        vectors=2,
        loop_errors=1,
        now=datetime(2026, 8, 21, 11, 2, tzinfo=timezone.utc),
    )

    previous = worker._pending_worker_hour_documents[0]
    assert previous["worker_hour_bucket"] == "2026-08-21T10:00:00+00:00"
    assert previous["worker_hour_processed_count"] == 20
    assert previous["worker_hour_advanced_count"] == 18
    assert previous["worker_hour_vector_completed_count"] == 7
    assert previous["worker_hour_failure_count"] == 1
    current = worker._worker_hour_document()
    assert current["worker_hour_bucket"] == "2026-08-21T11:00:00+00:00"
    assert current["worker_hour_processed_count"] == 5
    assert current["worker_hour_advanced_count"] == 4
    assert current["worker_hour_vector_completed_count"] == 2
    assert current["worker_hour_loop_error_count"] == 1


def test_paused_worker_only_heartbeats_and_never_touches_backends(monkeypatch, tmp_path: Path):
    worker = object.__new__(SyncWorker)
    worker._worker_paused = True
    worker._worker_heartbeat_file = tmp_path / "worker.heartbeat"

    def stop_after_first_sleep(_seconds: int) -> None:
        raise RuntimeError("stop-test-loop")

    monkeypatch.setattr("app.sync_worker.time.sleep", stop_after_first_sleep)

    with pytest.raises(RuntimeError, match="stop-test-loop"):
        worker.run_forever(
            interval_seconds=1,
            batch_size=1,
            max_errors_before_sleep=1,
            failed_batch_size=1,
        )

    assert worker._worker_heartbeat_file.is_file()


def test_runtime_progress_publisher_uses_lightweight_mysql_and_qdrant_snapshots():
    calls = []

    class Mysql:
        def historical_backfill_overview(self, job_name, min_index_id):
            calls.append(("mysql", job_name, min_index_id))
            return {"currentIndexId": 250, "progressPercent": 75.0}

    class Qdrant:
        def count_points(self, exact):
            calls.append(("qdrant", exact))
            return 95

    class Admin:
        def publish_runtime_progress(self, index, **payload):
            calls.append(("admin", index, payload))

    worker = object.__new__(SyncWorker)
    worker._search_stat_admin = Admin()
    worker._search_stat_index = "search_stat_test_v1"
    worker._stats_runtime_publish_interval_seconds = 60
    worker._last_stats_runtime_publish_at = 0.0
    worker._last_successful_sync_time = "2026-08-17T01:04:30+00:00"
    worker._worker_node_id = "main-test"
    worker._worker_node_ip = "111.228.53.158"
    worker._worker_role = "primary"
    worker._worker_instance_id = "instance-1"
    worker._worker_started_time = __import__("datetime").datetime.now(__import__("datetime").timezone.utc)
    worker._worker_started_monotonic = 0.0
    worker._worker_processed_total = 20
    worker._worker_advanced_total = 20
    worker._worker_vector_completed_total = 8
    worker._worker_failure_total = 0
    worker._worker_loop_error_total = 0
    worker._worker_sync_batch_size = 20
    worker._worker_sync_interval_seconds = 5
    worker._image_download_concurrency = 4
    worker._embed_batch_size = 4
    worker._sync_images_per_second = 5.0
    worker._mysql = Mysql()
    worker._historical_backfill_job_name = "backfill_test"
    worker._historical_backfill_min_index_id = 1
    worker._historical_backfill_enabled = True
    worker._canonical_enabled = True
    worker._canonical_qdrant = Qdrant()
    worker._qdrant = Qdrant()
    # 运行时文档里新增的运行时开关快照（SYNC_TASK_CLAIM_* / SYNC_PIPELINE_* /
    # SYNC_WORKER_PAUSED）由 __init__ 解析后写入；object.__new__ 绕过 __init__，
    # 这里补上默认值，否则 _worker_runtime_document() 取属性会 AttributeError。
    worker._sync_task_claim_batch_size = 20
    worker._sync_task_claim_seconds = 60
    worker._sync_pipeline_overlap_enabled = False
    worker._sync_pipeline_prefetch_depth = 2
    worker._sync_pipeline_download_workers = 4
    worker._worker_paused = False

    worker._publish_runtime_progress_if_due()

    assert calls[0] == ("mysql", "backfill_test", 1)
    assert calls[1] == ("qdrant", False)
    assert calls[2][0:2] == ("admin", "search_stat_test_v1")
    assert calls[2][2]["qdrant_vector_count"] == 95
    assert calls[2][2]["qdrant_valid_vector_count"] == 95
    assert calls[2][2]["worker_last_success_time"] == "2026-08-17T01:04:30+00:00"
    assert calls[2][2]["worker"]["worker_node_id"] == "main-test"
    assert calls[2][2]["worker"]["worker_node_ip"] == "111.228.53.158"


def _run_canonical_window_scenario(monkeypatch, *, overlap_enabled: bool, prefetch_depth: int = 2):
    """跑一遍 canonical 主循环（取图/推理两段全打桩），返回可断言的观测值。

    同一份场景分别跑"串行（默认）"与"流水线重叠"两条路径，用于断言：
    产出逐条一致（processed / flush 批次），且解码图片一张都不漏关。
    """
    tasks = [
        SimpleNamespace(
            id=index_id,
            index_id=index_id,
            task_key=f"task-{index_id}",
            lease_token=f"lease-{index_id}",
            retry_count=0,
        )
        for index_id in range(1, 11)
    ]
    rows = [SimpleNamespace(index_id=task.index_id, fact_needs_refresh=False) for task in tasks]

    class Mysql:
        def claim_sync_tasks(self, limit, lease_seconds):
            return tasks[:limit]

        def fetch_product_image_index_rows(self, index_ids):
            wanted = set(index_ids)
            return [row for row in rows if row.index_id in wanted]

        def renew_sync_task_leases(self, values, lease_seconds):
            return len(values)

        def renew_embedding_leases(self, values, lease_seconds):
            return len(values)

    lock = Lock()
    open_images = 0
    max_open_images = 0
    flushed_batch_sizes = []
    http_clients = []

    class HttpClient:
        def __init__(self, **_kwargs):
            self.closed = False
            http_clients.append(self)

        def close(self):
            self.closed = True

    monkeypatch.setattr("app.sync_worker.httpx.Client", HttpClient)

    class ImageHandle:
        def close(self):
            nonlocal open_images
            with lock:
                open_images -= 1

    worker = object.__new__(SyncWorker)
    worker._mysql = Mysql()
    worker._historical_backfill_enabled = False
    worker._sync_task_claim_batch_size = 10
    worker._embedding_claim_lease_seconds = 600
    worker._worker_lease_renew_interval_seconds = 60
    worker._image_download_concurrency = 3
    worker._embed_batch_size = 2
    worker._worker_vector_completed_total = 0
    worker._timeout = 1.0
    worker.seed_incremental_tasks = lambda limit=None, force=False: 0
    # SYNC_PIPELINE_* 三个属性在 __init__ 里由 resolve_* 解析；object.__new__ 绕过
    # 构造器，所以这里手工镜像（与 app/main.py 传入的默认值等价）。
    worker._sync_pipeline_overlap_enabled = overlap_enabled
    worker._prepare_window_size = max(
        worker._image_download_concurrency, worker._embed_batch_size
    )
    worker._download_worker_count = (
        worker._image_download_concurrency if not overlap_enabled else 3
    )
    worker._sync_pipeline_prefetch_depth = prefetch_depth

    def prepare(_client, task, row):
        nonlocal open_images, max_open_images
        with lock:
            open_images += 1
            max_open_images = max(max_open_images, open_images)
        return CanonicalPreparedItem(
            task=task,
            row=row,
            image_url=f"https://example.invalid/{row.index_id}.jpg",
            content_sha256=f"sha-{row.index_id}",
            embedding_id=row.index_id,
            lease_token=task.lease_token,
            image=ImageHandle(),
        )

    def flush(batch):
        flushed_batch_sizes.append(len(batch))
        if overlap_enabled:
            # 给生产者线程时间跑到"领先位置"，让重叠确实发生（否则断言不可靠）。
            time.sleep(0.01)
        return len(batch)

    worker._prepare_canonical_row = prepare
    worker._flush_canonical_batch = flush
    worker._sync_completed_search_stat_associations = lambda index_ids: None

    processed, advanced = worker._run_canonical_once(batch_size=10)

    return {
        "processed": processed,
        "advanced": advanced,
        "max_open_images": max_open_images,
        "open_images": open_images,
        "flushed_batch_sizes": flushed_batch_sizes,
        "worker_vector_completed_total": worker._worker_vector_completed_total,
        "http_clients": http_clients,
    }


def test_canonical_preparation_reuses_one_http_pool_and_closes_each_bounded_image_window(monkeypatch):
    result = _run_canonical_window_scenario(monkeypatch, overlap_enabled=False)

    assert (result["processed"], result["advanced"]) == (10, 10)
    # 串行路径（默认）：一窗最多 prepare_window = max(下载并发, 推理批) = 3 张在飞图。
    assert result["max_open_images"] <= 3
    assert result["open_images"] == 0
    assert result["flushed_batch_sizes"] == [2, 1, 2, 1, 2, 1, 1]
    assert result["worker_vector_completed_total"] == 10
    assert len(result["http_clients"]) == 1
    assert result["http_clients"][0].closed is True


def test_pipeline_overlap_yields_the_same_result_with_a_bounded_image_window(monkeypatch):
    """SYNC_PIPELINE_OVERLAP_ENABLED=true 时，产出必须与串行路径逐条一致。

    同时验证内存上界：在飞解码图 ≤ (预取深度 + 2) × 窗口（队列 depth 窗 + 生产者手上
    1 窗 + 消费者正在推理 1 窗），且全部关闭、一张不漏（否则是句柄/内存泄漏）。
    """
    depth = 2
    result = _run_canonical_window_scenario(
        monkeypatch, overlap_enabled=True, prefetch_depth=depth
    )

    assert (result["processed"], result["advanced"]) == (10, 10)
    assert result["flushed_batch_sizes"] == [2, 1, 2, 1, 2, 1, 1]
    assert result["worker_vector_completed_total"] == 10
    # 与串行路径不同：取图确实领先于推理（否则这个开关等于没开）。
    assert result["max_open_images"] > 3
    assert result["max_open_images"] <= (depth + 2) * 3
    assert result["open_images"] == 0
    assert len(result["http_clients"]) == 1
    assert result["http_clients"][0].closed is True


def test_peer_owned_embedding_is_deferred_without_counting_a_failure():
    calls = []

    class Mysql:
        def defer_sync_task(self, *args, **kwargs):
            calls.append((args, kwargs))
            return True

    task = SimpleNamespace(
        id=7,
        task_key="index:7:v1",
        lease_token="lease-7",
    )
    worker = object.__new__(SyncWorker)
    worker._mysql = Mysql()
    worker._worker_deferred_lease_total = 0
    worker._worker_failure_total = 0

    worker._defer_canonical_task(
        task,
        "canonical embedding lease owned by peer",
        12,
    )

    assert worker._worker_deferred_lease_total == 1
    assert worker._worker_failure_total == 0
    assert calls[0][1]["retry_after_seconds"] == 12


def test_lease_guard_periodically_renews_active_ownership_and_stops():
    renewed = Event()
    task = SimpleNamespace(
        id=1,
        task_key="index:1:v1",
        lease_token="task-token",
    )

    class Mysql:
        def renew_sync_task_leases(self, tasks, lease_seconds):
            assert lease_seconds == 30
            renewed.set()
            return len(tasks)

        def renew_embedding_leases(self, items, lease_seconds):
            assert lease_seconds == 30
            return len(items)

    guard = LeaseRenewalGuard(Mysql(), lease_seconds=30, interval_seconds=0.05)
    guard.add_tasks([task])
    guard.add_embeddings([(11, "embedding-token")])
    guard.start()

    assert renewed.wait(1.0)
    guard.stop()


def test_stage_latency_metrics_are_bounded_and_report_nearest_rank_p95():
    metrics = StageLatencyMetrics(max_samples=16)
    for milliseconds in range(1, 21):
        metrics.record_seconds("download", milliseconds / 1000.0)

    # Only the newest 16 values (5..20) are retained; nearest-rank P95 is 20.
    assert metrics.p95_ms("download") == 20.0
    assert metrics.p95_ms("missing") == 0.0


def test_worker_runtime_exposes_failure_breakdown_and_stage_p95():
    worker = object.__new__(SyncWorker)
    worker._worker_node_id = "third-test"
    worker._worker_node_ip = "43.139.170.147"
    worker._worker_role = "secondary"
    worker._worker_instance_id = "instance-1"
    worker._worker_started_time = datetime.now(timezone.utc)
    worker._worker_started_monotonic = 0.0
    worker._last_successful_sync_time = None
    worker._worker_processed_total = 10
    worker._worker_advanced_total = 10
    worker._worker_vector_completed_total = 4
    worker._worker_failure_total = 2
    worker._worker_loop_error_total = 0
    worker._worker_sync_batch_size = 20
    worker._worker_sync_interval_seconds = 5
    worker._image_download_concurrency = 4
    worker._embed_batch_size = 6
    worker._sync_images_per_second = 4.0
    # 同上：这些运行时开关由 __init__ 写入，object.__new__ 构造的替身需手动补。
    worker._sync_task_claim_batch_size = 20
    worker._sync_task_claim_seconds = 60
    worker._sync_pipeline_overlap_enabled = False
    worker._sync_pipeline_prefetch_depth = 2
    worker._sync_pipeline_download_workers = 4
    worker._worker_paused = False
    # _worker_runtime_document() 会读 self._mysql.claim_order（认领顺序生效证据）。
    worker._mysql = SimpleNamespace(claim_order="index_id")

    worker._record_failure_category("download")
    worker._record_failure_category("mysql_finalize")
    worker._record_stage_seconds("download", 0.125)
    worker._record_stage_seconds("mysql_finalize", 0.050)

    runtime = worker._worker_runtime_document()

    assert runtime["worker_failure_download_total"] == 1
    assert runtime["worker_failure_mysql_finalize_total"] == 1
    assert runtime["worker_download_p95_ms"] == 125.0
    assert runtime["worker_mysql_finalize_p95_ms"] == 50.0


def test_failure_classifier_distinguishes_pipeline_stages():
    assert SyncWorker._classify_failure("HTTP status 502") == "download"
    assert SyncWorker._classify_failure("cannot identify image file") == "decode"
    assert SyncWorker._classify_failure("embedding batch size mismatch") == "embedding"
    assert SyncWorker._classify_failure("qdrant upsert failed") == "qdrant"
    assert SyncWorker._classify_failure("embedding finalize failed") == "mysql_finalize"
    assert SyncWorker._classify_failure("sync task lease expired") == "lease"


def test_completed_canonical_rows_are_projected_to_search_stat():
    calls = []
    row = SimpleNamespace(
        index_id=7,
        product_id=8,
        doc_id=9,
        owner_user_id=11,
        source_type=0,
        role=1,
        sort_num=2,
        doc_deleted=0,
        storage_type=1,
        ext="jpg",
        mime_type="image/jpeg",
        local_key="images/7.jpg",
        cos_key=None,
        oss_key=None,
        content_sha256="a" * 64,
        embedding_id=12,
        embedding_status=1,
        index_update_time="2026-08-16 16:38:39",
        product_update_time="2026-08-16 16:38:39",
        doc_update_time="2026-08-16 16:38:39",
        effective_update_time="2026-08-16 16:38:39",
    )

    class Mysql:
        def fetch_product_image_index_rows(self, index_ids):
            calls.append(("mysql", index_ids))
            return [row]

    class Admin:
        def sync_completed_associations(self, index, documents, synced_at):
            calls.append(("admin", index, documents, synced_at))
            return {"updated": 1, "transitions": 1, "new_associations": 0}

    worker = object.__new__(SyncWorker)
    worker._mysql = Mysql()
    worker._search_stat_admin = Admin()
    worker._search_stat_index = "search_stat_test_v1"

    worker._sync_completed_search_stat_associations([7, 7])

    assert calls[0] == ("mysql", [7])
    assert calls[1][0:2] == ("admin", "search_stat_test_v1")
    assert calls[1][2][0]["source_type"] == 0
    assert calls[1][2][0]["embedding_id"] == 12
