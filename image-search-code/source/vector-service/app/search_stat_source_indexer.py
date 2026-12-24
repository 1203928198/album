from __future__ import annotations

import argparse
import json
import logging
import os
import re
import sqlite3
import time
from datetime import datetime
from pathlib import Path
from typing import Any, Dict, List, Mapping, Optional, Sequence

from sqlalchemy import create_engine, text
from sqlalchemy.engine import Engine

from app.search_stat_admin import SearchStatIndexAdmin


logger = logging.getLogger(__name__)
SAFE_TABLE = re.compile(r"^[a-z][a-z0-9_]*$")
VIDEO_EXTENSIONS = "'3gp','avi','m4v','mov','mp4','mpeg','mpg','quicktime','webm'"
STATUS_COUNTER_COLUMNS = (
    "success_images",
    "pending_images",
    "failed_images",
    "image_search_products",
    "success_products",
    "pending_products",
    "failed_products",
)


def batch_status_counters(rows: Sequence[Mapping[str, Any]]) -> Dict[str, int]:
    image_counts = {0: 0, 1: 0, 2: 0}
    product_statuses: Dict[int, set[int]] = {}
    for row in rows:
        status = int(row.get("sync_status") or 0)
        if status not in (0, 1, 2):
            status = 0
        image_counts[status] += 1
        product_statuses.setdefault(int(row["product_id"]), set()).add(status)
    return {
        "success_images": image_counts[1],
        "pending_images": image_counts[0],
        "failed_images": image_counts[2],
        "image_search_products": len(product_statuses),
        "success_products": sum(statuses == {1} for statuses in product_statuses.values()),
        "pending_products": sum(0 in statuses for statuses in product_statuses.values()),
        "failed_products": sum(2 in statuses for statuses in product_statuses.values()),
    }


def build_product_batch_sql() -> str:
    return """
SELECT id
FROM sys_product FORCE INDEX (idx_create_user_id)
WHERE create_user_id = :owner_user_id
  AND id > :last_product_id
  AND id <= :max_product_id
ORDER BY id
LIMIT :batch_size
"""


def build_source_projection_sql(product_count: int, fact_table: str) -> str:
    if product_count < 1:
        raise ValueError("product_count must be positive")
    if not SAFE_TABLE.fullmatch(fact_table):
        raise ValueError("invalid fact table")
    placeholders = ",".join(f":product_id_{index}" for index in range(product_count))
    return f"""
SELECT
  pdi.id AS index_id,
  pdi.product_id,
  pdi.doc_id,
  p.create_user_id AS owner_user_id,
  COALESCE(p.source_type, 9) AS source_type,
  pdi.role,
  pdi.sort_num,
  0 AS product_deleted,
  0 AS doc_deleted,
  0 AS is_video,
  d.storage_type,
  d.ext,
  d.original_name,
  d.mime_type,
  d.local_key,
  d.cos_key,
  d.oss_key,
  fact.content_sha256,
  fact.embedding_id,
  COALESCE(fact.embedding_status, 0) AS embedding_status,
  CASE WHEN fact.sync_status IN (1, 2) THEN fact.sync_status ELSE 0 END AS sync_status,
  fact.qdrant_point_id,
  pdi.update_time AS index_update_time,
  p.update_time AS product_update_time,
  d.update_time AS doc_update_time,
  fact.sync_time,
  fact.last_attempt_time,
  fact.error_type,
  fact.error_message,
  GREATEST(
    COALESCE(pdi.update_time, '1970-01-01 00:00:00'),
    COALESCE(p.update_time, '1970-01-01 00:00:00'),
    COALESCE(d.update_time, '1970-01-01 00:00:00')
  ) AS update_time
FROM sys_product p
STRAIGHT_JOIN sys_product_doc_index pdi FORCE INDEX (idx_product)
  ON pdi.product_id = p.id
STRAIGHT_JOIN sys_doc d FORCE INDEX (PRIMARY)
  ON d.id = pdi.doc_id
LEFT JOIN {fact_table} fact ON fact.index_id = pdi.id
WHERE p.id IN ({placeholders})
  AND COALESCE(p.deleted, 0) = 0
  AND COALESCE(p.source_type, 9) <> 9
  AND COALESCE(d.deleted, 0) = 0
  AND NOT (
    LOWER(TRIM(BOTH '.' FROM COALESCE(d.ext, ''))) IN ({VIDEO_EXTENSIONS})
    OR LOWER(TRIM(BOTH '.' FROM SUBSTRING_INDEX(
      SUBSTRING_INDEX(COALESCE(d.oss_key, d.local_key, d.cos_key, ''), '?', 1),
      '.', -1
    ))) IN ({VIDEO_EXTENSIONS})
  )
ORDER BY p.id, pdi.id
"""


class IndexCheckpoint:
    def __init__(self, path: str | Path):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self._connection = sqlite3.connect(str(self.path))
        self._connection.row_factory = sqlite3.Row
        self._connection.execute("PRAGMA journal_mode=WAL")
        self._connection.execute("PRAGMA synchronous=FULL")
        self._connection.execute(
            """
CREATE TABLE IF NOT EXISTS search_stat_index_state(
  owner_user_id INTEGER PRIMARY KEY,
  last_product_id INTEGER NOT NULL DEFAULT 0,
  max_product_id INTEGER NOT NULL,
  scanned_products INTEGER NOT NULL DEFAULT 0,
  indexed_associations INTEGER NOT NULL DEFAULT 0,
  success_images INTEGER NOT NULL DEFAULT 0,
  pending_images INTEGER NOT NULL DEFAULT 0,
  failed_images INTEGER NOT NULL DEFAULT 0,
  image_search_products INTEGER NOT NULL DEFAULT 0,
  success_products INTEGER NOT NULL DEFAULT 0,
  pending_products INTEGER NOT NULL DEFAULT 0,
  failed_products INTEGER NOT NULL DEFAULT 0,
  complete INTEGER NOT NULL DEFAULT 0,
  started_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  completed_at TEXT
)
"""
        )
        existing_columns = {
            str(row[1])
            for row in self._connection.execute(
                "PRAGMA table_info(search_stat_index_state)"
            ).fetchall()
        }
        for column in STATUS_COUNTER_COLUMNS:
            if column not in existing_columns:
                self._connection.execute(
                    f"ALTER TABLE search_stat_index_state ADD COLUMN {column} "
                    "INTEGER NOT NULL DEFAULT 0"
                )
        self._connection.commit()

    def close(self) -> None:
        self._connection.close()

    def initialize(self, owner_user_id: int, max_product_id: int) -> None:
        now = datetime.now().isoformat()
        with self._connection:
            self._connection.execute(
                """
INSERT OR IGNORE INTO search_stat_index_state(
  owner_user_id, max_product_id, started_at, updated_at
) VALUES(?, ?, ?, ?)
""",
                (int(owner_user_id), int(max_product_id), now, now),
            )

    def row(self, owner_user_id: int) -> Dict[str, Any]:
        row = self._connection.execute(
            "SELECT * FROM search_stat_index_state WHERE owner_user_id=?",
            (int(owner_user_id),),
        ).fetchone()
        if row is None:
            raise KeyError(owner_user_id)
        return dict(row)

    def commit_batch(
        self,
        owner_user_id: int,
        last_product_id: int,
        scanned_products: int,
        indexed_associations: int,
        counters: Optional[Mapping[str, Any]] = None,
    ) -> None:
        values = {
            column: int((counters or {}).get(column) or 0)
            for column in STATUS_COUNTER_COLUMNS
        }
        counter_updates = ",\n    ".join(
            f"{column}={column}+:{column}" for column in STATUS_COUNTER_COLUMNS
        )
        with self._connection:
            self._connection.execute(
                f"""
UPDATE search_stat_index_state
SET last_product_id=:last_product_id,
    scanned_products=scanned_products+:scanned_products,
    indexed_associations=indexed_associations+:indexed_associations,
    {counter_updates},
    updated_at=:updated_at
WHERE owner_user_id=:owner_user_id AND complete=0
""",
                {
                    "last_product_id": int(last_product_id),
                    "scanned_products": int(scanned_products),
                    "indexed_associations": int(indexed_associations),
                    **values,
                    "updated_at": datetime.now().isoformat(),
                    "owner_user_id": int(owner_user_id),
                },
            )

    def mark_complete(self, owner_user_id: int) -> None:
        now = datetime.now().isoformat()
        with self._connection:
            self._connection.execute(
                """
UPDATE search_stat_index_state
SET last_product_id=max_product_id, complete=1, updated_at=?, completed_at=?
WHERE owner_user_id=?
""",
                (now, now, int(owner_user_id)),
            )

    def summary(self) -> Dict[str, Any]:
        rows = [dict(row) for row in self._connection.execute(
            "SELECT * FROM search_stat_index_state ORDER BY owner_user_id"
        ).fetchall()]
        result = {
            "configuredUsers": len(rows),
            "completedUsers": sum(int(row["complete"] or 0) for row in rows),
            "scannedProducts": sum(int(row["scanned_products"] or 0) for row in rows),
            "indexedAssociations": sum(int(row["indexed_associations"] or 0) for row in rows),
            "complete": bool(rows) and all(int(row["complete"] or 0) == 1 for row in rows),
            "users": rows,
        }
        result.update({
            column: sum(int(row.get(column) or 0) for row in rows)
            for column in STATUS_COUNTER_COLUMNS
        })
        return result


def merge_source_and_projection_summaries(
    source_summary: Mapping[str, Any],
    projection_summary: Mapping[str, Any],
) -> Dict[str, Any]:
    """Combine exact source totals with exact import status counters.

    Source reconciliation owns the total/source-type counts. The projection
    checkpoint owns sync-state counts and only becomes authoritative after its
    full scan completes.
    """
    result = dict(source_summary)
    projection_by_owner = {
        int(row["owner_user_id"]): dict(row)
        for row in projection_summary.get("users") or []
    }
    merged_users: List[Dict[str, Any]] = []
    for source_user in source_summary.get("users") or []:
        user = dict(source_user)
        projection_user = projection_by_owner.get(int(user["owner_user_id"]), {})
        for column in STATUS_COUNTER_COLUMNS:
            user[column] = int(projection_user.get(column) or 0)
        user["indexed_associations"] = int(
            projection_user.get("indexed_associations") or 0
        )
        user["projection_complete"] = bool(projection_user.get("complete"))
        merged_users.append(user)
    result["users"] = merged_users
    for column in STATUS_COUNTER_COLUMNS:
        result[column] = int(projection_summary.get(column) or 0)
    result["indexed_associations"] = int(
        projection_summary.get("indexedAssociations") or 0
    )
    result["projection_complete"] = bool(projection_summary.get("complete"))
    return result


class SourceToSearchStatIndexer:
    def __init__(
        self,
        engine: Engine,
        admin: SearchStatIndexAdmin,
        checkpoint: IndexCheckpoint,
        index_name: str,
        owner_user_ids: Sequence[int],
        fact_table: str = "image_search_image_fact_test",
        product_batch_size: int = 500,
        bulk_size: int = 1000,
        statement_timeout_ms: int = 45_000,
        sleep_ms: int = 0,
    ) -> None:
        self._engine = engine
        self._admin = admin
        self._checkpoint = checkpoint
        self._index_name = index_name
        self._owner_user_ids = list(dict.fromkeys(int(value) for value in owner_user_ids))
        if not self._owner_user_ids:
            raise ValueError("at least one owner_user_id is required")
        if not SAFE_TABLE.fullmatch(fact_table):
            raise ValueError("invalid fact table")
        self._fact_table = fact_table
        self._product_batch_size = max(1, min(int(product_batch_size), 1000))
        self._bulk_size = max(1, min(int(bulk_size), 5000))
        self._statement_timeout_ms = max(1000, int(statement_timeout_ms))
        self._sleep_seconds = max(0, int(sleep_ms)) / 1000.0
        self._product_sql = text(build_product_batch_sql())

    def initialize(self) -> None:
        self._admin.ensure_index(self._index_name)
        with self._engine.connect() as connection:
            for owner_user_id in self._owner_user_ids:
                max_product_id = int(connection.execute(
                    text("SELECT COALESCE(MAX(id),0) FROM sys_product WHERE create_user_id=:owner"),
                    {"owner": owner_user_id},
                ).scalar_one() or 0)
                self._checkpoint.initialize(owner_user_id, max_product_id)

    def _scan_one_batch(self, owner_user_id: int) -> bool:
        state = self._checkpoint.row(owner_user_id)
        if int(state["complete"] or 0) == 1:
            return False
        with self._engine.connect() as connection:
            connection.execute(
                text("SET SESSION MAX_EXECUTION_TIME=:timeout_ms"),
                {"timeout_ms": self._statement_timeout_ms},
            )
            product_ids = [int(value) for value in connection.execute(
                self._product_sql,
                {
                    "owner_user_id": owner_user_id,
                    "last_product_id": int(state["last_product_id"]),
                    "max_product_id": int(state["max_product_id"]),
                    "batch_size": self._product_batch_size,
                },
            ).scalars().all()]
            if not product_ids:
                self._checkpoint.mark_complete(owner_user_id)
                return False
            params = {f"product_id_{index}": value for index, value in enumerate(product_ids)}
            rows = [dict(row) for row in connection.execute(
                text(build_source_projection_sql(len(product_ids), self._fact_table)),
                params,
            ).mappings().all()]
        indexed = 0
        for offset in range(0, len(rows), self._bulk_size):
            indexed += self._admin.index_associations(
                self._index_name, rows[offset:offset + self._bulk_size]
            )
        self._checkpoint.commit_batch(
            owner_user_id,
            product_ids[-1],
            len(product_ids),
            indexed,
            batch_status_counters(rows),
        )
        if product_ids[-1] >= int(state["max_product_id"]):
            self._checkpoint.mark_complete(owner_user_id)
        return True

    def run(
        self,
        stop_file: Optional[str | Path] = None,
        max_batches: Optional[int] = None,
    ) -> Dict[str, Any]:
        self.initialize()
        stop_path = Path(stop_file) if stop_file else None
        batches = 0
        while True:
            made_progress = False
            for owner_user_id in self._owner_user_ids:
                if stop_path and stop_path.exists():
                    return self._checkpoint.summary()
                if max_batches is not None and batches >= max_batches:
                    return self._checkpoint.summary()
                if self._scan_one_batch(owner_user_id):
                    batches += 1
                    made_progress = True
                    logger.info(
                        "search_stat indexing progress batches=%s owner=%s checkpoint=%s",
                        batches,
                        owner_user_id,
                        self._checkpoint.row(owner_user_id)["last_product_id"],
                    )
                    if self._sleep_seconds:
                        time.sleep(self._sleep_seconds)
            if not made_progress:
                break
        return self._checkpoint.summary()


def _owner_ids(raw: str) -> List[int]:
    return [int(value.strip()) for value in raw.split(",") if value.strip()]


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Resumable MySQL to search_stat indexer")
    parser.add_argument("--mysql-dsn", default=os.environ.get("MYSQL_DSN", ""))
    parser.add_argument("--es-url", default=os.environ.get("ELASTICSEARCH_URL", ""))
    parser.add_argument("--es-username", default=os.environ.get("ELASTICSEARCH_USERNAME", ""))
    parser.add_argument("--es-password", default=os.environ.get("ELASTICSEARCH_PASSWORD", ""))
    parser.add_argument("--es-ca", default=os.environ.get("ELASTICSEARCH_CA_CERTIFICATE_PATH", ""))
    parser.add_argument("--index", default="search_stat_test_v1")
    parser.add_argument("--owner-user-ids", required=True)
    parser.add_argument("--fact-table", default="image_search_image_fact_test")
    parser.add_argument("--checkpoint", required=True)
    parser.add_argument("--stop-file")
    parser.add_argument("--product-batch-size", type=int, default=500)
    parser.add_argument("--bulk-size", type=int, default=1000)
    parser.add_argument("--statement-timeout-ms", type=int, default=45_000)
    parser.add_argument("--sleep-ms", type=int, default=0)
    parser.add_argument("--max-batches", type=int)
    parser.add_argument("--summary-only", action="store_true")
    args = parser.parse_args(argv)
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    checkpoint = IndexCheckpoint(args.checkpoint)
    if args.summary_only:
        print(json.dumps(checkpoint.summary(), ensure_ascii=False, default=str))
        checkpoint.close()
        return 0
    if not args.mysql_dsn or not args.es_url or not args.es_username or not args.es_password:
        parser.error("MySQL and Elasticsearch connection settings are required")
    admin = SearchStatIndexAdmin(
        args.es_url,
        args.es_username,
        args.es_password,
        verify=args.es_ca or True,
    )
    try:
        runner = SourceToSearchStatIndexer(
            create_engine(args.mysql_dsn, pool_pre_ping=True, pool_recycle=300),
            admin,
            checkpoint,
            args.index,
            _owner_ids(args.owner_user_ids),
            fact_table=args.fact_table,
            product_batch_size=args.product_batch_size,
            bulk_size=args.bulk_size,
            statement_timeout_ms=args.statement_timeout_ms,
            sleep_ms=args.sleep_ms,
        )
        print(json.dumps(runner.run(args.stop_file, args.max_batches), ensure_ascii=False, default=str))
        return 0
    finally:
        admin.close()
        checkpoint.close()


if __name__ == "__main__":
    raise SystemExit(main())
