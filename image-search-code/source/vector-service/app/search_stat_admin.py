from __future__ import annotations

import json
from collections import defaultdict
from datetime import date, datetime
from typing import Any, Dict, Iterable, Mapping, Optional

import httpx

from app.search_stat_schema import (
    SEARCH_STAT_MAPPING,
    association_id,
    global_summary_id,
    runtime_progress_id,
    runtime_worker_hour_id,
    runtime_worker_id,
    user_summary_id,
)


class SearchStatIndexAdmin:
    """Narrow index writer for the search-owned statistics index family."""

    DATE_FIELDS = {
        "index_update_time",
        "product_update_time",
        "doc_update_time",
        "sync_time",
        "last_attempt_time",
        "update_time",
        "reconciled_at",
        "historical_state_update_time",
        "worker_last_success_time",
        "worker_started_time",
        "worker_last_heartbeat_time",
        "worker_hour_bucket",
        "worker_hour_updated_time",
        "runtime_update_time",
    }

    def __init__(
        self,
        base_url: str,
        username: str,
        password: str,
        verify: bool | str = True,
        timeout: float = 30.0,
        client: Optional[httpx.Client] = None,
    ) -> None:
        self._base_url = base_url.rstrip("/")
        self._client = client or httpx.Client(
            auth=(username, password),
            verify=verify,
            timeout=httpx.Timeout(timeout),
        )

    def close(self) -> None:
        self._client.close()

    def ensure_index(self, index_name: str) -> bool:
        safe_index = self._safe_index(index_name)
        response = self._client.head(f"{self._base_url}/{safe_index}")
        if response.status_code == 200:
            mapping = self._client.put(
                f"{self._base_url}/{safe_index}/_mapping",
                # Existing search_stat indices use dynamic=strict.  Updating
                # only worker fields leaves newly-added summary counters (for
                # example source_type=5/manual_publish_images) unmapped and
                # makes Elasticsearch reject the entire summary document.
                json={"properties": SEARCH_STAT_MAPPING["mappings"]["properties"]},
            )
            mapping.raise_for_status()
            return False
        if response.status_code != 404:
            response.raise_for_status()
        created = self._client.put(
            f"{self._base_url}/{safe_index}", json=SEARCH_STAT_MAPPING
        )
        created.raise_for_status()
        return True

    def publish_reconcile_summary(
        self,
        index_name: str,
        summary: Mapping[str, Any],
    ) -> int:
        safe_index = self._safe_index(index_name)
        reconciled_at = datetime.now().isoformat()
        users = list(summary.get("users") or [])
        documents = [
            (
                global_summary_id(),
                {
                    "doc_kind": "summary",
                    "summary_scope": "global",
                    "total_images": int(summary.get("total_images") or 0),
                    "success_images": int(summary.get("success_images") or 0),
                    "pending_images": int(summary.get("pending_images") or 0),
                    "failed_images": int(summary.get("failed_images") or 0),
                    "image_search_products": int(summary.get("image_search_products") or 0),
                    "success_products": int(summary.get("success_products") or 0),
                    "pending_products": int(summary.get("pending_products") or 0),
                    "failed_products": int(summary.get("failed_products") or 0),
                    "normal_images": int(summary.get("normal_images") or 0),
                    "move_images": int(summary.get("move_images") or 0),
                    "one_click_transfer_images": int(summary.get("one_click_transfer_images") or 0),
                    "batch_transfer_images": int(summary.get("batch_transfer_images") or 0),
                    "auto_transfer_images": int(summary.get("auto_transfer_images") or 0),
                    "manual_publish_images": int(summary.get("manual_publish_images") or 0),
                    "total_users": int(summary.get("total_users") or 0),
                    "configured_users": int(summary.get("configured_users") or 0),
                    "indexed_associations": int(summary.get("indexed_associations") or 0),
                    "reconcile_complete": bool(summary.get("complete")),
                    "projection_complete": bool(summary.get("projection_complete")),
                    "reconciled_at": reconciled_at,
                },
            )
        ]
        global_document = documents[0][1]
        if bool(summary.get("overview_complete")):
            global_document.update({
                "overview_complete": True,
                "unique_content_count": int(summary.get("unique_content_count") or 0),
                "content_reference_count": int(summary.get("content_reference_count") or 0),
                "embedding_success_count": int(summary.get("embedding_success_count") or 0),
                "pending_embedding_count": int(summary.get("pending_embedding_count") or 0),
                "last_index_id": int(summary.get("last_index_id") or 0),
            })
            if summary.get("last_sync_time"):
                global_document["last_sync_time"] = summary["last_sync_time"]
        for user in users:
            owner_user_id = int(user["owner_user_id"])
            documents.append(
                (
                    user_summary_id(owner_user_id),
                    {
                        "doc_kind": "summary",
                        "summary_scope": "user",
                        "owner_user_id": owner_user_id,
                        "total_images": int(user.get("total_images") or 0),
                        "success_images": int(user.get("success_images") or 0),
                        "pending_images": int(user.get("pending_images") or 0),
                        "failed_images": int(user.get("failed_images") or 0),
                        "image_search_products": int(user.get("image_search_products") or 0),
                        "success_products": int(user.get("success_products") or 0),
                        "pending_products": int(user.get("pending_products") or 0),
                        "failed_products": int(user.get("failed_products") or 0),
                        "normal_images": int(user.get("normal_images") or 0),
                        "move_images": int(user.get("move_images") or 0),
                        "one_click_transfer_images": int(user.get("one_click_transfer_images") or 0),
                        "batch_transfer_images": int(user.get("batch_transfer_images") or 0),
                        "auto_transfer_images": int(user.get("auto_transfer_images") or 0),
                        "manual_publish_images": int(user.get("manual_publish_images") or 0),
                        "scanned_products": int(user.get("scanned_products") or 0),
                        "last_product_id": int(user.get("last_product_id") or 0),
                        "max_product_id": int(user.get("max_product_id") or 0),
                        "indexed_associations": int(user.get("indexed_associations") or 0),
                        "reconcile_complete": bool(user.get("complete")),
                        "projection_complete": bool(user.get("projection_complete")),
                        "reconciled_at": reconciled_at,
                    },
                )
            )
        return self._bulk_index(safe_index, documents)

    def publish_runtime_progress(
        self,
        index_name: str,
        *,
        historical: Mapping[str, Any],
        qdrant_vector_count: int,
        qdrant_valid_vector_count: int,
        historical_enabled: bool,
        worker_last_success_time: Any,
        worker: Optional[Mapping[str, Any]] = None,
        worker_hours: Optional[Iterable[Mapping[str, Any]]] = None,
    ) -> int:
        safe_index = self._safe_index(index_name)
        document = {
            "doc_kind": "runtime",
            "runtime_scope": "progress",
            "qdrant_vector_count": max(0, int(qdrant_vector_count)),
            "qdrant_valid_vector_count": max(0, int(qdrant_valid_vector_count)),
            "historical_enabled": bool(historical_enabled),
            "historical_source_max_index_id": int(historical.get("sourceMaxIndexId") or 0),
            "historical_min_index_id": int(historical.get("minIndexId") or 0),
            "historical_source_index_count": int(historical.get("sourceIndexCount") or 0),
            "historical_current_index_id": int(historical.get("currentIndexId") or 0),
            "historical_scanned_index_count": int(historical.get("scannedIndexCount") or 0),
            "historical_progress_percent": float(historical.get("progressPercent") or 0),
            "historical_completed": bool(historical.get("completed")),
            "historical_state_update_time": self._json_value(
                "historical_state_update_time", historical.get("stateUpdateTime")
            ),
            "worker_last_success_time": self._json_value(
                "worker_last_success_time", worker_last_success_time
            ),
            "historical_active_task_count": int(historical.get("activeTaskCount") or 0),
            "runtime_update_time": datetime.now().isoformat(),
        }
        documents = [(runtime_progress_id(), document)]
        if worker and str(worker.get("worker_node_id") or "").strip():
            worker_document = {
                key: self._json_value(key, value)
                for key, value in worker.items()
            }
            worker_document["doc_kind"] = "runtime"
            worker_document["runtime_scope"] = "worker"
            worker_document["runtime_update_time"] = datetime.now().isoformat()
            worker_node_id = str(worker_document["worker_node_id"])
            documents.append((runtime_worker_id(worker_node_id), worker_document))
        for worker_hour in worker_hours or []:
            worker_node_id = str(worker_hour.get("worker_node_id") or "").strip()
            worker_instance_id = str(worker_hour.get("worker_instance_id") or "").strip()
            bucket_hour = self._json_value(
                "worker_hour_bucket", worker_hour.get("worker_hour_bucket")
            )
            if not worker_node_id or not worker_instance_id or not bucket_hour:
                continue
            hour_document = {
                key: self._json_value(key, value)
                for key, value in worker_hour.items()
            }
            hour_document["doc_kind"] = "runtime"
            hour_document["runtime_scope"] = "worker_hour"
            hour_document["worker_hour_bucket"] = bucket_hour
            hour_document["worker_hour_updated_time"] = datetime.now().isoformat()
            documents.append((
                runtime_worker_hour_id(
                    worker_node_id,
                    worker_instance_id,
                    str(bucket_hour),
                ),
                hour_document,
            ))
        return self._bulk_index(safe_index, documents, refresh=False)

    def publish_worker_runtime(
        self,
        index_name: str,
        worker: Mapping[str, Any],
    ) -> int:
        """Publish only one worker's live runtime document.

        This deliberately avoids the progress snapshot, MySQL backfill queries,
        Qdrant counts and hourly history.  The worker heartbeat thread calls this
        narrow write so those heavier dependencies cannot delay liveness updates.
        """
        worker_node_id = str(worker.get("worker_node_id") or "").strip()
        if not worker_node_id:
            return 0
        safe_index = self._safe_index(index_name)
        document = {
            key: self._json_value(key, value)
            for key, value in worker.items()
        }
        document["doc_kind"] = "runtime"
        document["runtime_scope"] = "worker"
        document["runtime_update_time"] = datetime.now().isoformat()
        return self._bulk_index(
            safe_index,
            [(runtime_worker_id(worker_node_id), document)],
            refresh=False,
        )

    def index_associations(
        self,
        index_name: str,
        rows: Iterable[Mapping[str, Any]],
    ) -> int:
        safe_index = self._safe_index(index_name)
        documents = []
        for row in rows:
            index_id = int(row["index_id"])
            document = {
                key: self._json_value(key, value)
                for key, value in row.items()
            }
            document["doc_kind"] = "association"
            documents.append((association_id(index_id), document))
        return self._bulk_index(safe_index, documents, refresh=False)

    def sync_completed_associations(
        self,
        index_name: str,
        rows: Iterable[Mapping[str, Any]],
        *,
        synced_at: Any,
    ) -> Dict[str, int]:
        """Upsert completed image associations and advance fast summaries.

        Existing association documents are read before the write so a retried
        Worker batch does not increment summary counters twice.  The operation
        intentionally touches only the search-owned index family.
        """
        safe_index = self._safe_index(index_name)
        serialized_rows = []
        for row in rows:
            document = {
                key: self._json_value(key, value)
                for key, value in row.items()
                if value is not None
            }
            document["doc_kind"] = "association"
            document["sync_status"] = 1
            document["embedding_status"] = 1
            document["sync_time"] = self._json_value("sync_time", synced_at)
            document["last_attempt_time"] = self._json_value(
                "last_attempt_time", synced_at
            )
            document["error_type"] = None
            document["error_message"] = None
            serialized_rows.append(document)
        if not serialized_rows:
            return {"updated": 0, "transitions": 0, "new_associations": 0}

        document_ids = [
            association_id(int(document["index_id"]))
            for document in serialized_rows
        ]
        current_response = self._client.post(
            f"{self._base_url}/{safe_index}/_mget",
            json={"ids": document_ids},
        )
        current_response.raise_for_status()
        current_by_id = {
            str(item.get("_id")): item
            for item in current_response.json().get("docs", [])
        }

        lines = []
        global_delta = defaultdict(int)
        user_deltas: Dict[int, Dict[str, int]] = defaultdict(
            lambda: defaultdict(int)
        )
        transitions = 0
        new_associations = 0
        for document_id, document in zip(document_ids, serialized_rows):
            current = current_by_id.get(document_id) or {}
            found = bool(current.get("found"))
            source = current.get("_source") or {}
            previous_status = int(source.get("sync_status") or 0) if found else None
            owner_user_id = int(
                document.get("owner_user_id")
                if document.get("owner_user_id") is not None
                else source.get("owner_user_id")
            )
            if previous_status != 1:
                transitions += 1
                global_delta["success_images"] += 1
                user_deltas[owner_user_id]["success_images"] += 1
                if previous_status is None:
                    new_associations += 1
                    global_delta["total_images"] += 1
                    global_delta["indexed_associations"] += 1
                    user_deltas[owner_user_id]["total_images"] += 1
                    user_deltas[owner_user_id]["indexed_associations"] += 1
                    source_type = int(document.get("source_type", 9) or 0)
                    source_field = {
                        0: "normal_images",
                        1: "move_images",
                        2: "one_click_transfer_images",
                        3: "batch_transfer_images",
                        4: "auto_transfer_images",
                        5: "manual_publish_images",
                    }.get(source_type)
                    if source_field:
                        global_delta[source_field] += 1
                        user_deltas[owner_user_id][source_field] += 1
                elif previous_status == 2:
                    global_delta["failed_images"] -= 1
                    user_deltas[owner_user_id]["failed_images"] -= 1
                else:
                    global_delta["pending_images"] -= 1
                    user_deltas[owner_user_id]["pending_images"] -= 1

            lines.append(json.dumps({
                "update": {"_index": safe_index, "_id": document_id}
            }))
            lines.append(json.dumps({
                "doc": document,
                "doc_as_upsert": True,
            }, ensure_ascii=False, default=str))

        self._post_bulk(lines, refresh=False)
        if transitions:
            self._apply_summary_image_deltas(
                safe_index,
                global_delta,
                user_deltas,
                synced_at=self._json_value("last_sync_time", synced_at),
            )
        return {
            "updated": len(serialized_rows),
            "transitions": transitions,
            "new_associations": new_associations,
        }

    def _apply_summary_image_deltas(
        self,
        index_name: str,
        global_delta: Mapping[str, int],
        user_deltas: Mapping[int, Mapping[str, int]],
        *,
        synced_at: Any,
    ) -> None:
        script = """
for (entry in params.delta.entrySet()) {
  def oldValue = ctx._source.containsKey(entry.getKey()) ? ctx._source[entry.getKey()] : 0;
  def nextValue = oldValue + entry.getValue();
  ctx._source[entry.getKey()] = nextValue < 0 ? 0 : nextValue;
}
ctx._source.last_sync_time = params.synced_at;
if (params.invalidate_overview) {
  ctx._source.overview_complete = false;
}
""".strip()
        operations = []

        def append_summary(
            document_id: str,
            scope: str,
            delta: Mapping[str, int],
            owner_user_id: Optional[int] = None,
        ) -> None:
            upsert = {
                "doc_kind": "summary",
                "summary_scope": scope,
                "total_images": 0,
                "success_images": 0,
                "pending_images": 0,
                "failed_images": 0,
                "indexed_associations": 0,
                "last_sync_time": synced_at,
            }
            if owner_user_id is not None:
                upsert["owner_user_id"] = int(owner_user_id)
            operations.append(json.dumps({
                "update": {"_index": index_name, "_id": document_id}
            }))
            operations.append(json.dumps({
                "script": {
                    "lang": "painless",
                    "source": script,
                    "params": {
                        "delta": {key: int(value) for key, value in delta.items()},
                        "synced_at": synced_at,
                        "invalidate_overview": bool(global_delta.get("total_images")),
                    },
                },
                "upsert": upsert,
            }, ensure_ascii=False, default=str))

        append_summary(global_summary_id(), "global", global_delta)
        for owner_user_id, delta in user_deltas.items():
            append_summary(
                user_summary_id(owner_user_id),
                "user",
                delta,
                owner_user_id=owner_user_id,
            )
        self._post_bulk(operations, refresh=False)

    @staticmethod
    def _json_value(key: str, value: Any) -> Any:
        if isinstance(value, (date, datetime)):
            return value.isoformat()
        if key in SearchStatIndexAdmin.DATE_FIELDS and isinstance(value, str):
            try:
                return datetime.fromisoformat(value.strip()).isoformat()
            except ValueError:
                return value
        return value

    def switch_alias(self, alias: str, index_name: str) -> None:
        safe_alias = self._safe_index(alias)
        safe_index = self._safe_index(index_name)
        response = self._client.get(f"{self._base_url}/_alias/{safe_alias}")
        existing = []
        if response.status_code == 200:
            existing = [self._safe_index(value) for value in response.json().keys()]
        elif response.status_code != 404:
            response.raise_for_status()
        actions = [
            {"remove": {"index": value, "alias": safe_alias}}
            for value in existing
            if value != safe_index
        ]
        actions.append({"add": {"index": safe_index, "alias": safe_alias}})
        updated = self._client.post(
            f"{self._base_url}/_aliases", json={"actions": actions}
        )
        updated.raise_for_status()

    def _bulk_index(
        self,
        index_name: str,
        documents: Iterable[tuple[str, Mapping[str, Any]]],
        refresh: bool = True,
    ) -> int:
        lines = []
        count = 0
        for document_id, document in documents:
            lines.append(json.dumps({"index": {"_index": index_name, "_id": document_id}}))
            lines.append(json.dumps(dict(document), ensure_ascii=False, default=str))
            count += 1
        if not lines:
            return 0
        self._post_bulk(lines, refresh=refresh)
        return count

    def _post_bulk(self, lines: Iterable[str], *, refresh: bool) -> None:
        serialized = list(lines)
        if not serialized:
            return
        response = self._client.post(
            f"{self._base_url}/_bulk?refresh={'wait_for' if refresh else 'false'}",
            content="\n".join(serialized) + "\n",
            headers={"Content-Type": "application/x-ndjson"},
        )
        response.raise_for_status()
        payload = response.json()
        if payload.get("errors"):
            failures = [
                item
                for item in payload.get("items", [])
                if int(item.get("index", {}).get("status") or 500) >= 300
            ]
            raise RuntimeError(f"Elasticsearch bulk failed: {failures[:3]}")

    @staticmethod
    def _safe_index(value: str) -> str:
        candidate = str(value or "").strip()
        if not candidate.startswith("search_stat"):
            raise ValueError("only the search_stat index family can be managed")
        if any(char not in "abcdefghijklmnopqrstuvwxyz0123456789._-" for char in candidate):
            raise ValueError("invalid Elasticsearch index or alias")
        return candidate
