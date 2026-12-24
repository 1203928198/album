from __future__ import annotations

import argparse
import logging
from typing import Any, Dict, Iterable, List

from qdrant_client import QdrantClient
from sqlalchemy import create_engine

from app.table_namespace import text

from .settings import Settings


logger = logging.getLogger(__name__)


def chunked(items: List[Dict[str, Any]], size: int) -> Iterable[List[Dict[str, Any]]]:
    for index in range(0, len(items), size):
        yield items[index : index + size]


def fetch_rows(engine, last_id: int, limit: int) -> List[Dict[str, Any]]:
    sql = text(
        """
SELECT
  pdi.id AS point_id,
  pdi.product_id,
  pdi.product_status,
  p.create_user_id AS owner_user_id,
  d.status AS doc_status,
  d.deleted AS doc_deleted,
  CASE
    WHEN d.status = 1
     AND d.deleted = 0
     AND LOWER(TRIM(BOTH '.' FROM COALESCE(d.ext, ''))) NOT IN (
       'mp4', 'mov', 'm4v', 'avi', '3gp', 'webm', 'mpeg', 'mpg', 'quicktime'
     )
    THEN TRUE ELSE FALSE
  END AS doc_valid
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
WHERE pdi.id > :last_id
ORDER BY pdi.id ASC
LIMIT :limit
"""
    )
    with engine.begin() as conn:
        return [dict(row) for row in conn.execute(sql, {"last_id": last_id, "limit": limit}).mappings().all()]


def repair_payload(batch_size: int, set_payload_batch_size: int, dry_run: bool) -> None:
    settings = Settings()
    logging.basicConfig(
        level=getattr(logging, settings.log_level.upper(), logging.INFO),
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )
    engine = create_engine(
        settings.mysql_dsn,
        pool_pre_ping=True,
        pool_recycle=3600,
        connect_args={"connect_timeout": int(settings.mysql_connect_timeout)},
    )
    qdrant = QdrantClient(url=settings.qdrant_url, timeout=settings.qdrant_timeout)

    last_id = 0
    total = 0
    while True:
        rows = fetch_rows(engine, last_id=last_id, limit=batch_size)
        if not rows:
            break
        last_id = int(rows[-1]["point_id"])
        total += len(rows)

        if dry_run:
            logger.info("dry run: would repair payload rows=%s last_id=%s", len(rows), last_id)
            continue

        for group in chunked(rows, set_payload_batch_size):
            for row in group:
                qdrant.set_payload(
                    collection_name=settings.qdrant_collection,
                    payload={
                        "product_id": int(row["product_id"]),
                        "product_status": int(row["product_status"]),
                        "owner_user_id": int(row["owner_user_id"]),
                        "doc_status": int(row["doc_status"]),
                        "doc_deleted": int(row["doc_deleted"]),
                        "doc_valid": bool(row["doc_valid"]),
                    },
                    points=[int(row["point_id"])],
                    wait=True,
                )
        logger.info("repaired payload rows=%s total=%s last_id=%s", len(rows), total, last_id)

    logger.info("repair completed total=%s dry_run=%s", total, dry_run)


def main() -> None:
    parser = argparse.ArgumentParser(description="Repair Qdrant product image payload from MySQL product ownership.")
    parser.add_argument("--batch-size", type=int, default=1000)
    parser.add_argument("--set-payload-batch-size", type=int, default=100)
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    repair_payload(
        batch_size=max(1, args.batch_size),
        set_payload_batch_size=max(1, args.set_payload_batch_size),
        dry_run=args.dry_run,
    )


if __name__ == "__main__":
    main()
