from __future__ import annotations

import argparse
import json
import logging
import os
import sqlite3
import time
from datetime import datetime
from pathlib import Path
from typing import Any, Dict, Iterable, List, Mapping, Optional, Sequence

from sqlalchemy import create_engine, text
from sqlalchemy.engine import Engine


logger = logging.getLogger(__name__)

VIDEO_EXTENSIONS = (
    "'3gp','avi','m4v','mov','mp4','mpeg','mpg','quicktime','webm'"
)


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


def build_count_sql(product_count: int) -> str:
    if product_count < 1:
        raise ValueError("product_count must be positive")
    placeholders = ",".join(f":product_id_{index}" for index in range(product_count))
    return f"""
SELECT
  COUNT(*) AS total_images,
  COUNT(DISTINCT pdi.product_id) AS image_search_products,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 0), 0) AS normal_images,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 1), 0) AS move_images,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 2), 0) AS one_click_transfer_images,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 3), 0) AS batch_transfer_images,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 4), 0) AS auto_transfer_images,
  COALESCE(SUM(COALESCE(p.source_type, 9) = 5), 0) AS manual_publish_images
FROM sys_product p
STRAIGHT_JOIN sys_product_doc_index pdi FORCE INDEX (idx_product)
  ON pdi.product_id = p.id
STRAIGHT_JOIN sys_doc d FORCE INDEX (PRIMARY)
  ON d.id = pdi.doc_id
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
"""


class ReconcileStore:
    COUNTER_COLUMNS = (
        "total_images",
        "image_search_products",
        "normal_images",
        "move_images",
        "one_click_transfer_images",
        "batch_transfer_images",
        "auto_transfer_images",
        "manual_publish_images",
    )

    def __init__(self, path: str | Path):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self._connection = sqlite3.connect(str(self.path))
        self._connection.row_factory = sqlite3.Row
        self._connection.execute("PRAGMA journal_mode=WAL")
        self._connection.execute("PRAGMA synchronous=FULL")
        self._ensure_schema()

    def close(self) -> None:
        self._connection.close()

    def _ensure_schema(self) -> None:
        self._connection.executescript(
            """
CREATE TABLE IF NOT EXISTS source_stats_reconcile (
  owner_user_id INTEGER PRIMARY KEY,
  last_product_id INTEGER NOT NULL DEFAULT 0,
  max_product_id INTEGER NOT NULL,
  scanned_products INTEGER NOT NULL DEFAULT 0,
  total_images INTEGER NOT NULL DEFAULT 0,
  image_search_products INTEGER NOT NULL DEFAULT 0,
  normal_images INTEGER NOT NULL DEFAULT 0,
  move_images INTEGER NOT NULL DEFAULT 0,
  one_click_transfer_images INTEGER NOT NULL DEFAULT 0,
  batch_transfer_images INTEGER NOT NULL DEFAULT 0,
  auto_transfer_images INTEGER NOT NULL DEFAULT 0,
  manual_publish_images INTEGER NOT NULL DEFAULT 0,
  complete INTEGER NOT NULL DEFAULT 0,
  started_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  completed_at TEXT
);
"""
        )
        columns = {
            str(row[1])
            for row in self._connection.execute("PRAGMA table_info(source_stats_reconcile)")
        }
        if "manual_publish_images" not in columns:
            self._connection.execute(
                "ALTER TABLE source_stats_reconcile "
                "ADD COLUMN manual_publish_images INTEGER NOT NULL DEFAULT 0"
            )
        self._connection.commit()

    def initialize_owner(self, owner_user_id: int, max_product_id: int) -> None:
        now = datetime.now().isoformat()
        with self._connection:
            self._connection.execute(
                """
INSERT OR IGNORE INTO source_stats_reconcile(
  owner_user_id, max_product_id, started_at, updated_at
) VALUES(?, ?, ?, ?)
""",
                (int(owner_user_id), int(max_product_id), now, now),
            )

    def row(self, owner_user_id: int) -> Dict[str, Any]:
        row = self._connection.execute(
            "SELECT * FROM source_stats_reconcile WHERE owner_user_id = ?",
            (int(owner_user_id),),
        ).fetchone()
        if row is None:
            raise KeyError(owner_user_id)
        return dict(row)

    def add_batch(
        self,
        owner_user_id: int,
        last_product_id: int,
        scanned_products: int,
        counters: Mapping[str, Any],
    ) -> None:
        assignments = ", ".join(f"{name} = {name} + ?" for name in self.COUNTER_COLUMNS)
        values = [int(counters.get(name) or 0) for name in self.COUNTER_COLUMNS]
        now = datetime.now().isoformat()
        with self._connection:
            self._connection.execute(
                f"""
UPDATE source_stats_reconcile
SET last_product_id = ?,
    scanned_products = scanned_products + ?,
    {assignments},
    updated_at = ?
WHERE owner_user_id = ? AND complete = 0
""",
                (
                    int(last_product_id),
                    int(scanned_products),
                    *values,
                    now,
                    int(owner_user_id),
                ),
            )

    def mark_complete(self, owner_user_id: int) -> None:
        now = datetime.now().isoformat()
        with self._connection:
            self._connection.execute(
                """
UPDATE source_stats_reconcile
SET last_product_id = max_product_id,
    complete = 1,
    updated_at = ?,
    completed_at = ?
WHERE owner_user_id = ?
""",
                (now, now, int(owner_user_id)),
            )

    def summary(self) -> Dict[str, Any]:
        rows = [dict(row) for row in self._connection.execute(
            "SELECT * FROM source_stats_reconcile ORDER BY owner_user_id"
        ).fetchall()]
        totals = {
            name: sum(int(row.get(name) or 0) for row in rows)
            for name in self.COUNTER_COLUMNS
        }
        totals.update(
            {
                "total_users": sum(1 for row in rows if int(row.get("total_images") or 0) > 0),
                "completed_users": sum(int(row.get("complete") or 0) for row in rows),
                "configured_users": len(rows),
                "complete": bool(rows) and all(int(row.get("complete") or 0) == 1 for row in rows),
                "users": rows,
            }
        )
        return totals


class SourceStatsReconciler:
    def __init__(
        self,
        engine: Engine,
        store: ReconcileStore,
        owner_user_ids: Sequence[int],
        batch_size: int = 200,
        statement_timeout_ms: int = 45_000,
        sleep_ms: int = 0,
    ):
        normalized = list(dict.fromkeys(int(value) for value in owner_user_ids))
        if not normalized:
            raise ValueError("at least one owner_user_id is required")
        self._engine = engine
        self._store = store
        self._owner_user_ids = normalized
        self._batch_size = max(1, min(int(batch_size), 1000))
        self._statement_timeout_ms = max(1_000, int(statement_timeout_ms))
        self._sleep_seconds = max(0, int(sleep_ms)) / 1000.0
        self._product_batch_sql = text(build_product_batch_sql())

    def initialize(self) -> None:
        with self._engine.connect() as connection:
            for owner_user_id in self._owner_user_ids:
                max_product_id = int(
                    connection.execute(
                        text(
                            "SELECT COALESCE(MAX(id), 0) FROM sys_product "
                            "WHERE create_user_id = :owner_user_id"
                        ),
                        {"owner_user_id": owner_user_id},
                    ).scalar_one()
                    or 0
                )
                self._store.initialize_owner(owner_user_id, max_product_id)

    def _scan_one_batch(self, owner_user_id: int) -> bool:
        state = self._store.row(owner_user_id)
        if int(state["complete"] or 0) == 1:
            return False
        with self._engine.connect() as connection:
            connection.execute(
                text("SET SESSION MAX_EXECUTION_TIME=:timeout_ms"),
                {"timeout_ms": self._statement_timeout_ms},
            )
            product_ids = [
                int(value)
                for value in connection.execute(
                    self._product_batch_sql,
                    {
                        "owner_user_id": owner_user_id,
                        "last_product_id": int(state["last_product_id"]),
                        "max_product_id": int(state["max_product_id"]),
                        "batch_size": self._batch_size,
                    },
                ).scalars().all()
            ]
            if not product_ids:
                self._store.mark_complete(owner_user_id)
                return False
            params = {
                f"product_id_{index}": product_id
                for index, product_id in enumerate(product_ids)
            }
            counters = dict(
                connection.execute(
                    text(build_count_sql(len(product_ids))), params
                ).mappings().one()
            )
        self._store.add_batch(
            owner_user_id,
            last_product_id=product_ids[-1],
            scanned_products=len(product_ids),
            counters=counters,
        )
        if product_ids[-1] >= int(state["max_product_id"]):
            self._store.mark_complete(owner_user_id)
        return True

    def run(
        self,
        stop_file: Optional[str | Path] = None,
        max_batches: Optional[int] = None,
    ) -> Dict[str, Any]:
        self.initialize()
        stop_path = Path(stop_file) if stop_file else None
        processed_batches = 0
        while True:
            made_progress = False
            for owner_user_id in self._owner_user_ids:
                if stop_path and stop_path.exists():
                    logger.warning("stop file detected; checkpoints are durable")
                    return self._store.summary()
                if max_batches is not None and processed_batches >= max_batches:
                    return self._store.summary()
                if self._scan_one_batch(owner_user_id):
                    processed_batches += 1
                    made_progress = True
                    logger.info(
                        "source count progress batches=%s owner=%s checkpoint=%s",
                        processed_batches,
                        owner_user_id,
                        self._store.row(owner_user_id)["last_product_id"],
                    )
                    if self._sleep_seconds:
                        time.sleep(self._sleep_seconds)
            if not made_progress:
                break
        return self._store.summary()


def parse_owner_user_ids(raw: str) -> List[int]:
    return [int(value.strip()) for value in raw.split(",") if value.strip()]


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Resumable source image statistics reconciliation")
    parser.add_argument("--mysql-dsn", default=os.environ.get("MYSQL_DSN", ""))
    parser.add_argument("--owner-user-ids", required=True)
    parser.add_argument("--checkpoint", required=True)
    parser.add_argument("--stop-file")
    parser.add_argument("--batch-size", type=int, default=200)
    parser.add_argument("--statement-timeout-ms", type=int, default=45_000)
    parser.add_argument("--sleep-ms", type=int, default=0)
    parser.add_argument("--max-batches", type=int)
    parser.add_argument("--summary-only", action="store_true")
    parser.add_argument("--log-level", default="INFO")
    args = parser.parse_args(argv)
    logging.basicConfig(
        level=getattr(logging, str(args.log_level).upper(), logging.INFO),
        format="%(asctime)s %(levelname)s %(message)s",
    )
    store = ReconcileStore(args.checkpoint)
    try:
        if args.summary_only:
            result = store.summary()
        else:
            if not args.mysql_dsn:
                parser.error("--mysql-dsn or MYSQL_DSN is required")
            reconciler = SourceStatsReconciler(
                create_engine(args.mysql_dsn, pool_pre_ping=True, pool_recycle=300),
                store,
                parse_owner_user_ids(args.owner_user_ids),
                batch_size=args.batch_size,
                statement_timeout_ms=args.statement_timeout_ms,
                sleep_ms=args.sleep_ms,
            )
            result = reconciler.run(args.stop_file, args.max_batches)
        print(json.dumps(result, ensure_ascii=False, default=str))
        return 0
    finally:
        store.close()


if __name__ == "__main__":
    raise SystemExit(main())
