from __future__ import annotations

import datetime as dt

import pytest

from app.search_snapshot_export import build_query, encode_tsv_row, parse_owner_ids


def test_product_query_is_bounded_and_owner_filtered() -> None:
    query, params = build_query("sys_product", 100, 200, (525, 528))

    assert "id > :start_id" in query
    assert "id <= :end_id" in query
    assert "create_user_id IN (:owner_0,:owner_1)" in query
    assert "COALESCE(deleted, 0) = 0" in query
    assert params == {"start_id": 100, "end_id": 200, "owner_0": 525, "owner_1": 528}


def test_export_table_name_is_whitelisted() -> None:
    with pytest.raises(ValueError, match="unsupported export table"):
        build_query("sys_product; DROP TABLE sys_product", 0, 1)


def test_tsv_encoding_handles_null_and_control_characters() -> None:
    row = encode_tsv_row((None, "a\tb\nc\\d", dt.datetime(2026, 8, 16, 20, 0, 1)))

    assert row == b"\\N\ta\\tb\\nc\\\\d\t2026-08-16 20:00:01\n"


def test_owner_ids_are_unique_and_positive() -> None:
    assert parse_owner_ids("525,528,525") == (525, 528)
    with pytest.raises(ValueError):
        parse_owner_ids("0")
