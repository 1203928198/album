"""同步链路的源码契约：认领排序必须含套餐 level、legacy 路径不得再有逐行 retrieve。

沿用 tests/test_mysql_repo_sql_contracts.py 的做法：只读源码文本，不连接任何后端。
显式指定 encoding="utf-8"，避免 Windows 上按 locale（GBK）解码失败。
"""

import re
from datetime import datetime, timezone
from pathlib import Path
from types import SimpleNamespace


APP = Path(__file__).parents[1] / "app"
MYSQL_REPO = APP / "mysql_repo.py"
SYNC_WORKER = APP / "sync_worker.py"
QDRANT_REPO = APP / "qdrant_repo.py"


def _read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def _method(source: str, name: str, next_name: str) -> str:
    return source.split(f"def {name}", 1)[1].split(f"def {next_name}", 1)[0]


def test_claim_order_switches_between_fifo_priority_and_global_newest():
    method = _method(_read(MYSQL_REPO), "claim_sync_tasks", "list_priority_users")
    # 排序键写在**候选 SELECT**上（认领为两步式：SELECT 候选 id → 单表 UPDATE 打租约；
    # 多表 UPDATE 不允许 ORDER BY，MySQL 会报 ERROR 1221）。
    # fifo 保持既有套餐优先；newest 把全局任务 id 提到第一位，才不会被历史高优先级
    # 任务挡住新保存图片。两个排序表达式均只能由受控常量和 ASC/DESC 白名单拼成。
    assert 'priority_order = "(prio.owner_user_id IS NULL) ASC, prio.level DESC"' in method
    assert 'candidate_order = f"{priority_order}, t.id {claim_direction}"' in method
    assert 'candidate_order = f"t.id {claim_direction}, {priority_order}"' in method


def test_claim_order_uses_whitelisted_direction_and_keeps_single_table_update():
    method = _method(_read(MYSQL_REPO), "claim_sync_tasks", "list_priority_users")
    # 方向来自白名单映射（claim_order_sql_direction 只可能返回 ASC/DESC），
    # 且必须先取好再插值：绝不把原始配置字符串拼进 SQL。
    assert "claim_direction = self._claim_order_direction" in method
    assert "{candidate_order}" in method
    # DESC/ASC 字面量不许出现在 SQL 里（否则等于硬编码方向、开关失效）。
    assert "ORDER BY {candidate_order}" in method

    # 认领 UPDATE 是单表、无 ORDER BY/LIMIT/JOIN —— 否则 MySQL 直接报 1221，
    # worker 一个任务都领不到（P0 回归守卫）。
    claim_update = method.split("UPDATE image_search_sync_task", 1)[1].split(
        "SELECT id, task_key", 1
    )[0]
    assert "WHERE id IN (" in claim_update
    assert "ORDER BY" not in claim_update
    assert "LIMIT" not in claim_update
    assert "JOIN" not in claim_update


def test_claim_order_defaults_to_fifo_and_is_wired_from_settings():
    repo_source = _read(MYSQL_REPO)
    tuning_source = _read(APP / "sync_tuning.py")
    settings_source = _read(APP / "settings.py")
    main_source = _read(APP / "main.py")

    # 默认值必须是 fifo（= 改动前的先到先得），"默认不改变现有行为"。
    assert "DEFAULT_SYNC_CLAIM_ORDER = CLAIM_ORDER_FIFO" in tuning_source
    assert "claim_order: str = DEFAULT_SYNC_CLAIM_ORDER" in repo_source
    assert "self._claim_order = coerce_sync_claim_order(claim_order, log=logger)" in repo_source
    assert "sync_claim_order: str = DEFAULT_SYNC_CLAIM_ORDER" in settings_source
    assert "claim_order=settings.sync_claim_order" in main_source
    # 非法值不崩：设置层与 repo 构造器共用同一个 coerce（回落 fifo）。
    assert "coerce_sync_claim_order(value, log=logger)" in settings_source
    # 生效证据：启动日志 + ES worker 运行时文档字段。
    worker_source = _read(SYNC_WORKER)
    assert "sync claim order resolved: order=%s t_id_direction=%s" in worker_source
    assert '"worker_sync_claim_order": getattr(self._mysql, "claim_order", "unknown")' in worker_source
    assert '"worker_sync_claim_order": {' in _read(APP / "search_stat_schema.py")


def test_ordinary_users_keep_first_come_first_serve_order():
    # FIFO 下普通用户在 prio 表里没有行 → level 为 NULL；第一键已把它们与加速用户分开，
    # 第二键对它们恒为并列，因此相对顺序仍完全由 t.id 决定。
    method = _method(_read(MYSQL_REPO), "claim_sync_tasks", "list_priority_users")
    assert "LEFT JOIN {self._priority_user_table} prio" in method
    assert "prio.expire_time IS NULL OR prio.expire_time > NOW()" in method
    assert "prio.level DESC" in method


def test_priority_level_column_is_actually_populated():
    source = _read(MYSQL_REPO)
    assert "level TINYINT NOT NULL DEFAULT 1" in source
    assert "level = VALUES(level)" in source
    assert '"level": int(row["level"] or 1)' in source


def test_legacy_row_loop_no_longer_retrieves_payload_per_row():
    source = _read(SYNC_WORKER)
    process_rows = _method(source, "_process_rows(", "_process_doc_only(")
    assert "existing_payloads = self._prefetch_existing_payloads(rows)" in process_rows
    assert "existing_payload_for(row)" in process_rows
    # 主循环里不允许再出现逐行 retrieve；回退分支只存在于 existing_payload_for 内部。
    loop_body = process_rows.split("for row in rows:", 1)[1]
    assert "self._qdrant.get_payload(point_id=row.index_id)" not in loop_body


def test_batch_prefetch_falls_back_to_per_row_retrieve_on_failure():
    source = _read(SYNC_WORKER)
    prefetch = _method(source, "_prefetch_existing_payloads(", "_process_rows(")
    assert "self._qdrant.get_payloads(point_ids)" in prefetch
    # 批量读取失败必须退化成逐行读取，而不是让整批失败或跳过复用校验。
    assert "return None" in prefetch
    assert "falling back to per-row retrieve" in prefetch


def test_doc_only_branch_reuses_the_prefetched_payload_without_changing_signature():
    source = _read(SYNC_WORKER)
    doc_only = _method(source, "_process_doc_only(", "_build_image_url")
    assert "existing_payload: Any = _PAYLOAD_UNSET" in doc_only
    assert "if existing_payload is _PAYLOAD_UNSET" in doc_only


def test_qdrant_repo_batch_retrieve_shares_single_point_retry_semantics():
    source = _read(QDRANT_REPO)
    get_payloads = _method(source, "get_payloads(", "_retrieve_with_retry")
    assert "self._retrieve_ids_with_retry(ordered_ids, with_vectors=False)" in get_payloads
    single = _method(source, "_retrieve_with_retry(", "_retrieve_ids_with_retry")
    assert "return self._retrieve_ids_with_retry([point_id], with_vectors)" in single
    batch = _method(source, "_retrieve_ids_with_retry(", "_is_retryable_search_error")
    assert "ids=ids" in batch
    # 重试语义（可重试判定 + 退避次数）必须是同一份实现，不允许批量路径另写一套。
    assert "retryable = isinstance(exc, httpx.TransportError)" in batch
    assert "self._point_read_retry_attempts" in batch


def test_worker_wires_the_derived_claim_batch_from_tuning_module():
    source = _read(SYNC_WORKER)
    tuning_imports = source.split("from app.sync_tuning import", 1)[1].split(")", 1)[0]
    assert "resolve_burst_capacity" in tuning_imports
    assert "resolve_claim_batch_size" in tuning_imports
    assert "resolve_claim_batch_size(" in source
    assert "resolve_burst_capacity(self._sync_images_per_second, self._embed_batch_size)" in source
    # 快照里要能看到解析后的值，便于运维核对"加机器后是否真的生效"。
    assert '"worker_sync_task_claim_batch_size": self._sync_task_claim_batch_size' in source
    assert '"worker_images_per_second": self._sync_images_per_second' in source


def test_worker_wires_pipeline_overlap_switches_and_bounds_them():
    source = _read(SYNC_WORKER)
    tuning_imports = source.split("from app.sync_tuning import", 1)[1].split(")", 1)[0]

    # 深度/取图线程必须经 sync_tuning 的 resolve_* 夹取（窗口与内存/核数上界在这里生效），
    # 不允许在 Worker 里直接对配置做裸 int()。
    assert "resolve_sync_pipeline_prefetch_depth" in tuning_imports
    assert "resolve_sync_pipeline_download_workers" in tuning_imports
    assert "resolve_sync_pipeline_prefetch_depth(" in source
    assert "resolve_sync_pipeline_download_workers(" in source
    # 关闭时取图线程数严格等于 IMAGE_DOWNLOAD_CONCURRENCY（= 改动前线程数）。
    assert (
        "self._download_worker_count = (\n"
        "            resolved_download_workers\n"
        "            if self._sync_pipeline_overlap_enabled\n"
        "            else self._image_download_concurrency\n"
        "        )"
    ) in source
    # 串行路径与重叠路径共用同一个"消费一窗"实现（避免两份逻辑漂移）。
    assert source.count("self._consume_canonical_window(") == 2
    assert "def _consume_canonical_window(" in source
    # 重叠路径必须显式 close 生成器（立刻停生产者 + 释放残留位图，不等 GC）。
    assert "pipeline.close()" in source
    # 生效证据。
    assert '"worker_pipeline_overlap_enabled": self._sync_pipeline_overlap_enabled' in source
    assert '"worker_pipeline_prefetch_depth": self._sync_pipeline_prefetch_depth' in source
    assert '"worker_pipeline_download_workers": self._sync_pipeline_download_workers' in source
    schema = _read(APP / "search_stat_schema.py")
    for key in (
        "worker_pipeline_overlap_enabled",
        "worker_pipeline_prefetch_depth",
        "worker_pipeline_download_workers",
    ):
        assert f'"{key}": {{' in schema, f"{key} 未登记在 strict mapping 中"


def test_pipeline_overlap_defaults_to_off_and_keeps_serial_path_verbatim():
    worker_source = _read(SYNC_WORKER)
    tuning_source = _read(APP / "sync_tuning.py")
    settings_source = _read(APP / "settings.py")

    assert "DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED = False" in tuning_source
    assert (
        "sync_pipeline_overlap_enabled: bool = DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED"
        in settings_source
    )
    assert "sync_pipeline_overlap_enabled: bool = False," in worker_source
    # 默认（关闭）走改动前的串行路径：先取完一窗，再串行推理。
    after_switch = worker_source.split("if self._sync_pipeline_overlap_enabled:", 1)[1]
    serial_branch = after_switch.split("else:", 1)[1].split(
        "def _consume_canonical_window", 1
    )[0]
    assert "results = prepare_window_tasks(task_window)" in serial_branch
    assert "iter_prefetched_windows(" not in serial_branch


def test_claim_limit_still_caps_by_configured_batch():
    source = _read(SYNC_WORKER)
    canonical = _method(source, "_run_canonical_once(", "def ")
    assert re.search(
        r"claim_limit = max\(\s*1, min\(int\(batch_size\), self\._sync_task_claim_batch_size\)\s*\)",
        canonical,
    )


def test_new_runtime_document_fields_are_declared_in_strict_es_mapping():
    # search_stat 的 mapping 是 dynamic: strict，运行时文档里出现的字段必须已登记，
    # 否则 Worker 每次发布统计都会被 ES 拒绝（stats 静默停更）。
    schema = _read(APP / "search_stat_schema.py")
    worker_source = _read(SYNC_WORKER)
    assert '"dynamic": "strict"' in schema
    for key in (
        "worker_sync_task_claim_batch_size",
        "worker_sync_task_claim_seconds",
        # 「任务/小时 / 唯一向量/小时」的速率口径来源（2026-09-24 改滚动 60 分钟窗口）。
        "worker_rate_window_mode",
        "worker_rate_window_seconds",
        "worker_processed_window_total",
        "worker_vector_completed_window_total",
    ):
        assert f'"{key}":' in worker_source, f"{key} 未出现在 Worker 运行时文档"
        assert f'"{key}": {{' in schema, f"{key} 未登记在 strict mapping 中"


# --------------------------------------------------------------------------
# 「任务/小时 / 唯一向量/小时」= 滚动 60 分钟窗口（2026-09-24）
# --------------------------------------------------------------------------


def _rate_window_worker(*, uptime_seconds=7200.0):
    """构造一个只够跑 ``_worker_rate_window`` 的 Worker 替身（不走 ``__init__``）。

    小时桶数据源就是既有的四个 ``_worker_hour_*_count`` 计数 + 上一个整点桶快照，
    因此这里只需要手摆这些字段。``_worker_hour_bucket`` 默认取**当前** UTC 整点，
    这样调用 ``_worker_rate_window()``（不传 now）时不会触发跨桶滚动。
    """
    from app.sync_worker import SyncWorker

    worker = object.__new__(SyncWorker)
    worker._worker_stats_history_enabled = True
    worker._worker_started_monotonic = 10_000.0 - uptime_seconds
    worker._worker_hour_bucket = SyncWorker._utc_hour(datetime.now(timezone.utc))
    worker._worker_hour_processed_count = 600
    worker._worker_hour_advanced_count = 0
    worker._worker_hour_vector_completed_count = 300
    worker._worker_hour_failure_count = 0
    worker._worker_hour_loop_error_count = 0
    worker._previous_worker_hour_counts = None
    worker._pending_worker_hour_documents = []
    worker._worker_node_id = "node"
    worker._worker_node_ip = "10.0.0.1"
    worker._worker_role = "worker"
    worker._worker_instance_id = "inst"
    return worker


def _rate_window_document(worker):
    """把 Worker 替身补齐到能渲染整套运行时文档，并返回该文档。"""
    from app.sync_worker import SyncWorker

    worker._worker_processed_total = 700
    worker._worker_advanced_total = 0
    worker._worker_vector_completed_total = 350
    worker._worker_failure_total = 0
    worker._worker_loop_error_total = 0
    worker._worker_deferred_lease_total = 0
    worker._worker_failure_categories = {}
    worker._worker_sync_batch_size = 1
    worker._worker_sync_interval_seconds = 1
    worker._image_download_concurrency = 1
    worker._embed_batch_size = 1
    worker._sync_images_per_second = 1.0
    worker._sync_task_claim_batch_size = 1
    worker._sync_task_claim_seconds = 1.0
    worker._worker_started_time = datetime.now(timezone.utc)
    worker._last_successful_sync_time = None
    worker._sync_pipeline_overlap_enabled = False
    worker._sync_pipeline_prefetch_depth = 0
    worker._sync_pipeline_download_workers = 0
    worker._worker_paused = False
    worker._mysql = SimpleNamespace(claim_order="newest")
    assert SyncWorker is not None
    return worker._worker_runtime_document()


def test_rate_window_is_rolling_60_minutes_not_a_lifetime_average(monkeypatch):
    """核心口径：per-hour 必须来自**最近 60 分钟**，而不是 ``total * 3600 / uptime``。

    构造最能暴露差异的场景：实例已跑 2 小时，生命周期总量（700/350）远小于
    当前整点桶里的量（600/300）—— 旧口径会给出被摊薄的均值（350/175），
    新口径给出当前速率（600/300）。这就是甲方看到 436 与 101.97 两个数的根因。
    """
    worker = _rate_window_worker()
    monkeypatch.setattr("app.sync_worker.time.monotonic", lambda: 10_000.0)

    document = _rate_window_document(worker)

    # ① 口径标记 + 窗口长度 = min(3600, uptime) = 3600（实例已跑 2 小时）。
    assert document["worker_rate_window_mode"] == "rolling_60m"
    assert document["worker_rate_window_seconds"] == 3600
    # ② 窗口内计数 = 当前桶 600/300（上一桶为空、且没有跨桶）。
    assert document["worker_processed_window_total"] == 600
    assert document["worker_vector_completed_window_total"] == 300
    # ③ per-hour = 窗口内计数 * 3600 / 3600。
    assert document["worker_processed_per_hour"] == 600.0
    assert document["worker_vectors_per_hour"] == 300.0
    # ④ 旧口径（生命周期均值）会给出完全不同的数 —— 证明口径真的换了。
    assert round(worker._worker_processed_total * 3600.0 / 7200, 2) == 350.0
    assert round(worker._worker_vector_completed_total * 3600.0 / 7200, 2) == 175.0
    assert document["worker_vectors_per_hour"] != 175.0
    assert document["worker_processed_per_hour"] != 350.0


def test_rate_window_floors_at_60_seconds_on_a_fresh_instance(monkeypatch):
    """刚启动的实例不能按"几秒"外推：1 分钟内的正常抖动会被放大成每小时几万条。

    实测形态：重启后 10 秒处理了 600 条，按 10 秒外推 = 216000 条/小时
    （甲方看到的"不可能的速率"）；加 60 秒下限后 = 36000 条/小时，
    仍然是"当前速率"口径，但不再是量级失真的数字。
    """
    worker = _rate_window_worker(uptime_seconds=10.0)
    monkeypatch.setattr("app.sync_worker.time.monotonic", lambda: 10_000.0)

    document = _rate_window_document(worker)

    assert document["worker_rate_window_seconds"] == 60
    assert document["worker_processed_per_hour"] == 36000.0
    assert document["worker_vectors_per_hour"] == 18000.0
    # 对照：按真实 uptime(10s) 外推会得到 216000/108000，正是要避免的放大
    assert document["worker_processed_per_hour"] != 216000.0


def test_rate_window_apportions_the_previous_hour_bucket():
    """窗口跨小时时，上一整点桶按"落在窗口内的比例"线性折算，而不是整桶计入。"""
    worker = _rate_window_worker()
    worker._worker_hour_bucket = datetime(2026, 9, 24, 4, 0, tzinfo=timezone.utc)
    worker._worker_hour_processed_count = 60
    worker._worker_hour_vector_completed_count = 60
    worker._previous_worker_hour_counts = {
        "bucket": datetime(2026, 9, 24, 3, 0, tzinfo=timezone.utc),
        "processed": 600,
        "advanced": 0,
        "vectors": 600,
        "failures": 0,
        "loop_errors": 0,
    }
    # 04:50 → 当前桶已过 50 分钟 → 上一桶只有末尾 10 分钟落在窗口内 → 权重 10/60。
    moment = datetime(2026, 9, 24, 4, 50, tzinfo=timezone.utc)

    window = worker._worker_rate_window(moment)

    assert window["rate_mode"] == "rolling_60m"
    # 60 + 600 * (10/60) = 60 + 100 = 160
    assert round(window["processed"]) == 160
    assert round(window["vectors"]) == 160


def test_rate_window_ignores_a_stale_previous_bucket():
    """跨了多个整点桶（长时间没有记录）时，不把几小时前的量当成窗口内的量。"""
    worker = _rate_window_worker()
    worker._worker_hour_bucket = datetime(2026, 9, 24, 6, 0, tzinfo=timezone.utc)
    worker._worker_hour_processed_count = 0
    worker._worker_hour_vector_completed_count = 0
    worker._previous_worker_hour_counts = {
        "bucket": datetime(2026, 9, 24, 3, 0, tzinfo=timezone.utc),  # 不是紧邻上一桶
        "processed": 99_999,
        "advanced": 0,
        "vectors": 99_999,
        "failures": 0,
        "loop_errors": 0,
    }
    moment = datetime(2026, 9, 24, 6, 0, tzinfo=timezone.utc)

    window = worker._worker_rate_window(moment)

    assert round(window["processed"]) == 0
    assert round(window["vectors"]) == 0


def test_rolling_hour_roll_snapshots_the_previous_bucket_and_keeps_publishing_it():
    """跨桶时必须先**快照**上一个整点桶的计数，再清零当前桶（否则窗口拿不到上一桶）。"""
    worker = _rate_window_worker()
    worker._worker_hour_bucket = datetime(2026, 9, 24, 3, 0, tzinfo=timezone.utc)
    worker._worker_hour_processed_count = 111
    worker._worker_hour_vector_completed_count = 222

    worker._roll_worker_hour_if_needed(
        datetime(2026, 9, 24, 4, 0, 30, tzinfo=timezone.utc)
    )

    assert worker._previous_worker_hour_counts["bucket"] == datetime(
        2026, 9, 24, 3, 0, tzinfo=timezone.utc
    )
    assert worker._previous_worker_hour_counts["processed"] == 111
    assert worker._previous_worker_hour_counts["vectors"] == 222
    assert worker._worker_hour_bucket == datetime(2026, 9, 24, 4, 0, tzinfo=timezone.utc)
    assert worker._worker_hour_processed_count == 0
    # 上一个桶仍要照旧发布（小时历史不能因为本修复而丢数据）。
    assert worker._pending_worker_hour_documents[-1]["worker_hour_processed_count"] == 111


def test_rate_window_falls_back_to_lifetime_average_when_hour_stats_are_off(monkeypatch):
    """小时统计被关掉时不得显示"恒为 0"：退回旧均值口径，并**如实标注**口径。"""
    worker = _rate_window_worker()
    worker._worker_stats_history_enabled = False
    monkeypatch.setattr("app.sync_worker.time.monotonic", lambda: 10_000.0)

    document = _rate_window_document(worker)

    assert document["worker_rate_window_mode"] == "lifetime_average"
    # 2 小时 uptime、总量 350 → 旧均值 175.0（不是 0）。
    assert document["worker_vectors_per_hour"] == 175.0
    assert document["worker_processed_per_hour"] == 350.0


def test_rate_window_reports_a_shorter_window_right_after_restart(monkeypatch):
    """实例刚启动（uptime < 60 分钟）时窗口长度如实上报。

    页面据此标注"数据从实例启动开始累计"（小时桶不回溯）。同时证明：
    按**已覆盖时长**外推，所以刚重启不会像旧口径那样被 uptime 稀释。
    """
    worker = _rate_window_worker(uptime_seconds=300.0)
    monkeypatch.setattr("app.sync_worker.time.monotonic", lambda: 10_000.0)

    document = _rate_window_document(worker)

    assert document["worker_rate_window_mode"] == "rolling_60m"
    assert document["worker_rate_window_seconds"] == 300
    # 300 秒窗口内 300 条向量 → 3600/h（= 窗口内计数 × 3600 / 300）。
    assert document["worker_vector_completed_window_total"] == 300
    assert document["worker_vectors_per_hour"] == 3600.0

