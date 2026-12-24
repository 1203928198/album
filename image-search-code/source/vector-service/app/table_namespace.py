from __future__ import annotations

import os
import re
from typing import Any

from sqlalchemy import text as sqlalchemy_text


_TABLE_NAMES = (
    "image_search_embedding",
    "image_search_sync_task",
    "image_search_image_fact",
    "image_search_fact_sync_state",
    "image_search_stats_dirty_index",
    "image_search_stats_snapshot",
    "image_search_stats_hourly",
    "image_search_user_stats",
    "image_search_stats_rollup_state",
    "image_search_stats_index_projection",
    "image_search_stats_hourly_rollup",
    "image_search_stats_product_rollup",
    "image_search_stats_product_hourly_rollup",
    "image_search_stats_user_rollup",
    "image_search_stats_user_hourly_rollup",
    "image_search_stats_content_rollup",
    "image_search_stats_embedding_rollup",
    "image_search_stats_snapshot_rollup",
    "vector_sync_stats_snapshot",
    "vector_sync_stats_hourly",
    "vector_sync_priority_user",
    "product_stats_summary",
)
_TABLE_PATTERN = re.compile(r"\b(" + "|".join(_TABLE_NAMES) + r")\b")
_SUFFIX_PATTERN = re.compile(r"^[a-z0-9_]{0,32}$")


def get_table_suffix() -> str:
    suffix = os.environ.get("IMAGE_SEARCH_TABLE_SUFFIX", "").strip().lower()
    if not _SUFFIX_PATTERN.fullmatch(suffix):
        raise RuntimeError(
            "IMAGE_SEARCH_TABLE_SUFFIX must contain only lowercase letters, digits, or underscores"
        )
    return suffix


def get_table_name(name: str) -> str:
    return f"{name}{get_table_suffix()}"


def rewrite_image_search_tables(statement: str, suffix: str | None = None) -> str:
    selected_suffix = get_table_suffix() if suffix is None else suffix.strip().lower()
    if not _SUFFIX_PATTERN.fullmatch(selected_suffix):
        raise ValueError("table suffix must contain only lowercase letters, digits, or underscores")
    if not selected_suffix:
        return statement
    return _TABLE_PATTERN.sub(lambda match: f"{match.group(1)}{selected_suffix}", statement)


def text(statement: str, *args: Any, **kwargs: Any):
    return sqlalchemy_text(rewrite_image_search_tables(statement), *args, **kwargs)
