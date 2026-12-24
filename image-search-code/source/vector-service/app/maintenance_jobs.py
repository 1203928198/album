from __future__ import annotations

from typing import Any, Optional

from sqlalchemy.engine import Engine

from app.table_namespace import text


class MaintenanceJobStore:
    _STATUS_NAMES = {0: "queued", 1: "running", 2: "success", 3: "retry", 4: "failed"}

    def __init__(self, engine: Engine):
        self._engine = engine

    @staticmethod
    def _task_key(job_id: str) -> str:
        return f"facts_rebuild:{job_id}"

    def create(self, job_id: str) -> dict[str, Any]:
        task_key = self._task_key(job_id)
        with self._engine.begin() as conn:
            conn.execute(
                text("INSERT INTO image_search_sync_task("
                     "task_key, task_type, status, next_retry_time, last_error) "
                     "VALUES (:task_key, 'facts_rebuild', 0, NOW(), NULL)"),
                {"task_key": task_key},
            )
        return {"jobId": job_id, "status": "queued"}

    def update(self, job_id: str, status: int, error: Optional[str] = None) -> None:
        with self._engine.begin() as conn:
            result = conn.execute(
                text("UPDATE image_search_sync_task "
                     "SET status = :status, last_error = :last_error, "
                     "next_retry_time = NULL, lease_token = NULL, lease_until = NULL, "
                     "update_time = NOW() "
                     "WHERE task_key = :task_key AND task_type = 'facts_rebuild'"),
                {
                    "task_key": self._task_key(job_id),
                    "status": int(status),
                    "last_error": (error or "")[:500] or None,
                },
            )
            if int(result.rowcount or 0) != 1:
                raise RuntimeError("maintenance job row is missing")

    def get(self, job_id: str) -> Optional[dict[str, Any]]:
        with self._engine.begin() as conn:
            row = conn.execute(
                text("SELECT status, last_error, create_time, update_time "
                     "FROM image_search_sync_task "
                     "WHERE task_key = :task_key AND task_type = 'facts_rebuild' "
                     "LIMIT 1"),
                {"task_key": self._task_key(job_id)},
            ).mappings().first()
        if row is None:
            return None
        result: dict[str, Any] = {
            "jobId": job_id,
            "status": self._STATUS_NAMES.get(int(row["status"]), "unknown"),
            "createdAt": row["create_time"].isoformat() if row["create_time"] else None,
            "updatedAt": row["update_time"].isoformat() if row["update_time"] else None,
        }
        if row["last_error"]:
            result["error"] = row["last_error"]
        return result
