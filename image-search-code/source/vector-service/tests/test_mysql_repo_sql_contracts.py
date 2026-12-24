import re
from pathlib import Path


MYSQL_REPO = Path(__file__).parents[1] / "app" / "mysql_repo.py"
SYNC_WORKER = Path(__file__).parents[1] / "app" / "sync_worker.py"


def _method_source(source: str, name: str) -> str:
    """截取类方法源码：从 ``def name`` 起，到下一个同级方法定义为止。

    原先按「下一个具体方法名」做切分，一旦方法在文件中的先后顺序调整
    （例如在两者之间插入新方法），切片就会把后续方法一并纳入，
    导致断言在无关代码上误判。按缩进级别切割可避免这种耦合。
    """
    body = source.split(f"def {name}", 1)[1]
    return re.split(r"\n    def ", body, maxsplit=1)[0]


def test_task_row_fetch_does_not_reference_unbound_sha_parameter():
    source = MYSQL_REPO.read_text()
    method = source.split("def fetch_product_image_index_rows", 1)[1].split(
        "def _product_image_index_from_mapping", 1
    )[0]

    assert ":sha256" not in method


def test_incremental_fact_fetch_aliases_sha256_to_upsert_parameter():
    source = MYSQL_REPO.read_text()
    method = source.split("def refresh_image_search_image_fact_incremental", 1)[1].split(
        "def refresh_product_stats_summary", 1
    )[0]

    assert "d.sha256 AS content_sha256" in method


def test_recovery_seeder_preserves_in_flight_state_and_never_clears_retry_count():
    """播种器不得打断"进行中"的任务，也**绝不**把 ``retry_count`` 清零。

    ⚠️ 本用例原名 ``test_recovery_seeder_preserves_retry_and_dead_letter_state``，
    它把"**从不重置 status=4**"当作契约写死了 —— 而那正是"死信堵住队首"的缺陷
    （队首 20 条死信每轮被取到、每轮 0 行实质变更，后面 364 条永远轮不到）。
    2026-09-20 已改正：死信**可以**被重新认领，但受终生上限约束
    （见下面两个用例）。这里只保留仍然成立的那一半不变量：
    ``status=2``（已完成）之外的行不改 ``retry_count``、进行中的 ``status`` 不被改写。
    """
    source = MYSQL_REPO.read_text()
    method = _method_source(source, "enqueue_pending_index_tasks")

    assert "WHEN image_search_sync_task.status = 2 THEN 0" in method
    assert "ELSE image_search_sync_task.retry_count" in method
    # 非"完成"、非"死信重置"的行保持原状态（不再据此断言"死信永不重置"）。
    assert "ELSE image_search_sync_task.status" in method
    # 播种器永远不清零 retry_count：它被当作"终生尝试计数"使用，
    # 清零会让重放次数失去上界（无限打转）。
    assert "retry_count = 0" not in method


def test_recovery_seeder_reclaims_dead_letters_inside_the_replay_window():
    """正向断言：命中"重放窗口"的死信必须被重新认领回 ``status = 0``。

    这是"死信堵住队首"修复的前一半（后一半是 ``NOT EXISTS`` 排除窗口外的行）。
    断言到 SQL 形状级别：``status`` / ``next_retry_time`` / ``last_error`` /
    ``lease_token`` / ``lease_until`` **五处** ``status = 4`` 分支都必须插值
    ``_dead_letter_replay_window_sql`` 生成的**同一份**窗口谓词（防止守卫与
    ON DUPLICATE KEY UPDATE 漂移 —— 漂移就会出现"守卫放行了、UPDATE 没重置"、
    死信每轮占队首却零变更的旧缺陷）。渲染后的 SQL 断言见
    ``test_mysql_repo_behavior.test_recovery_seeder_threads_every_dead_letter_knob_into_the_statement``。

    窗口口径（2026-09-24 替换掉原先的"retry_count >= 上限即永久排除"）::

        retry_count < 立即门槛
        OR (retry_count < 重生上限 AND update_time <= NOW() - INTERVAL 静默小时 HOUR)
    """
    from app.mysql_repo import MySqlRepo

    source = MYSQL_REPO.read_text()
    method = _method_source(source, "enqueue_pending_index_tasks")
    odku = method.split("ON DUPLICATE KEY UPDATE", 1)[1]

    # 窗口谓词的自身形状（直接调用静态方法，不依赖字符串切片）。
    window = MySqlRepo._dead_letter_replay_window_sql("image_search_sync_task.")
    assert window.count(":dead_letter_max_retries") == 1
    assert window.count(":dead_letter_rebirth_ceiling") == 1
    assert window.count(":dead_letter_rebirth_hours") == 1
    # 窗口由"立即门槛"或"重生上限 + 静默时间窗"两条组成。
    assert "< :dead_letter_max_retries" in window
    assert "< :dead_letter_rebirth_ceiling" in window
    assert "update_time <=" in window
    assert "DATE_SUB(NOW(), INTERVAL :dead_letter_rebirth_hours HOUR)" in window

    # ① 五处 status=4 分支全部插值同一份窗口谓词（status / next_retry_time /
    #    last_error / lease_token / lease_until）。
    assert odku.count("WHEN image_search_sync_task.status = 4") == 5
    assert (
        odku.count("self._dead_letter_replay_window_sql('image_search_sync_task.')") == 5
    ), "五处死信分支必须共用同一份重放窗口谓词"
    # 旧的裸比较形状必须彻底消失（它等于"永久终态"，正是本次要修的缺陷）。
    assert "retry_count < :dead_letter_max_retries THEN" not in odku
    assert "THEN 0" in odku  # status 仍会被置回 pending

    # ② 立即到期，否则重放要等到旧的 next_retry_time（死信是 NULL，会被无限期跳过）
    assert "THEN NOW()" in odku

    # ③ 清掉失败痕迹，否则统计/排查仍在报旧的下载失败原因
    assert "last_error = CASE" in odku

    # ④ 释放租约（死信本就没有在飞租约；重置时显式清空，避免将来语义漂移）
    for column in ("lease_token", "lease_until"):
        assert f"{column} = CASE" in odku, f"死信重放未清空 {column}"

    # ⑤ 三个参数都来自构造器（可注入/可断言），不是散落在 SQL 里的魔法数字
    assert "dead_letter_max_retries: int = DEFAULT_DEAD_LETTER_MAX_RETRIES" in source
    assert "dead_letter_rebirth_hours: int = DEFAULT_DEAD_LETTER_REBIRTH_HOURS" in source
    assert (
        "dead_letter_rebirth_ceiling: int = DEFAULT_DEAD_LETTER_REBIRTH_CEILING" in source
    )
    assert "self._dead_letter_max_retries = normalize_dead_letter_max_retries(" in source
    assert "self._dead_letter_rebirth_hours = normalize_dead_letter_rebirth_hours(" in source
    assert (
        "self._dead_letter_rebirth_ceiling = normalize_dead_letter_rebirth_ceiling("
        in source
    )
    for key in (
        "dead_letter_max_retries",
        "dead_letter_rebirth_hours",
        "dead_letter_rebirth_ceiling",
    ):
        assert f'"{key}":' in method, f"{key} 必须作为绑定参数下发"


def test_recovery_seeder_excludes_dead_letters_outside_the_replay_window():
    """正向断言：**不在重放窗口内**的死信必须被排除出播种集合，队首才能往前走。

    只做"重置 status=4"是不够的：窗口外的行若仍留在集合里，它依旧每轮占满
    ``ORDER BY ... LIMIT n`` 的队首。因此必须有 ``NOT EXISTS`` 守卫，
    且守卫要在 ``ORDER BY`` / ``LIMIT`` **之前**（否则截断发生在过滤之后）。

    ⚠️ 与 2026-09-20 版的区别（本次修复）：守卫**不再**用
    ``stuck.retry_count >= :dead_letter_max_retries`` 把整批死信**永久**排除，
    而是"取反重放窗口"—— 于是达到立即门槛但静默已满、且未达重生上限的死信
    仍会被放行（有界重生），只有"达重生上限"或"静默未满"才被排除。
    """
    source = MYSQL_REPO.read_text()
    method = _method_source(source, "enqueue_pending_index_tasks")

    assert "AND NOT EXISTS (" in method
    guard = method.split("AND NOT EXISTS (", 1)[1].split("ORDER BY fact.index_id", 1)[0]
    assert "stuck.status = 4" in guard
    assert "stuck.task_type = 'index'" in guard
    assert "stuck.index_id = fact.index_id" in guard
    # 守卫用的是「NOT(重放窗口)」，与 ODKU 共用同一份谓词（同一个静态方法）。
    assert "NOT (" in guard
    assert "self._dead_letter_replay_window_sql('stuck.')" in guard
    # 旧的"永久排除"形状必须不再作为守卫条件出现。
    assert "AND stuck.retry_count >= :dead_letter_max_retries" not in guard

    # 守卫必须先于截断：WHERE 早于 ORDER BY 早于 LIMIT。
    assert method.index("AND NOT EXISTS (") < method.index("ORDER BY fact.index_id")
    assert method.index("AND NOT EXISTS (") < method.index("LIMIT :limit")


def test_dead_letter_rebirth_is_bounded_and_cannot_be_switched_off_silently():
    """重生口径必须**有界**（不是无限重试），且配错不得把"重生"静默关掉。

    口径（可直接对外解释）：
      * ``dead_letter_max_retries``（默认 16）= 达到即停止**立即**重放；
      * ``dead_letter_rebirth_ceiling``（默认 24）= 终生 ``retry_count`` 硬天花板，
        到此永久终态 ⇒ 每条死信最多再重放 ``24 - 16 = 8`` 次；
      * ``dead_letter_rebirth_hours``（默认 6）= 相邻两次重放之间的**静默时间窗**，
        所以"8 次"不会在几秒内烧完（上界 8 次 / 48 小时）。
    """
    from app.seed_order_tuning import (
        DEFAULT_DEAD_LETTER_MAX_RETRIES,
        DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
        DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
        normalize_dead_letter_rebirth_ceiling,
        normalize_dead_letter_rebirth_hours,
    )

    # 有界：重生上限严格大于立即门槛 ⇒ "再放 8 次"这个上界存在。
    assert DEFAULT_DEAD_LETTER_REBIRTH_CEILING > DEFAULT_DEAD_LETTER_MAX_RETRIES
    assert DEFAULT_DEAD_LETTER_REBIRTH_CEILING - DEFAULT_DEAD_LETTER_MAX_RETRIES == 8
    assert DEFAULT_DEAD_LETTER_REBIRTH_HOURS >= 1

    # 时间窗配错 -> 回落默认（而不是 1 小时，那等于放开限流）。
    assert normalize_dead_letter_rebirth_hours(None) == DEFAULT_DEAD_LETTER_REBIRTH_HOURS
    assert normalize_dead_letter_rebirth_hours("nope") == DEFAULT_DEAD_LETTER_REBIRTH_HOURS
    assert normalize_dead_letter_rebirth_hours(0) == 1

    # ⚠️ 关键不变量：重生上限 <= 立即门槛 会让"重生"这一段彻底失效
    # （行为回退成"永久终态" = 本次要修的缺陷），因此强制抬到 immediate + 1。
    assert (
        normalize_dead_letter_rebirth_ceiling(8, immediate_ceiling=16) == 17
    ), "配错时不得静默关掉重生"
    assert normalize_dead_letter_rebirth_ceiling(None, immediate_ceiling=16) == (
        DEFAULT_DEAD_LETTER_REBIRTH_CEILING
    )
    assert normalize_dead_letter_rebirth_ceiling(40, immediate_ceiling=16) == 40


def test_recovery_seeder_keeps_cursor_batch_and_single_flight_lock_untouched():
    """回归护栏：游标语义、批量上限保持不动；播种器的集群单飞锁按 2026-10-03 的设计**必须存在**。

    背景变更（2026-10-03）：线上出现「多节点同时播种同一批 pending 行 → 互相等锁 →
    单条播种 INSERT 阻塞 120s → 全平台吞吐掉到 0」。因此给**增量播种器**加上了
    与历史回填 feeder 同款的 ``GET_LOCK(name, 0)`` 单飞锁：
    抢不到就跳过本轮（非阻塞），拿到就干完立刻释放，并且**失败放行**（fail-open），
    保证老版本 MySQL / 代理 / 测试替身上行为与改动前一致。
    """
    source = MYSQL_REPO.read_text()
    seeder = _method_source(source, "enqueue_pending_index_tasks")

    # 排序方向仍然只由白名单映射出的 {direction} 提供（不拼接原始配置）。
    assert "ORDER BY fact.index_id {direction}" in seeder
    assert "LIMIT :limit" in seeder
    # 单飞锁：存在、非阻塞（0 秒超时）、失败放行、且用 finally 释放（连接回池不残留锁）。
    assert "GET_LOCK(:name, 0)" in seeder
    assert "RELEASE_LOCK(:name)" in seeder
    assert "seeding without cluster lock" in seeder
    assert "finally:" in seeder
    assert "logger.info(\"seed skipped: another node holds the cluster seed lock\")" in seeder

    backfill = _method_source(source, "enqueue_historical_backfill_tasks")
    # 历史回填的游标语义与单飞锁原样保留。
    assert "GET_LOCK(:lock_name, 0)" in backfill
    assert "last_id" in backfill
    assert "ORDER BY pdi.id DESC" in backfill


def test_fact_cursor_is_not_bootstrapped_from_epoch_on_normal_startup():
    source = MYSQL_REPO.read_text()
    method = source.split("def ensure_state_table", 1)[1].split(
        "def _ensure_product_source_columns", 1
    )[0]
    fact_insert = method.split("INSERT INTO image_search_fact_sync_state", 1)[1]

    assert '"last_update_time": datetime.now()' in fact_insert


def test_online_task_fetch_does_not_require_an_existing_fact_row():
    source = MYSQL_REPO.read_text()
    method = source.split("def fetch_product_image_index_rows", 1)[1].split(
        "def _product_image_index_from_mapping", 1
    )[0]

    assert "RIGHT JOIN sys_product_doc_index" in method
    assert "WHERE pdi.id IN" in method


def test_existing_unchanged_fact_rows_skip_materialization_write():
    mysql_source = MYSQL_REPO.read_text()
    fetch_method = mysql_source.split("def fetch_product_image_index_rows", 1)[1].split(
        "def _product_image_index_from_mapping", 1
    )[0]
    worker_source = SYNC_WORKER.read_text()
    prepare_method = worker_source.split("def prepare_task", 1)[1].split(
        "with ThreadPoolExecutor", 1
    )[0]

    assert "END AS fact_needs_refresh" in fetch_method
    assert "fact.product_update_time <=> p.update_time" in fetch_method
    assert "if row.fact_needs_refresh:" in prepare_method


def test_canonical_schema_validation_is_read_only():
    source = MYSQL_REPO.read_text()
    method = source.split("def validate_canonical_schema", 1)[1].split(
        "def purge_completed_sync_tasks", 1
    )[0]

    assert "information_schema.COLUMNS" in method
    assert "information_schema.STATISTICS" in method
    assert "idx_image_search_sync_task_index_event" in method
    assert "idx_image_search_sync_task_lease_fetch" in method
    assert "idx_image_search_sync_task_cleanup" in method
    assert "idx_image_fact_embedding_scope" in method
    assert "CREATE TABLE" not in method
    assert "ALTER TABLE" not in method


def test_terminal_task_retention_is_bounded():
    source = MYSQL_REPO.read_text()
    method = source.split("def purge_terminal_sync_tasks", 1)[1].split(
        "def purge_completed_sync_tasks", 1
    )[0]
    compatibility_alias = source.split("def purge_completed_sync_tasks", 1)[1].split(
        "def claim_embedding", 1
    )[0]

    assert "WHERE status IN (2, 4)" in method
    assert "SELECT GET_LOCK(:lock_name, 0)" in method
    assert "SELECT RELEASE_LOCK(:lock_name)" in method
    assert "TIMESTAMPADD(SECOND, -:interval_seconds, NOW())" in method
    assert "ORDER BY status, update_time, id" in method
    assert "LIMIT :limit" in method
    assert "image_search_fact_sync_state" in method
    assert "purge_terminal_sync_tasks" in compatibility_alias


def test_legacy_mysql_runtime_stats_fail_closed_without_full_table_counts():
    source = MYSQL_REPO.read_text()
    method = source.split("def canonical_runtime_stats", 1)[1].split(
        "def find_orphan_embedding_ids", 1
    )[0]

    assert "raise RuntimeError" in method
    assert "COUNT(*)" not in method
    assert "image_search_embedding" not in method


def test_python_worker_only_claims_index_tasks():
    source = MYSQL_REPO.read_text()
    method = source.split("def claim_sync_tasks", 1)[1].split(
        "def renew_sync_task_leases", 1
    )[0]

    assert "task_type = 'index'" in method
    assert "index_id IS NOT NULL" in method
    assert method.count("task_type = 'index'") == 2
    assert method.count("index_id IS NOT NULL") == 2


def test_distributed_leases_use_database_clock():
    source = MYSQL_REPO.read_text()
    claim_embedding = source.split("def claim_embedding", 1)[1].split(
        "def reopen_embedding_if_point_missing", 1
    )[0]
    claim_tasks = source.split("def claim_sync_tasks", 1)[1].split(
        "def renew_sync_task_leases", 1
    )[0]

    assert "DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND)" in claim_embedding
    assert "DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND)" in claim_tasks


def test_embedding_gc_uses_database_clock():
    source = MYSQL_REPO.read_text()
    find_orphans = source.split("def find_orphan_embedding_ids", 1)[1].split(
        "def claim_orphan_embeddings_for_gc", 1
    )[0]
    claim_orphans = source.split("def claim_orphan_embeddings_for_gc", 1)[1].split(
        "def complete_embedding_gc", 1
    )[0]

    assert "DATE_SUB(NOW(), INTERVAL :retention_days DAY)" in find_orphans
    assert "DATE_SUB(NOW(), INTERVAL :retention_days DAY)" in claim_orphans
    assert "DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND)" in claim_orphans
    assert "datetime.now()" not in find_orphans
    assert "datetime.now()" not in claim_orphans


def test_generation_changed_index_event_is_requeued_after_active_lease_finishes():
    source = MYSQL_REPO.read_text()
    method = source.split("def complete_sync_task", 1)[1].split(
        "def fail_sync_task", 1
    )[0]

    assert "claimed_version = event_version" in method
    assert "THEN 2 ELSE 0" in method
    assert "claimed_version = NULL" in method


def test_oversized_images_are_failed_without_requeueing():
    source = SYNC_WORKER.read_text()
    run_method = source.split("def _run_canonical_once", 1)[1].split(
        "def _prepare_canonical_row", 1
    )[0]

    assert "isinstance(error, ImageTooLargeError)" in run_method
    assert "max_retries=1 if terminal else self._sync_task_max_retries" in run_method


def test_recovery_task_seed_is_disabled_unless_enabled_or_forced():
    source = SYNC_WORKER.read_text()
    method = source.split("def seed_incremental_tasks", 1)[1].split(
        "def refresh_incremental_facts", 1
    )[0]

    assert "if not self._recovery_task_seed_enabled and not force" in method
    assert "return 0" in method


def test_matching_content_fanout_is_keyset_batched():
    source = MYSQL_REPO.read_text()
    method = source.split("def attach_embedding_to_matching_content", 1)[1].split(
        "def matching_content_rows", 1
    )[0]

    assert "fact.index_id > :after_index_id" in method
    assert "LIMIT :limit" in method
    assert "WHERE fact.index_id IN" in method


def test_canonical_product_resolution_uses_mysql_projection_filters():
    source = MYSQL_REPO.read_text()
    method = source.split("def resolve_products_by_embeddings", 1)[1].split(
        "def mark_missing_index_invalid", 1
    )[0]

    assert "FROM image_search_image_fact f" in method
    assert "JOIN sys_product_doc_index pdi ON pdi.id = f.index_id" in method
    assert "LEFT JOIN sys_doc d ON d.id = f.doc_id" in method
    assert "f.embedding_id IN" in method
    assert "f.product_deleted = 0" in method
    assert "f.doc_deleted = 0" in method
    assert "f.is_video = 0" in method
    assert "f.source_type <> 9" in method
    assert "f.sync_status = 1" in method
    assert "pdi.product_status = :product_status" in method
    assert "matched_image_url" in method


def test_online_statistics_reads_never_scan_the_large_fact_table():
    source = MYSQL_REPO.read_text()
    overview = source.split("def image_search_overview", 1)[1].split(
        "def image_search_user_stats", 1
    )[0]
    users = source.split("def image_search_user_stats", 1)[1].split(
        "def image_search_image_items", 1
    )[0]
    details = source.split("def image_search_image_items", 1)[1].split(
        "def _video_condition_sql", 1
    )[0]

    assert "image_search_image_fact" not in overview
    assert "image_search_image_fact" not in users
    assert "image_search_stats_index_projection" in details
    assert "JOIN image_search_image_fact raw ON raw.index_id = f.index_id" in details
    assert "FROM image_search_image_fact raw" not in details
    assert "raw.error_message AS errorMessage" in details
    assert "_bounded_count" in details
    assert "if not rollup_ready:" in details
    assert "incremental statistics backfill is not complete" in details


def test_online_statistics_refresh_rejects_full_fact_rebuild():
    source = MYSQL_REPO.read_text()
    refresh = source.split("def refresh_stats_snapshot", 1)[1].split(
        "def refresh_qdrant_snapshot_only", 1
    )[0]

    assert "if refresh_facts:" in refresh
    assert "raise ValueError" in refresh
    assert "refresh_image_search_image_fact()" not in refresh
    assert "refresh_image_search_stats_hourly()" not in refresh
    assert "refresh_image_search_user_stats()" not in refresh


def test_removed_fact_scan_helpers_cannot_be_reintroduced_accidentally():
    source = MYSQL_REPO.read_text()

    assert "def _image_search_user_stats_from_fact" not in source
    assert "def _failure_stats_from_fact" not in source
    assert "def _range_count_products_by_status" not in source
    assert "def _range_count_users_by_status" not in source


def test_rollup_backfill_updates_cursor_inside_the_same_locked_transaction():
    source = (Path(__file__).parents[1] / "app" / "stats_rollup.py").read_text()
    backfill = source.split("def backfill_once", 1)[1].split(
        "def overview", 1
    )[0]

    assert "SELECT GET_LOCK(:lock_name, 0)" in backfill
    assert "return self._backfill_locked(conn, safe_batch)" in backfill
    assert "processed = self._sync_locked(conn, ids)" in backfill
    assert "SET last_index_id = GREATEST" in backfill
    assert "self.sync_index_ids(ids)" not in backfill


def test_fact_mutations_publish_durable_stats_reconciliation_markers():
    source = MYSQL_REPO.read_text()

    assert "def _mark_incremental_stats_dirty" in source
    assert "generation = generation + 1" in source
    assert "self._mark_incremental_stats_dirty(conn, [row.index_id])" in source
    assert "self._mark_incremental_stats_dirty(conn, changed_index_ids)" in source


def test_terminal_retry_reset_only_touches_terminal_index_tasks():
    source = MYSQL_REPO.read_text()
    method = _method_source(source, "reset_terminal_sync_tasks")

    # Only permanent-failure terminal tasks are requeued.
    assert "AND status = 4" in method
    # 实现里 task_type 是 WHERE 的第一个条件（`WHERE task_type = 'index'`），
    # 因此这里断言不带前导 AND，否则断言永远不成立。
    assert "task_type = 'index'" in method
    assert "AND index_id IN" in method
    # Retry budget and error are cleared so the task starts fresh.
    assert "retry_count = 0" in method
    assert "last_error = NULL" in method
    # Claim state must be released so a worker can pick it up again.
    assert "lease_token = NULL" in method
    assert "claimed_version = NULL" in method
    assert "next_retry_time = NOW()" in method
    # Never rewrites non-terminal rows: status is constrained in the WHERE.
    assert method.count("status = 0") >= 1
    assert "status = 3" not in method


def test_claim_prioritizes_users_with_active_boost_in_fifo_mode(monkeypatch):
    source = MYSQL_REPO.read_text()
    method = source.split("def claim_sync_tasks", 1)[1].split(
        "def renew_sync_task_leases", 1
    )[0]

    # Priority rows come first (NULL owner sorted last), then the higher boost
    # level (level 越大越先同步), preserving FIFO inside the same tier.
    # 表名走 table_namespace 占位符（literal 名只在构造器里出现一次）。
    assert "LEFT JOIN {self._priority_user_table} prio" in method
    assert "(prio.owner_user_id IS NULL) ASC" in method
    assert "prio.expire_time > NOW()" in method
    # 排序只能在**候选 SELECT**上（认领已改回两步式，见下一个用例：多表 UPDATE 不允许
    # ORDER BY，MySQL 会直接报 1221）。认领后的回查 SELECT 仍按 id 排序，与此无关。
    candidate_select = method.split("SELECT t.id", 1)[1].split("FOR UPDATE SKIP LOCKED", 1)[0]
    # fifo 保持改动前的套餐优先，再按最旧任务认领。
    assert "ORDER BY {candidate_order}" in candidate_select
    fifo_sql = _claim_sql_for_order(monkeypatch, "fifo")
    assert "ORDER BY (prio.owner_user_id IS NULL) ASC, prio.level DESC, t.id ASC" in fifo_sql
    assert "claim_direction = self._claim_order_direction" in method
    # 方向来自白名单映射，原始配置值不会拼进 SQL。
    # 普通用户没有 prio 行 → level 为 NULL，第二键对它们恒并列，仍按 t.id 决定先后。
    assert "prio.level DESC" in method
    # 认领 UPDATE 必须是单表、无排序、无 LIMIT：那条 SQL 才会被 MySQL 接受。
    claim_update = method.split("UPDATE image_search_sync_task", 1)[1].split(
        "SELECT id, task_key", 1
    )[0]
    assert "WHERE id IN (" in claim_update
    assert "ORDER BY" not in claim_update
    assert "LIMIT" not in claim_update
    assert "JOIN" not in claim_update
    assert "ORDER BY id" not in claim_update


def test_claim_resolves_priority_owner_from_source_products_not_test_fact_table(monkeypatch):
    """加速优先的 owner 必须来自**源库** `sys_product.create_user_id`（经 `pdi` 关联）。

    回归的是 2026-09-24 实测的覆盖率缺陷：owner 原先取自 `image_search_image_fact`，
    而该表名会被 `app/table_namespace` 改写成 `..._test`；待领任务绝大多数还没有
    `_test` 事实行（事实行是 worker 处理成功后才写的），于是 owner 解析不出来、
    加速用户的任务排不到队首。117 实测（`_test` 命名空间、203,885 条可认领任务）：
    事实表口径只能解析 **142** 条，源库口径能解析 **198,442** 条。

    两个 JOIN 必须是 LEFT：`pdi` / `sys_product` 行缺失的任务改前也是"可认领但
    无 owner（排最后）"，退化成 INNER 会让它们永远领不到、把队列高水位顶死。
    """
    # 断言**真正下发给 MySQL 的那条候选语句**（不是读源码字符串）。
    sql = _claim_sql_for_order(monkeypatch, "newest")

    # owner 走源库：sys_product_doc_index → sys_product.create_user_id。
    assert "LEFT JOIN sys_product_doc_index pdi" in sql
    assert "ON pdi.id = t.index_id" in sql
    assert "LEFT JOIN sys_product prod" in sql
    assert "ON prod.id = pdi.product_id" in sql
    assert "ON prio.owner_user_id = prod.create_user_id" in sql
    # 匹配与过期判据逐字未改。
    assert "(prio.expire_time IS NULL OR prio.expire_time > NOW())" in sql
    # 事实表不再参与 owner 解析（它会被 table_namespace 改写成 _test 表）。
    assert "image_search_image_fact" not in sql
    # 两个新 JOIN 都必须是 LEFT JOIN（不是 INNER）——见 docstring 的队列高水位理由。
    assert re.findall(r"(?<!LEFT )\bJOIN\s+sys_product(?:_doc_index)?\b", sql) == []
    # newest 用全局任务 id 倒序，避免历史加速队列持续挡住刚保存的图片。
    assert (
        "ORDER BY t.id DESC, (prio.owner_user_id IS NULL) ASC, prio.level DESC" in sql
    )

    # 源码级兜底：认领方法里不得再出现事实表别名 `fact`（按**方法体**检查，
    # 因此注释里说明历史口径时提到表名不算违规 —— 只看真正会下发的 SQL 模板）。
    source = MYSQL_REPO.read_text()
    method = source.split("def claim_sync_tasks", 1)[1].split(
        "def renew_sync_task_leases", 1
    )[0]
    sql_bodies = re.findall(r'text\(f?"""(.*?)"""', method, re.S)
    assert sql_bodies, "认领方法里应当能抽出 SQL 模板"
    for body in sql_bodies:
        assert "image_search_image_fact" not in body
        assert "fact." not in body


def test_priority_user_table_registered_in_namespace():
    source = (Path(__file__).parents[1] / "app" / "table_namespace.py").read_text()
    assert "vector_sync_priority_user" in source


def _claim_sql_calls(monkeypatch, claim_order: str, candidate_ids=(11, 12)):
    """构造真实 repo（引擎换成 MagicMock）并抓出认领实际下发的 SQL 语句序列。

    三步式认领的语句序列是：

    1. **只读**候选窗口 SELECT（`ORDER BY` 优先级 + `LIMIT`，**不带** `FOR UPDATE`）；
    2. 按主键 `IN` 列表的**有界加锁读**（带 `FOR UPDATE SKIP LOCKED`，复检同一套谓词）；
    3. 单表认领 UPDATE；
    4. 回查自己租到的行。

    为什么①必须是**只读**的：`FOR UPDATE` 锁的是"计划实际读到的每一行"，而①的
    `ORDER BY` 前两个键来自 JOIN、无法用索引消除排序，MySQL 必须先扫出全部候选再
    filesort 才能应用 `LIMIT` —— 于是整段候选区间（实测 19.7 万~43.5 万行）被 X 锁住。
    把宽扫描挪进非锁定一致性读后，行锁只出现在②，且被 `t.id IN (...)` 限制在 ≤limit 行。
    """
    from unittest.mock import MagicMock

    from app.mysql_repo import MySqlRepo

    # 只换引擎，不改任何 SQL 组装逻辑：断言的是**真正执行的那条语句**。
    monkeypatch.setattr("app.mysql_repo.create_engine", lambda *args, **kwargs: MagicMock())
    repo = MySqlRepo(
        mysql_dsn="mysql+pymysql://user:pass@localhost/db",
        state_table="vector_sync_state",
        job_name="job",
        claim_order=claim_order,
    )
    connection = MagicMock()
    # ① 只读候选窗口：走 `.scalars().all()`，返回**标量 id**（不再是映射行）。
    candidates_result = MagicMock()
    candidates_result.scalars.return_value.all.return_value = [
        int(candidate_id) for candidate_id in candidate_ids
    ]
    # ② 有界加锁读：返回真正锁到的 id（这里假设全部锁到）。
    locked_result = MagicMock()
    locked_result.scalars.return_value.all.return_value = [
        int(candidate_id) for candidate_id in candidate_ids
    ]
    claim_result = MagicMock(rowcount=len(candidate_ids))
    rows_result = MagicMock()
    rows_result.mappings.return_value.all.return_value = []
    connection.execute.side_effect = [
        candidates_result,
        locked_result,
        claim_result,
        rows_result,
    ]
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction

    assert repo.claim_sync_tasks(limit=5, lease_seconds=60) == []
    return [str(call.args[0]) for call in connection.execute.call_args_list]


def _claim_sql_for_order(monkeypatch, claim_order: str) -> str:
    """认领第一个语句（候选 SELECT）的 SQL 文本 —— 排序键就写在这条上。"""
    return _claim_sql_calls(monkeypatch, claim_order)[0]


def test_claim_is_three_step_and_the_update_has_no_order_by(monkeypatch):
    """多表 UPDATE + ORDER BY 会被 MySQL 拒绝（ERROR 1221），必须拆步认领。

    三步式：① 只读候选窗口（**无行锁**）→ ② 主键 `IN` 列表的有界加锁读
    → ③ 单表 UPDATE。行锁只在②出现，且被 `t.id IN (...)` 限制在 ≤limit 行。
    """
    statements = _claim_sql_calls(monkeypatch, "fifo")
    assert len(statements) == 4, statements

    candidate_select, locking_read, claim_update, readback = statements
    # ① 候选 SELECT：JOIN 出优先级、带 ORDER BY 与 LIMIT，但**不加锁**（宽度扫描不进锁）。
    assert candidate_select.strip().startswith("SELECT t.id")
    assert "ORDER BY" in candidate_select
    assert "LIMIT :limit" in candidate_select
    assert "FOR UPDATE" not in candidate_select, (
        "候选窗口必须是无锁一致性读：否则整段候选区间都会被 X 锁住"
    )
    # ② 有界加锁读：只对①选出的 ≤limit 个 id 取锁，按主键升序（与③的 PK 扫序一致 → 不死锁）。
    assert locking_read.strip().startswith("SELECT t.id")
    assert "WHERE t.id IN (" in locking_read
    assert "ORDER BY t.id ASC" in locking_read
    assert "FOR UPDATE SKIP LOCKED" in locking_read
    assert "LIMIT" not in locking_read
    # ③ 认领 UPDATE：单表、按 id 打租约，**没有 ORDER BY / LIMIT / JOIN**。
    assert claim_update.strip().startswith("UPDATE image_search_sync_task")
    assert "ORDER BY" not in claim_update
    assert "LIMIT" not in claim_update
    assert "JOIN" not in claim_update
    assert "WHERE id IN (:claim_id_0,:claim_id_1)" in claim_update
    assert "DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND)" in claim_update
    assert "claimed_version = event_version" in claim_update
    # ④ 回查自己租到的行（返回结构不变）。
    assert readback.strip().startswith(
        "SELECT id, task_key, task_type, index_id, product_id, doc_id, retry_count, lease_token"
    )
    assert "lease_token = :token" in readback


def test_claim_candidate_select_keeps_every_safety_predicate(monkeypatch):
    """安全条件逐条保留：可重试/过期租约/任务类型/索引键/退避时间。

    ①（只读窗口）与②（加锁复检）必须用**同一套**谓词——①不加锁，所以②的复检是
    "不认领已被别人拿走的行"的唯一保证。
    """
    statements = _claim_sql_calls(monkeypatch, "fifo")
    candidate_select, locking_read = statements[0], statements[1]

    for sql in (candidate_select, locking_read):
        assert "t.status IN (0, 3)" in sql
        assert "t.status = 1 AND t.lease_until IS NOT NULL AND t.lease_until < NOW()" in sql
        assert "t.task_type = 'index'" in sql
        assert "t.index_id IS NOT NULL" in sql
        assert "(t.next_retry_time IS NULL OR t.next_retry_time <= NOW())" in sql

    # 行锁不能丢：否则另一个 worker 可能同时选中同一批候选行。
    assert "FOR UPDATE SKIP LOCKED" not in candidate_select
    assert "FOR UPDATE SKIP LOCKED" in locking_read


def test_claim_skips_the_update_when_no_candidate_is_available(monkeypatch):
    """空队列周期不得发空 `IN ()` 的 UPDATE，只发一条候选 SELECT 就返回。"""
    statements = _claim_sql_calls(monkeypatch, "fifo", candidate_ids=())
    assert len(statements) == 1, statements
    assert statements[0].strip().startswith("SELECT t.id")
    assert "SET status = 1" not in statements[0]
    assert "WHERE id IN (" not in statements[0]


def test_claim_sync_tasks_order_follows_sync_claim_order(monkeypatch):
    """fifo 保持套餐优先；newest 必须全局最新优先，避免旧队列挡住新图片。"""
    fifo_sql = _claim_sql_for_order(monkeypatch, "fifo")
    newest_sql = _claim_sql_for_order(monkeypatch, "newest")

    boost_keys = "(prio.owner_user_id IS NULL) ASC, prio.level DESC"
    assert f"ORDER BY {boost_keys}, t.id ASC" in fifo_sql
    assert f"ORDER BY t.id DESC, {boost_keys}" in newest_sql


def test_claim_sync_tasks_defaults_to_fifo_without_any_configuration(monkeypatch):
    """不传 claim_order 时必须与改动前的 SQL 完全一致（默认不改变现有行为）。"""
    from unittest.mock import MagicMock

    from app.mysql_repo import MySqlRepo

    monkeypatch.setattr("app.mysql_repo.create_engine", lambda *args, **kwargs: MagicMock())
    repo = MySqlRepo(
        mysql_dsn="mysql+pymysql://user:pass@localhost/db",
        state_table="vector_sync_state",
        job_name="job",
    )
    assert repo.claim_order == "fifo"
    assert repo.claim_order_direction == "ASC"


def test_priority_user_mutations_exist_and_are_parameterized():
    source = MYSQL_REPO.read_text()

    upsert = source.split("def upsert_priority_users", 1)[1].split(
        "def remove_priority_users", 1
    )[0]
    assert "INSERT INTO" in upsert
    assert "ON DUPLICATE KEY UPDATE" in upsert
    assert "expire_time = VALUES(expire_time)" in upsert

    remove = source.split("def remove_priority_users", 1)[1].split(
        "def list_priority_users", 1
    )[0]
    assert "DELETE FROM" in remove
    assert "owner_user_id IN" in remove
