"""Offline assertions for the four management-statistics defects (P0).

Runs without httpx/Elasticsearch/MySQL: ``httpx`` is stubbed and a fake client
answers the search requests. Execute with:

    python tests/verify_p0_fixes_offline.py

Every assertion prints ``ok <name>``; a failed assertion raises and returns a
non-zero exit code.
"""

from __future__ import annotations

import json
import sys
import types
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

if "httpx" not in sys.modules:
    stub = types.ModuleType("httpx")

    class _Client:  # pragma: no cover - exists only so the import succeeds
        def __init__(self, *args, **kwargs):
            raise RuntimeError("real httpx is not installed in this environment")

    class _Timeout:  # pragma: no cover
        def __init__(self, *args, **kwargs):
            pass

    stub.Client = _Client
    stub.Timeout = _Timeout
    sys.modules["httpx"] = stub

from app.search_stat_repo import SearchStatRepo  # noqa: E402

CHECKS: list[str] = []


def check(name, condition, detail=""):
    if not condition:
        raise AssertionError(f"{name} failed: {detail}")
    CHECKS.append(name)
    print(f"ok {name}")


class FakeResponse:
    def __init__(self, payload, status_code=200):
        self._payload = payload
        self.status_code = status_code

    def raise_for_status(self):
        return None

    def json(self):
        return self._payload


class FakeClient:
    """Serves doc GETs and ``_search`` POSTs from simple substring maps."""

    def __init__(self, docs=None, searches=None):
        self.docs = dict(docs or {})
        self.searches = dict(searches or {})
        self.calls: list[tuple[str, str, dict | None]] = []

    def post(self, url, json=None):
        self.calls.append(("POST", url, json))
        for key, payload in self.searches.items():
            if key in url:
                return FakeResponse(payload)
        raise AssertionError(f"unexpected POST {url}")

    def get(self, url):
        self.calls.append(("GET", url, None))
        for key, payload in self.docs.items():
            if key in url:
                # A ``None`` payload models a missing document (HTTP 404).
                return FakeResponse(payload, 404 if payload is None else 200)
        return FakeResponse(None, 404)

    def search_bodies(self, path_fragment):
        return [
            call[2]
            for call in self.calls
            if call[0] == "POST" and path_fragment in call[1]
        ]


def build_repo(docs=None, searches=None):
    client = FakeClient(docs, searches)
    return SearchStatRepo("https://es.test", client=client), client


def product_hit(product_id, name=None):
    source = {"id": product_id}
    if name is not None:
        source.update({"name": name, "status": 1, "deleted": 0})
    return {"_source": source}


# ---------------------------------------------------------------------------
# Defect 3: date range resolution
# ---------------------------------------------------------------------------
def test_date_ranges():
    repo, _client = build_repo()
    fixed = datetime(2026, 8, 17, 10, 30, tzinfo=timezone(timedelta(hours=8)))

    def window(date_type):
        start, end = repo._resolve_time_range(date_type, None, None, now=fixed)
        return start.isoformat(), end.isoformat()

    check(
        "today window is the local day and serialized with its offset",
        window("today") == ("2026-08-17T00:00:00+08:00", "2026-08-18T00:00:00+08:00"),
        window("today"),
    )
    check(
        "yesterday window unchanged",
        window("yesterday") == ("2026-08-16T00:00:00+08:00", "2026-08-17T00:00:00+08:00"),
        window("yesterday"),
    )
    check(
        "last7days window unchanged",
        window("last7days") == ("2026-08-11T00:00:00+08:00", "2026-08-18T00:00:00+08:00"),
        window("last7days"),
    )
    check(
        "last30days window unchanged",
        window("last30days") == ("2026-07-19T00:00:00+08:00", "2026-08-18T00:00:00+08:00"),
        window("last30days"),
    )
    check(
        "total still means no time filter",
        repo._resolve_time_range("total", None, None) is None,
    )
    check(
        "alias spellings resolve to the same windows",
        window("last_7_days") == window("last7days")
        and window("7days") == window("last7days")
        and window("LAST30DAYS") == window("last30days")
        and window("30days") == window("last30days"),
    )
    check(
        "unknown dateType keeps the legacy single-day window",
        window("something-else") == window("today"),
    )

    check(
        "custom without bounds does not narrow to today",
        repo._resolve_time_range("custom", None, None) is None
        and repo._resolve_time_range("custom", "", "   ") is None,
    )
    custom_filters = repo._base_filters("custom", None, None)
    check(
        "custom without bounds sends no index_update_time range",
        not any("range" in clause for clause in custom_filters),
        custom_filters,
    )

    start, end = repo._resolve_time_range("custom", "2026-08-01", "2026-08-17", now=fixed)
    check(
        "custom date-only bounds still include the end day",
        start.isoformat() == "2026-08-01T00:00:00+08:00"
        and end.isoformat() == "2026-08-18T00:00:00+08:00",
        (start.isoformat(), end.isoformat()),
    )
    start_only, _ = repo._resolve_time_range("custom", "2026-08-01", None, now=fixed)
    check(
        "custom with only a start bound keeps just that bound",
        start_only.isoformat() == "2026-08-01T00:00:00+08:00",
        start_only,
    )
    _, end_only = repo._resolve_time_range("custom", None, "2026-08-17", now=fixed)
    check(
        "custom with only an end bound keeps just that bound",
        end_only.isoformat() == "2026-08-18T00:00:00+08:00",
        end_only,
    )
    swapped_start, swapped_end = repo._resolve_time_range(
        "custom", "2026-08-17", "2026-08-01", now=fixed
    )
    # Legacy behaviour: the date-only end expands to 2026-08-02 and the pair is
    # then reordered, so the resulting window is [2026-08-02, 2026-08-17).
    check(
        "inverted custom bounds are still swapped",
        swapped_start.isoformat() == "2026-08-02T00:00:00+08:00"
        and swapped_end.isoformat() == "2026-08-17T00:00:00+08:00",
        (swapped_start.isoformat(), swapped_end.isoformat()),
    )

    explicit = repo._parse_date_bound("2026-08-17T00:00:00Z")
    check(
        "explicitly offset bounds are honoured as sent",
        explicit.isoformat() == "2026-08-17T00:00:00+00:00"
        and explicit.utcoffset() == timedelta(0),
        explicit.isoformat(),
    )
    naive = repo._parse_date_bound("2026-08-17 00:00:00")
    check(
        "browser wall-clock bounds are read in the container local zone",
        naive.tzinfo is not None
        and naive.utcoffset() == repo._local_midnight().utcoffset(),
        (naive.isoformat(), repo._local_midnight().isoformat()),
    )
    check(
        "a date-only upper bound still expands by one day",
        repo._parse_date_bound("2026-08-17", exclusive_next_day=True)
        - repo._parse_date_bound("2026-08-17")
        == timedelta(days=1),
    )

    ranges = [
        clause for clause in repo._base_filters("today", None, None) if "range" in clause
    ]
    check("a preset window still emits exactly one range clause", len(ranges) == 1, ranges)
    bounds = ranges[0]["range"]["index_update_time"]
    check(
        "range bounds are timezone aware instead of being read as UTC",
        datetime.fromisoformat(bounds["gte"]).tzinfo is not None
        and datetime.fromisoformat(bounds["lt"]).tzinfo is not None,
        bounds,
    )


def test_date_type_normalization():
    repo, _client = build_repo()
    check(
        "dateType normalization folds case and separators",
        repo._normalized_date_type("LAST_7_Days") == "last7days"
        and repo._normalized_date_type("  total ") == "total"
        and repo._normalized_date_type(None) == "total",
    )
    check(
        "total detection agrees with the range resolver",
        repo._is_total_range("total") is True
        and repo._is_total_range("TOTAL") is True
        and repo._is_total_range("today") is False,
    )


# ---------------------------------------------------------------------------
# Defect 4: lastSyncTime picks the newest available source
# ---------------------------------------------------------------------------
def test_last_sync_time():
    repo, _client = build_repo()
    check(
        "summary timestamp is kept when the runtime value is missing",
        repo._latest_sync_time("2026-08-17T01:02:03", None) == "2026-08-17T01:02:03",
    )
    check(
        "a fresher summary timestamp is no longer hidden by the runtime value",
        repo._latest_sync_time("2026-08-17T01:05:00", "2026-08-17T01:02:03")
        == "2026-08-17T01:05:00",
    )
    check(
        "a fresher runtime timestamp still wins",
        repo._latest_sync_time("2026-08-17T01:02:03", "2026-08-17T01:04:30")
        == "2026-08-17T01:04:30",
    )
    check("no source yields no timestamp", repo._latest_sync_time(None, "") is None)
    check(
        "mixed offsets are compared as instants, not as text",
        # 09:02:03+08:00 is 01:02:03Z, i.e. older than 01:05:00Z.
        repo._latest_sync_time("2026-08-17T09:02:03+08:00", "2026-08-17T01:05:00Z")
        == "2026-08-17T01:05:00Z"
        and repo._latest_sync_time("2026-08-17T09:02:03+08:00", "2026-08-17T00:30:00Z")
        == "2026-08-17T09:02:03+08:00",
    )


def test_overview_last_sync_time_from_sources():
    global_summary = {
        "doc_kind": "summary",
        "summary_scope": "global",
        "total_images": 10,
        "success_images": 10,
        "pending_images": 0,
        "failed_images": 0,
        "image_search_products": 3,
        "success_products": 3,
        "pending_products": 0,
        "failed_products": 0,
        "total_users": 1,
        "indexed_associations": 10,
        "unique_content_count": 9,
        "content_reference_count": 10,
        "embedding_success_count": 9,
        "pending_embedding_count": 1,
        "last_index_id": 100,
        "last_sync_time": "2026-08-17T01:05:00",
        "reconcile_complete": True,
        "projection_complete": True,
        "overview_complete": True,
        "reconciled_at": "2026-08-17T01:00:00",
    }
    runtime_progress = {
        "_source": {
            "doc_kind": "runtime",
            "runtime_scope": "progress",
            "worker_last_success_time": "2026-08-17T01:02:03",
            "qdrant_vector_count": 9,
            "qdrant_valid_vector_count": 9,
        }
    }
    repo, _client = build_repo(
        docs={"summary:global": {"_source": global_summary}, "runtime:progress": runtime_progress},
        searches={"search_stat/_search": {"hits": {"total": {"value": 0}, "hits": []}}},
    )
    result = repo.image_search_overview()
    check(
        "/stats/overview reports the freshest sync time",
        result["lastSyncTime"] == "2026-08-17T01:05:00",
        result["lastSyncTime"],
    )


# ---------------------------------------------------------------------------
# Defect 2: product-name keyword filter no longer fails or over-narrows
# ---------------------------------------------------------------------------
def test_product_name_filter():
    repo, client = build_repo(
        searches={
            "products/_search": {
                "hits": {"total": {"value": 1, "relation": "eq"}, "hits": [product_hit(20)]}
            }
        }
    )
    resolved = repo._resolve_product_name_filter("白色上衣")
    body = client.search_bodies("products/_search")[0]
    check(
        "the product name match is lenient (operator or)",
        body["query"] == {"match": {"name": {"query": "白色上衣", "operator": "or"}}},
        body["query"],
    )
    check(
        "a small match set is reported exact and not truncated",
        resolved
        == {"ids": [20], "matchedTotal": 1, "matchedTotalExact": True, "truncated": False},
        resolved,
    )
    check(
        "the legacy id-only helper keeps working",
        repo._resolve_product_ids_by_name("白色上衣") == [20],
    )

    overflow, _client = build_repo(
        searches={
            "products/_search": {
                "hits": {
                    "total": {"value": 10001, "relation": "gte"},
                    "hits": [product_hit(20), product_hit(21)],
                }
            }
        }
    )
    truncated = overflow._resolve_product_name_filter("商品")
    check(
        "overflow is truncated and reported instead of raising",
        truncated["ids"] == [20, 21]
        and truncated["truncated"] is True
        and truncated["matchedTotal"] == 10001
        and truncated["matchedTotalExact"] is False,
        truncated,
    )

    detail, detail_client = build_repo(
        docs={"summary:global": None},
        searches={
            "products/_search": {
                "hits": {
                    "total": {"value": 10001, "relation": "gte"},
                    "hits": [product_hit(20)],
                }
            },
            "search_stat/_search": {
                "hits": {"total": {"value": 7, "relation": "eq"}, "hits": []}
            },
        },
    )
    page = detail.image_search_image_items(keyword="商品")
    check(
        "the detail page exposes truncation metadata",
        page["truncated"] is True
        and page["matchedTotal"] == 10001
        and page["matchedTotalExact"] is False
        and page["total"] == 7,
        {key: page[key] for key in ("truncated", "matchedTotal", "matchedTotalExact", "total")},
    )
    stat_filters = detail_client.search_bodies("search_stat/_search")[0]["query"]["bool"]["filter"]
    check(
        "the association query still filters on resolved ids and original_name",
        {
            "bool": {
                "should": [
                    {"match": {"original_name": "商品"}},
                    {"terms": {"product_id": [20]}},
                ],
                "minimum_should_match": 1,
            }
        }
        in stat_filters,
        stat_filters,
    )

    plain, _plain_client = build_repo(
        docs={"summary:global": None},
        searches={
            "search_stat/_search": {
                "hits": {"total": {"value": 2, "relation": "eq"}, "hits": []}
            }
        },
    )
    plain_page = plain.image_search_image_items()
    check(
        "requests without a name keyword report no truncation",
        plain_page["truncated"] is False
        and plain_page["matchedTotal"] is None
        and plain_page["matchedTotalExact"] is None,
        {key: plain_page[key] for key in ("truncated", "matchedTotal", "matchedTotalExact")},
    )


# ---------------------------------------------------------------------------
# Defect 1: the product name is always displayable
# ---------------------------------------------------------------------------
def association_payload():
    return {
        "hits": {
            "total": {"value": 1, "relation": "eq"},
            "hits": [
                {
                    "_id": "10",
                    "sort": ["2026-08-17T04:00:00Z", 10],
                    "_source": {
                        "index_id": 10,
                        "product_id": 20,
                        "doc_id": 30,
                        "owner_user_id": 40,
                        "source_type": 3,
                        "sync_status": 1,
                        "sync_time": "2026-08-17T04:00:00Z",
                        "index_update_time": "2026-08-16T16:38:39Z",
                        "original_name": "白色上衣主图.jpg",
                        "local_key": "images/a.jpg",
                    },
                }
            ],
        }
    }


def test_product_name_backfill():
    named, _client = build_repo(
        docs={"summary:global": None},
        searches={
            "products/_search": {
                "hits": {
                    "total": {"value": 1, "relation": "eq"},
                    "hits": [product_hit(20, "白色上衣")],
                }
            },
            "search_stat/_search": association_payload(),
        },
    )
    record = named.image_search_image_items(image_base_url="https://files.test")["records"][0]
    check(
        "the product name from the products index still wins",
        record["productName"] == "白色上衣" and record["originalName"] == "白色上衣主图.jpg",
        (record["productName"], record["originalName"]),
    )
    check(
        "the image url is unchanged",
        record["imageUrl"] == "https://files.test/api/files/images/a.jpg",
        record["imageUrl"],
    )

    missing_product, _client = build_repo(
        docs={"summary:global": None},
        searches={
            "products/_search": {"hits": {"total": {"value": 0, "relation": "eq"}, "hits": []}},
            "search_stat/_search": association_payload(),
        },
    )
    fallback = missing_product.image_search_image_items()["records"][0]
    check(
        "a missing product row falls back to the original document name",
        fallback["productName"] == "白色上衣主图.jpg"
        and fallback["originalName"] == "白色上衣主图.jpg",
        (fallback["productName"], fallback["originalName"]),
    )

    alias, _client = build_repo(
        docs={"summary:global": None},
        searches={
            "products/_search": {
                "hits": {
                    "total": {"value": 1, "relation": "eq"},
                    "hits": [{"_source": {"id": 20, "product_name": "白色上衣", "status": 1, "deleted": 0}}],
                }
            },
            "search_stat/_search": association_payload(),
        },
    )
    alias_record = alias.image_search_image_items()["records"][0]
    check(
        "an alternate product name field spelling is still resolved",
        alias_record["productName"] == "白色上衣",
        alias_record["productName"],
    )

    blank_name, _client = build_repo(
        docs={"summary:global": None},
        searches={
            "products/_search": {
                "hits": {
                    "total": {"value": 1, "relation": "eq"},
                    "hits": [{"_source": {"id": 20, "name": "   ", "status": 1, "deleted": 0}}],
                }
            },
            "search_stat/_search": association_payload(),
        },
    )
    blank_record = blank_name.image_search_image_items()["records"][0]
    check(
        "a blank product name still falls back to the document name",
        blank_record["productName"] == "白色上衣主图.jpg",
        blank_record["productName"],
    )


def main() -> int:
    tests = [
        test_date_ranges,
        test_date_type_normalization,
        test_last_sync_time,
        test_overview_last_sync_time_from_sources,
        test_product_name_filter,
        test_product_name_backfill,
    ]
    for test in tests:
        test()
    print(
        json.dumps(
            {"checks": len(CHECKS), "tests": [test.__name__ for test in tests]},
            ensure_ascii=False,
        )
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
