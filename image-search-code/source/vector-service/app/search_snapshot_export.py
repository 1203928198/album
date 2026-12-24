from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import sys
import time
from dataclasses import dataclass
from typing import Any, Iterable, Sequence

from sqlalchemy import create_engine, text


DEFAULT_OWNER_IDS = (525, 528, 529, 532, 535, 1054, 1171, 1313, 1326, 1330)


@dataclass(frozen=True)
class ExportSpec:
    key_column: str
    columns: tuple[str, ...]
    extra_where: str = ""


EXPORT_SPECS = {
    "sys_product": ExportSpec(
        key_column="id",
        columns=("id", "create_user_id", "source_type", "status", "deleted", "update_time"),
        extra_where=(
            "AND COALESCE(deleted, 0) = 0 "
            "AND COALESCE(source_type, 9) <> 9 "
            "AND create_user_id IN ({owner_placeholders})"
        ),
    ),
    "sys_product_doc_index": ExportSpec(
        key_column="id",
        columns=("id", "product_id", "doc_id", "role", "sort_num", "update_time"),
    ),
    "sys_doc": ExportSpec(
        key_column="id",
        columns=(
            "id",
            "storage_type",
            "ext",
            "original_name",
            "mime_type",
            "local_key",
            "cos_key",
            "oss_key",
            "deleted",
            "update_time",
        ),
        extra_where="AND COALESCE(deleted, 0) = 0",
    ),
    "image_search_image_fact_test": ExportSpec(
        key_column="index_id",
        columns=(
            "index_id",
            "content_sha256",
            "embedding_id",
            "embedding_status",
            "sync_status",
            "qdrant_point_id",
            "sync_time",
            "last_attempt_time",
            "error_type",
            "error_message",
        ),
    ),
}


def parse_owner_ids(raw: str) -> tuple[int, ...]:
    values = tuple(dict.fromkeys(int(item.strip()) for item in raw.split(",") if item.strip()))
    if not values or any(value <= 0 for value in values):
        raise ValueError("owner ids must be positive integers")
    return values


def build_query(
    table: str,
    start_id: int,
    end_id: int,
    owner_ids: Sequence[int] = DEFAULT_OWNER_IDS,
) -> tuple[str, dict[str, int]]:
    if table not in EXPORT_SPECS:
        raise ValueError(f"unsupported export table: {table}")
    if start_id < 0 or end_id <= start_id:
        raise ValueError("end id must be greater than start id")

    spec = EXPORT_SPECS[table]
    params: dict[str, int] = {"start_id": int(start_id), "end_id": int(end_id)}
    extra_where = spec.extra_where
    if "{owner_placeholders}" in extra_where:
        placeholders = []
        for index, owner_id in enumerate(owner_ids):
            name = f"owner_{index}"
            placeholders.append(f":{name}")
            params[name] = int(owner_id)
        extra_where = extra_where.format(owner_placeholders=",".join(placeholders))

    query = f"""
SELECT {", ".join(spec.columns)}
FROM {table}
WHERE {spec.key_column} > :start_id
  AND {spec.key_column} <= :end_id
  {extra_where}
ORDER BY {spec.key_column}
"""
    return query, params


def encode_tsv_value(value: Any) -> bytes:
    if value is None:
        return b"\\N"
    if isinstance(value, (dt.datetime, dt.date, dt.time)):
        raw = value.isoformat(sep=" ") if isinstance(value, dt.datetime) else value.isoformat()
    elif isinstance(value, bytes):
        raw = value.decode("utf-8", "replace")
    else:
        raw = str(value)
    return (
        raw.replace("\\", "\\\\")
        .replace("\t", "\\t")
        .replace("\r", "\\r")
        .replace("\n", "\\n")
        .encode("utf-8")
    )


def encode_tsv_row(row: Iterable[Any]) -> bytes:
    return b"\t".join(encode_tsv_value(value) for value in row) + b"\n"


def run_export(args: argparse.Namespace) -> dict[str, Any]:
    mysql_dsn = os.environ.get("MYSQL_DSN", "").strip()
    if not mysql_dsn:
        raise RuntimeError("MYSQL_DSN is required")

    owner_ids = parse_owner_ids(args.owner_ids)
    query, params = build_query(args.table, args.start_id, args.end_id, owner_ids)
    engine = create_engine(
        mysql_dsn,
        pool_pre_ping=True,
        pool_recycle=300,
        connect_args={"connect_timeout": args.connect_timeout, "read_timeout": args.read_timeout},
    )
    output = sys.stdout.buffer
    started = time.monotonic()
    row_count = 0

    try:
        with engine.connect() as connection:
            connection.exec_driver_sql(f"SET SESSION MAX_EXECUTION_TIME={args.max_statement_ms:d}")
            result = connection.execution_options(stream_results=True).execute(text(query), params)
            while True:
                rows = result.fetchmany(args.fetch_size)
                if not rows:
                    break
                output.writelines(encode_tsv_row(row) for row in rows)
                row_count += len(rows)
            output.flush()
    finally:
        engine.dispose()

    return {
        "table": args.table,
        "start_id": args.start_id,
        "end_id": args.end_id,
        "rows": row_count,
        "elapsed_seconds": round(time.monotonic() - started, 3),
    }


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Stream a resumable image-search MySQL snapshot shard as TSV")
    parser.add_argument("--table", required=True, choices=sorted(EXPORT_SPECS))
    parser.add_argument("--start-id", required=True, type=int)
    parser.add_argument("--end-id", required=True, type=int)
    parser.add_argument("--owner-ids", default=",".join(str(value) for value in DEFAULT_OWNER_IDS))
    parser.add_argument("--fetch-size", type=int, default=2000)
    parser.add_argument("--connect-timeout", type=int, default=10)
    parser.add_argument("--read-timeout", type=int, default=180)
    parser.add_argument("--max-statement-ms", type=int, default=120_000)
    return parser


def main() -> None:
    args = build_parser().parse_args()
    summary = run_export(args)
    print(json.dumps(summary, ensure_ascii=False), file=sys.stderr, flush=True)


if __name__ == "__main__":
    main()
