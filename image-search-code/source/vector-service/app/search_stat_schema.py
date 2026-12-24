from __future__ import annotations

from typing import Any, Dict


SEARCH_STAT_MAPPING: Dict[str, Any] = {
    "settings": {
        "number_of_shards": 1,
        "number_of_replicas": 0,
        "refresh_interval": "5s",
    },
    "mappings": {
        "dynamic": "strict",
        "properties": {
            "doc_kind": {"type": "keyword"},
            "index_id": {"type": "long"},
            "product_id": {"type": "long"},
            "doc_id": {"type": "long"},
            "owner_user_id": {"type": "long"},
            "source_type": {"type": "byte"},
            "role": {"type": "byte"},
            "sort_num": {"type": "integer"},
            "product_deleted": {"type": "byte"},
            "doc_deleted": {"type": "byte"},
            "is_video": {"type": "byte"},
            "storage_type": {"type": "byte"},
            "ext": {"type": "keyword", "ignore_above": 32},
            "original_name": {
                "type": "text",
                "fields": {"keyword": {"type": "keyword", "ignore_above": 512}},
            },
            "mime_type": {"type": "keyword", "ignore_above": 128},
            "local_key": {"type": "keyword", "index": False, "doc_values": False},
            "cos_key": {"type": "keyword", "index": False, "doc_values": False},
            "oss_key": {"type": "keyword", "index": False, "doc_values": False},
            "content_sha256": {"type": "keyword", "ignore_above": 64},
            "embedding_id": {"type": "long"},
            "embedding_status": {"type": "byte"},
            "sync_status": {"type": "byte"},
            "qdrant_point_id": {"type": "keyword", "ignore_above": 128},
            "index_update_time": {"type": "date"},
            "product_update_time": {"type": "date"},
            "doc_update_time": {"type": "date"},
            "sync_time": {"type": "date"},
            "last_attempt_time": {"type": "date"},
            "update_time": {"type": "date"},
            "error_type": {"type": "keyword", "ignore_above": 128},
            "error_message": {"type": "keyword", "index": False, "doc_values": False},
            # Reconciliation summaries live in the same search-owned index.
            "summary_scope": {"type": "keyword"},
            "total_images": {"type": "long"},
            "success_images": {"type": "long"},
            "pending_images": {"type": "long"},
            "failed_images": {"type": "long"},
            "image_search_products": {"type": "long"},
            "success_products": {"type": "long"},
            "pending_products": {"type": "long"},
            "failed_products": {"type": "long"},
            "normal_images": {"type": "long"},
            "move_images": {"type": "long"},
            "one_click_transfer_images": {"type": "long"},
            "batch_transfer_images": {"type": "long"},
            "auto_transfer_images": {"type": "long"},
            "manual_publish_images": {"type": "long"},
            "total_users": {"type": "long"},
            "configured_users": {"type": "long"},
            "scanned_products": {"type": "long"},
            "last_product_id": {"type": "long"},
            "max_product_id": {"type": "long"},
            "indexed_associations": {"type": "long"},
            "reconcile_complete": {"type": "boolean"},
            "projection_complete": {"type": "boolean"},
            # Optional one-time aggregation snapshot used by the total-range
            # overview.  The fast path is enabled only when overview_complete
            # is true, so partially populated summaries cannot hide detail data.
            "overview_complete": {"type": "boolean"},
            "unique_content_count": {"type": "long"},
            "content_reference_count": {"type": "long"},
            "embedding_success_count": {"type": "long"},
            "pending_embedding_count": {"type": "long"},
            "last_index_id": {"type": "long"},
            "last_sync_time": {"type": "date"},
            "reconciled_at": {"type": "date"},
            # Lightweight runtime progress is updated by the Worker and read
            # by the API from ES.  Management requests never query MySQL.
            "runtime_scope": {"type": "keyword"},
            "qdrant_vector_count": {"type": "long"},
            "qdrant_valid_vector_count": {"type": "long"},
            "historical_enabled": {"type": "boolean"},
            "historical_source_max_index_id": {"type": "long"},
            "historical_min_index_id": {"type": "long"},
            "historical_source_index_count": {"type": "long"},
            "historical_current_index_id": {"type": "long"},
            "historical_scanned_index_count": {"type": "long"},
            "historical_progress_percent": {"type": "double"},
            "historical_completed": {"type": "boolean"},
            "historical_state_update_time": {"type": "date"},
            "historical_active_task_count": {"type": "long"},
            "worker_last_success_time": {"type": "date"},
            "runtime_update_time": {"type": "date"},
            # Per-node Worker runtime documents provide observable throughput
            # without attributing shared-queue deltas by guesswork.
            "worker_node_id": {"type": "keyword", "ignore_above": 128},
            "worker_node_ip": {"type": "keyword", "ignore_above": 64},
            "worker_role": {"type": "keyword", "ignore_above": 32},
            "worker_instance_id": {"type": "keyword", "ignore_above": 64},
            "worker_started_time": {"type": "date"},
            "worker_last_heartbeat_time": {"type": "date"},
            "worker_uptime_seconds": {"type": "long"},
            "worker_processed_total": {"type": "long"},
            "worker_advanced_total": {"type": "long"},
            "worker_vector_completed_total": {"type": "long"},
            "worker_failure_total": {"type": "long"},
            "worker_loop_error_total": {"type": "long"},
            "worker_deferred_lease_total": {"type": "long"},
            "worker_failure_download_total": {"type": "long"},
            "worker_failure_decode_total": {"type": "long"},
            # HTTP 200 但响应体不是图片（CDN 反爬页伪装 200）的独立计数：
            # 与 decode/download 分开，才能一眼看出"是被反爬了"而不是"图片坏了"。
            "worker_failure_not_image_total": {"type": "long"},
            "worker_failure_embedding_total": {"type": "long"},
            "worker_failure_qdrant_total": {"type": "long"},
            "worker_failure_mysql_finalize_total": {"type": "long"},
            "worker_failure_lease_total": {"type": "long"},
            "worker_failure_other_total": {"type": "long"},
            "worker_download_p95_ms": {"type": "double"},
            "worker_decode_p95_ms": {"type": "double"},
            "worker_embedding_p95_ms": {"type": "double"},
            "worker_qdrant_p95_ms": {"type": "double"},
            "worker_mysql_finalize_p95_ms": {"type": "double"},
            "worker_processed_per_hour": {"type": "double"},
            "worker_vectors_per_hour": {"type": "double"},
            # 「任务/小时」「唯一向量/小时」的速率口径来源（2026-09-24 修）：
            # 这两个字段现在是**滚动 60 分钟窗口**，不再是"生命周期均值"。
            # rate_window_mode 取值：rolling_60m（正常）/ lifetime_average（小时统计被关掉时的回退）。
            # rate_window_seconds = min(3600, uptime)：窗口实际覆盖时长，实例刚启动时 < 3600，
            # 页面口径应标注"数据从实例启动开始累计"。
            # mapping 为 dynamic: strict，新增字段必须同时登记在这里，否则 worker 运行时
            # 文档会被 ES 拒绝写入（整个心跳文档丢失，节点被判离线）。
            "worker_rate_window_mode": {"type": "keyword", "ignore_above": 32},
            "worker_rate_window_seconds": {"type": "long"},
            "worker_processed_window_total": {"type": "long"},
            "worker_vector_completed_window_total": {"type": "long"},
            "worker_sync_batch_size": {"type": "integer"},
            "worker_sync_interval_seconds": {"type": "integer"},
            "worker_image_download_concurrency": {"type": "integer"},
            "worker_embedding_batch_size": {"type": "integer"},
            "worker_images_per_second": {"type": "double"},
            # 解析后的认领批次（限速 × SYNC_TASK_CLAIM_SECONDS 推导，见 app/sync_tuning.py）：
            # 运维核对"加机器/调限速后是否真的生效"用得到。mapping 为 dynamic: strict，
            # 新增字段必须同时登记在这里，否则 worker 运行时文档会被 ES 拒绝写入。
            "worker_sync_task_claim_batch_size": {"type": "integer"},
            "worker_sync_task_claim_seconds": {"type": "double"},
            # 认领顺序（SYNC_CLAIM_ORDER）与取图/推理流水线重叠（SYNC_PIPELINE_*）的
            # 生效证据：改完 env 后可直接查 search_stat 的 worker 运行时文档核对，
            # 不用登机器看日志。同样受 dynamic: strict 约束，必须登记在这里。
            "worker_sync_claim_order": {"type": "keyword", "ignore_above": 16},
            "worker_pipeline_overlap_enabled": {"type": "boolean"},
            "worker_pipeline_prefetch_depth": {"type": "integer"},
            "worker_pipeline_download_workers": {"type": "integer"},
            # 每轮预算拆分（2026-09-30）的生效证据：播种上限与两个辅助任务的限频秒数。
            # 同样受 dynamic: strict 约束 —— 不登记这里的字段会让整个心跳文档被 ES 拒绝，
            # 节点因此被判离线（这正是下面 worker_paused 注释里踩过的坑）。
            "worker_sync_seed_batch_size": {"type": "integer"},
            "worker_retry_failed_interval_seconds": {"type": "double"},
            "worker_stats_rollup_backfill_interval_seconds": {"type": "double"},
            # 主动暂停（SYNC_WORKER_PAUSED=true）标记：管理端据此把节点显示为
            # "已暂停"，而不是把它算成"心跳超时"。mapping 为 dynamic: strict，
            # 新增字段必须登记在这里，否则暂停节点的心跳文档会被 ES 拒绝写入
            # （那就正好把"暂停"变成了真的"没有心跳"）。
            "worker_paused": {"type": "boolean"},
            # 下载前去重（2026-10-03「改动②」）的生效证据：命中同 doc_id 兄弟节点的
            # 已入库 content_sha256 而**免下载**的行数，与因 guard（doc/product 更新
            # 时间不一致）主动放弃复用的行数。reused_rows 持续为 0 说明没命中或
            # 开关被 SYNC_ALLOW_SIBLING_HASH_REUSE=false 关掉，不用登机器看日志。
            "worker_sibling_hash_reuse_enabled": {"type": "boolean"},
            "worker_sibling_hash_reused_rows": {"type": "long"},
            "worker_sibling_hash_guard_missed_rows": {"type": "long"},
            # Compact, idempotent per-instance hourly counters.  A Worker
            # overwrites the same node/instance/hour document on every
            # heartbeat; API aggregation sums restarts within the same hour.
            "worker_hour_bucket": {"type": "date"},
            "worker_hour_processed_count": {"type": "long"},
            "worker_hour_advanced_count": {"type": "long"},
            "worker_hour_vector_completed_count": {"type": "long"},
            "worker_hour_failure_count": {"type": "long"},
            "worker_hour_loop_error_count": {"type": "long"},
            "worker_hour_updated_time": {"type": "date"},
        },
    },
}


WORKER_RUNTIME_MAPPING_PROPERTIES: Dict[str, Any] = {
    key: value
    for key, value in SEARCH_STAT_MAPPING["mappings"]["properties"].items()
    if key.startswith("worker_")
}


def association_id(index_id: int) -> str:
    return f"association:{int(index_id)}"


def global_summary_id() -> str:
    return "summary:global"


def user_summary_id(owner_user_id: int) -> str:
    return f"summary:user:{int(owner_user_id)}"


def runtime_progress_id() -> str:
    return "runtime:progress"


def runtime_worker_id(worker_node_id: str) -> str:
    import hashlib

    digest = hashlib.sha256(worker_node_id.encode("utf-8")).hexdigest()[:32]
    return f"runtime:worker:{digest}"


def runtime_worker_hour_id(
    worker_node_id: str,
    worker_instance_id: str,
    bucket_hour: str,
) -> str:
    import hashlib

    identity = f"{worker_node_id}\0{worker_instance_id}\0{bucket_hour}"
    digest = hashlib.sha256(identity.encode("utf-8")).hexdigest()[:40]
    return f"runtime:worker-hour:{digest}"
