from __future__ import annotations

import argparse
import json
import logging
import os
import time
from pathlib import Path
from typing import Any, Dict, Iterable, Mapping, Optional, Sequence

import httpx
from sqlalchemy import create_engine, text

from app.search_stat_schema import association_id, global_summary_id, user_summary_id
from app.settings import Settings


logger = logging.getLogger(__name__)


STATUS_QUERY = text("""
SELECT
  id,
  index_id,
  sync_status,
  content_sha256,
  embedding_id,
  qdrant_point_id,
  sync_time,
  last_attempt_time,
  error_type,
  error_message
FROM image_search_image_fact FORCE INDEX (idx_owner_status)
WHERE sync_status = :sync_status
  AND owner_user_id = :owner_user_id
  AND id > :last_id
  AND product_deleted = 0
  AND doc_deleted = 0
  AND is_video = 0
  AND source_type <> 9
ORDER BY id
LIMIT :batch_size
""")


def _iso(value: Any) -> Any:
    return value.isoformat() if hasattr(value, "isoformat") else value


def _atomic_json(path: Path, value: Mapping[str, Any]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(
        json.dumps(dict(value), ensure_ascii=False, sort_keys=True),
        encoding="utf-8",
    )
    os.replace(temporary, path)


def _load_state(path: Path) -> Dict[str, Any]:
    if not path.exists():
        return {
            "read": 0,
            "updated": 0,
            "missing": 0,
            "batches": 0,
            "complete": False,
        }
    return json.loads(path.read_text(encoding="utf-8"))


def _patch_batch(
    client: httpx.Client,
    base_url: str,
    index_name: str,
    rows: Iterable[Mapping[str, Any]],
) -> tuple[int, int]:
    lines = []
    row_count = 0
    for row in rows:
        sync_status = int(row["sync_status"])
        document = {
            "sync_status": sync_status,
            "embedding_status": 1 if sync_status == 1 else 2,
            "content_sha256": row.get("content_sha256"),
            "embedding_id": row.get("embedding_id"),
            "qdrant_point_id": (
                str(row.get("qdrant_point_id"))
                if row.get("qdrant_point_id") is not None
                else None
            ),
            "sync_time": _iso(row.get("sync_time")),
            "last_attempt_time": _iso(row.get("last_attempt_time")),
            "error_type": row.get("error_type"),
            "error_message": row.get("error_message"),
        }
        document = {key: value for key, value in document.items() if value is not None}
        if sync_status == 1:
            document["error_type"] = None
            document["error_message"] = None
        lines.append(json.dumps({
            "update": {
                "_index": index_name,
                "_id": association_id(int(row["index_id"])),
            }
        }))
        lines.append(json.dumps({"doc": document}, ensure_ascii=False, default=str))
        row_count += 1
    if not lines:
        return 0, 0
    response = client.post(
        f"{base_url}/_bulk?refresh=false",
        content="\n".join(lines) + "\n",
        headers={"Content-Type": "application/x-ndjson"},
    )
    response.raise_for_status()
    payload = response.json()
    missing = 0
    failures = []
    for item in payload.get("items", []):
        result = item.get("update", {})
        status = int(result.get("status") or 500)
        if status == 404:
            missing += 1
        elif status >= 300:
            failures.append(item)
    if failures:
        raise RuntimeError(f"Elasticsearch status catch-up bulk failed: {failures[:3]}")
    return row_count - missing, missing


def _refresh_image_summary_counts(
    client: httpx.Client,
    base_url: str,
    index_name: str,
) -> Dict[str, int]:
    response = client.post(
        f"{base_url}/{index_name}/_search",
        json={
            "size": 0,
            "track_total_hits": True,
            "query": {"term": {"doc_kind": "association"}},
            "aggs": {
                "statuses": {
                    "filters": {
                        "filters": {
                            "pending": {"term": {"sync_status": 0}},
                            "success": {"term": {"sync_status": 1}},
                            "failed": {"term": {"sync_status": 2}},
                        }
                    }
                },
                "users": {
                    "terms": {"field": "owner_user_id", "size": 1000},
                    "aggs": {
                        "statuses": {
                            "filters": {
                                "filters": {
                                    "pending": {"term": {"sync_status": 0}},
                                    "success": {"term": {"sync_status": 1}},
                                    "failed": {"term": {"sync_status": 2}},
                                }
                            }
                        }
                    },
                },
            },
        },
    )
    response.raise_for_status()
    payload = response.json()
    total = int(payload.get("hits", {}).get("total", {}).get("value") or 0)
    status_buckets = payload["aggregations"]["statuses"]["buckets"]
    lines = []

    def append(document_id: str, values: Mapping[str, int]) -> None:
        lines.append(json.dumps({
            "update": {"_index": index_name, "_id": document_id}
        }))
        lines.append(json.dumps({"doc": dict(values)}))

    global_values = {
        "total_images": total,
        "indexed_associations": total,
        "success_images": int(status_buckets["success"]["doc_count"]),
        "pending_images": int(status_buckets["pending"]["doc_count"]),
        "failed_images": int(status_buckets["failed"]["doc_count"]),
    }
    append(global_summary_id(), global_values)
    for bucket in payload["aggregations"]["users"]["buckets"]:
        user_statuses = bucket["statuses"]["buckets"]
        append(user_summary_id(int(bucket["key"])), {
            "total_images": int(bucket["doc_count"]),
            "indexed_associations": int(bucket["doc_count"]),
            "success_images": int(user_statuses["success"]["doc_count"]),
            "pending_images": int(user_statuses["pending"]["doc_count"]),
            "failed_images": int(user_statuses["failed"]["doc_count"]),
        })
    bulk = client.post(
        f"{base_url}/_bulk?refresh=wait_for",
        content="\n".join(lines) + "\n",
        headers={"Content-Type": "application/x-ndjson"},
    )
    bulk.raise_for_status()
    result = bulk.json()
    if result.get("errors"):
        raise RuntimeError("Elasticsearch summary refresh bulk failed")
    return global_values


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Resume-safe search_stat association status catch-up"
    )
    parser.add_argument("--state", required=True)
    parser.add_argument("--index", default="search_stat_test_v1")
    parser.add_argument("--batch-size", type=int, default=2000)
    parser.add_argument("--sleep-ms", type=int, default=20)
    parser.add_argument("--owner-user-ids", required=True)
    parser.add_argument("--stop-file")
    args = parser.parse_args(argv)
    if not str(args.index).startswith("search_stat"):
        parser.error("only search_stat index family is allowed")
    try:
        owner_user_ids = sorted({
            int(value.strip())
            for value in str(args.owner_user_ids).split(",")
            if value.strip()
        })
    except ValueError:
        parser.error("owner-user-ids must be comma-separated integers")
    if not owner_user_ids:
        parser.error("at least one owner-user-id is required")
    state_path = Path(args.state)
    stop_path = Path(args.stop_file) if args.stop_file else None
    state = _load_state(state_path)
    if bool(state.get("complete")):
        print(json.dumps(state, ensure_ascii=False))
        return 0

    settings = Settings()
    verify: bool | str = settings.elasticsearch_verify_tls
    if settings.elasticsearch_ca_certificate_path:
        verify = settings.elasticsearch_ca_certificate_path
    engine = create_engine(settings.mysql_dsn, pool_pre_ping=True)
    batch_size = max(1, min(int(args.batch_size), 5000))
    with httpx.Client(
        auth=(settings.elasticsearch_username, settings.elasticsearch_password),
        verify=verify,
        timeout=httpx.Timeout(120),
    ) as client:
        base_url = settings.elasticsearch_url.rstrip("/")
        state["owner_user_ids"] = owner_user_ids
        for owner_user_id in owner_user_ids:
            for sync_status in (1, 2):
                state_key = f"owner_{owner_user_id}_status_{sync_status}_last_id"
                while True:
                    if stop_path is not None and stop_path.exists():
                        state["stopped"] = True
                        state["updated_at"] = time.strftime("%Y-%m-%dT%H:%M:%S%z")
                        _atomic_json(state_path, state)
                        print(json.dumps(state, ensure_ascii=False, sort_keys=True))
                        return 75
                    with engine.connect() as connection:
                        rows = [dict(row) for row in connection.execute(
                            STATUS_QUERY,
                            {
                                "owner_user_id": owner_user_id,
                                "sync_status": sync_status,
                                "last_id": int(state.get(state_key) or 0),
                                "batch_size": batch_size,
                            },
                        ).mappings().all()]
                    if not rows:
                        break
                    updated, missing = _patch_batch(
                        client, base_url, args.index, rows
                    )
                    state[state_key] = int(rows[-1]["id"])
                    state["read"] = int(state.get("read") or 0) + len(rows)
                    state["updated"] = int(state.get("updated") or 0) + updated
                    state["missing"] = int(state.get("missing") or 0) + missing
                    state["batches"] = int(state.get("batches") or 0) + 1
                    state["updated_at"] = time.strftime("%Y-%m-%dT%H:%M:%S%z")
                    _atomic_json(state_path, state)
                    if int(state["batches"]) % 10 == 0:
                        logger.info("catch-up progress=%s", state)
                    if args.sleep_ms > 0:
                        time.sleep(args.sleep_ms / 1000.0)

        counts = _refresh_image_summary_counts(client, base_url, args.index)
        state["summary"] = counts
        state["complete"] = True
        state["completed_at"] = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        _atomic_json(state_path, state)
    print(json.dumps(state, ensure_ascii=False, sort_keys=True))
    return 0


if __name__ == "__main__":
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )
    raise SystemExit(main())
