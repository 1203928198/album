from __future__ import annotations

import argparse
import json
import os
import sqlite3
from pathlib import Path
from typing import Any, Dict, List, Mapping, Optional, Sequence

from app.search_stat_admin import SearchStatIndexAdmin
from app.search_stat_source_indexer import (
    STATUS_COUNTER_COLUMNS,
    merge_source_and_projection_summaries,
)
from app.source_stats_reconcile import ReconcileStore


def _read_rows(path: str | Path, query: str) -> List[Dict[str, Any]]:
    resolved = Path(path).resolve()
    connection = sqlite3.connect(f"file:{resolved.as_posix()}?mode=ro", uri=True)
    connection.row_factory = sqlite3.Row
    try:
        return [dict(row) for row in connection.execute(query).fetchall()]
    finally:
        connection.close()


def load_source_summary(path: str | Path) -> Dict[str, Any]:
    rows = _read_rows(
        path,
        "SELECT * FROM source_stats_reconcile ORDER BY owner_user_id",
    )
    totals = {
        name: sum(int(row.get(name) or 0) for row in rows)
        for name in ReconcileStore.COUNTER_COLUMNS
    }
    totals.update({
        "total_users": sum(1 for row in rows if int(row.get("total_images") or 0) > 0),
        "completed_users": sum(int(row.get("complete") or 0) for row in rows),
        "configured_users": len(rows),
        "complete": bool(rows) and all(int(row.get("complete") or 0) == 1 for row in rows),
        "users": rows,
    })
    return totals


def load_projection_summary(path: str | Path) -> Dict[str, Any]:
    rows = _read_rows(
        path,
        "SELECT * FROM search_stat_index_state ORDER BY owner_user_id",
    )
    result: Dict[str, Any] = {
        "configuredUsers": len(rows),
        "completedUsers": sum(int(row.get("complete") or 0) for row in rows),
        "scannedProducts": sum(int(row.get("scanned_products") or 0) for row in rows),
        "indexedAssociations": sum(int(row.get("indexed_associations") or 0) for row in rows),
        "complete": bool(rows) and all(int(row.get("complete") or 0) == 1 for row in rows),
        "users": rows,
    }
    result.update({
        column: sum(int(row.get(column) or 0) for row in rows)
        for column in STATUS_COUNTER_COLUMNS
    })
    return result


def build_publish_summary(
    source_summary: Mapping[str, Any],
    projection_summary: Optional[Mapping[str, Any]] = None,
) -> Dict[str, Any]:
    if not bool(source_summary.get("complete")):
        raise RuntimeError("source reconciliation is not complete")
    if projection_summary is None:
        result = dict(source_summary)
        result["projection_complete"] = False
        return result
    if not bool(projection_summary.get("complete")):
        raise RuntimeError("search_stat projection is not complete")
    return merge_source_and_projection_summaries(source_summary, projection_summary)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Publish exact search_stat summaries")
    parser.add_argument("--source-checkpoint", required=True)
    parser.add_argument("--projection-checkpoint")
    parser.add_argument("--index", default="search_stat_test_v1")
    parser.add_argument("--es-url", default=os.environ.get("ELASTICSEARCH_URL", ""))
    parser.add_argument("--es-username", default=os.environ.get("ELASTICSEARCH_USERNAME", ""))
    parser.add_argument("--es-password", default=os.environ.get("ELASTICSEARCH_PASSWORD", ""))
    parser.add_argument("--es-ca", default=os.environ.get("ELASTICSEARCH_CA_CERTIFICATE_PATH", ""))
    args = parser.parse_args(argv)
    if not args.es_url or not args.es_username or not args.es_password:
        parser.error("Elasticsearch connection settings are required")

    source_summary = load_source_summary(args.source_checkpoint)
    projection_summary = (
        load_projection_summary(args.projection_checkpoint)
        if args.projection_checkpoint
        else None
    )
    summary = build_publish_summary(source_summary, projection_summary)
    admin = SearchStatIndexAdmin(
        args.es_url,
        args.es_username,
        args.es_password,
        verify=args.es_ca or True,
    )
    try:
        admin.ensure_index(args.index)
        written = admin.publish_reconcile_summary(args.index, summary)
    finally:
        admin.close()
    print(json.dumps({
        "written": written,
        "index": args.index,
        "total_images": int(summary.get("total_images") or 0),
        "image_search_products": int(summary.get("image_search_products") or 0),
        "reconcile_complete": bool(summary.get("complete")),
        "projection_complete": bool(summary.get("projection_complete")),
    }, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
