import pytest

from app.table_namespace import get_table_name, rewrite_image_search_tables


def test_default_table_namespace_keeps_production_tables_unchanged(monkeypatch):
    monkeypatch.delenv("IMAGE_SEARCH_TABLE_SUFFIX", raising=False)

    assert get_table_name("image_search_sync_task") == "image_search_sync_task"
    assert rewrite_image_search_tables("SELECT * FROM image_search_sync_task") == (
        "SELECT * FROM image_search_sync_task"
    )


def test_test_table_namespace_rewrites_only_managed_tables(monkeypatch):
    monkeypatch.setenv("IMAGE_SEARCH_TABLE_SUFFIX", "_test")

    statement = (
        "SELECT * FROM image_search_sync_task task "
        "JOIN image_search_image_fact fact ON fact.index_id = task.index_id "
        "JOIN sys_product product ON product.id = fact.product_id"
    )

    assert get_table_name("image_search_stats_snapshot") == "image_search_stats_snapshot_test"
    assert rewrite_image_search_tables(statement) == (
        "SELECT * FROM image_search_sync_task_test task "
        "JOIN image_search_image_fact_test fact ON fact.index_id = task.index_id "
        "JOIN sys_product product ON product.id = fact.product_id"
    )


def test_table_namespace_rejects_unsafe_suffix(monkeypatch):
    monkeypatch.setenv("IMAGE_SEARCH_TABLE_SUFFIX", "_test;drop")

    with pytest.raises(RuntimeError, match="must contain only"):
        get_table_name("image_search_sync_task")
