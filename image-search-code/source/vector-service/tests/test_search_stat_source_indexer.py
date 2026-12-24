from pathlib import Path

from app.search_stat_source_indexer import (
    IndexCheckpoint,
    batch_status_counters,
    build_product_batch_sql,
    build_source_projection_sql,
    merge_source_and_projection_summaries,
)


def test_projection_sql_uses_only_search_owned_fields_and_test_fact():
    sql = build_source_projection_sql(2, "image_search_image_fact_test")
    assert "p.id IN (:product_id_0,:product_id_1)" in sql
    assert "LEFT JOIN image_search_image_fact_test" in sql
    assert "product_name" not in sql
    assert "price" not in sql
    assert "COALESCE(p.source_type, 9) <> 9" in sql
    assert "FORCE INDEX (idx_product)" in sql


def test_projection_sql_rejects_an_unsafe_fact_table():
    try:
        build_source_projection_sql(1, "image_search_image_fact_test; DROP TABLE products")
    except ValueError as error:
        assert "fact table" in str(error)
    else:
        raise AssertionError("unsafe SQL identifier must be rejected")


def test_index_checkpoint_advances_only_after_committed_batch(tmp_path: Path):
    checkpoint = IndexCheckpoint(tmp_path / "index.sqlite3")
    checkpoint.initialize(7, 100)
    checkpoint.commit_batch(7, 20, scanned_products=3, indexed_associations=10)
    row = checkpoint.row(7)
    assert row["last_product_id"] == 20
    assert row["scanned_products"] == 3
    assert row["indexed_associations"] == 10
    assert checkpoint.summary()["complete"] is False
    checkpoint.mark_complete(7)
    assert checkpoint.summary()["complete"] is True
    checkpoint.close()


def test_status_counters_keep_pending_and_failed_product_sets_independent(tmp_path: Path):
    rows = [
        {"product_id": 10, "sync_status": 0},
        {"product_id": 10, "sync_status": 2},
        {"product_id": 20, "sync_status": 1},
    ]
    counters = batch_status_counters(rows)
    assert counters == {
        "success_images": 1,
        "pending_images": 1,
        "failed_images": 1,
        "image_search_products": 2,
        "success_products": 1,
        "pending_products": 1,
        "failed_products": 1,
    }

    checkpoint = IndexCheckpoint(tmp_path / "status.sqlite3")
    checkpoint.initialize(7, 100)
    checkpoint.commit_batch(7, 20, 2, 3, counters)
    summary = checkpoint.summary()
    assert summary["indexedAssociations"] == 3
    assert summary["success_images"] == 1
    assert summary["pending_products"] == 1
    checkpoint.close()


def test_source_and_projection_summaries_merge_without_changing_source_totals():
    result = merge_source_and_projection_summaries(
        {
            "total_images": 10,
            "image_search_products": 4,
            "complete": True,
            "users": [{
                "owner_user_id": 7,
                "total_images": 10,
                "image_search_products": 4,
                "complete": True,
            }],
        },
        {
            "indexedAssociations": 10,
            "success_images": 7,
            "pending_images": 2,
            "failed_images": 1,
            "image_search_products": 4,
            "success_products": 2,
            "pending_products": 1,
            "failed_products": 1,
            "complete": True,
            "users": [{
                "owner_user_id": 7,
                "indexed_associations": 10,
                "success_images": 7,
                "pending_images": 2,
                "failed_images": 1,
                "image_search_products": 4,
                "success_products": 2,
                "pending_products": 1,
                "failed_products": 1,
                "complete": 1,
            }],
        },
    )

    assert result["total_images"] == 10
    assert result["projection_complete"] is True
    assert result["success_products"] == 2
    assert result["users"][0]["projection_complete"] is True


def test_product_scan_is_keyset_not_offset():
    sql = build_product_batch_sql()
    assert "id > :last_product_id" in sql
    assert "ORDER BY id" in sql
    assert "OFFSET" not in sql.upper()
