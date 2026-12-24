from unittest.mock import MagicMock

from app.stats_rollup import IncrementalStatsRollup


def test_busy_incremental_lock_is_non_blocking():
    rollup = IncrementalStatsRollup(MagicMock(), "job")
    rollup.schema_ready = MagicMock(return_value=True)
    connection = MagicMock()
    connection.execute.return_value.scalar_one.return_value = 0
    rollup._engine.connect.return_value.__enter__.return_value = connection

    assert rollup.sync_index_ids([1]) == 0


def test_custom_job_backfill_creates_state_before_reading_cursor():
    rollup = IncrementalStatsRollup(MagicMock(), "custom-job")
    connection = MagicMock()
    state_result = MagicMock()
    state_result.mappings.return_value.first.return_value = {"last_index_id": 0, "ready": 0}
    ids_result = MagicMock()
    ids_result.scalars.return_value.all.return_value = []
    rollup._drain_dirty_locked = MagicMock(return_value=0)
    rollup._dirty_count_locked = MagicMock(return_value=0)
    connection.execute.side_effect = [MagicMock(), MagicMock(), state_result, ids_result, MagicMock()]

    result = rollup._backfill_locked(connection, 10)

    assert result == {"processed": 0, "ready": True, "schemaReady": True}
    first_params = connection.execute.call_args_list[0].args[1]
    assert first_params == {"job_name": "custom-job"}


def test_ready_rollup_drains_dirty_rows_instead_of_stopping():
    rollup = IncrementalStatsRollup(MagicMock(), "job")
    connection = MagicMock()
    state_result = MagicMock()
    state_result.mappings.return_value.first.return_value = {
        "last_index_id": 10,
        "ready": 1,
    }
    connection.execute.side_effect = [MagicMock(), MagicMock(), state_result]
    rollup._drain_dirty_locked = MagicMock(return_value=2)

    result = rollup._backfill_locked(connection, 10)

    assert result == {
        "processed": 2,
        "ready": True,
        "schemaReady": True,
        "reconciled": 2,
    }
    rollup._drain_dirty_locked.assert_called_once_with(connection, 10)


def test_text_and_binary_content_hashes_compare_as_the_same_projection():
    digest = bytes.fromhex("ab" * 32)
    old = {
        "product_id": 1,
        "owner_user_id": 2,
        "bucket_hour": "2026-07-28 10:00:00",
        "source_type": 0,
        "sync_status": 1,
        "content_sha256": "AB" * 32,
        "embedding_id": 3,
        "embedding_status": 1,
        "sync_time": "2026-07-28 10:01:00",
    }
    new = {**old, "content_sha256": digest}

    assert IncrementalStatsRollup._same_projection(old, new) is True


def test_fact_hash_is_normalized_before_projection_upsert():
    row = {
        "product_deleted": 0,
        "doc_deleted": 0,
        "is_video": 0,
        "source_type": None,
        "sync_status": 1,
        "embedding_status": 1,
        "content_sha256": bytes.fromhex("cd" * 32),
    }

    normalized = IncrementalStatsRollup._normalize_fact(row)

    assert normalized["content_sha256"] == "cd" * 32


def test_snapshot_rebuild_uses_existing_rollups_without_scanning_fact_table():
    rollup = IncrementalStatsRollup(MagicMock(), "job")
    connection = MagicMock()

    rollup._rebuild_snapshot_locked(connection)

    statement = str(connection.execute.call_args.args[0])
    assert "image_search_image_fact" not in statement
    assert "image_search_stats_user_rollup" in statement
    assert "image_search_stats_product_rollup" in statement
    assert "image_search_stats_content_rollup" in statement
    assert "image_search_stats_embedding_rollup" in statement
    assert connection.execute.call_args.args[1] == {"job_name": "job"}
