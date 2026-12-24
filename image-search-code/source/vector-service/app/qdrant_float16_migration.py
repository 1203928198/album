from __future__ import annotations

import argparse
import json
import os
import statistics
import time
from pathlib import Path
from typing import Any, Iterable, Optional

from qdrant_client import QdrantClient
from qdrant_client.http import models as qm
from qdrant_client.http.exceptions import UnexpectedResponse


CHECKPOINT_VERSION = 1


def _unnamed_vectors(collection_info: Any) -> qm.VectorParams:
    vectors = collection_info.config.params.vectors
    if not isinstance(vectors, qm.VectorParams):
        raise RuntimeError("named-vector collections are not supported by this migration")
    return vectors


def _effective_datatype(vectors: qm.VectorParams) -> qm.Datatype:
    return vectors.datatype or qm.Datatype.FLOAT32


def _write_checkpoint(path: Path, state: dict[str, Any]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(
        json.dumps(state, ensure_ascii=False, indent=2, sort_keys=True, default=str),
        encoding="utf-8",
    )
    os.replace(temporary, path)


def _load_checkpoint(path: Path, source: str, destination: str) -> dict[str, Any]:
    if not path.exists():
        return {
            "version": CHECKPOINT_VERSION,
            "source": source,
            "destination": destination,
            "next_offset": None,
            "copied_total": 0,
            "complete": False,
        }
    state = json.loads(path.read_text(encoding="utf-8"))
    expected = (CHECKPOINT_VERSION, source, destination)
    actual = (state.get("version"), state.get("source"), state.get("destination"))
    if actual != expected:
        raise RuntimeError(
            "checkpoint does not belong to this source/destination migration"
        )
    return state


def _validate_float16_target(
    source_info: Any,
    target_info: Any,
    destination: str,
    scalar_quantization_enabled: bool = False,
    minimum_hnsw_m: int = 0,
    minimum_hnsw_ef_construct: int = 0,
) -> None:
    source_vectors = _unnamed_vectors(source_info)
    target_vectors = _unnamed_vectors(target_info)
    if int(target_vectors.size) != int(source_vectors.size):
        raise RuntimeError(
            f"destination {destination!r} vector size is {target_vectors.size}, "
            f"expected {source_vectors.size}"
        )
    if target_vectors.distance != source_vectors.distance:
        raise RuntimeError(
            f"destination {destination!r} distance is {target_vectors.distance}, "
            f"expected {source_vectors.distance}"
        )
    if _effective_datatype(target_vectors) != qm.Datatype.FLOAT16:
        raise RuntimeError(
            f"destination {destination!r} is not float16; never change datatype in place"
        )
    quantization = getattr(target_info.config, "quantization_config", None)
    if scalar_quantization_enabled and quantization is None:
        raise RuntimeError(
            f"destination {destination!r} is missing the required scalar quantization copy"
        )
    if not scalar_quantization_enabled and quantization is not None:
        raise RuntimeError(
            f"destination {destination!r} has extra quantization enabled; "
            "use a clean float16 collection to keep the storage target predictable"
        )
    hnsw = getattr(target_info.config, "hnsw_config", None)
    if minimum_hnsw_m and int(getattr(hnsw, "m", 0) or 0) < minimum_hnsw_m:
        raise RuntimeError(
            f"destination {destination!r} hnsw m is lower than {minimum_hnsw_m}"
        )
    if (
        minimum_hnsw_ef_construct
        and int(getattr(hnsw, "ef_construct", 0) or 0) < minimum_hnsw_ef_construct
    ):
        raise RuntimeError(
            f"destination {destination!r} hnsw ef_construct is lower than "
            f"{minimum_hnsw_ef_construct}"
        )


def ensure_float16_target(
    client: QdrantClient,
    source: str,
    destination: str,
    scalar_quantization_enabled: bool = False,
    scalar_quantization_quantile: float = 0.99,
    scalar_quantization_always_ram: bool = True,
    hnsw_m: int = 0,
    hnsw_ef_construct: int = 0,
) -> tuple[Any, Any, bool]:
    if source == destination:
        raise RuntimeError("source and destination collections must be different")
    if not client.collection_exists(source):
        raise RuntimeError(f"source collection {source!r} does not exist")

    source_info = client.get_collection(source)
    source_vectors = _unnamed_vectors(source_info)
    created = False
    if not client.collection_exists(destination):
        params = source_info.config.params
        quantization_config = None
        if scalar_quantization_enabled:
            quantization_config = qm.ScalarQuantization(
                scalar=qm.ScalarQuantizationConfig(
                    type=qm.ScalarType.INT8,
                    quantile=scalar_quantization_quantile,
                    always_ram=scalar_quantization_always_ram,
                )
            )
        create_kwargs: dict[str, Any] = {
            "collection_name": destination,
            "vectors_config": qm.VectorParams(
                size=source_vectors.size,
                distance=source_vectors.distance,
                on_disk=True,
                datatype=qm.Datatype.FLOAT16,
            ),
            "quantization_config": quantization_config,
        }
        if hnsw_m or hnsw_ef_construct:
            create_kwargs["hnsw_config"] = qm.HnswConfigDiff(
                m=hnsw_m or None,
                ef_construct=hnsw_ef_construct or None,
                on_disk=False,
            )
        for source_name, target_name in (
            ("shard_number", "shard_number"),
            ("replication_factor", "replication_factor"),
            ("write_consistency_factor", "write_consistency_factor"),
            ("on_disk_payload", "on_disk_payload"),
        ):
            value = getattr(params, source_name, None)
            if value is not None:
                create_kwargs[target_name] = value
        client.create_collection(**create_kwargs)
        created = True

    target_info = client.get_collection(destination)
    _validate_float16_target(
        source_info,
        target_info,
        destination,
        scalar_quantization_enabled=scalar_quantization_enabled,
        minimum_hnsw_m=hnsw_m,
        minimum_hnsw_ef_construct=hnsw_ef_construct,
    )
    return source_info, target_info, created


def _copy_payload_indexes(client: QdrantClient, source_info: Any, destination: str) -> None:
    for field_name, index_info in (source_info.payload_schema or {}).items():
        field_schema = getattr(index_info, "params", None) or index_info.data_type
        try:
            client.create_payload_index(
                collection_name=destination,
                field_name=field_name,
                field_schema=field_schema,
                wait=True,
            )
        except UnexpectedResponse as exc:
            if int(getattr(exc, "status_code", 0) or 0) != 409:
                raise


def migrate_float16(
    client: QdrantClient,
    source: str,
    destination: str,
    checkpoint_file: Path,
    batch_size: int = 256,
    max_points: int = 0,
    scalar_quantization_enabled: bool = False,
    scalar_quantization_quantile: float = 0.99,
    scalar_quantization_always_ram: bool = True,
    hnsw_m: int = 0,
    hnsw_ef_construct: int = 0,
) -> dict[str, Any]:
    if batch_size < 1:
        raise ValueError("batch_size must be positive")
    if max_points < 0:
        raise ValueError("max_points cannot be negative")

    source_info, _target_info, created = ensure_float16_target(
        client,
        source,
        destination,
        scalar_quantization_enabled=scalar_quantization_enabled,
        scalar_quantization_quantile=scalar_quantization_quantile,
        scalar_quantization_always_ram=scalar_quantization_always_ram,
        hnsw_m=hnsw_m,
        hnsw_ef_construct=hnsw_ef_construct,
    )
    checkpoint_existed = checkpoint_file.exists()
    state = _load_checkpoint(checkpoint_file, source, destination)
    target_count_before = int(client.count(destination, exact=True).count or 0)
    if not checkpoint_existed and target_count_before:
        raise RuntimeError(
            "destination already contains points but no matching checkpoint exists; "
            "refusing to overwrite an untracked collection"
        )
    if not checkpoint_existed:
        # Persist the migration identity before the first upsert. If the
        # process exits between a later upsert and checkpoint advance, the
        # same batch is safely replayed by point ID.
        _write_checkpoint(checkpoint_file, state)
    if state.get("complete"):
        return {
            **state,
            "created": created,
            "source_count": int(client.count(source, exact=True).count or 0),
            "destination_count": target_count_before,
            "resumed": True,
        }

    copied_this_run = 0
    started_at = time.monotonic()
    while True:
        remaining = max_points - copied_this_run if max_points else batch_size
        if max_points and remaining <= 0:
            state["stopped_at_limit"] = True
            break
        limit = min(batch_size, remaining) if max_points else batch_size
        records, next_offset = client.scroll(
            collection_name=source,
            limit=limit,
            offset=state.get("next_offset"),
            with_payload=True,
            with_vectors=True,
        )
        if not records:
            state["complete"] = next_offset is None
            state["next_offset"] = next_offset
            break

        points = []
        for record in records:
            vector = record.vector
            if isinstance(vector, dict):
                vector = vector.get("")
            if not isinstance(vector, list) or not vector:
                raise RuntimeError(f"source point {record.id!r} has no unnamed dense vector")
            points.append(
                qm.PointStruct(
                    id=record.id,
                    vector=vector,
                    payload=record.payload or {},
                )
            )
        client.upsert(collection_name=destination, points=points, wait=True)

        copied_this_run += len(points)
        state["copied_total"] = int(state.get("copied_total", 0)) + len(points)
        state["next_offset"] = next_offset
        state["updated_at_epoch"] = time.time()
        state["complete"] = next_offset is None
        state.pop("stopped_at_limit", None)
        _write_checkpoint(checkpoint_file, state)
        if next_offset is None:
            break

    if state.get("complete"):
        _copy_payload_indexes(client, source_info, destination)
    _write_checkpoint(checkpoint_file, state)

    elapsed = max(time.monotonic() - started_at, 0.000001)
    source_count = int(client.count(source, exact=True).count or 0)
    destination_count = int(client.count(destination, exact=True).count or 0)
    if destination_count < int(state.get("copied_total", 0)):
        raise RuntimeError(
            "destination count is lower than the durable migration checkpoint"
        )
    return {
        **state,
        "created": created,
        "source_count": source_count,
        "destination_count": destination_count,
        "copied_this_run": copied_this_run,
        "elapsed_seconds": round(elapsed, 3),
        "points_per_second": round(copied_this_run / elapsed, 2),
        "resumed": int(state.get("copied_total", 0)) > copied_this_run,
    }


def _percentile(values: list[float], percentile: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(round((len(ordered) - 1) * percentile))))
    return ordered[index]


def _ids(points: Iterable[Any]) -> list[Any]:
    return [point.id for point in points]


def verify_float16(
    client: QdrantClient,
    source: str,
    destination: str,
    samples: int = 100,
    limit: int = 20,
    min_mean_overlap: float = 0.98,
    exact: bool = False,
    scalar_quantization_enabled: bool = False,
    hnsw_m: int = 0,
    hnsw_ef_construct: int = 0,
    hnsw_ef: int = 0,
    quantization_oversampling: float = 1.0,
    min_sample_overlap: float = 0.0,
) -> dict[str, Any]:
    if samples < 1 or limit < 1:
        raise ValueError("samples and limit must be positive")
    if not client.collection_exists(destination):
        raise RuntimeError(
            f"destination collection {destination!r} does not exist; verification never creates it"
        )
    ensure_float16_target(
        client,
        source,
        destination,
        scalar_quantization_enabled=scalar_quantization_enabled,
        hnsw_m=hnsw_m,
        hnsw_ef_construct=hnsw_ef_construct,
    )

    source_count_before = int(client.count(source, exact=True).count or 0)
    destination_count_before = int(client.count(destination, exact=True).count or 0)
    if source_count_before != destination_count_before:
        raise RuntimeError(
            json.dumps(
                {
                    "passed": False,
                    "reason": "point_count_mismatch",
                    "source_count": source_count_before,
                    "destination_count": destination_count_before,
                },
                ensure_ascii=False,
                sort_keys=True,
            )
        )

    records, _ = client.scroll(
        collection_name=source,
        limit=samples,
        with_payload=False,
        with_vectors=True,
    )
    overlaps: list[float] = []
    source_latency: list[float] = []
    destination_latency: list[float] = []
    for record in records:
        vector = record.vector
        if isinstance(vector, dict):
            vector = vector.get("")
        if not isinstance(vector, list) or not vector:
            continue

        source_query_options: dict[str, Any] = {}
        destination_query_options: dict[str, Any] = {}
        if exact:
            exact_params = qm.SearchParams(
                exact=True,
                quantization=qm.QuantizationSearchParams(ignore=True),
            )
            source_query_options["search_params"] = exact_params
            destination_query_options["search_params"] = exact_params
        elif hnsw_ef or scalar_quantization_enabled:
            destination_query_options["search_params"] = qm.SearchParams(
                hnsw_ef=hnsw_ef or None,
                quantization=(
                    qm.QuantizationSearchParams(
                        ignore=False,
                        rescore=True,
                        oversampling=max(1.0, quantization_oversampling),
                    )
                    if scalar_quantization_enabled
                    else None
                ),
            )

        started = time.monotonic()
        source_result = client.query_points(
            collection_name=source,
            query=vector,
            limit=limit,
            with_payload=False,
            **source_query_options,
        )
        source_latency.append(time.monotonic() - started)

        started = time.monotonic()
        destination_result = client.query_points(
            collection_name=destination,
            query=vector,
            limit=limit,
            with_payload=False,
            **destination_query_options,
        )
        destination_latency.append(time.monotonic() - started)

        source_ids = set(_ids(source_result.points))
        destination_ids = set(_ids(destination_result.points))
        overlaps.append(len(source_ids & destination_ids) / max(1, len(source_ids)))

    if not overlaps:
        raise RuntimeError("no source vectors were available for verification")
    source_count_after = int(client.count(source, exact=True).count or 0)
    destination_count_after = int(client.count(destination, exact=True).count or 0)
    counts_stable = (
        source_count_before == source_count_after
        and destination_count_before == destination_count_after
        and source_count_after == destination_count_after
    )
    mean_overlap = statistics.fmean(overlaps)
    result = {
        "samples": len(overlaps),
        "limit": limit,
        "mean_overlap_at_k": round(mean_overlap, 6),
        "min_overlap_at_k": round(min(overlaps), 6),
        "source_latency_ms_p50": round(statistics.median(source_latency) * 1000, 3),
        "source_latency_ms_p95": round(_percentile(source_latency, 0.95) * 1000, 3),
        "destination_latency_ms_p50": round(statistics.median(destination_latency) * 1000, 3),
        "destination_latency_ms_p95": round(_percentile(destination_latency, 0.95) * 1000, 3),
        "source_count": source_count_after,
        "destination_count": destination_count_after,
        "counts_stable": counts_stable,
        "passed": mean_overlap >= min_mean_overlap and counts_stable,
        "required_mean_overlap": min_mean_overlap,
        "exact": exact,
    }
    result["passed"] = bool(
        result["passed"] and min(overlaps) >= min_sample_overlap
    )
    result["required_min_sample_overlap"] = min_sample_overlap
    if not result["passed"]:
        if not counts_stable:
            result["reason"] = "point_count_changed_during_verification"
        raise RuntimeError(json.dumps(result, ensure_ascii=False, sort_keys=True))
    return result


def _build_client(url: str, timeout: int) -> QdrantClient:
    kwargs: dict[str, Any] = {
        "url": url,
        "timeout": timeout,
    }
    api_key = os.getenv("QDRANT_API_KEY", "").strip()
    if api_key:
        kwargs["api_key"] = api_key
    ca_path = os.getenv("QDRANT_CA_CERTIFICATE_PATH", "").strip()
    if ca_path:
        kwargs["verify"] = ca_path
    return QdrantClient(**kwargs)


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Create, resume, and verify a rollback-safe Qdrant float16 migration"
    )
    parser.add_argument("--url", default=os.getenv("QDRANT_URL", "http://127.0.0.1:6333"))
    parser.add_argument("--timeout", type=int, default=30)
    subparsers = parser.add_subparsers(dest="command", required=True)

    migrate = subparsers.add_parser("migrate")
    migrate.add_argument("--source", required=True)
    migrate.add_argument("--destination", required=True)
    migrate.add_argument("--checkpoint-file", type=Path, required=True)
    migrate.add_argument("--batch-size", type=int, default=256)
    migrate.add_argument("--max-points", type=int, default=0)
    migrate.add_argument("--scalar-quantization-enabled", action="store_true")
    migrate.add_argument("--scalar-quantization-quantile", type=float, default=0.99)
    migrate.add_argument("--scalar-quantization-on-disk", action="store_true")
    migrate.add_argument("--hnsw-m", type=int, default=0)
    migrate.add_argument("--hnsw-ef-construct", type=int, default=0)

    verify = subparsers.add_parser("verify")
    verify.add_argument("--source", required=True)
    verify.add_argument("--destination", required=True)
    verify.add_argument("--samples", type=int, default=100)
    verify.add_argument("--limit", type=int, default=20)
    verify.add_argument("--min-mean-overlap", type=float, default=0.98)
    verify.add_argument("--exact", action="store_true")
    verify.add_argument("--scalar-quantization-enabled", action="store_true")
    verify.add_argument("--hnsw-m", type=int, default=0)
    verify.add_argument("--hnsw-ef-construct", type=int, default=0)
    verify.add_argument("--hnsw-ef", type=int, default=0)
    verify.add_argument("--quantization-oversampling", type=float, default=1.0)
    verify.add_argument("--min-sample-overlap", type=float, default=0.0)
    return parser


def main() -> None:
    args = _parser().parse_args()
    client = _build_client(args.url, args.timeout)
    if args.command == "migrate":
        result = migrate_float16(
            client=client,
            source=args.source,
            destination=args.destination,
            checkpoint_file=args.checkpoint_file,
            batch_size=args.batch_size,
            max_points=args.max_points,
            scalar_quantization_enabled=args.scalar_quantization_enabled,
            scalar_quantization_quantile=args.scalar_quantization_quantile,
            scalar_quantization_always_ram=not args.scalar_quantization_on_disk,
            hnsw_m=args.hnsw_m,
            hnsw_ef_construct=args.hnsw_ef_construct,
        )
    else:
        result = verify_float16(
            client=client,
            source=args.source,
            destination=args.destination,
            samples=args.samples,
            limit=args.limit,
            min_mean_overlap=args.min_mean_overlap,
            exact=args.exact,
            scalar_quantization_enabled=args.scalar_quantization_enabled,
            hnsw_m=args.hnsw_m,
            hnsw_ef_construct=args.hnsw_ef_construct,
            hnsw_ef=args.hnsw_ef,
            quantization_oversampling=args.quantization_oversampling,
            min_sample_overlap=args.min_sample_overlap,
        )
    print(json.dumps(result, ensure_ascii=False, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
