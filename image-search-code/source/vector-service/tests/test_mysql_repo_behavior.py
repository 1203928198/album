from datetime import datetime
from types import SimpleNamespace
from unittest.mock import MagicMock

import pytest
from sqlalchemy.exc import InvalidRequestError

from app.mysql_repo import MySqlRepo, ProductImageIndexRow
from app.seed_order_tuning import (
    DEFAULT_DEAD_LETTER_MAX_RETRIES,
    DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
    DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
    DEFAULT_SYNC_SEED_BATCH,
    DEFAULT_SYNC_SEED_ORDER,
    normalize_dead_letter_max_retries,
    normalize_dead_letter_rebirth_ceiling,
    normalize_dead_letter_rebirth_hours,
)



def _repo_with_result(rowcounts):
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    connection = MagicMock()
    connection.execute.side_effect = [MagicMock(rowcount=value) for value in rowcounts]
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction
    return repo, connection


def _cleanup_repo_with_results(*results):
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    connection = MagicMock()
    connection.execute.side_effect = list(results)
    context = MagicMock()
    context.__enter__.return_value = connection
    context.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.connect.return_value = context
    return repo, connection


def _sql_result(*, scalar=None, rowcount=0):
    result = MagicMock(rowcount=rowcount)
    result.scalar.return_value = scalar
    return result


def test_terminal_cleanup_is_database_locked_batched_and_persistently_throttled():
    repo, connection = _cleanup_repo_with_results(
        _sql_result(scalar=1),
        _sql_result(scalar=None),
        _sql_result(rowcount=500),
        _sql_result(rowcount=12),
        _sql_result(),
        _sql_result(scalar=1),
    )

    deleted = repo.purge_terminal_sync_tasks(
        14,
        limit=500,
        max_batches=10,
        minimum_interval_seconds=3600,
    )

    assert deleted == 512
    sql = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert "GET_LOCK" in sql[0]
    assert "TIMESTAMPADD" in sql[1]
    assert sql[2].lstrip().startswith("DELETE FROM image_search_sync_task")
    assert "ORDER BY status, update_time, id" in sql[2]
    assert sql[3].lstrip().startswith("DELETE FROM image_search_sync_task")
    assert "INSERT INTO image_search_fact_sync_state" in sql[4]
    assert "RELEASE_LOCK" in sql[5]


def test_terminal_cleanup_skips_when_another_worker_holds_the_lock():
    repo, connection = _cleanup_repo_with_results(_sql_result(scalar=0))

    assert repo.purge_terminal_sync_tasks(14) == 0
    assert connection.execute.call_count == 1


def test_terminal_cleanup_skips_when_another_worker_already_ran_this_interval():
    repo, connection = _cleanup_repo_with_results(
        _sql_result(scalar=1),
        _sql_result(scalar=0),
        _sql_result(scalar=1),
    )

    assert repo.purge_terminal_sync_tasks(14) == 0
    sql = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert not any(statement.lstrip().startswith("DELETE") for statement in sql)
    assert "RELEASE_LOCK" in sql[-1]


def test_historical_backfill_feeder_skips_when_another_worker_holds_the_lock():
    repo, connection = _cleanup_repo_with_results(_sql_result(scalar=0))

    assert repo.enqueue_historical_backfill_tasks("backfill", 500, 2000) == 0
    assert connection.execute.call_count == 1
    assert "GET_LOCK" in str(connection.execute.call_args.args[0])


def test_historical_backfill_feeder_releases_lock_when_cursor_is_complete():
    empty_state = MagicMock()
    empty_state.mappings.return_value.first.return_value = {"last_id": 0}
    repo, connection = _cleanup_repo_with_results(
        _sql_result(scalar=1),
        _sql_result(),
        empty_state,
        _sql_result(scalar=1),
    )

    assert repo.enqueue_historical_backfill_tasks("backfill", 500, 2000) == 0
    sql = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert "INSERT IGNORE INTO image_search_fact_sync_state" in sql[1]
    assert "FOR UPDATE" in sql[2]
    assert "RELEASE_LOCK" in sql[-1]


def _source_row(source_hash="a" * 64):
    now = datetime.now()
    return ProductImageIndexRow(
        index_id=1,
        product_id=2,
        doc_id=3,
        role=1,
        sort_num=0,
        product_status=1,
        index_update_time=now,
        owner_user_id=4,
        source_type=1,
        storage_type=1,
        local_key=None,
        cos_key=None,
        oss_key="images/a.jpg",
        sha256=source_hash,
        mime_type="image/jpeg",
        ext="jpg",
        doc_status=1,
        doc_deleted=0,
        doc_update_time=now,
        effective_update_time=now,
    )


def test_complete_sync_task_reports_lost_lease():
    repo, _connection = _repo_with_result([0])

    assert repo.complete_sync_task(1, "index:1:v1", "lost-token") is False


def test_complete_sync_task_requeues_a_generation_changed_task_atomically():
    repo, connection = _repo_with_result([1])

    assert repo.complete_sync_task(1, "index:1:v1", "active-token") is True
    sql = str(connection.execute.call_args.args[0])
    assert "claimed_version = event_version" in sql
    assert "THEN 2 ELSE 0" in sql
    assert "claimed_version = NULL" in sql


def test_lease_renewals_use_one_set_based_statement_per_batch():
    repo, connection = _repo_with_result([2])
    tasks = [
        SimpleNamespace(id=1, task_key="index:1:v1", lease_token="token-1"),
        SimpleNamespace(id=2, task_key="index:2:v1", lease_token="token-2"),
    ]

    assert repo.renew_sync_task_leases(tasks, 600) == 2
    assert connection.execute.call_count == 1
    sql = str(connection.execute.call_args.args[0])
    assert "(id, task_key, lease_token) IN" in sql
    assert ":id_0" in sql and ":id_1" in sql


def test_embedding_and_fact_batch_completion_is_atomic():
    repo, connection = _repo_with_result([2, 2])

    completed = repo.complete_embeddings_and_attach_indexes_batch([
        (11, "lease-11", 101, "a" * 64),
        (12, "lease-12", 102, "b" * 64),
    ])

    assert completed == 2
    # ES-only statistics mode does not write the retired MySQL rollup queue.
    # The transaction contains only the embedding and fact updates.
    assert connection.execute.call_count == 2
    embedding_params = connection.execute.call_args_list[0].args[1]
    fact_params = connection.execute.call_args_list[1].args[1]
    assert len(embedding_params) == 2
    assert len(fact_params) == 2
    assert "image_search_embedding" in str(connection.execute.call_args_list[0].args[0])
    assert "image_search_image_fact" in str(connection.execute.call_args_list[1].args[0])


def test_embedding_batch_completion_rejects_partial_lease_match():
    repo, _connection = _repo_with_result([1])

    with pytest.raises(RuntimeError, match="embedding lease expired"):
        repo.complete_embeddings_and_attach_indexes_batch([
            (11, "lease-11", 101, "a" * 64),
            (12, "lease-12", 102, "b" * 64),
        ])


def test_sync_task_batch_completion_uses_one_transaction():
    repo, connection = _repo_with_result([2])
    tasks = [
        SimpleNamespace(id=1, task_key="index:1:v1", lease_token="token-1"),
        SimpleNamespace(id=2, task_key="index:2:v1", lease_token="token-2"),
    ]

    assert repo.complete_sync_tasks_batch(tasks) == 2
    assert connection.execute.call_count == 1
    params = connection.execute.call_args.args[1]
    assert len(params) == 2
    assert "claimed_version = event_version" in str(connection.execute.call_args.args[0])


def test_defer_sync_task_releases_lease_without_consuming_retry():
    repo, connection = _repo_with_result([1])

    assert repo.defer_sync_task(
        1,
        "index:1:v1",
        "active-token",
        "canonical embedding lease owned by peer",
        retry_after_seconds=9,
    ) is True

    sql = str(connection.execute.call_args.args[0])
    params = connection.execute.call_args.args[1]
    assert "ELSE retry_count END" in sql
    assert "retry_count + 1" not in sql
    assert "status = 1" in sql
    assert "lease_token = :lease_token" in sql
    assert params["retry_after_seconds"] == 9


def test_defer_sync_task_is_idempotent_after_lease_ownership_changes():
    repo, _connection = _repo_with_result([0])

    assert repo.defer_sync_task(
        1,
        "index:1:v1",
        "stale-token",
        "canonical embedding lease owned by peer",
    ) is False


def test_fail_sync_task_requeues_a_newer_business_event_without_consuming_retry():
    repo, connection = _repo_with_result([1])

    repo.fail_sync_task(1, "index:1:v1", "active-token", "stale failure")

    sql = str(connection.execute.call_args.args[0])
    assert "claimed_version <> event_version" in sql
    assert "THEN 0" in sql
    assert "THEN NOW()" in sql
    assert "THEN 0 ELSE retry_count + 1" in sql
    assert "THEN NULL ELSE :error" in sql


def test_untrusted_source_hash_is_not_materialized_into_fact():
    repo, connection = _repo_with_result([1, 1])

    repo.upsert_fact_from_source_row(_source_row(), source_sha256_trusted=False)

    params = connection.execute.call_args_list[0].args[1]
    assert params["content_sha256"] is None


def test_trusted_source_hash_can_be_materialized_into_fact():
    repo, connection = _repo_with_result([1, 1])

    repo.upsert_fact_from_source_row(_source_row(), source_sha256_trusted=True)

    params = connection.execute.call_args_list[0].args[1]
    assert params["content_sha256"] == "a" * 64


def test_source_rows_default_to_refresh_for_callers_without_fact_metadata():
    assert _source_row().fact_needs_refresh is True


def test_online_refresh_rejects_full_rebuild_before_database_access():
    repo = object.__new__(MySqlRepo)
    repo._engine = MagicMock()
    repo._job_name = "sys_product_image_vector"

    try:
        repo.refresh_stats_snapshot(refresh_facts=True)
    except ValueError as error:
        assert "online full statistics rebuild is disabled" in str(error)
    else:
        raise AssertionError("full online statistics rebuild must be rejected")

    repo._engine.connect.assert_not_called()


def test_fact_mutation_marks_stats_dirty_inside_same_transaction():
    repo, connection = _repo_with_result([1, 1])
    repo._incremental_stats_enabled = True
    repo._stats_rollup = MagicMock()
    repo._stats_rollup.sync_index_ids.return_value = 1
    repo._job_name = "job"

    repo.upsert_fact_from_source_row(_source_row(), source_sha256_trusted=False)

    dirty_sql = str(connection.execute.call_args_list[1].args[0])
    dirty_params = connection.execute.call_args_list[1].args[1]
    assert "image_search_stats_dirty_index" in dirty_sql
    assert dirty_params == [{"job_name": "job", "index_id": 1}]


def test_es_stats_mode_skips_legacy_incremental_rollup_writes():
    repo = object.__new__(MySqlRepo)
    repo._incremental_stats_enabled = False
    repo._job_name = "job"
    repo._stats_rollup = MagicMock()
    connection = MagicMock()

    assert repo.sync_incremental_stats([1, 2]) == 0
    repo._mark_incremental_stats_dirty(connection, [1, 2])
    backfill = repo.backfill_incremental_stats(500)

    repo._stats_rollup.sync_index_ids.assert_not_called()
    connection.execute.assert_not_called()
    assert backfill["disabled"] is True


def test_missing_incremental_stats_flag_fails_closed():
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    repo._stats_rollup = MagicMock()
    connection = MagicMock()

    assert repo.incremental_stats_ready() is False
    assert repo.sync_incremental_stats([1, 2]) == 0
    repo._mark_incremental_stats_dirty(connection, [1, 2])
    assert repo.backfill_incremental_stats(500)["disabled"] is True

    repo._stats_rollup.is_ready.assert_not_called()
    repo._stats_rollup.sync_index_ids.assert_not_called()
    connection.execute.assert_not_called()


def test_latest_completed_sync_task_time_uses_successful_index_tasks():
    expected = datetime(2026, 8, 5, 3, 17, 41)
    connection = MagicMock()
    connection.execute.return_value.scalar.return_value = expected

    assert MySqlRepo._get_latest_completed_sync_task_time(connection) == expected

    sql = str(connection.execute.call_args.args[0])
    assert "MAX(update_time)" in sql
    assert "image_search_sync_task" in sql
    assert "task_type = 'index'" in sql
    assert "status = 2" in sql


def test_stats_refresh_persists_latest_completed_sync_task_time():
    repo, connection = _repo_with_result([1, 1, 1])
    repo._job_name = "job"

    repo.refresh_qdrant_snapshot_only(123, 120)

    sql = str(connection.execute.call_args_list[0].args[0])
    assert "LEFT JOIN" in sql
    assert "MAX(update_time) AS completed_task_time" in sql
    assert "snapshot.last_sync_time" in sql
    assert "task_type = 'index' AND status = 2" in sql


def test_overview_uses_actual_sync_time_for_legacy_state_update_time():
    completed_time = datetime(2026, 8, 5, 3, 17, 41)
    watermark_time = datetime(2026, 7, 29, 0, 23, 18)
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    repo._stats_rollup = MagicMock()
    repo._stats_rollup.schema_ready.return_value = True
    repo.incremental_stats_ready = MagicMock(return_value=True)
    repo._stats_rollup.overview.return_value = {
        "total_images": 1,
        "success_images": 1,
        "pending_images": 0,
        "failed_images": 0,
        "image_search_products": 1,
        "success_products": 1,
        "pending_products": 0,
        "failed_products": 0,
        "total_users": 1,
        "completed_users": 1,
        "remaining_users": 0,
        "failed_users": 0,
        "normal_images": 0,
        "move_images": 0,
        "one_click_transfer_images": 0,
        "batch_transfer_images": 0,
        "auto_transfer_images": 0,
        "unique_content_count": 1,
        "embedding_success_count": 1,
        "pending_embedding_count": 0,
        "last_index_id": 1,
        "last_sync_time": watermark_time,
        "progress_percent": 100,
        "update_time": watermark_time,
    }
    repo._get_watermark = MagicMock(
        return_value={"last_update_time": watermark_time, "update_time": watermark_time, "last_id": 1}
    )
    repo._get_product_stats = MagicMock(return_value={"totalProducts": 1, "activeProducts": 1})
    repo._get_snapshot_qdrant_stats = MagicMock(return_value={"qdrantVectorCount": 1, "qdrantValidVectorCount": 1})
    repo._get_latest_completed_sync_task_time = MagicMock(return_value=completed_time)
    repo._build_health_status = MagicMock(return_value={})
    connection = MagicMock()
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction

    overview = repo.image_search_overview()

    assert overview["lastSyncTime"] == completed_time
    assert overview["stateUpdateTime"] == completed_time
    assert overview["watermarkStateUpdateTime"] == watermark_time


# --------------------------------------------------------------------------
# 死信（status=4）堵住队首 —— 2026-09-20 修复的行为断言
# --------------------------------------------------------------------------


def _seeder_repo(
    rowcount=0,
    *,
    dead_letter_max_retries=DEFAULT_DEAD_LETTER_MAX_RETRIES,
    dead_letter_rebirth_hours=DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
    dead_letter_rebirth_ceiling=DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
):
    """构造一个只带播种所需字段的 repo，并捕获真正下发的 SQL 与参数。"""
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    repo._seed_order = DEFAULT_SYNC_SEED_ORDER
    repo._seed_batch = DEFAULT_SYNC_SEED_BATCH
    repo._dead_letter_max_retries = normalize_dead_letter_max_retries(
        dead_letter_max_retries
    )
    repo._dead_letter_rebirth_hours = normalize_dead_letter_rebirth_hours(
        dead_letter_rebirth_hours
    )
    repo._dead_letter_rebirth_ceiling = normalize_dead_letter_rebirth_ceiling(
        dead_letter_rebirth_ceiling,
        immediate_ceiling=repo._dead_letter_max_retries,
    )
    connection = MagicMock()
    connection.execute.return_value = MagicMock(rowcount=rowcount)
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction
    # 2026-10-03：播种现在走 `connect()` + 显式事务（为了 GET_LOCK 的集群单飞锁），
    # 所以 connect() 也必须返回**同一个被观测的连接**，否则断言看不到真正下发的语句。
    connect_cm = MagicMock()
    connect_cm.__enter__.return_value = connection
    connect_cm.__exit__.return_value = False
    repo._engine.connect.return_value = connect_cm
    repo._seed_lock_name = "test_seed_lock"
    return repo, connection


def _seeder_insert_call(connection):
    """取「播种 INSERT」那一次调用（现在前后还有 GET_LOCK / RELEASE_LOCK 各一次）。"""
    for call in reversed(connection.execute.call_args_list):
        if "INSERT INTO image_search_sync_task" in str(call.args[0]):
            return call
    raise AssertionError("seeder INSERT was not issued")


def test_recovery_seeder_threads_every_dead_letter_knob_into_the_statement():
    """三个死信参数必须从构造器一路传到**渲染后的 SQL**，而不是写死。

    渲染后的 SQL 里每个参数各出现 **6 次**：5 处 ON DUPLICATE KEY UPDATE 分支
    （``status`` / ``next_retry_time`` / ``last_error`` / ``lease_token`` /
    ``lease_until``）+ 1 处 ``NOT EXISTS`` 守卫 —— 守卫与 UPK 共用同一份窗口谓词，
    这样才不会出现"守卫放行、UPDATE 不重置"的漂移（那正是死信堵队首的成因）。
    """
    repo, connection = _seeder_repo(rowcount=7, dead_letter_max_retries=16)

    count = repo.enqueue_pending_index_tasks(20)

    # 返回值是 DB 的 rowcount（"实质变更行数"），不是"取到几行"。
    assert count == 7
    statement, params = _seeder_insert_call(connection).args
    sql = str(statement)
    assert params == {
        "limit": 20,
        "dead_letter_max_retries": 16,
        "dead_letter_rebirth_hours": DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
        "dead_letter_rebirth_ceiling": DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
    }
    assert sql.count(":dead_letter_max_retries") == 6
    assert sql.count(":dead_letter_rebirth_ceiling") == 6
    assert sql.count(":dead_letter_rebirth_hours") == 6
    # 五处死信分支必须真的插值了同一份窗口谓词（渲染后逐字一致）。
    window = MySqlRepo._dead_letter_replay_window_sql("image_search_sync_task.")
    assert sql.count(window) == 5
    assert MySqlRepo._dead_letter_replay_window_sql("stuck.") in sql
    # 旧形状（裸比较 -> 永久排除）必须消失。
    assert "stuck.retry_count >= :dead_letter_max_retries" not in sql


def test_recovery_seeder_honours_injected_rebirth_window_values():
    """注入的重生窗口数值必须**逐字**进 SQL 参数（口径可现场调整、可断言）。"""
    repo, connection = _seeder_repo(
        dead_letter_max_retries=8,
        dead_letter_rebirth_hours=2,
        dead_letter_rebirth_ceiling=12,
    )
    repo.enqueue_pending_index_tasks(20)

    _, params = _seeder_insert_call(connection).args
    assert params["dead_letter_max_retries"] == 8
    assert params["dead_letter_rebirth_hours"] == 2
    assert params["dead_letter_rebirth_ceiling"] == 12

    # ⚠️ 重生上限 <= 立即门槛 会把"重生"静默关掉（回退成永久排除的缺陷），
    # 因此规整函数强制抬到 immediate + 1。
    repo2, connection2 = _seeder_repo(
        dead_letter_max_retries=16, dead_letter_rebirth_ceiling=10
    )
    repo2.enqueue_pending_index_tasks(20)
    _, params2 = _seeder_insert_call(connection2).args
    assert params2["dead_letter_rebirth_ceiling"] == 17


def test_recovery_seeder_clamps_and_falls_back_on_bad_ceiling_values():
    """上限配错时的"安全方向"：非数值回落默认值，数值下限 1，绝不静默关掉修复。"""
    # 非数值 -> 回落默认（回落 1 会让所有死信都无法重放 = 静默关掉修复）。
    assert (
        normalize_dead_letter_max_retries("not-a-number")
        == DEFAULT_DEAD_LETTER_MAX_RETRIES
    )
    assert normalize_dead_letter_max_retries(None) == DEFAULT_DEAD_LETTER_MAX_RETRIES
    # 0 / 负数 -> 夹到 1（由调用方负责保证 > SYNC_TASK_MAX_RETRIES）。
    assert normalize_dead_letter_max_retries(0) == 1
    assert normalize_dead_letter_max_retries(-5) == 1
    # 合法值原样保留。
    assert normalize_dead_letter_max_retries(24) == 24


def test_dead_letter_ceiling_defaults_and_is_exposed_on_a_real_instance():
    """真实构造（create_engine 是惰性的，不建连）后的默认值与属性。"""
    repo = MySqlRepo(
        "mysql+pymysql://u:p@127.0.0.1:3306/ht_db",
        "image_search_fact_sync_state",
        "job",
    )

    assert repo.dead_letter_max_retries == DEFAULT_DEAD_LETTER_MAX_RETRIES
    # 不变量：必须严格大于 SYNC_TASK_MAX_RETRIES（默认 8），否则死信永不被重放。
    assert repo.dead_letter_max_retries > 8
    assert (
        MySqlRepo(
            "mysql+pymysql://u:p@127.0.0.1:3306/ht_db",
            "image_search_fact_sync_state",
            "job",
            dead_letter_max_retries=24,
        ).dead_letter_max_retries
        == 24
    )


def test_recovery_seeder_sends_the_guard_before_the_truncation():
    """守卫必须真的在 SQL 里、且在 ORDER BY / LIMIT 之前（顺序错了队首仍被堵死）。"""
    repo, connection = _seeder_repo()
    repo.enqueue_pending_index_tasks(20)
    sql = str(_seeder_insert_call(connection).args[0])

    assert "NOT EXISTS" in sql
    assert "stuck.status = 4" in sql
    # 守卫是「NOT(重放窗口)」，不再把整批死信永久排除。
    assert "NOT (" in sql
    assert MySqlRepo._dead_letter_replay_window_sql("stuck.") in sql
    assert "stuck.retry_count >= :dead_letter_max_retries" not in sql
    assert sql.index("NOT EXISTS") < sql.index("ORDER BY fact.index_id")
    assert sql.index("NOT EXISTS") < sql.index("LIMIT :limit")
    # 单飞锁/游标语义不在本方法里（回归护栏）。
    assert "GET_LOCK" not in sql
    assert "last_id" not in sql


def test_seeder_does_not_begin_a_transaction_after_get_lock():
    """回归（2026-10-04 线上事故）：GET_LOCK 之后不能再 ``conn.begin()``。

    SQLAlchemy 2.0 的 ``Connection`` 在第一条语句后自动开启事务（autobegin），
    此时 ``with conn.begin():`` 会抛 ``InvalidRequestError: This connection has
    already initialized a SQLAlchemy Transaction() object`` —— 节点一旦走到播种
    分支就每轮 ``ERROR app.sync_worker sync run failed``，播种与认领全程停摆
    （当时"总有活可认领"的节点不走到这条分支，所以表面看只有部分节点异常）。

    旧实现的替身是纯 ``MagicMock``：``begin()`` 来者不拒，于是单测全绿、线上崩。
    这里改为对**同一条连接**断言 ``begin`` 从未被调用，并在 GET_LOCK 之后
    必须有 ``commit`` 把隐式事务收掉。
    """
    repo, connection = _seeder_repo(rowcount=7)

    assert repo.enqueue_pending_index_tasks(20) == 7

    assert connection.begin.call_count == 0
    statements = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert "GET_LOCK" in statements[0]
    assert any("INSERT INTO image_search_sync_task" in s for s in statements)
    assert "RELEASE_LOCK" in statements[-1]
    # GET_LOCK 之后 / INSERT 之后 / RELEASE_LOCK 之后各一次提交。
    assert connection.commit.call_count >= 3


def test_seeder_fail_open_rolls_back_then_seeds_and_releases():
    """fail-open（不支持 GET_LOCK）时：先回滚清理，再照旧播种，最后释放锁。"""
    repo, connection = _seeder_repo(rowcount=3)
    connection.execute.side_effect = [
        InvalidRequestError("GET_LOCK is not supported"),
        MagicMock(rowcount=3),  # 播种 INSERT
        MagicMock(rowcount=1),  # RELEASE_LOCK
    ]

    assert repo.enqueue_pending_index_tasks(20) == 3

    assert connection.rollback.call_count >= 1
    assert connection.begin.call_count == 0
    statements = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert any("INSERT INTO image_search_sync_task" in s for s in statements)
    assert any("RELEASE_LOCK" in s for s in statements)


def test_seeder_skips_round_when_another_node_holds_the_lock():
    """抢不到锁：不发播种 INSERT、不加锁，直接返回 0（由持有者把活干完）。"""
    repo, connection = _seeder_repo(rowcount=0)
    connection.execute.return_value = MagicMock(rowcount=0)
    connection.execute.return_value.scalar.return_value = 0  # GET_LOCK -> 0

    assert repo.enqueue_pending_index_tasks(20) == 0

    statements = [str(call.args[0]) for call in connection.execute.call_args_list]
    assert not any("INSERT INTO image_search_sync_task" in s for s in statements)
    assert connection.begin.call_count == 0
