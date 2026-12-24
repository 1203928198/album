from __future__ import annotations

import argparse
import os
import statistics
import time

import requests


SOURCE_FIELDS = [
    "id", "name", "description", "imageList", "categoryList", "barcode",
    "productCode", "price", "priceNum", "inventory", "mainImage", "status",
    "createUserId", "createTime", "updateTime", "deleted",
]
FILTER_FIELDS = [
    "id", "status", "deleted", "createUserId", "categoryList",
    "price", "priceNum", "inventory",
]


def percentile(values: list[float], fraction: float) -> float:
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(len(ordered) * fraction + 0.999999) - 1))
    return ordered[index]


def main() -> None:
    parser = argparse.ArgumentParser(description="Read-only shop_product latency benchmark")
    parser.add_argument("--url", required=True)
    parser.add_argument("--alias", default="products")
    parser.add_argument("--username", required=True)
    parser.add_argument("--ca", required=True)
    parser.add_argument("--batch-size", type=int, default=100)
    parser.add_argument("--runs", type=int, default=30)
    parser.add_argument("--projection", choices=("full", "filter"), default="full")
    args = parser.parse_args()
    password = os.environ["IMAGE_SEARCH_ES_LIVE_PASSWORD"]

    session = requests.Session()
    session.auth = (args.username, password)
    session.verify = args.ca
    session.headers.update({"Content-Type": "application/json"})
    search_url = f"{args.url.rstrip('/')}/{args.alias}/_search"

    sample = session.post(
        search_url,
        json={"size": args.batch_size, "_source": ["id"], "query": {"match_all": {}}},
        timeout=5,
    )
    sample.raise_for_status()
    product_ids = [hit["_source"]["id"] for hit in sample.json()["hits"]["hits"]]
    if not product_ids:
        raise RuntimeError("products sample returned no ids")

    request = {
        "size": len(product_ids),
        "track_total_hits": False,
        "_source": FILTER_FIELDS if args.projection == "filter" else SOURCE_FIELDS,
        "query": {
            "bool": {
                "should": [
                    {"terms": {"id": product_ids}},
                    {"terms": {"product_id": product_ids}},
                    {"terms": {"productId": product_ids}},
                ],
                "minimum_should_match": 1,
            }
        },
    }

    for _ in range(3):
        response = session.post(search_url, json=request, timeout=5)
        response.raise_for_status()

    durations: list[float] = []
    hit_count = 0
    es_took_ms = 0
    for _ in range(args.runs):
        started = time.perf_counter()
        response = session.post(search_url, json=request, timeout=5)
        response.raise_for_status()
        durations.append((time.perf_counter() - started) * 1000)
        payload = response.json()
        hit_count = len(payload["hits"]["hits"])
        es_took_ms = int(payload.get("took", 0))

    print(
        f"alias={args.alias} projection={args.projection} "
        f"batch={len(product_ids)} hits={hit_count} runs={args.runs}"
    )
    print(
        "client_ms "
        f"min={min(durations):.2f} avg={statistics.mean(durations):.2f} "
        f"p50={statistics.median(durations):.2f} p95={percentile(durations, 0.95):.2f} "
        f"max={max(durations):.2f}"
    )
    print(f"last_es_took_ms={es_took_ms}")


if __name__ == "__main__":
    main()
