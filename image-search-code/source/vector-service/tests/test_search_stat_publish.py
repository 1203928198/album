from pathlib import Path

from app.search_stat_publish import (
    build_publish_summary,
    load_projection_summary,
    load_source_summary,
)
from app.search_stat_source_indexer import IndexCheckpoint, batch_status_counters
from app.source_stats_reconcile import ReconcileStore


def test_publish_summary_requires_a_complete_source(tmp_path: Path):
    source_path = tmp_path / "source.sqlite3"
    source = ReconcileStore(source_path)
    source.initialize_owner(7, 100)
    source.close()
    summary = load_source_summary(source_path)
    try:
        build_publish_summary(summary)
    except RuntimeError as error:
        assert "source reconciliation" in str(error)
    else:
        raise AssertionError("an incomplete source checkpoint must not be published")


def test_publish_summary_merges_only_a_complete_projection(tmp_path: Path):
    source_path = tmp_path / "source.sqlite3"
    source = ReconcileStore(source_path)
    source.initialize_owner(7, 100)
    source.add_batch(7, 100, 2, {
        "total_images": 3,
        "image_search_products": 2,
        "move_images": 3,
    })
    source.mark_complete(7)
    source.close()

    projection_path = tmp_path / "projection.sqlite3"
    projection = IndexCheckpoint(projection_path)
    projection.initialize(7, 100)
    counters = batch_status_counters([
        {"product_id": 10, "sync_status": 1},
        {"product_id": 20, "sync_status": 0},
        {"product_id": 20, "sync_status": 2},
    ])
    projection.commit_batch(7, 100, 2, 3, counters)
    projection.mark_complete(7)
    projection.close()

    summary = build_publish_summary(
        load_source_summary(source_path),
        load_projection_summary(projection_path),
    )
    assert summary["total_images"] == 3
    assert summary["success_images"] == 1
    assert summary["pending_images"] == 1
    assert summary["failed_images"] == 1
    assert summary["projection_complete"] is True
    assert summary["users"][0]["indexed_associations"] == 3
