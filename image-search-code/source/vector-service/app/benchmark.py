from __future__ import annotations

import argparse
import json
import time

from app.main import build_runtime, maybe_warmup_embedder


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--count", type=int, default=20)
    parser.add_argument("--timeout-seconds", type=int, default=900)
    # 写入同步速度（甲方需求「优化向量库写入同步速度」）的两个关键开关：
    # 压测时成对跑 on/off，才能看出「取图/推理重叠」到底值不值得开。
    parser.add_argument(
        "--pipeline-overlap",
        choices=["on", "off"],
        default="off",
        help="取图与推理重叠（对应 SYNC_PIPELINE_OVERLAP_ENABLED）",
    )
    parser.add_argument(
        "--images-per-second",
        type=float,
        default=0,
        help="令牌桶上限；0 = 不限速（对应 SYNC_IMAGES_PER_SECOND）",
    )
    args = parser.parse_args()

    target = max(1, min(int(args.count), 500))
    overlap_enabled = args.pipeline_overlap == "on"
    runtime = build_runtime(
        {
            "service_mode": "worker",
            "worker_role": "primary",
            "canonical_enabled": True,
            "canonical_dual_write": False,
            "sync_worker_paused": False,
            "historical_backfill_enabled": True,
            "historical_backfill_batch_size": target,
            "historical_backfill_queue_high_watermark": target,
            "sync_task_claim_batch_size": target,
            "sync_images_per_second": max(0.0, float(args.images_per_second)),
            "sync_pipeline_overlap_enabled": overlap_enabled,
            "incremental_fact_bootstrap_enabled": False,
            "recovery_task_seed_enabled": False,
        }
    )
    runtime.mysql_repo.validate_canonical_schema()
    runtime.qdrant_repo.ensure_collection()
    runtime.canonical_qdrant_repo.ensure_collection()
    maybe_warmup_embedder(runtime.embedder, True)

    canonical_before = runtime.canonical_qdrant_repo.count_points()
    started_at = time.monotonic()
    processed = 0
    advanced = 0
    cycles = 0
    deadline = started_at + max(1, int(args.timeout_seconds))
    while processed < target and time.monotonic() < deadline:
        cycle_processed, cycle_advanced = runtime.worker.run_once(target - processed)
        processed += cycle_processed
        advanced += cycle_advanced
        cycles += 1
        if cycle_processed == 0 and cycle_advanced == 0:
            break

    elapsed = max(0.001, time.monotonic() - started_at)
    canonical_after = runtime.canonical_qdrant_repo.count_points()
    print(
        json.dumps(
            {
                "target": target,
                "processed_references": processed,
                "advanced": advanced,
                "cycles": cycles,
                "elapsed_seconds": round(elapsed, 3),
                "references_per_hour": round(processed * 3600 / elapsed, 2),
                # 口径必须随结果一起输出：processed 是「图片关联数」，
                # new_unique_vectors 才是真正新写入 Qdrant 的向量数；
                # 去重命中时两者天然不等，不能拿 processed 冒充向量写入速度。
                "pipeline_overlap": overlap_enabled,
                "images_per_second_limit": float(args.images_per_second),
                "canonical_vectors_before": canonical_before,
                "canonical_vectors_after": canonical_after,
                "new_unique_vectors": max(0, canonical_after - canonical_before),
                "timed_out": time.monotonic() >= deadline,
            },
            ensure_ascii=False,
        )
    )


if __name__ == "__main__":
    main()
