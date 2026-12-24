from __future__ import annotations

from typing import Any, Optional
from urllib.parse import urljoin


def join_base_and_path(base: str, path: str) -> str:
    if not base.endswith("/"):
        base = base + "/"
    if path.startswith("/"):
        path = path[1:]
    return urljoin(base, path)


def coalesce_str(*values: Optional[str]) -> Optional[str]:
    for v in values:
        if v is not None and str(v).strip() != "":
            return v
    return None


def parse_csv_ints(raw: str | None) -> list[int] | None:
    if raw is None:
        return None
    values = [part.strip() for part in raw.split(",") if part.strip()]
    if not values:
        return []
    return [int(part) for part in values]


def parse_role_score_weights(raw: str | None) -> dict[int, float]:
    if not raw:
        return {}
    weights: dict[int, float] = {}
    for item in raw.split(","):
        piece = item.strip()
        if not piece:
            continue
        role_raw, weight_raw = piece.split(":", 1)
        weights[int(role_raw.strip())] = float(weight_raw.strip())
    return weights


def empty_search_result(
    reason: str,
    *,
    top_k_images: int,
    top_k_products: int,
    min_score: float | None,
    applied_filters: dict[str, Any],
) -> dict[str, Any]:
    return {
        "top_k_images": top_k_images,
        "top_k_products": top_k_products,
        "min_score": min_score,
        "product_ids": [],
        "items": [],
        "empty": True,
        "empty_reason": reason,
        "applied_filters": applied_filters,
    }
