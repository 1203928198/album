from __future__ import annotations

from collections import defaultdict
from datetime import datetime
from time import monotonic
from typing import Any, Dict, Iterable, List, Optional, Tuple

from sqlalchemy.engine import Engine

from app.table_namespace import text


ROLLUP_TABLES = (
    "image_search_stats_rollup_state",
    "image_search_stats_dirty_index",
    "image_search_stats_index_projection",
    "image_search_stats_hourly_rollup",
    "image_search_stats_product_rollup",
    "image_search_stats_product_hourly_rollup",
    "image_search_stats_user_rollup",
    "image_search_stats_user_hourly_rollup",
    "image_search_stats_content_rollup",
    "image_search_stats_embedding_rollup",
    "image_search_stats_snapshot_rollup",
)


def _normalize_sha256(value: Any) -> Optional[str]:
    """Return one lowercase hex representation for DB text/binary hashes."""
    if value is None:
        return None
    if isinstance(value, memoryview):
        value = value.tobytes()
    if isinstance(value, (bytes, bytearray)):
        value = bytes(value).hex()
    normalized = str(value).strip().lower()
    return normalized or None


class IncrementalStatsRollup:
    def __init__(self, engine: Engine, job_name: str):
        self._engine = engine
        self._job_name = job_name
        self._lock_name = f"image_search_stats_rollup:{job_name}"
        self._schema_ready_cache: Optional[bool] = None
        self._schema_checked_at = 0.0

    def schema_ready(self) -> bool:
        if self._schema_ready_cache is True:
            return True
        if self._schema_ready_cache is False and monotonic() - self._schema_checked_at < 30:
            return False
        with self._engine.begin() as conn:
            count = conn.execute(
                text(
                    """
SELECT COUNT(DISTINCT TABLE_NAME)
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN (
  'image_search_stats_rollup_state', 'image_search_stats_index_projection',
  'image_search_stats_dirty_index',
  'image_search_stats_hourly_rollup', 'image_search_stats_product_rollup',
  'image_search_stats_product_hourly_rollup', 'image_search_stats_user_rollup',
  'image_search_stats_user_hourly_rollup', 'image_search_stats_content_rollup',
  'image_search_stats_embedding_rollup', 'image_search_stats_snapshot_rollup'
)
"""
                )
            ).scalar_one()
        self._schema_ready_cache = int(count or 0) == len(ROLLUP_TABLES)
        self._schema_checked_at = monotonic()
        return self._schema_ready_cache

    def is_ready(self) -> bool:
        if not self.schema_ready():
            return False
        with self._engine.begin() as conn:
            value = conn.execute(
                text("SELECT ready FROM image_search_stats_rollup_state WHERE job_name = :job_name"),
                {"job_name": self._job_name},
            ).scalar()
        return int(value or 0) == 1

    def sync_index_ids(self, index_ids: Iterable[int]) -> int:
        values = sorted({int(value) for value in index_ids if value is not None})
        if not values or not self.schema_ready():
            return 0
        with self._engine.connect() as conn:
            acquired = conn.execute(
                text("SELECT GET_LOCK(:lock_name, 2)"), {"lock_name": self._lock_name}
            ).scalar_one()
            conn.commit()
            if int(acquired or 0) != 1:
                return 0
            try:
                with conn.begin():
                    return self._sync_locked(conn, values)
            finally:
                conn.execute(text("SELECT RELEASE_LOCK(:lock_name)"), {"lock_name": self._lock_name})
                conn.commit()

    def backfill_once(self, batch_size: int = 500) -> Dict[str, Any]:
        safe_batch = max(1, min(int(batch_size), 2000))
        if not self.schema_ready():
            return {"processed": 0, "ready": False, "schemaReady": False}
        with self._engine.connect() as conn:
            acquired = conn.execute(
                text("SELECT GET_LOCK(:lock_name, 0)"), {"lock_name": self._lock_name}
            ).scalar_one()
            conn.commit()
            if int(acquired or 0) != 1:
                return {
                    "processed": 0,
                    "ready": False,
                    "schemaReady": True,
                    "lockBusy": True,
                }
            try:
                with conn.begin():
                    return self._backfill_locked(conn, safe_batch)
            finally:
                conn.execute(
                    text("SELECT RELEASE_LOCK(:lock_name)"),
                    {"lock_name": self._lock_name},
                )
                conn.commit()

    def _backfill_locked(self, conn: Any, safe_batch: int) -> Dict[str, Any]:
        conn.execute(
            text(
                """
INSERT INTO image_search_stats_rollup_state(job_name, last_index_id, ready, backfill_started_at)
VALUES(:job_name, 0, 0, NOW())
ON DUPLICATE KEY UPDATE job_name = VALUES(job_name)
"""
            ),
            {"job_name": self._job_name},
        )
        conn.execute(
            text(
                """
INSERT INTO image_search_stats_snapshot_rollup(job_name)
VALUES(:job_name)
ON DUPLICATE KEY UPDATE job_name = VALUES(job_name)
"""
            ),
            {"job_name": self._job_name},
        )
        state = conn.execute(
            text(
                """
SELECT last_index_id, ready
FROM image_search_stats_rollup_state
WHERE job_name = :job_name
FOR UPDATE
"""
            ),
            {"job_name": self._job_name},
        ).mappings().first()
        last_index_id = int((state or {}).get("last_index_id") or 0)
        ready = int((state or {}).get("ready") or 0) == 1
        if ready:
            processed = self._drain_dirty_locked(conn, safe_batch)
            return {
                "processed": processed,
                "ready": True,
                "schemaReady": True,
                "reconciled": processed,
            }
        ids = [
            int(value)
            for value in conn.execute(
                text(
                    """
SELECT index_id
FROM image_search_image_fact
WHERE index_id > :last_index_id
ORDER BY index_id
LIMIT :limit
"""
                ),
                {"last_index_id": last_index_id, "limit": safe_batch},
            ).scalars().all()
        ]
        if not ids:
            processed = self._drain_dirty_locked(conn, safe_batch)
            if processed > 0 or self._dirty_count_locked(conn) > 0:
                return {
                    "processed": processed,
                    "ready": False,
                    "schemaReady": True,
                    "reconciled": processed,
                }
            conn.execute(
                text(
                    """
UPDATE image_search_stats_rollup_state
SET ready = 1, backfill_completed_at = NOW(), update_time = NOW()
WHERE job_name = :job_name
"""
                ),
                {"job_name": self._job_name},
            )
            return {"processed": 0, "ready": True, "schemaReady": True}
        processed = self._sync_locked(conn, ids)
        conn.execute(
            text(
                """
UPDATE image_search_stats_rollup_state
SET last_index_id = GREATEST(last_index_id, :last_index_id), update_time = NOW()
WHERE job_name = :job_name
"""
            ),
            {"job_name": self._job_name, "last_index_id": ids[-1]},
        )
        return {"processed": processed, "ready": False, "schemaReady": True, "lastIndexId": ids[-1]}

    def _drain_dirty_locked(self, conn: Any, safe_batch: int) -> int:
        dirty_rows = conn.execute(
            text(
                """
SELECT index_id, generation
FROM image_search_stats_dirty_index
WHERE job_name = :job_name
ORDER BY update_time, index_id
LIMIT :limit
FOR UPDATE
"""
            ),
            {"job_name": self._job_name, "limit": safe_batch},
        ).mappings().all()
        if not dirty_rows:
            return 0
        index_ids = [int(row["index_id"]) for row in dirty_rows]
        processed = self._sync_locked(conn, index_ids)
        conn.execute(
            text(
                """
DELETE FROM image_search_stats_dirty_index
WHERE job_name = :job_name AND index_id = :index_id AND generation = :generation
"""
            ),
            [
                {
                    "job_name": self._job_name,
                    "index_id": int(row["index_id"]),
                    "generation": int(row["generation"]),
                }
                for row in dirty_rows
            ],
        )
        return processed

    def _dirty_count_locked(self, conn: Any) -> int:
        return int(
            conn.execute(
                text(
                    "SELECT COUNT(*) FROM image_search_stats_dirty_index WHERE job_name = :job_name"
                ),
                {"job_name": self._job_name},
            ).scalar_one()
            or 0
        )

    def overview(self, start: Optional[datetime], end: Optional[datetime]) -> Dict[str, Any]:
        with self._engine.begin() as conn:
            ready = int(
                conn.execute(
                    text("SELECT ready FROM image_search_stats_rollup_state WHERE job_name = :job_name"),
                    {"job_name": self._job_name},
                ).scalar()
                or 0
            ) == 1
            if start is None or end is None:
                row = conn.execute(
                    text(
                        """
SELECT * FROM image_search_stats_snapshot_rollup WHERE job_name = :job_name
"""
                    ),
                    {"job_name": self._job_name},
                ).mappings().first()
                if row is None:
                    # A partial import or a manual table restore can leave the detailed
                    # rollups intact while the single global row is missing. Rebuild the
                    # absolute snapshot from those rollups instead of returning zeros or
                    # rescanning the multi-million-row fact table.
                    self._rebuild_snapshot_locked(conn)
                    row = conn.execute(
                        text(
                            "SELECT * FROM image_search_stats_snapshot_rollup "
                            "WHERE job_name = :job_name"
                        ),
                        {"job_name": self._job_name},
                    ).mappings().first()
                result = dict(row or {})
            else:
                result = self._range_overview(conn, start, end)
        result["rollupReady"] = ready
        return result

    def user_stats(
        self,
        page: int,
        size: int,
        keyword: Optional[str],
        status: Optional[str],
        start: Optional[datetime],
        end: Optional[datetime],
    ) -> Dict[str, Any]:
        table = "image_search_stats_user_rollup"
        time_where = ""
        params: Dict[str, Any] = {"job_name": self._job_name}
        if start is not None and end is not None:
            table = "image_search_stats_user_hourly_rollup"
            time_where = " AND r.bucket_hour >= :start_time AND r.bucket_hour < :end_time"
            params.update({"start_time": start, "end_time": end})
        keyword_where = ""
        if keyword:
            keyword_where = " AND (CAST(r.owner_user_id AS CHAR) LIKE :keyword OR u.nickname LIKE :keyword OR u.username LIKE :keyword)"
            params["keyword"] = f"%{keyword.strip()}%"
        product_table = "image_search_stats_product_rollup"
        product_time_where = ""
        if start is not None and end is not None:
            product_table = "image_search_stats_product_hourly_rollup"
            product_time_where = " AND p.bucket_hour >= :start_time AND p.bucket_hour < :end_time"
        grouped = f"""
SELECT r.owner_user_id AS ownerUserId, u.nickname, u.username,
       SUM(r.total_images) AS totalImages,
       SUM(r.success_images) AS successImages,
       SUM(r.pending_images) AS pendingImages,
       SUM(r.failed_images) AS failedImages,
       SUM(r.normal_images) AS normalImages,
       SUM(r.move_images) AS moveImages,
       SUM(r.one_click_transfer_images) AS oneClickTransferImages,
       SUM(r.batch_transfer_images) AS batchTransferImages,
       SUM(r.auto_transfer_images) AS autoTransferImages,
       SUM(r.manual_publish_images) AS manualPublishImages,
       MAX(r.latest_sync_time) AS latestImageUpdateTime,
       COALESCE(MAX(products.imageSearchProducts), 0) AS imageSearchProducts,
       COALESCE(MAX(products.successProducts), 0) AS successProducts,
       COALESCE(MAX(products.pendingProducts), 0) AS pendingProducts,
       COALESCE(MAX(products.failedProducts), 0) AS failedProducts
FROM {table} r
LEFT JOIN sys_user u ON u.id = r.owner_user_id
LEFT JOIN (
  SELECT owner_user_id,
         COUNT(*) AS imageSearchProducts,
         SUM(CASE WHEN pending_images = 0 AND failed_images = 0 THEN 1 ELSE 0 END) AS successProducts,
         SUM(CASE WHEN pending_images > 0 THEN 1 ELSE 0 END) AS pendingProducts,
         SUM(CASE WHEN failed_images > 0 THEN 1 ELSE 0 END) AS failedProducts
  FROM (
    SELECT p.owner_user_id, p.product_id,
           SUM(p.total_images) AS total_images,
           SUM(p.pending_images) AS pending_images,
           SUM(p.failed_images) AS failed_images
    FROM {product_table} p
    WHERE p.job_name = :job_name {product_time_where}
    GROUP BY p.owner_user_id, p.product_id
    HAVING SUM(p.total_images) > 0
  ) owner_products
  GROUP BY owner_user_id
) products ON products.owner_user_id = r.owner_user_id
WHERE r.job_name = :job_name {time_where} {keyword_where}
GROUP BY r.owner_user_id, u.nickname, u.username
"""
        having_conditions = ["totalImages > 0"]
        normalized_status = (status or "").strip().lower()
        if normalized_status == "failed":
            having_conditions.append("failedImages > 0")
        elif normalized_status in ("pending", "unfinished"):
            having_conditions.append("pendingImages > 0")
        elif normalized_status == "completed":
            having_conditions.append("pendingImages = 0")
        having = " HAVING " + " AND ".join(having_conditions)
        with self._engine.begin() as conn:
            total = int(
                conn.execute(text(f"SELECT COUNT(*) FROM ({grouped}{having}) grouped_users"), params).scalar()
                or 0
            )
            records = [
                dict(row)
                for row in conn.execute(
                    text(
                        grouped
                        + having
                        + " ORDER BY pendingImages DESC, failedImages DESC, totalImages DESC LIMIT :limit OFFSET :offset"
                    ),
                    {**params, "limit": size, "offset": (page - 1) * size},
                ).mappings().all()
            ]
        for row in records:
            row["completed"] = int(row.get("pendingImages") or 0) == 0
        return self._page(records, total, page, size, True)

    def rebuild_snapshot(self) -> Dict[str, Any]:
        """Recreate the global row from existing incremental rollups.

        This operation is idempotent and does not scan ``image_search_image_fact``.
        It is intended for recovery when imported per-user/product rollups exist but
        the single global snapshot row was not created or was lost.
        """
        if not self.schema_ready():
            raise RuntimeError("incremental statistics schema is not installed")
        with self._engine.begin() as conn:
            self._rebuild_snapshot_locked(conn)
            row = conn.execute(
                text(
                    "SELECT * FROM image_search_stats_snapshot_rollup "
                    "WHERE job_name = :job_name"
                ),
                {"job_name": self._job_name},
            ).mappings().first()
        return dict(row or {})

    def _rebuild_snapshot_locked(self, conn: Any) -> None:
        conn.execute(
            text(
                """
INSERT INTO image_search_stats_snapshot_rollup(
  job_name, total_images, success_images, pending_images, failed_images,
  image_search_products, success_products, pending_products, failed_products,
  total_users, completed_users, remaining_users, failed_users,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images, auto_transfer_images, manual_publish_images,
  unique_content_count, embedding_success_count, pending_embedding_count,
  last_index_id, last_sync_time
)
SELECT
  :job_name,
  users.total_images, users.success_images, users.pending_images, users.failed_images,
  products.image_search_products, products.success_products, products.pending_products, products.failed_products,
  users.total_users, users.completed_users, users.remaining_users, users.failed_users,
  users.normal_images, users.move_images, users.one_click_transfer_images,
  users.batch_transfer_images, users.auto_transfer_images, users.manual_publish_images,
  contents.unique_content_count, embeddings.embedding_success_count,
  contents.pending_embedding_count,
  projection.last_index_id, users.last_sync_time
FROM (
  SELECT COALESCE(SUM(total_images), 0) AS total_images,
         COALESCE(SUM(success_images), 0) AS success_images,
         COALESCE(SUM(pending_images), 0) AS pending_images,
         COALESCE(SUM(failed_images), 0) AS failed_images,
         COUNT(*) AS total_users,
         COALESCE(SUM(pending_images = 0), 0) AS completed_users,
         COALESCE(SUM(pending_images > 0), 0) AS remaining_users,
         COALESCE(SUM(failed_images > 0), 0) AS failed_users,
         COALESCE(SUM(normal_images), 0) AS normal_images,
         COALESCE(SUM(move_images), 0) AS move_images,
         COALESCE(SUM(one_click_transfer_images), 0) AS one_click_transfer_images,
         COALESCE(SUM(batch_transfer_images), 0) AS batch_transfer_images,
         COALESCE(SUM(auto_transfer_images), 0) AS auto_transfer_images,
         COALESCE(SUM(manual_publish_images), 0) AS manual_publish_images,
         MAX(latest_sync_time) AS last_sync_time
  FROM image_search_stats_user_rollup
  WHERE job_name = :job_name AND total_images > 0
) users
CROSS JOIN (
  SELECT COUNT(*) AS image_search_products,
         COALESCE(SUM(pending_images = 0 AND failed_images = 0), 0) AS success_products,
         COALESCE(SUM(pending_images > 0), 0) AS pending_products,
         COALESCE(SUM(failed_images > 0), 0) AS failed_products
  FROM image_search_stats_product_rollup
  WHERE job_name = :job_name AND total_images > 0
) products
CROSS JOIN (
  SELECT COUNT(*) AS unique_content_count,
         COALESCE(SUM(pending_reference_count > 0), 0) AS pending_embedding_count
  FROM image_search_stats_content_rollup
  WHERE job_name = :job_name AND reference_count > 0
) contents
CROSS JOIN (
  SELECT COUNT(*) AS embedding_success_count
  FROM image_search_stats_embedding_rollup
  WHERE job_name = :job_name AND reference_count > 0
) embeddings
CROSS JOIN (
  SELECT COALESCE(MAX(index_id), 0) AS last_index_id
  FROM image_search_stats_index_projection
  WHERE job_name = :job_name
) projection
WHERE 1 = 1
ON DUPLICATE KEY UPDATE
  total_images = VALUES(total_images),
  success_images = VALUES(success_images),
  pending_images = VALUES(pending_images),
  failed_images = VALUES(failed_images),
  image_search_products = VALUES(image_search_products),
  success_products = VALUES(success_products),
  pending_products = VALUES(pending_products),
  failed_products = VALUES(failed_products),
  total_users = VALUES(total_users),
  completed_users = VALUES(completed_users),
  remaining_users = VALUES(remaining_users),
  failed_users = VALUES(failed_users),
  normal_images = VALUES(normal_images),
  move_images = VALUES(move_images),
  one_click_transfer_images = VALUES(one_click_transfer_images),
  batch_transfer_images = VALUES(batch_transfer_images),
  auto_transfer_images = VALUES(auto_transfer_images),
  manual_publish_images = VALUES(manual_publish_images),
  unique_content_count = VALUES(unique_content_count),
  embedding_success_count = VALUES(embedding_success_count),
  pending_embedding_count = VALUES(pending_embedding_count),
  last_index_id = VALUES(last_index_id),
  last_sync_time = VALUES(last_sync_time),
  update_time = NOW()
"""
            ),
            {"job_name": self._job_name},
        )

    def _sync_locked(self, conn: Any, index_ids: List[int]) -> int:
        placeholders, params = self._in_params(index_ids, "index")
        params["job_name"] = self._job_name
        old_rows = {
            int(row["index_id"]): dict(row)
            for row in conn.execute(
                text(
                    f"""
SELECT index_id, product_id, owner_user_id, bucket_hour, source_type, sync_status,
       LOWER(HEX(content_sha256)) AS content_sha256, embedding_id, embedding_status, sync_time
FROM image_search_stats_index_projection
WHERE job_name = :job_name AND index_id IN ({placeholders})
FOR UPDATE
"""
                ),
                params,
            ).mappings().all()
        }
        current_rows = {
            int(row["index_id"]): self._normalize_fact(dict(row))
            for row in conn.execute(
                text(
                    f"""
SELECT index_id, product_id, owner_user_id,
       STR_TO_DATE(DATE_FORMAT(COALESCE(index_update_time, create_time), '%Y-%m-%d %H:00:00'), '%Y-%m-%d %H:%i:%s') AS bucket_hour,
       source_type, sync_status, content_sha256, embedding_id, embedding_status, sync_time,
       product_deleted, doc_deleted, is_video
FROM image_search_image_fact
WHERE index_id IN ({placeholders})
"""
                ),
                params,
            ).mappings().all()
        }
        changes = []
        for index_id in index_ids:
            old = old_rows.get(index_id)
            new = current_rows.get(index_id)
            if new is not None and not new.pop("active"):
                new = None
            if self._same_projection(old, new):
                continue
            changes.append((index_id, old, new))
        if not changes:
            return 0

        hourly = defaultdict(self._empty_image_delta)
        product_hourly = defaultdict(self._empty_status_delta)
        product_total = defaultdict(self._empty_status_delta)
        user_hourly = defaultdict(self._empty_user_delta)
        user_total = defaultdict(self._empty_user_delta)
        content = defaultdict(lambda: {"references": 0, "pending": 0})
        embedding = defaultdict(int)
        snapshot_images = self._empty_image_delta()

        for index_id, old, new in changes:
            if old:
                self._accumulate(index_id, old, -1, hourly, product_hourly, product_total, user_hourly, user_total, content, embedding, snapshot_images)
            if new:
                self._accumulate(index_id, new, 1, hourly, product_hourly, product_total, user_hourly, user_total, content, embedding, snapshot_images)

        product_before = self._load_status_rows(conn, "image_search_stats_product_rollup", "product_id", [key for key in product_total])
        user_before = self._load_status_rows(conn, "image_search_stats_user_rollup", "owner_user_id", [key for key in user_total])
        content_before = self._load_ref_rows(conn, "image_search_stats_content_rollup", "content_sha256", [key for key in content])
        embedding_before = self._load_ref_rows(conn, "image_search_stats_embedding_rollup", "embedding_id", [key for key in embedding])

        self._apply_hourly(conn, hourly)
        self._apply_product_rows(conn, "image_search_stats_product_hourly_rollup", product_hourly, hourly=True)
        self._apply_product_rows(conn, "image_search_stats_product_rollup", product_total, hourly=False)
        self._apply_user_rows(conn, "image_search_stats_user_hourly_rollup", user_hourly, hourly=True)
        self._apply_user_rows(conn, "image_search_stats_user_rollup", user_total, hourly=False)
        self._apply_content_rows(conn, content)
        self._apply_embedding_rows(conn, embedding)

        product_after = self._load_status_rows(conn, "image_search_stats_product_rollup", "product_id", [key for key in product_total])
        user_after = self._load_status_rows(conn, "image_search_stats_user_rollup", "owner_user_id", [key for key in user_total])
        content_after = self._load_ref_rows(conn, "image_search_stats_content_rollup", "content_sha256", [key for key in content])
        embedding_after = self._load_ref_rows(conn, "image_search_stats_embedding_rollup", "embedding_id", [key for key in embedding])

        snapshot_groups = self._snapshot_group_delta(product_before, product_after, user_before, user_after)
        snapshot_groups["unique_content_count"] = self._presence_delta(content_before, content_after, "reference_count")
        snapshot_groups["pending_embedding_count"] = self._presence_delta(content_before, content_after, "pending_reference_count")
        snapshot_groups["embedding_success_count"] = self._presence_delta(embedding_before, embedding_after, "reference_count")
        self._apply_snapshot(conn, snapshot_images, snapshot_groups, changes)
        self._store_projections(conn, changes)
        self._refresh_affected_maxima(
            conn,
            list(hourly),
            list(user_total),
            list(user_hourly),
        )
        return len(changes)

    def _refresh_affected_maxima(
        self,
        conn: Any,
        buckets: List[datetime],
        user_ids: List[int],
        user_hour_keys: List[Tuple[datetime, int]],
    ) -> None:
        if buckets:
            placeholders, params = self._in_params(buckets, "bucket")
            params["job_name"] = self._job_name
            maxima = {
                row["bucket_hour"]: row
                for row in conn.execute(
                    text(
                        f"""
SELECT bucket_hour, MAX(index_id) AS last_index_id, MAX(sync_time) AS last_sync_time
FROM image_search_stats_index_projection
WHERE job_name = :job_name AND bucket_hour IN ({placeholders})
GROUP BY bucket_hour
"""
                    ),
                    params,
                ).mappings().all()
            }
            conn.execute(
                text(
                    """
UPDATE image_search_stats_hourly_rollup
SET last_index_id = :last_index_id, last_sync_time = :last_sync_time
WHERE job_name = :job_name AND bucket_hour = :bucket_hour
"""
                ),
                [
                    {
                        "job_name": self._job_name,
                        "bucket_hour": bucket,
                        "last_index_id": int((maxima.get(bucket) or {}).get("last_index_id") or 0),
                        "last_sync_time": (maxima.get(bucket) or {}).get("last_sync_time"),
                    }
                    for bucket in buckets
                ],
            )
        if user_ids:
            placeholders, params = self._in_params(user_ids, "user")
            params["job_name"] = self._job_name
            maxima = {
                int(row["owner_user_id"]): row["latest_sync_time"]
                for row in conn.execute(
                    text(
                        f"""
SELECT owner_user_id, MAX(sync_time) AS latest_sync_time
FROM image_search_stats_index_projection
WHERE job_name = :job_name AND owner_user_id IN ({placeholders})
GROUP BY owner_user_id
"""
                    ),
                    params,
                ).mappings().all()
            }
            conn.execute(
                text(
                    """
UPDATE image_search_stats_user_rollup
SET latest_sync_time = :latest_sync_time
WHERE job_name = :job_name AND owner_user_id = :owner_user_id
"""
                ),
                [
                    {
                        "job_name": self._job_name,
                        "owner_user_id": user_id,
                        "latest_sync_time": maxima.get(user_id),
                    }
                    for user_id in user_ids
                ],
            )
        if user_hour_keys:
            bucket_values = sorted({key[0] for key in user_hour_keys})
            user_values = sorted({key[1] for key in user_hour_keys})
            bucket_placeholders, params = self._in_params(bucket_values, "hour_bucket")
            user_placeholders, user_params = self._in_params(user_values, "hour_user")
            params.update(user_params)
            params["job_name"] = self._job_name
            maxima = {
                (row["bucket_hour"], int(row["owner_user_id"])): row["latest_sync_time"]
                for row in conn.execute(
                    text(
                        f"""
SELECT bucket_hour, owner_user_id, MAX(sync_time) AS latest_sync_time
FROM image_search_stats_index_projection
WHERE job_name = :job_name
  AND bucket_hour IN ({bucket_placeholders})
  AND owner_user_id IN ({user_placeholders})
GROUP BY bucket_hour, owner_user_id
"""
                    ),
                    params,
                ).mappings().all()
            }
            conn.execute(
                text(
                    """
UPDATE image_search_stats_user_hourly_rollup
SET latest_sync_time = :latest_sync_time
WHERE job_name = :job_name AND bucket_hour = :bucket_hour AND owner_user_id = :owner_user_id
"""
                ),
                [
                    {
                        "job_name": self._job_name,
                        "bucket_hour": bucket,
                        "owner_user_id": user_id,
                        "latest_sync_time": maxima.get((bucket, user_id)),
                    }
                    for bucket, user_id in user_hour_keys
                ],
            )

    def _range_overview(self, conn: Any, start: datetime, end: datetime) -> Dict[str, Any]:
        params = {"job_name": self._job_name, "start_time": start, "end_time": end}
        row = dict(
            conn.execute(
                text(
                    """
SELECT COALESCE(SUM(total_images), 0) AS total_images,
       COALESCE(SUM(success_images), 0) AS success_images,
       COALESCE(SUM(pending_images), 0) AS pending_images,
       COALESCE(SUM(failed_images), 0) AS failed_images,
       COALESCE(SUM(normal_images), 0) AS normal_images,
       COALESCE(SUM(move_images), 0) AS move_images,
       COALESCE(SUM(one_click_transfer_images), 0) AS one_click_transfer_images,
       COALESCE(SUM(batch_transfer_images), 0) AS batch_transfer_images,
       COALESCE(SUM(auto_transfer_images), 0) AS auto_transfer_images,
       COALESCE(SUM(manual_publish_images), 0) AS manual_publish_images,
       COALESCE(MAX(last_index_id), 0) AS last_index_id,
       MAX(last_sync_time) AS last_sync_time,
       MAX(update_time) AS update_time
FROM image_search_stats_hourly_rollup
WHERE job_name = :job_name AND bucket_hour >= :start_time AND bucket_hour < :end_time
"""
                ),
                params,
            ).mappings().one()
        )
        product = conn.execute(
            text(
                """
SELECT COUNT(*) AS image_search_products,
       COALESCE(SUM(CASE WHEN pending_images = 0 AND failed_images = 0 THEN 1 ELSE 0 END), 0) AS success_products,
       COALESCE(SUM(CASE WHEN pending_images > 0 THEN 1 ELSE 0 END), 0) AS pending_products,
       COALESCE(SUM(CASE WHEN failed_images > 0 THEN 1 ELSE 0 END), 0) AS failed_products
FROM (
  SELECT product_id, SUM(pending_images) AS pending_images, SUM(failed_images) AS failed_images
  FROM image_search_stats_product_hourly_rollup
  WHERE job_name = :job_name AND bucket_hour >= :start_time AND bucket_hour < :end_time
  GROUP BY product_id
  HAVING SUM(total_images) > 0
) product_range
"""
            ),
            params,
        ).mappings().one()
        users = conn.execute(
            text(
                """
SELECT COUNT(*) AS total_users,
       COALESCE(SUM(CASE WHEN pending_images = 0 THEN 1 ELSE 0 END), 0) AS completed_users,
       COALESCE(SUM(CASE WHEN pending_images > 0 THEN 1 ELSE 0 END), 0) AS remaining_users,
       COALESCE(SUM(CASE WHEN failed_images > 0 THEN 1 ELSE 0 END), 0) AS failed_users
FROM (
  SELECT owner_user_id, SUM(pending_images) AS pending_images, SUM(failed_images) AS failed_images
  FROM image_search_stats_user_hourly_rollup
  WHERE job_name = :job_name AND bucket_hour >= :start_time AND bucket_hour < :end_time
  GROUP BY owner_user_id
  HAVING SUM(total_images) > 0
) user_range
"""
            ),
            params,
        ).mappings().one()
        row.update(dict(product))
        row.update(dict(users))
        return row

    @staticmethod
    def _normalize_fact(row: Dict[str, Any]) -> Dict[str, Any]:
        source_type = 9 if row["source_type"] is None else int(row["source_type"])
        row["active"] = not bool(
            row.pop("product_deleted") or row.pop("doc_deleted") or row.pop("is_video")
        ) and source_type != 9
        row["source_type"] = source_type
        row["sync_status"] = int(row["sync_status"] or 0)
        row["embedding_status"] = int(row["embedding_status"] or 0)
        row["content_sha256"] = _normalize_sha256(row.get("content_sha256"))
        return row

    @staticmethod
    def _same_projection(old: Optional[Dict[str, Any]], new: Optional[Dict[str, Any]]) -> bool:
        if old is None or new is None:
            return old is new
        old = dict(old)
        new = dict(new)
        old["content_sha256"] = _normalize_sha256(old.get("content_sha256"))
        new["content_sha256"] = _normalize_sha256(new.get("content_sha256"))
        keys = (
            "product_id", "owner_user_id", "bucket_hour", "source_type", "sync_status",
            "content_sha256", "embedding_id", "embedding_status", "sync_time",
        )
        return all(old.get(key) == new.get(key) for key in keys)

    @staticmethod
    def _empty_status_delta() -> Dict[str, Any]:
        return {"total": 0, "success": 0, "pending": 0, "failed": 0, "owner_user_id": 0}

    @staticmethod
    def _empty_image_delta() -> Dict[str, int]:
        return {"total": 0, "success": 0, "pending": 0, "failed": 0, "normal": 0, "move": 0, "one": 0, "batch": 0, "auto": 0, "manual": 0}

    @classmethod
    def _empty_user_delta(cls) -> Dict[str, Any]:
        return {**cls._empty_image_delta(), "latest_sync_time": None}

    def _accumulate(
        self,
        index_id: int,
        row: Dict[str, Any],
        sign: int,
        hourly: Any,
        product_hourly: Any,
        product_total: Any,
        user_hourly: Any,
        user_total: Any,
        content: Any,
        embedding: Any,
        snapshot: Dict[str, int],
    ) -> None:
        status = int(row["sync_status"])
        source = int(row["source_type"])
        bucket = row["bucket_hour"]
        product_key = (bucket, int(row["product_id"]))
        user_key = (bucket, int(row["owner_user_id"]))
        image_delta = self._empty_image_delta()
        image_delta["total"] = sign
        if status == 1:
            image_delta["success"] = sign
        elif status == 0:
            image_delta["pending"] = sign
        elif status == 2:
            image_delta["failed"] = sign
        source_key = {0: "normal", 1: "move", 2: "one", 3: "batch", 4: "auto", 5: "manual"}.get(source)
        if source_key:
            image_delta[source_key] = sign
        for key, value in image_delta.items():
            hourly[bucket][key] += value
            user_hourly[user_key][key] += value
            user_total[int(row["owner_user_id"])][key] += value
            snapshot[key] += value
        hourly[bucket]["last_index_id"] = max(
            int(hourly[bucket].get("last_index_id") or 0),
            int(index_id),
        )
        sync_time = row.get("sync_time")
        if sign > 0 and sync_time:
            current_hour_sync = hourly[bucket].get("last_sync_time")
            if current_hour_sync is None or sync_time > current_hour_sync:
                hourly[bucket]["last_sync_time"] = sync_time
        for target in (product_hourly[product_key], product_total[int(row["product_id"])]):
            target["total"] += sign
            target["owner_user_id"] = int(row["owner_user_id"])
            if status == 1:
                target["success"] += sign
            elif status == 0:
                target["pending"] += sign
            elif status == 2:
                target["failed"] += sign
        if sign > 0 and sync_time:
            user_hourly[user_key]["latest_sync_time"] = sync_time
            user_total[int(row["owner_user_id"])]["latest_sync_time"] = sync_time
        sha256 = row.get("content_sha256")
        if sha256:
            content[sha256]["references"] += sign
            if int(row.get("embedding_status") or 0) in (0, 2):
                content[sha256]["pending"] += sign
        embedding_id = row.get("embedding_id")
        if embedding_id is not None and int(row.get("embedding_status") or 0) == 1:
            embedding[int(embedding_id)] += sign

    def _apply_hourly(self, conn: Any, deltas: Dict[Any, Dict[str, Any]]) -> None:
        sql = text(
            """
INSERT INTO image_search_stats_hourly_rollup(
  job_name, bucket_hour, total_images, success_images, pending_images, failed_images,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images, auto_transfer_images, manual_publish_images,
  last_index_id, last_sync_time
) VALUES(
  :job_name, :bucket, :total, :success, :pending, :failed,
  :normal, :move, :one, :batch, :auto, :manual, :last_index_id, :last_sync_time
)
ON DUPLICATE KEY UPDATE
  total_images = GREATEST(0, total_images + VALUES(total_images)),
  success_images = GREATEST(0, success_images + VALUES(success_images)),
  pending_images = GREATEST(0, pending_images + VALUES(pending_images)),
  failed_images = GREATEST(0, failed_images + VALUES(failed_images)),
  normal_images = GREATEST(0, normal_images + VALUES(normal_images)),
  move_images = GREATEST(0, move_images + VALUES(move_images)),
  one_click_transfer_images = GREATEST(0, one_click_transfer_images + VALUES(one_click_transfer_images)),
  batch_transfer_images = GREATEST(0, batch_transfer_images + VALUES(batch_transfer_images)),
  auto_transfer_images = GREATEST(0, auto_transfer_images + VALUES(auto_transfer_images)),
  manual_publish_images = GREATEST(0, manual_publish_images + VALUES(manual_publish_images)),
  last_index_id = GREATEST(last_index_id, VALUES(last_index_id)),
  last_sync_time = GREATEST(COALESCE(last_sync_time, '1970-01-01'), COALESCE(VALUES(last_sync_time), '1970-01-01'))
"""
        )
        params = [
            {
                "job_name": self._job_name,
                "bucket": bucket,
                "last_index_id": int(delta.get("last_index_id") or 0),
                "last_sync_time": delta.get("last_sync_time"),
                **delta,
            }
            for bucket, delta in deltas.items()
        ]
        if params:
            conn.execute(sql, params)

    def _apply_product_rows(self, conn: Any, table: str, deltas: Dict[Any, Dict[str, Any]], hourly: bool) -> None:
        key_columns = "job_name, bucket_hour, product_id" if hourly else "job_name, product_id"
        key_values = ":job_name, :bucket, :entity_id" if hourly else ":job_name, :entity_id"
        sql = text(
            f"""
INSERT INTO {table}({key_columns}, owner_user_id, total_images, success_images, pending_images, failed_images)
VALUES({key_values}, :owner_user_id, :total, :success, :pending, :failed)
ON DUPLICATE KEY UPDATE
  owner_user_id = VALUES(owner_user_id),
  total_images = GREATEST(0, total_images + VALUES(total_images)),
  success_images = GREATEST(0, success_images + VALUES(success_images)),
  pending_images = GREATEST(0, pending_images + VALUES(pending_images)),
  failed_images = GREATEST(0, failed_images + VALUES(failed_images))
"""
        )
        params = []
        for key, delta in deltas.items():
            bucket, entity_id = key if hourly else (None, key)
            params.append({"job_name": self._job_name, "bucket": bucket, "entity_id": entity_id, **delta})
        if params:
            conn.execute(sql, params)

    def _apply_user_rows(self, conn: Any, table: str, deltas: Dict[Any, Dict[str, Any]], hourly: bool) -> None:
        key_columns = "job_name, bucket_hour, owner_user_id" if hourly else "job_name, owner_user_id"
        key_values = ":job_name, :bucket, :entity_id" if hourly else ":job_name, :entity_id"
        sql = text(
            f"""
INSERT INTO {table}(
  {key_columns}, total_images, success_images, pending_images, failed_images,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images, auto_transfer_images, manual_publish_images,
  latest_sync_time
) VALUES(
  {key_values}, :total, :success, :pending, :failed,
  :normal, :move, :one, :batch, :auto, :manual, :latest_sync_time
)
ON DUPLICATE KEY UPDATE
  total_images = GREATEST(0, total_images + VALUES(total_images)),
  success_images = GREATEST(0, success_images + VALUES(success_images)),
  pending_images = GREATEST(0, pending_images + VALUES(pending_images)),
  failed_images = GREATEST(0, failed_images + VALUES(failed_images)),
  normal_images = GREATEST(0, normal_images + VALUES(normal_images)),
  move_images = GREATEST(0, move_images + VALUES(move_images)),
  one_click_transfer_images = GREATEST(0, one_click_transfer_images + VALUES(one_click_transfer_images)),
  batch_transfer_images = GREATEST(0, batch_transfer_images + VALUES(batch_transfer_images)),
  auto_transfer_images = GREATEST(0, auto_transfer_images + VALUES(auto_transfer_images)),
  manual_publish_images = GREATEST(0, manual_publish_images + VALUES(manual_publish_images)),
  latest_sync_time = GREATEST(COALESCE(latest_sync_time, '1970-01-01'), COALESCE(VALUES(latest_sync_time), '1970-01-01'))
"""
        )
        params = []
        for key, delta in deltas.items():
            bucket, entity_id = key if hourly else (None, key)
            params.append({"job_name": self._job_name, "bucket": bucket, "entity_id": entity_id, **delta})
        if params:
            conn.execute(sql, params)

    def _apply_content_rows(self, conn: Any, deltas: Dict[str, Dict[str, int]]) -> None:
        sql = text(
            """
INSERT INTO image_search_stats_content_rollup(job_name, content_sha256, reference_count, pending_reference_count)
VALUES(:job_name, :content_sha256, :references, :pending)
ON DUPLICATE KEY UPDATE
  reference_count = GREATEST(0, reference_count + VALUES(reference_count)),
  pending_reference_count = GREATEST(0, pending_reference_count + VALUES(pending_reference_count))
"""
        )
        params = [
            {"job_name": self._job_name, "content_sha256": sha256, **delta}
            for sha256, delta in deltas.items()
        ]
        if params:
            conn.execute(sql, params)

    def _apply_embedding_rows(self, conn: Any, deltas: Dict[int, int]) -> None:
        sql = text(
            """
INSERT INTO image_search_stats_embedding_rollup(job_name, embedding_id, reference_count)
VALUES(:job_name, :embedding_id, :references)
ON DUPLICATE KEY UPDATE reference_count = GREATEST(0, reference_count + VALUES(reference_count))
"""
        )
        params = [
            {"job_name": self._job_name, "embedding_id": embedding_id, "references": references}
            for embedding_id, references in deltas.items()
        ]
        if params:
            conn.execute(sql, params)

    def _apply_snapshot(
        self,
        conn: Any,
        image_delta: Dict[str, int],
        group_delta: Dict[str, int],
        changes: List[Tuple[int, Optional[Dict[str, Any]], Optional[Dict[str, Any]]]],
    ) -> None:
        last_index_id = max(index_id for index_id, _old, _new in changes)
        last_sync_time = max((new.get("sync_time") for _index_id, _old, new in changes if new and new.get("sync_time")), default=None)
        conn.execute(
            text(
                """
INSERT INTO image_search_stats_snapshot_rollup(
  job_name, total_images, success_images, pending_images, failed_images,
  image_search_products, success_products, pending_products, failed_products,
  total_users, completed_users, remaining_users, failed_users,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images, auto_transfer_images, manual_publish_images,
  unique_content_count, embedding_success_count, pending_embedding_count, last_index_id, last_sync_time
) VALUES(
  :job_name, :total, :success, :pending, :failed,
  :image_search_products, :success_products, :pending_products, :failed_products,
  :total_users, :completed_users, :remaining_users, :failed_users,
  :normal, :move, :one, :batch, :auto, :manual,
  :unique_content_count, :embedding_success_count, :pending_embedding_count, :last_index_id, :last_sync_time
)
ON DUPLICATE KEY UPDATE
  total_images = GREATEST(0, total_images + VALUES(total_images)),
  success_images = GREATEST(0, success_images + VALUES(success_images)),
  pending_images = GREATEST(0, pending_images + VALUES(pending_images)),
  failed_images = GREATEST(0, failed_images + VALUES(failed_images)),
  image_search_products = GREATEST(0, image_search_products + VALUES(image_search_products)),
  success_products = GREATEST(0, success_products + VALUES(success_products)),
  pending_products = GREATEST(0, pending_products + VALUES(pending_products)),
  failed_products = GREATEST(0, failed_products + VALUES(failed_products)),
  total_users = GREATEST(0, total_users + VALUES(total_users)),
  completed_users = GREATEST(0, completed_users + VALUES(completed_users)),
  remaining_users = GREATEST(0, remaining_users + VALUES(remaining_users)),
  failed_users = GREATEST(0, failed_users + VALUES(failed_users)),
  normal_images = GREATEST(0, normal_images + VALUES(normal_images)),
  move_images = GREATEST(0, move_images + VALUES(move_images)),
  one_click_transfer_images = GREATEST(0, one_click_transfer_images + VALUES(one_click_transfer_images)),
  batch_transfer_images = GREATEST(0, batch_transfer_images + VALUES(batch_transfer_images)),
  auto_transfer_images = GREATEST(0, auto_transfer_images + VALUES(auto_transfer_images)),
  manual_publish_images = GREATEST(0, manual_publish_images + VALUES(manual_publish_images)),
  unique_content_count = GREATEST(0, unique_content_count + VALUES(unique_content_count)),
  embedding_success_count = GREATEST(0, embedding_success_count + VALUES(embedding_success_count)),
  pending_embedding_count = GREATEST(0, pending_embedding_count + VALUES(pending_embedding_count)),
  last_index_id = GREATEST(last_index_id, VALUES(last_index_id)),
  last_sync_time = GREATEST(COALESCE(last_sync_time, '1970-01-01'), COALESCE(VALUES(last_sync_time), '1970-01-01'))
"""
            ),
            {"job_name": self._job_name, **image_delta, **group_delta, "last_index_id": last_index_id, "last_sync_time": last_sync_time},
        )

    def _store_projections(self, conn: Any, changes: List[Tuple[int, Optional[Dict[str, Any]], Optional[Dict[str, Any]]]]) -> None:
        deleted = [
            {"job_name": self._job_name, "index_id": index_id}
            for index_id, _old, new in changes
            if new is None
        ]
        if deleted:
            conn.execute(
                text("DELETE FROM image_search_stats_index_projection WHERE job_name = :job_name AND index_id = :index_id"),
                deleted,
            )
        upserts = [
            {"job_name": self._job_name, "index_id": index_id, **new}
            for index_id, _old, new in changes
            if new is not None
        ]
        if upserts:
            conn.execute(
                text(
                    """
INSERT INTO image_search_stats_index_projection(
  job_name, index_id, product_id, owner_user_id, bucket_hour, source_type, sync_status,
  content_sha256, embedding_id, embedding_status, sync_time
) VALUES(
  :job_name, :index_id, :product_id, :owner_user_id, :bucket_hour, :source_type, :sync_status,
  UNHEX(:content_sha256), :embedding_id, :embedding_status, :sync_time
)
ON DUPLICATE KEY UPDATE
  product_id = VALUES(product_id), owner_user_id = VALUES(owner_user_id),
  bucket_hour = VALUES(bucket_hour),
  source_type = VALUES(source_type), sync_status = VALUES(sync_status),
  content_sha256 = VALUES(content_sha256), embedding_id = VALUES(embedding_id),
  embedding_status = VALUES(embedding_status), sync_time = VALUES(sync_time)
"""
                ),
                upserts,
            )

    def _load_status_rows(self, conn: Any, table: str, key_name: str, keys: List[Any]) -> Dict[Any, Dict[str, int]]:
        if not keys:
            return {}
        placeholders, params = self._in_params(keys, "key")
        params["job_name"] = self._job_name
        return {
            row[key_name]: dict(row)
            for row in conn.execute(
                text(
                    f"SELECT {key_name}, total_images, pending_images, failed_images FROM {table} WHERE job_name = :job_name AND {key_name} IN ({placeholders})"
                ),
                params,
            ).mappings().all()
        }

    def _load_ref_rows(self, conn: Any, table: str, key_name: str, keys: List[Any]) -> Dict[Any, Dict[str, int]]:
        if not keys:
            return {}
        placeholders, params = self._in_params(keys, "key")
        params["job_name"] = self._job_name
        columns = "reference_count, pending_reference_count" if table.endswith("content_rollup") else "reference_count"
        return {
            row[key_name]: dict(row)
            for row in conn.execute(
                text(f"SELECT {key_name}, {columns} FROM {table} WHERE job_name = :job_name AND {key_name} IN ({placeholders})"),
                params,
            ).mappings().all()
        }

    @staticmethod
    def _state_flags(row: Optional[Dict[str, Any]], entity: str) -> Dict[str, int]:
        total = int((row or {}).get("total_images") or 0)
        pending = int((row or {}).get("pending_images") or 0)
        failed = int((row or {}).get("failed_images") or 0)
        if entity == "product":
            return {"image_search_products": int(total > 0), "success_products": int(total > 0 and pending == 0 and failed == 0), "pending_products": int(pending > 0), "failed_products": int(failed > 0)}
        return {"total_users": int(total > 0), "completed_users": int(total > 0 and pending == 0), "remaining_users": int(pending > 0), "failed_users": int(failed > 0)}

    def _snapshot_group_delta(self, product_before: Dict[Any, Any], product_after: Dict[Any, Any], user_before: Dict[Any, Any], user_after: Dict[Any, Any]) -> Dict[str, int]:
        result = {"image_search_products": 0, "success_products": 0, "pending_products": 0, "failed_products": 0, "total_users": 0, "completed_users": 0, "remaining_users": 0, "failed_users": 0}
        for key in set(product_before) | set(product_after):
            before = self._state_flags(product_before.get(key), "product")
            after = self._state_flags(product_after.get(key), "product")
            for name in before:
                result[name] += after[name] - before[name]
        for key in set(user_before) | set(user_after):
            before = self._state_flags(user_before.get(key), "user")
            after = self._state_flags(user_after.get(key), "user")
            for name in before:
                result[name] += after[name] - before[name]
        return result

    @staticmethod
    def _presence_delta(before: Dict[Any, Any], after: Dict[Any, Any], column: str) -> int:
        result = 0
        for key in set(before) | set(after):
            result += int(int((after.get(key) or {}).get(column) or 0) > 0) - int(int((before.get(key) or {}).get(column) or 0) > 0)
        return result

    @staticmethod
    def _in_params(values: Iterable[Any], prefix: str) -> Tuple[str, Dict[str, Any]]:
        params = {f"{prefix}_{index}": value for index, value in enumerate(values)}
        return ",".join(f":{name}" for name in params), params

    @staticmethod
    def _page(records: List[Dict[str, Any]], total: int, page: int, size: int, exact: bool) -> Dict[str, Any]:
        return {"records": records, "items": records, "total": total, "page": page, "size": size, "pages": (total + size - 1) // size, "totalExact": exact}
