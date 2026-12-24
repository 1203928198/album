from __future__ import annotations

import logging
from dataclasses import dataclass
from time import monotonic
from typing import Any

import uvicorn

from app.api import ApiDeps, create_app
from app.embedding import ImageEmbedder
from app.mysql_repo import MySqlRepo
from app.qdrant_repo import QdrantRepo
from app.search_stat_admin import SearchStatIndexAdmin
from app.search_stat_repo import SearchStatRepo
from app.runtime_policy import should_warmup_embedder
from app.runtime_config_overrides import (
    apply_runtime_config_overrides,
    fetch_hot_worker_config,
    start_hot_config_refresher,
)
from app.settings import Settings
from app.sync_worker import SyncWorker


@dataclass
class Runtime:
    mode: str
    settings: Settings
    mysql_repo: Any
    qdrant_repo: Any
    canonical_qdrant_repo: Any
    embedder: Any
    worker: Any
    search_stat_repo: Any
    app: Any


def _configure_logging(level: str) -> None:
    logging.basicConfig(level=getattr(logging, level.upper(), logging.INFO), format="%(asctime)s %(levelname)s %(name)s %(message)s")


def _parse_auto_label_candidates(raw: str) -> list[str]:
    return [item.strip() for item in raw.split(",") if item.strip()]


def canonical_qdrant_options(settings: Settings) -> dict[str, object]:
    """Resolve canonical overrides without mutating the legacy Qdrant config."""
    return {
        "vector_datatype": (
            settings.canonical_vector_datatype or settings.qdrant_vector_datatype
        ),
        "vectors_on_disk": (
            settings.qdrant_vectors_on_disk
            if settings.canonical_vectors_on_disk is None
            else settings.canonical_vectors_on_disk
        ),
        "scalar_quantization_enabled": (
            settings.qdrant_scalar_quantization_enabled
            if settings.canonical_scalar_quantization_enabled is None
            else settings.canonical_scalar_quantization_enabled
        ),
        "scalar_quantization_quantile": (
            settings.qdrant_scalar_quantization_quantile
            if settings.canonical_scalar_quantization_quantile is None
            else settings.canonical_scalar_quantization_quantile
        ),
        "scalar_quantization_always_ram": (
            settings.qdrant_scalar_quantization_always_ram
            if settings.canonical_scalar_quantization_always_ram is None
            else settings.canonical_scalar_quantization_always_ram
        ),
        "float16_scalar_quantization_allowed": (
            settings.canonical_float16_scalar_quantization_allowed
        ),
        "search_hnsw_ef": settings.canonical_search_hnsw_ef,
        "search_quantization_rescore": (
            settings.canonical_search_quantization_rescore
        ),
        "search_quantization_oversampling": (
            settings.canonical_search_quantization_oversampling
        ),
    }


def build_runtime(overrides: dict[str, object] | None = None) -> Runtime:
    settings = Settings(**(overrides or {}))
    # 管理端「同步参数配置」保存的图片大小/限速参数（system_config 分组 16）覆盖 env/默认：
    # 甲方需求「搜图同步向量图片大小优化」的阈值入口在管理端，Python 侧只在**启动时**读一次，
    # 因此保存后需要重建 Worker/API 容器才生效（页面上有"需重建容器生效"标注）。
    # 读失败不阻塞启动（沿用 env/默认），见 app/runtime_config_overrides.py。
    apply_runtime_config_overrides(settings)
    mode = (settings.service_mode or "api").lower()
    if settings.qdrant_read_only and mode == "worker":
        raise RuntimeError("QDRANT_READ_ONLY=true is only supported in API diagnostic mode")
    stats_store = (settings.stats_store or "es").strip().lower()
    if stats_store != "es":
        raise RuntimeError(
            "STATS_STORE must be es; legacy MySQL/shadow management statistics are disabled"
        )

    mysql_repo = MySqlRepo(
        mysql_dsn=settings.mysql_dsn,
        state_table=settings.state_table,
        job_name=settings.state_job_name,
        connect_timeout=settings.mysql_connect_timeout,
        failure_table=settings.failure_table,
        # MySQL remains available for source/task data, but the legacy
        # management-statistics projection must never be maintained again.
        incremental_stats_enabled=False,
        # 播种顺序/批量：SYNC_SEED_ORDER 默认 newest（新数据优先），见
        # app/seed_order_tuning.py。oldest 会重演"新商品排在孤儿历史行后面"的卡点。
        seed_order=settings.sync_seed_order,
        seed_batch=settings.sync_seed_batch,
        # 认领顺序（SYNC_CLAIM_ORDER）：默认 fifo = 先到先得（改动前行为）；
        # newest = 全局新任务优先，见 app/sync_tuning.py。
        claim_order=settings.sync_claim_order,
    )
    qdrant_repo = QdrantRepo(
        url=settings.qdrant_url,
        collection=settings.qdrant_collection,
        vector_size=settings.qdrant_vector_size,
        vector_datatype=settings.qdrant_vector_datatype,
        timeout=settings.qdrant_timeout,
        vectors_on_disk=settings.qdrant_vectors_on_disk,
        scalar_quantization_enabled=settings.qdrant_scalar_quantization_enabled,
        scalar_quantization_quantile=settings.qdrant_scalar_quantization_quantile,
        scalar_quantization_always_ram=settings.qdrant_scalar_quantization_always_ram,
        float16_scalar_quantization_allowed=settings.qdrant_float16_scalar_quantization_allowed,
        search_hnsw_ef=settings.qdrant_search_hnsw_ef,
        search_quantization_rescore=settings.qdrant_search_quantization_rescore,
        search_quantization_oversampling=settings.qdrant_search_quantization_oversampling,
        read_only=settings.qdrant_read_only,
        point_read_retry_attempts=settings.qdrant_point_read_retry_attempts,
        point_read_retry_delay_seconds=settings.qdrant_point_read_retry_delay_seconds,
        search_retry_attempts=settings.qdrant_search_retry_attempts,
        search_retry_delay_seconds=settings.qdrant_search_retry_delay_seconds,
    )
    canonical_qdrant_repo = None
    if settings.canonical_enabled or settings.canonical_dual_write:
        canonical_options = canonical_qdrant_options(settings)
        canonical_qdrant_repo = QdrantRepo(
            url=settings.qdrant_url,
            collection=settings.canonical_collection,
            vector_size=settings.qdrant_vector_size,
            vector_datatype=canonical_options["vector_datatype"],
            timeout=settings.qdrant_timeout,
            vectors_on_disk=canonical_options["vectors_on_disk"],
            scalar_quantization_enabled=canonical_options["scalar_quantization_enabled"],
            scalar_quantization_quantile=canonical_options["scalar_quantization_quantile"],
            scalar_quantization_always_ram=canonical_options["scalar_quantization_always_ram"],
            float16_scalar_quantization_allowed=canonical_options["float16_scalar_quantization_allowed"],
            search_hnsw_ef=canonical_options["search_hnsw_ef"],
            search_quantization_rescore=canonical_options["search_quantization_rescore"],
            search_quantization_oversampling=canonical_options["search_quantization_oversampling"],
            read_only=settings.qdrant_read_only,
            point_read_retry_attempts=settings.qdrant_point_read_retry_attempts,
            point_read_retry_delay_seconds=settings.qdrant_point_read_retry_delay_seconds,
            search_retry_attempts=settings.qdrant_search_retry_attempts,
            search_retry_delay_seconds=settings.qdrant_search_retry_delay_seconds,
        )
    embedder = ImageEmbedder(
        model_name=settings.embedding_model_name,
        device=settings.embedding_device,
        expected_dim=settings.qdrant_vector_size,
        torch_num_threads=settings.embedding_torch_num_threads,
        torch_num_interop_threads=settings.embedding_torch_num_interop_threads,
        max_embed_pixels=settings.image_max_embed_pixels,
    )
    search_stat_repo = None
    search_stat_admin = None
    if mode != "worker":
        verify: bool | str = settings.elasticsearch_verify_tls
        if settings.elasticsearch_ca_certificate_path:
            verify = settings.elasticsearch_ca_certificate_path
        search_stat_repo = SearchStatRepo(
            base_url=settings.elasticsearch_url,
            search_stat_alias=settings.search_stat_alias,
            shop_product_alias=settings.shop_product_alias,
            username=settings.elasticsearch_username,
            password=settings.elasticsearch_password,
            verify=verify,
            timeout=settings.elasticsearch_timeout,
        )
    if mode == "worker":
        verify: bool | str = settings.elasticsearch_verify_tls
        if settings.elasticsearch_ca_certificate_path:
            verify = settings.elasticsearch_ca_certificate_path
        search_stat_admin = SearchStatIndexAdmin(
            base_url=settings.elasticsearch_url,
            username=settings.elasticsearch_username,
            password=settings.elasticsearch_password,
            verify=verify,
            timeout=settings.elasticsearch_timeout,
        )
    worker = SyncWorker(
        mysql_repo=mysql_repo,
        qdrant_repo=qdrant_repo,
        embedder=embedder,
        auto_label_enabled=settings.auto_label_enabled,
        auto_label_candidates=_parse_auto_label_candidates(settings.auto_label_candidates),
        image_base_url=settings.image_base_url,
        image_path_prefix=settings.image_path_prefix,
        connect_timeout=settings.http_connect_timeout,
        read_timeout=settings.http_read_timeout,
        max_retries=settings.http_max_retries,
        image_download_max_bytes=settings.image_download_max_bytes,
        image_download_concurrency=settings.image_download_concurrency,
        image_max_pixels=settings.image_max_pixels,
        image_download_trusted_hosts=settings.image_download_trusted_hosts,
        # 取图请求的浏览器身份（UA + Referer）：CDN 反爬加固，见 app/image_safety.py。
        image_download_user_agent=settings.image_download_user_agent,
        image_download_referer=settings.image_download_referer,
        max_item_failures=settings.sync_max_item_failures,
        embed_batch_size=settings.embedding_batch_size,
        stats_refresh_interval_seconds=settings.stats_refresh_interval_seconds,
        canonical_qdrant_repo=canonical_qdrant_repo,
        canonical_enabled=settings.canonical_enabled or settings.canonical_dual_write,
        canonical_dual_write=settings.canonical_dual_write,
        embedding_model_key=settings.embedding_model_key,
        embedding_model_version=settings.embedding_model_version,
        embedding_preprocess_version=settings.embedding_preprocess_version,
        canonical_pixel_hash_enabled=settings.canonical_pixel_hash_enabled,
        source_sha256_trusted=settings.source_sha256_trusted,
        embedding_claim_lease_seconds=settings.embedding_claim_lease_seconds,
        worker_lease_renew_interval_seconds=settings.worker_lease_renew_interval_seconds,
        sync_task_claim_batch_size=settings.sync_task_claim_batch_size,
        sync_task_claim_seconds=settings.sync_task_claim_seconds,
        sync_task_claim_batch_max=settings.sync_task_claim_batch_max,
        sync_task_max_retries=settings.sync_task_max_retries,
        incremental_fact_batch_size=settings.incremental_fact_batch_size,
        incremental_fact_bootstrap_enabled=settings.incremental_fact_bootstrap_enabled,
        recovery_task_seed_enabled=settings.recovery_task_seed_enabled,
        # 每轮预算拆分（2026-09-30）：播种预算 = SYNC_SEED_BATCH（默认 5000），
        # 辅助任务按时间间隔触发。见 app/sync_worker.py 的 __init__ 注释。
        sync_seed_batch_size=settings.sync_seed_batch,
        retry_failed_interval_seconds=settings.sync_retry_failed_interval_seconds,
        stats_rollup_backfill_interval_seconds=settings.sync_stats_rollup_backfill_interval_seconds,
        # 下载前去重（2026-10-03）：用本行/同 doc 兄弟行自己算出的 content_sha256 在下载前
        # 命中已有向量。见 app/mysql_repo.py 的 sibling_content_hashes。
        allow_sibling_hash_reuse=settings.allow_sibling_hash_reuse,
        schema_auto_create_enabled=settings.schema_auto_create_enabled,
        sync_task_retention_days=settings.sync_task_retention_days,
        sync_task_cleanup_interval_seconds=settings.sync_task_cleanup_interval_seconds,
        sync_task_cleanup_batch_size=settings.sync_task_cleanup_batch_size,
        sync_task_cleanup_max_batches=settings.sync_task_cleanup_max_batches,
        # 取图域名熔断（2026-11-01）：403/429/567 与 EdgeOne 拦截按域名冷却，
        # 冷却期间不发请求、任务退回队列。见 app/host_circuit.py。
        image_host_cooldown_seconds=settings.image_host_cooldown_seconds,
        image_host_cooldown_max_seconds=settings.image_host_cooldown_max_seconds,
        # 封禁日志节流窗口（秒）：默认 60，避免同一域名的重复失败逐条刷屏。
        image_host_blocked_log_interval_seconds=(
            settings.image_host_blocked_log_interval_seconds
        ),
        # 索引行兜底播种（2026-11-01，方案 A）：补「有索引行、没有 fact 行」的数据。
        # 默认关闭；开启后按 index_id 水位增量播种，见 mysql_repo.enqueue_index_row_tasks。
        index_row_seed_enabled=settings.sync_index_row_seed_enabled,
        index_row_seed_batch=settings.sync_index_row_seed_batch,
        index_row_seed_min_id=settings.sync_index_row_seed_min_id,
        index_row_seed_interval_seconds=settings.sync_index_row_seed_interval_seconds,
        # 被封域名"让路"开关：命中冷却中域名的任务整批退回，把产能让给可成功的任务。
        blocked_host_fast_defer_enabled=(
            settings.sync_blocked_host_fast_defer_enabled
        ),
        sync_images_per_second=settings.sync_images_per_second,
        # 取图/推理流水线重叠：默认关闭（= 改动前的"先取一批再串行推理"）。
        # 深度/取图线程在这里的解析要结合 embed_batch_size 与 image_download_concurrency，
        # 因此由 SyncWorker 构造器调用 app/sync_tuning.py 的 resolve_* 完成夹取。
        sync_pipeline_overlap_enabled=settings.sync_pipeline_overlap_enabled,
        sync_pipeline_prefetch_depth=settings.sync_pipeline_prefetch_depth,
        sync_pipeline_download_workers=settings.sync_pipeline_download_workers,
        worker_paused=settings.sync_worker_paused,
        worker_heartbeat_file=settings.worker_heartbeat_file,
        worker_node_id=settings.worker_node_id,
        worker_node_ip=settings.worker_node_ip,
        worker_role=settings.worker_role,
        historical_backfill_enabled=settings.historical_backfill_enabled,
        historical_backfill_job_name=settings.historical_backfill_job_name,
        historical_backfill_batch_size=settings.historical_backfill_batch_size,
        historical_backfill_queue_high_watermark=settings.historical_backfill_queue_high_watermark,
        historical_backfill_min_index_id=settings.historical_backfill_min_index_id,
        stats_rollup_backfill_enabled=settings.stats_rollup_backfill_enabled,
        stats_rollup_backfill_batch_size=settings.stats_rollup_backfill_batch_size,
        stats_refresh_enabled=False,
        search_stat_admin=search_stat_admin,
        search_stat_index=settings.search_stat_alias,
        stats_runtime_publish_interval_seconds=settings.stats_runtime_publish_interval_seconds,
        worker_stats_history_enabled=settings.worker_stats_history_enabled,
        hot_config_loader=lambda: fetch_hot_worker_config(settings),
    )

    app = None if mode == "worker" else create_app(
        ApiDeps(
            mysql_repo=mysql_repo,
            qdrant_repo=qdrant_repo,
            canonical_qdrant_repo=canonical_qdrant_repo,
            embedder=embedder,
            worker=worker,
            settings=settings,
            search_stat_repo=search_stat_repo,
        )
    )
    return Runtime(
        mode=mode,
        settings=settings,
        mysql_repo=mysql_repo,
        qdrant_repo=qdrant_repo,
        canonical_qdrant_repo=canonical_qdrant_repo,
        embedder=embedder,
        worker=worker,
        search_stat_repo=search_stat_repo,
        app=app,
    )


def maybe_warmup_embedder(
    embedder: Any,
    enabled: bool,
    batch_size: int = 1,
) -> Any:
    if enabled and hasattr(embedder, "warmup"):
        started_at = monotonic()
        vector = embedder.warmup(batch_size=batch_size)
        logging.getLogger(__name__).info(
            "embedding startup warmup complete batch_size=%s elapsed_ms=%.1f",
            batch_size,
            (monotonic() - started_at) * 1000.0,
        )
        return vector
    return None


def maybe_warmup_qdrant(
    repo: Any,
    vector: Any,
    enabled: bool,
    *,
    model_key: str | None = None,
    model_version: str | None = None,
    preprocess_version: str | None = None,
    top_k: int = 1,
    batch_size: int = 1,
) -> None:
    if not enabled or vector is None or not hasattr(repo, "warmup_search"):
        return
    started_at = monotonic()
    try:
        repo.warmup_search(
            vector,
            model_key=model_key,
            model_version=model_version,
            preprocess_version=preprocess_version,
            top_k=max(1, int(top_k)),
            batch_size=max(1, int(batch_size)),
            with_payload=True,
        )
        logging.getLogger(__name__).info(
            "Qdrant startup search warmup complete elapsed_ms=%.1f",
            (monotonic() - started_at) * 1000.0,
        )
    except Exception:
        # Warmup is an optimization, not a readiness gate.  A transient Qdrant
        # restart must not keep the API process down; the normal request path
        # still fails closed if vector search remains unavailable.
        logging.getLogger(__name__).exception("Qdrant startup search warmup failed")


def main() -> None:
    runtime = build_runtime()
    _configure_logging(runtime.settings.log_level)
    # 图片阈值参数热更（2026-10-19）：管理端「同步参数配置」保存后不再需要重建容器。
    # 启动瞬间的值由 build_runtime 里的 apply_runtime_config_overrides 兜底，
    # 这里起的是运行期周期同步线程（API 进程改 settings，worker 进程同时改实例变量）。
    start_hot_config_refresher(
        runtime.settings,
        embedder=runtime.embedder,
        worker=runtime.worker,
    )
    warmup_enabled = should_warmup_embedder(
        runtime.mode,
        runtime.settings.sync_worker_paused,
        runtime.settings.embedding_warmup_enabled,
    )
    warmup_vector = maybe_warmup_embedder(
        runtime.embedder,
        warmup_enabled,
        batch_size=max(1, runtime.settings.search_query_variant_max),
    )
    canonical_active = bool(
        runtime.canonical_qdrant_repo is not None
        and (runtime.settings.canonical_enabled or runtime.settings.canonical_dual_write)
    )
    warmup_repo = runtime.canonical_qdrant_repo if canonical_active else runtime.qdrant_repo
    maybe_warmup_qdrant(
        warmup_repo,
        warmup_vector,
        enabled=(
            runtime.mode != "worker"
            and warmup_enabled
            and runtime.settings.qdrant_search_warmup_enabled
        ),
        model_key=runtime.settings.embedding_model_key if canonical_active else None,
        model_version=runtime.settings.embedding_model_version if canonical_active else None,
        preprocess_version=(
            runtime.settings.embedding_preprocess_version if canonical_active else None
        ),
        top_k=runtime.settings.qdrant_search_warmup_top_k,
        batch_size=runtime.settings.qdrant_search_warmup_batch_size,
    )

    if runtime.mode == "worker":
        runtime.worker.run_forever(
            interval_seconds=runtime.settings.sync_interval_seconds,
            batch_size=runtime.settings.sync_batch_size,
            max_errors_before_sleep=runtime.settings.sync_max_errors_before_sleep,
            failed_batch_size=runtime.settings.sync_failed_batch_size,
        )
        return

    uvicorn.run(
        runtime.app,
        host=runtime.settings.api_host,
        port=runtime.settings.api_port,
        log_level=runtime.settings.log_level.lower(),
        limit_concurrency=max(
            runtime.settings.api_server_limit_concurrency,
            runtime.settings.api_max_concurrency + runtime.settings.api_queue_size,
        ),
    )


if __name__ == "__main__":
    main()
