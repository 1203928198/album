import json
from datetime import datetime, timedelta, timezone

import httpx

from app.search_stat_repo import SearchStatRepo


def test_canonical_runtime_stats_read_search_stat_runtime_document():
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.method == "GET"
        assert request.url.path == "/search_stat/_doc/runtime:progress"
        return httpx.Response(200, json={"_source": {
            "doc_kind": "runtime",
            "runtime_scope": "progress",
            "runtime_update_time": "2026-08-24T08:00:00Z",
            "worker_last_success_time": "2026-08-24T07:59:00Z",
            "qdrant_vector_count": 123,
            "qdrant_valid_vector_count": 120,
            "historical_enabled": True,
            "historical_progress_percent": 50.0,
        }})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.canonical_runtime_stats()

    assert result["statsSource"] == "search_stat_runtime"
    assert result["qdrantVectorCount"] == 123
    assert result["qdrantValidVectorCount"] == 120
    assert result["historicalBackfill"]["enabled"] is True


def test_worker_history_aggregates_hourly_totals_and_node_breakdown(monkeypatch):
    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        filters = body["query"]["bool"]["filter"]
        assert {"term": {"runtime_scope": "worker_hour"}} in filters
        histogram = body["aggs"]["hours"]["date_histogram"]
        assert histogram["fixed_interval"] == "1h"
        # ES 7.17 may exclude a document exactly on hard_bounds.max. The range
        # query already caps source documents, so extended_bounds is sufficient.
        assert "hard_bounds" not in histogram
        return httpx.Response(
            200,
            json={
                "aggregations": {
                    "hours": {
                        "buckets": [
                            {
                                "key_as_string": "2026-08-21T10:00:00.000Z",
                                "processed": {"value": 11158},
                                "vectors": {"value": 4441},
                                "failures": {"value": 2},
                                "loop_errors": {"value": 1},
                                "nodes": {
                                    "buckets": [
                                        {
                                            "key": "main-test",
                                            "ips": {"buckets": [{"key": "111.228.53.158"}]},
                                            "roles": {"buckets": [{"key": "primary"}]},
                                            "processed": {"value": 3390},
                                            "vectors": {"value": 1066},
                                            "failures": {"value": 0},
                                            "loop_errors": {"value": 0},
                                        },
                                        {
                                            "key": "secondary-test",
                                            "ips": {"buckets": [{"key": "175.178.57.33"}]},
                                            "roles": {"buckets": [{"key": "secondary"}]},
                                            "processed": {"value": 7768},
                                            "vectors": {"value": 3375},
                                            "failures": {"value": 2},
                                            "loop_errors": {"value": 1},
                                        },
                                    ]
                                },
                            }
                        ]
                    }
                }
            },
        )

    class FrozenDateTime:
        @classmethod
        def now(cls, tz):
            from datetime import datetime

            return datetime.fromisoformat("2026-08-21T11:20:00+00:00")

    monkeypatch.setattr("app.search_stat_repo.datetime", FrozenDateTime)
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.worker_history(hours=24)

    assert result["hours"] == 24
    assert result["items"][0]["processedCount"] == 11158
    assert result["items"][0]["vectorCompletedCount"] == 4441
    assert result["items"][0]["failureCount"] == 2
    assert result["items"][0]["nodes"] == [
        {
            "workerNodeId": "main-test",
            "workerNodeIp": "111.228.53.158",
            "workerRole": "primary",
            "processedCount": 3390,
            "vectorCompletedCount": 1066,
            "failureCount": 0,
            "loopErrorCount": 0,
        },
        {
            "workerNodeId": "secondary-test",
            "workerNodeIp": "175.178.57.33",
            "workerRole": "secondary",
            "processedCount": 7768,
            "vectorCompletedCount": 3375,
            "failureCount": 2,
            "loopErrorCount": 1,
        },
    ]


def test_worker_stats_reports_each_node_without_shared_queue_guessing(monkeypatch):
    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        assert body["query"] == {"term": {"runtime_scope": "worker"}}
        assert body["sort"] == [
            {
                "worker_node_id": {
                    "order": "asc",
                    "unmapped_type": "keyword",
                }
            }
        ]
        return httpx.Response(200, json={
            "hits": {
                "total": {"value": 2, "relation": "eq"},
                "hits": [
                    {"_source": {
                        "worker_node_id": "main-test",
                        "worker_node_ip": "111.228.53.158",
                        "worker_role": "primary",
                        "worker_last_heartbeat_time": "2026-08-19T06:00:00+00:00",
                        "worker_processed_per_hour": 3200,
                        "worker_vectors_per_hour": 1400,
                    }},
                    {"_source": {
                        "worker_node_id": "secondary-test",
                        "worker_node_ip": "175.178.57.33",
                        "worker_role": "secondary",
                        "worker_last_heartbeat_time": "2026-08-19T06:00:00+00:00",
                        "worker_processed_per_hour": 7100,
                        "worker_vectors_per_hour": 3600,
                        "worker_failure_download_total": 7,
                        "worker_failure_decode_total": 2,
                        "worker_failure_mysql_finalize_total": 1,
                        "worker_deferred_lease_total": 11,
                        "worker_download_p95_ms": 850.5,
                        "worker_decode_p95_ms": 12.25,
                        "worker_embedding_p95_ms": 320.0,
                        "worker_qdrant_p95_ms": 9.5,
                        "worker_mysql_finalize_p95_ms": 88.75,
                    }},
                ],
            },
        })

    class FrozenDateTime:
        @classmethod
        def now(cls, tz):
            from datetime import datetime

            return datetime.fromisoformat("2026-08-19T06:00:30+00:00")

        @classmethod
        def fromisoformat(cls, value):
            from datetime import datetime

            return datetime.fromisoformat(value)

    monkeypatch.setattr("app.search_stat_repo.datetime", FrozenDateTime)
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.worker_stats(stale_after_seconds=180)

    assert result["total"] == 2
    assert result["active"] == 2
    assert result["processedPerHour"] == 10300.0
    assert result["vectorsPerHour"] == 5000.0
    assert [item["workerNodeId"] for item in result["items"]] == [
        "main-test",
        "secondary-test",
    ]
    assert [item["workerNodeIp"] for item in result["items"]] == [
        "111.228.53.158",
        "175.178.57.33",
    ]
    secondary = result["items"][1]
    assert secondary["failureDownloadTotal"] == 7
    assert secondary["failureDecodeTotal"] == 2
    assert secondary["failureMysqlFinalizeTotal"] == 1
    assert secondary["deferredLeaseTotal"] == 11
    assert secondary["downloadP95Ms"] == 850.5
    assert secondary["mysqlFinalizeP95Ms"] == 88.75


def test_embedding_resolution_reads_search_stat_and_product_alias_only():
    requests = []
    timings = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        body = json.loads(request.content)
        if request.url.path == "/search_stat/_search":
            assert body["query"] == {"terms": {"embedding_id": [88, 99]}}
            assert body["track_total_hits"] == 251
            assert "storage_type" not in body["_source"]
            assert {"sync_status", "doc_deleted", "owner_user_id"}.issubset(body["_source"])
            return httpx.Response(200, json={"hits": {
                "total": {"value": 2, "relation": "eq"},
                "hits": [
                {"_source": {
                    "embedding_id": 88,
                    "product_id": 5420643,
                    "doc_id": 6143591,
                    "owner_user_id": 525,
                    "role": 0,
                    "source_type": 3,
                    "sync_status": 1,
                    "doc_deleted": 0,
                    "oss_key": "https://img.test/indexed.jpg",
                }},
                {"_source": {
                    "embedding_id": 99,
                    "product_id": 5420644,
                    "doc_id": 6143592,
                    "owner_user_id": 525,
                    "role": 1,
                    "source_type": 0,
                    "sync_status": 1,
                    "doc_deleted": 0,
                    "local_key": "images/deleted.jpg",
                }},
            ]}})
        assert request.url.path == "/products/_search"
        assert set(body["_source"]) == {
            "id", "product_id", "productId",
            "name", "product_name", "productName",
            "status", "deleted",
        }
        return httpx.Response(200, json={"hits": {"hits": [
            {"_source": {"id": 5420643, "name": "active", "status": 1, "deleted": 0}},
            {"_source": {"id": 5420644, "name": "deleted", "status": 1, "deleted": 1}},
        ]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    records = repo.resolve_products_by_embeddings(
        embedding_ids=[99, 88, 88],
        owner_user_ids=[525],
        product_status=1,
        roles=[0, 1],
        source_types=[0, 3],
        limit=250,
        image_base_url="https://files.test",
        timing_recorder=lambda stage, elapsed_ms: timings.append((stage, elapsed_ms)),
    )

    assert len(requests) == 2
    assert [stage for stage, _elapsed_ms in timings] == ["es_assoc", "es_product"]
    assert all(elapsed_ms >= 0 for _stage, elapsed_ms in timings)
    assert records == [{
        "embedding_id": 88,
        "product_id": 5420643,
        "role": 0,
        "source_type": 3,
        "doc_id": 6143591,
        "matched_doc_id": 6143591,
        "matched_image_url": "https://img.test/indexed.jpg",
    }]


def test_embedding_resolution_filters_small_exact_hit_set_in_memory():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        body = json.loads(request.content)
        if request.url.path == "/search_stat/_search":
            assert body["query"] == {"terms": {"embedding_id": [88]}}
            return httpx.Response(200, json={"hits": {
                "total": {"value": 4, "relation": "eq"},
                "hits": [
                    {"_source": {
                        "embedding_id": 88, "product_id": 1, "doc_id": 11,
                        "owner_user_id": 525, "role": 0, "source_type": 3,
                        "sync_status": 1, "doc_deleted": 0,
                    }},
                    {"_source": {
                        "embedding_id": 88, "product_id": 2, "doc_id": 12,
                        "owner_user_id": 526, "role": 0, "source_type": 3,
                        "sync_status": 1, "doc_deleted": 0,
                    }},
                    {"_source": {
                        "embedding_id": 88, "product_id": 3, "doc_id": 13,
                        "owner_user_id": 525, "role": 0, "source_type": 3,
                        "sync_status": 2, "doc_deleted": 0,
                    }},
                    {"_source": {
                        "embedding_id": 88, "product_id": 4, "doc_id": 14,
                        "owner_user_id": 525, "role": 0, "source_type": 3,
                        "sync_status": 1, "doc_deleted": 1,
                    }},
                ],
            }})
        assert request.url.path == "/products/_search"
        assert body["query"]["bool"]["should"] == [
            {"terms": {"id": [1]}},
            {"terms": {"product_id": [1]}},
            {"terms": {"productId": [1]}},
        ]
        return httpx.Response(200, json={"hits": {"hits": [
            {"_source": {"id": 1, "name": "active", "status": 1, "deleted": 0}},
        ]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    records = repo.resolve_products_by_embeddings(
        embedding_ids=[88],
        owner_user_ids=[525],
        roles=[0],
        source_types=[3],
        limit=100,
    )

    assert len(requests) == 2
    assert [record["product_id"] for record in records] == [1]


def test_embedding_resolution_falls_back_when_exact_hit_set_exceeds_limit():
    search_stat_requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        if request.url.path == "/search_stat/_search":
            search_stat_requests.append(body)
            if len(search_stat_requests) == 1:
                return httpx.Response(200, json={"hits": {
                    "total": {"value": 3, "relation": "gte"},
                    "hits": [
                        {"_source": {"embedding_id": 88, "product_id": 1}},
                        {"_source": {"embedding_id": 88, "product_id": 2}},
                    ],
                }})
            filters = body["query"]["bool"]["filter"]
            assert {"terms": {"embedding_id": [88]}} in filters
            assert {"term": {"sync_status": 1}} in filters
            assert {"term": {"doc_deleted": 0}} in filters
            assert {"terms": {"owner_user_id": [525]}} in filters
            return httpx.Response(200, json={"hits": {"hits": [
                {"_source": {
                    "embedding_id": 88, "product_id": 1, "doc_id": 11,
                    "owner_user_id": 525, "role": 0, "source_type": 3,
                    "sync_status": 1, "doc_deleted": 0,
                }},
            ]}})
        return httpx.Response(200, json={"hits": {"hits": [
            {"_source": {"id": 1, "name": "active", "status": 1, "deleted": 0}},
        ]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    records = repo.resolve_products_by_embeddings(
        embedding_ids=[88],
        owner_user_ids=[525],
        roles=[0],
        source_types=[3],
        limit=2,
    )

    assert len(search_stat_requests) == 2
    assert search_stat_requests[0]["track_total_hits"] == 3
    assert search_stat_requests[1]["track_total_hits"] is False
    assert [record["product_id"] for record in records] == [1]


def test_exact_hit_set_completeness_supports_legacy_integer_totals():
    assert SearchStatRepo._hit_set_is_complete(2, hit_count=2, limit=10) is True
    assert SearchStatRepo._hit_set_is_complete(3, hit_count=2, limit=10) is False
    assert SearchStatRepo._hit_set_is_complete(None, hit_count=2, limit=10) is False


def test_overview_reads_search_owned_metrics_without_global_product_count():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(404)
        assert request.url.path == "/search_stat/_search"
        body = json.loads(request.content)
        assert body["size"] == 0
        return httpx.Response(
            200,
            json={
                "hits": {"total": {"value": 10, "relation": "eq"}, "hits": []},
                "aggregations": {
                    "success": {"doc_count": 7},
                    "pending": {"doc_count": 2},
                    "failed": {"doc_count": 1},
                    "products": {"value": 5},
                    "success_products": {"doc_count": 7, "value": {"value": 4}},
                    "pending_products": {"doc_count": 2, "value": {"value": 1}},
                    "failed_products": {"doc_count": 1, "value": {"value": 1}},
                    "unfinished_products": {"doc_count": 3, "value": {"value": 2}},
                    "users": {"value": 3},
                    "pending_users": {"doc_count": 2, "value": {"value": 1}},
                    "failed_users": {"doc_count": 1, "value": {"value": 1}},
                    "unfinished_users": {"doc_count": 3, "value": {"value": 2}},
                    "unique_content": {"value": 8},
                    "embedding_success": {"doc_count": 7, "value": {"value": 6}},
                    "source_types": {"buckets": [{"key": 0, "doc_count": 6}, {"key": 3, "doc_count": 4}]},
                    "failure_types": {"doc_count": 1, "types": {"buckets": [{"key": "download", "doc_count": 1}]}},
                    "last_index_id": {"value": 99},
                    "last_sync_time": {"value_as_string": "2026-08-15T12:00:00"},
                    "snapshot_update_time": {"value_as_string": "2026-08-15T12:01:00"},
                },
            },
        )

    client = httpx.Client(transport=httpx.MockTransport(handler))
    repo = SearchStatRepo("https://es.test", client=client)

    result = repo.image_search_overview()

    assert result["statsSource"] == "search_stat"
    assert result["totalImages"] == 10
    assert result["successImages"] == 7
    assert result["imageSearchProducts"] == 5
    assert result["successProducts"] == 3
    assert result["totalProducts"] is None
    assert result["dedupeSavedCount"] == 2
    assert result["completedUsers"] == 1
    assert result["remainingUsers"] == 2
    assert result["embeddingSuccessCount"] == 6
    assert result["failureStats"] == [{"errorType": "download", "count": 1}]


def test_completed_reconcile_summary_controls_source_totals_without_faking_dedupe():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "total_images": 100,
                "image_search_products": 30,
                "total_users": 4,
                "normal_images": 10,
                "move_images": 90,
                "reconcile_complete": True,
                "reconciled_at": "2026-08-16T01:00:00",
            }})
        return httpx.Response(200, json={
            "hits": {"total": {"value": 20, "relation": "eq"}},
            "aggregations": {
                "success": {"doc_count": 15},
                "pending": {"doc_count": 5},
                "failed": {"doc_count": 0},
                "products": {"value": 5},
                "success_products": {"value": {"value": 4}},
                "pending_products": {"value": {"value": 1}},
                "failed_products": {"value": {"value": 0}},
                "unfinished_products": {"value": {"value": 1}},
                "users": {"value": 2},
                "pending_users": {"value": {"value": 1}},
                "failed_users": {"value": {"value": 0}},
                "unfinished_users": {"value": {"value": 1}},
                "unique_content": {"value": 12},
                "embedding_success": {"value": {"value": 12}},
                "source_types": {"buckets": []},
                "failure_types": {"types": {"buckets": []}},
                "last_index_id": {"value": 99},
                "last_sync_time": {},
                "snapshot_update_time": {},
            },
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview()

    assert result["statsSource"] == "search_stat_reconciled"
    assert result["totalImages"] == 100
    assert result["indexedImageReferenceCount"] == 20
    assert result["successImages"] == 15
    assert result["pendingImages"] == 85
    assert result["imageSearchProducts"] == 30
    assert result["totalUsers"] == 4
    assert result["dedupeSavedCount"] == 8
    assert result["transferImageStats"]["moveImages"] == 90


def test_completed_reconcile_summary_never_overrides_a_date_range():
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.method == "POST"
        return httpx.Response(200, json={
            "hits": {"total": {"value": 4}},
            "aggregations": {
                "success": {"doc_count": 3},
                "pending": {"doc_count": 1},
                "failed": {"doc_count": 0},
                "products": {"value": 2},
                "users": {"value": 1},
            },
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview(date_type="today")

    assert result["statsSource"] == "search_stat"
    assert result["totalImages"] == 4
    assert result["pendingImages"] == 1


def test_preset_date_ranges_keep_their_windows_with_a_local_utc_offset():
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )
    fixed = datetime(2026, 8, 17, 10, 30, tzinfo=timezone(timedelta(hours=8)))

    def window(date_type):
        start, end = repo._resolve_time_range(date_type, None, None, now=fixed)
        return start.isoformat(), end.isoformat()

    assert window("today") == ("2026-08-17T00:00:00+08:00", "2026-08-18T00:00:00+08:00")
    assert window("yesterday") == (
        "2026-08-16T00:00:00+08:00",
        "2026-08-17T00:00:00+08:00",
    )
    assert window("last7days") == (
        "2026-08-11T00:00:00+08:00",
        "2026-08-18T00:00:00+08:00",
    )
    assert window("last30days") == (
        "2026-07-19T00:00:00+08:00",
        "2026-08-18T00:00:00+08:00",
    )
    assert repo._resolve_time_range("total", None, None) is None
    # Bounds are instants for Elasticsearch; a naive midnight used to be read as
    # UTC and shifted every window by the container's local offset.
    # 时间窗口的过滤字段是 sync_time 而不是 index_update_time：后者镜像的关联行索引时间
    # 上游不更新时会一直冻结（导致"今日/近7日"永远 0 条），故 e49b5f5 改按 sync_time 过滤。
    bounds = [
        clause["range"]["sync_time"]
        for clause in repo._base_filters("today", None, None)
        if "range" in clause
    ][0]
    assert datetime.fromisoformat(bounds["gte"]).tzinfo is not None
    assert datetime.fromisoformat(bounds["lt"]).tzinfo is not None


def test_date_type_spelling_aliases_resolve_to_the_same_windows():
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )
    fixed = datetime(2026, 8, 17, 10, 30, tzinfo=timezone(timedelta(hours=8)))

    def window(date_type):
        start, end = repo._resolve_time_range(date_type, None, None, now=fixed)
        return start.isoformat(), end.isoformat()

    assert window("last_7_days") == window("last7days")
    assert window("7days") == window("last7days")
    assert window("30days") == window("last30days")
    # 2026-09-30（甲方反馈「近7日/近30日看着没统计」）：管理端日期单选实际发的是
    # recent7 / recent30，此前不在别名里 → 落进"未知值按当天"兜底，导致
    # 近7日/近30日的数字与今日完全相同（实测三者都是 51603，而昨日 62065）。
    assert window("recent7") == window("last7days")
    assert window("recent7") != window("today")
    assert window("recent30") == window("last30days")
    assert window("recent30") != window("today")
    assert window("recent_7_days") == window("last7days")
    assert repo._is_total_range("total") is True
    assert repo._is_total_range("today") is False


def test_custom_date_type_without_bounds_does_not_narrow_to_today():
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )

    # The management page sends dateType=custom before both ends are chosen.
    # Treating that as "today" made every click look like zero results.
    assert repo._resolve_time_range("custom", None, None) is None
    assert repo._resolve_time_range("custom", "", "   ") is None
    assert not any("range" in clause for clause in repo._base_filters("custom", None, None))


def test_custom_date_bounds_keep_one_sided_input_and_the_local_zone():
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )
    fixed = datetime(2026, 8, 17, 10, 30, tzinfo=timezone(timedelta(hours=8)))

    start, end = repo._resolve_time_range("custom", "2026-08-01", "2026-08-17", now=fixed)
    assert (start.isoformat(), end.isoformat()) == (
        "2026-08-01T00:00:00+08:00",
        "2026-08-18T00:00:00+08:00",
    )

    start_only, missing_end = repo._resolve_time_range("custom", "2026-08-01", None, now=fixed)
    assert start_only.isoformat() == "2026-08-01T00:00:00+08:00"
    assert missing_end is None

    missing_start, end_only = repo._resolve_time_range("custom", None, "2026-08-17", now=fixed)
    assert missing_start is None
    assert end_only.isoformat() == "2026-08-18T00:00:00+08:00"

    explicit = repo._parse_date_bound("2026-08-17T00:00:00Z")
    assert explicit.isoformat() == "2026-08-17T00:00:00+00:00"
    naive = repo._parse_date_bound("2026-08-17 00:00:00")
    assert naive.tzinfo is not None
    assert naive.utcoffset() == repo._local_midnight().utcoffset()


def test_completed_projection_summary_supplies_exact_status_counts():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "total_images": 100,
                "success_images": 70,
                "pending_images": 20,
                "failed_images": 10,
                "image_search_products": 40,
                "success_products": 25,
                "pending_products": 10,
                "failed_products": 8,
                "total_users": 3,
                "reconcile_complete": True,
                "projection_complete": True,
            }})
        return httpx.Response(200, json={
            "hits": {"total": {"value": 99}},
            "aggregations": {
                "success": {"doc_count": 1},
                "pending": {"doc_count": 1},
                "failed": {"doc_count": 1},
                "products": {"value": 1},
                "unfinished_products": {"value": {"value": 1}},
                "users": {"value": 1},
            },
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview()

    assert result["successImages"] == 70
    assert result["pendingImages"] == 20
    assert result["failedImages"] == 10
    assert result["successProducts"] == 25
    assert result["pendingProducts"] == 10
    assert result["failedProducts"] == 8
    assert result["projectionComplete"] is True


def test_completed_overview_snapshot_skips_association_aggregations():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append((request.method, request.url.path))
        if request.method == "GET":
            if request.url.path.endswith("/runtime:progress"):
                return httpx.Response(200, json={"_source": {
                    "doc_kind": "runtime",
                    "runtime_scope": "progress",
                    "qdrant_vector_count": 95,
                    "qdrant_valid_vector_count": 95,
                    "historical_enabled": True,
                    "historical_source_max_index_id": 1000,
                    "historical_min_index_id": 1,
                    "historical_source_index_count": 1000,
                    "historical_current_index_id": 250,
                    "historical_scanned_index_count": 750,
                    "historical_progress_percent": 75.0,
                    "historical_completed": False,
                    "historical_active_task_count": 3,
                    "worker_last_success_time": "2026-08-17T01:04:30",
                    "runtime_update_time": "2026-08-17T01:04:00",
                }})
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "total_images": 100,
                "success_images": 70,
                "pending_images": 30,
                "failed_images": 0,
                "image_search_products": 40,
                "success_products": 25,
                "pending_products": 15,
                "failed_products": 0,
                "total_users": 2,
                "indexed_associations": 100,
                "normal_images": 80,
                "move_images": 20,
                "unique_content_count": 90,
                "content_reference_count": 96,
                "embedding_success_count": 65,
                "pending_embedding_count": 25,
                "last_index_id": 123,
                "last_sync_time": "2026-08-17T01:02:03",
                "reconcile_complete": True,
                "projection_complete": True,
                "overview_complete": True,
                "reconciled_at": "2026-08-17T01:03:00",
            }})
        return httpx.Response(200, json={"hits": {"hits": [
            {"_source": {
                "doc_kind": "summary", "summary_scope": "user",
                "owner_user_id": 1, "pending_images": 0,
                "failed_images": 0, "reconcile_complete": True,
            }},
            {"_source": {
                "doc_kind": "summary", "summary_scope": "user",
                "owner_user_id": 2, "pending_images": 30,
                "failed_images": 0, "reconcile_complete": True,
            }},
        ]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview()

    assert requests == [
        ("GET", "/search_stat/_doc/summary:global"),
        ("POST", "/search_stat/_search"),
        ("GET", "/search_stat/_doc/runtime:progress"),
    ]
    assert result["statsSource"] == "search_stat_summary"
    assert result["uniqueContentCount"] == 90
    assert result["embeddingSuccessCount"] == 65
    assert result["pendingEmbeddingCount"] == 25
    assert result["dedupeSavedCount"] == 6
    assert result["totalWatermark"] == 1000
    assert result["currentWatermark"] == 123
    assert result["watermarkPendingImages"] == 877
    assert result["watermarkIndexGap"] == 877
    assert result["qdrantVectorCount"] == 95
    assert result["lastSyncTime"] == "2026-08-17T01:04:30"
    assert result["orphanVectorCount"] == 5
    assert result["historicalBackfill"]["progressPercent"] == 75.0
    assert result["completedUsers"] == 1
    assert result["remainingUsers"] == 1


def test_overview_last_sync_time_prefers_the_newest_available_source():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            if request.url.path.endswith("/runtime:progress"):
                return httpx.Response(200, json={"_source": {
                    "doc_kind": "runtime",
                    "runtime_scope": "progress",
                    "qdrant_vector_count": 10,
                    "qdrant_valid_vector_count": 10,
                    # Republished only every STATS_RUNTIME_PUBLISH_INTERVAL_SECONDS
                    # (60s) and shared by every Worker node.
                    "worker_last_success_time": "2026-08-17T01:02:03",
                }})
            return httpx.Response(200, json={"_source": {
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
                # Advanced by the Worker on every completed association batch.
                "last_sync_time": "2026-08-17T01:05:00",
                "reconcile_complete": True,
                "projection_complete": True,
                "overview_complete": True,
                "reconciled_at": "2026-08-17T01:00:00",
            }})
        return httpx.Response(200, json={"hits": {"hits": []}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview()

    assert result["lastSyncTime"] == "2026-08-17T01:05:00"


def test_latest_sync_time_compares_instants_and_ignores_missing_sources():
    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )

    assert repo._latest_sync_time(None, "") is None
    assert repo._latest_sync_time("2026-08-17T01:02:03", None) == "2026-08-17T01:02:03"
    assert (
        repo._latest_sync_time("2026-08-17T01:02:03", "2026-08-17T01:04:30")
        == "2026-08-17T01:04:30"
    )
    # 09:02:03+08:00 is 01:02:03Z, i.e. older than 01:05:00Z.
    assert (
        repo._latest_sync_time("2026-08-17T09:02:03+08:00", "2026-08-17T01:05:00Z")
        == "2026-08-17T01:05:00Z"
    )


def test_user_status_filter_is_applied_before_exact_pagination():
    requests = []

    def user_bucket(owner, success, pending, failed):
        return {
            "key": {"owner": owner},
            "doc_count": success + pending + failed,
            "success": {"doc_count": success},
            "pending": {"doc_count": pending},
            "failed": {"doc_count": failed},
            "products": {"value": 2},
            "pending_products": {"doc_count": pending, "value": {"value": 1 if pending else 0}},
            "failed_products": {"doc_count": failed, "value": {"value": 1 if failed else 0}},
            "unfinished_products": {
                "doc_count": pending + failed,
                "value": {"value": 1 if pending or failed else 0},
            },
            "latest": {"value_as_string": "2026-08-16T00:00:00"},
            "sources": {"buckets": [{"key": 0, "doc_count": success + pending + failed}]},
        }

    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(404)
        body = json.loads(request.content)
        requests.append(body)
        after = body["aggs"]["users"]["composite"].get("after")
        if after is None:
            buckets = [user_bucket(1, 3, 1, 0), user_bucket(2, 4, 0, 0)]
            after_key = {"owner": 2}
        else:
            buckets = [user_bucket(3, 3, 0, 1)]
            after_key = None
        users = {"buckets": buckets}
        if after_key:
            users["after_key"] = after_key
        return httpx.Response(200, json={"aggregations": {"users": users}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_user_stats(page=1, size=1, status="completed")

    assert len(requests) == 2
    assert result["total"] == 1
    assert result["totalExact"] is True
    assert result["statsSource"] == "search_stat"
    assert result["records"][0]["ownerUserId"] == 2
    assert result["records"][0]["successProducts"] == 2


def test_user_identity_filter_is_sent_to_es_before_pagination():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append(body)
        return httpx.Response(200, json={
            "aggregations": {
                "total_users": {"value": 0},
                "users": {"buckets": []},
            }
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_user_stats(
        owner_user_ids=[9, 7, 9],
        keyword="alice",
        date_type="today",
    )

    filters = requests[0]["query"]["bool"]["filter"]
    assert {"terms": {"owner_user_id": [7, 9]}} in filters
    assert result["total"] == 0


def test_user_reconcile_summaries_supply_missing_source_rows():
    search_calls = 0

    def handler(request: httpx.Request) -> httpx.Response:
        nonlocal search_calls
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "reconcile_complete": True,
            }})
        search_calls += 1
        if search_calls == 1:
            return httpx.Response(200, json={"aggregations": {
                "users": {"buckets": []}
            }})
        return httpx.Response(200, json={"hits": {"hits": [{"_source": {
            "doc_kind": "summary",
            "summary_scope": "user",
            "owner_user_id": 9,
            "total_images": 100,
            "image_search_products": 10,
            "move_images": 100,
            "reconcile_complete": True,
        }}]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_user_stats(status="pending")

    assert result["total"] == 1
    assert result["records"][0]["ownerUserId"] == 9
    assert result["records"][0]["totalImages"] == 100
    assert result["records"][0]["pendingImages"] == 100
    assert result["records"][0]["moveImages"] == 100


def test_user_summary_latest_image_time_prefers_incremental_worker_sync():
    record = SearchStatRepo._user_record_from_summary({
        "owner_user_id": 9,
        "reconcile_complete": True,
        "projection_complete": True,
        "reconciled_at": "2026-08-16T01:00:00",
        "last_sync_time": "2026-08-17T04:30:00+00:00",
    })

    assert record["latestImageUpdateTime"] == "2026-08-17T04:30:00+00:00"


def test_user_reconcile_preserves_overlapping_pending_and_failed_products():
    search_calls = 0

    def handler(request: httpx.Request) -> httpx.Response:
        nonlocal search_calls
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "reconcile_complete": True,
            }})
        search_calls += 1
        if search_calls == 1:
            return httpx.Response(200, json={"aggregations": {"users": {
                "buckets": [{
                    "key": {"owner": 9},
                    "doc_count": 5,
                    "success": {"doc_count": 3},
                    "pending": {"doc_count": 1},
                    "failed": {"doc_count": 1},
                    "products": {"value": 4},
                    "pending_products": {"value": {"value": 1}},
                    "failed_products": {"value": {"value": 1}},
                    "unfinished_products": {"value": {"value": 1}},
                    "sources": {"buckets": []},
                    "latest": {},
                }]
            }}})
        return httpx.Response(200, json={"hits": {"hits": [{"_source": {
            "doc_kind": "summary",
            "summary_scope": "user",
            "owner_user_id": 9,
            "total_images": 11,
            "image_search_products": 10,
            "reconcile_complete": True,
        }}]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    record = repo.image_search_user_stats()["records"][0]

    assert record["successProducts"] == 3
    assert record["failedProducts"] == 1
    assert record["pendingProducts"] == 7


def test_user_projection_summary_supplies_exact_status_counts():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "reconcile_complete": True,
                "projection_complete": True,
            }})
        return httpx.Response(200, json={"hits": {"hits": [{"_source": {
            "doc_kind": "summary",
            "summary_scope": "user",
            "owner_user_id": 9,
            "total_images": 10,
            "success_images": 6,
            "pending_images": 3,
            "failed_images": 1,
            "image_search_products": 5,
            "success_products": 2,
            "pending_products": 2,
            "failed_products": 1,
            "reconcile_complete": True,
            "projection_complete": True,
        }}]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    record = repo.image_search_user_stats()["records"][0]

    assert record["successImages"] == 6
    assert record["pendingImages"] == 3
    assert record["failedImages"] == 1
    assert record["successProducts"] == 2
    assert record["pendingProducts"] == 2
    assert record["failedProducts"] == 1
    assert record["projectionComplete"] is True


def test_image_details_resolve_product_name_from_products():
    requested_paths = []

    def handler(request: httpx.Request) -> httpx.Response:
        requested_paths.append(request.url.path)
        if request.method == "GET":
            return httpx.Response(404)
        if request.url.path == "/search_stat/_search":
            return httpx.Response(
                200,
                json={
                    "hits": {
                        "total": {"value": 1, "relation": "eq"},
                        "hits": [{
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
                                "local_key": "images/a.jpg",
                            },
                        }],
                    }
                },
            )
        assert request.url.path == "/products/_search"
        return httpx.Response(
            200,
            json={
                "hits": {
                    "hits": [{"_source": {"id": 20, "name": "白色上衣", "status": 1, "deleted": 0}}]
                }
            },
        )

    client = httpx.Client(transport=httpx.MockTransport(handler))
    repo = SearchStatRepo("https://es.test", client=client)

    result = repo.image_search_image_items(image_base_url="https://files.test")

    assert requested_paths == [
        "/search_stat/_doc/summary:global",
        "/search_stat/_search",
        "/products/_search",
    ]
    assert result["records"][0]["productName"] == "白色上衣"
    assert result["statsSource"] == "search_stat"
    assert result["records"][0]["productStatus"] == 1
    assert result["records"][0]["transferSourceType"] == "batch_transfer"
    assert result["records"][0]["imageUrl"] == "https://files.test/api/files/images/a.jpg"
    assert result["records"][0]["effectiveUpdateTime"] == "2026-08-17T04:00:00Z"
    assert result["records"][0]["sourceUpdateTime"] == "2026-08-16T16:38:39Z"


def test_image_details_fall_back_to_original_name_when_the_product_row_is_missing():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(404)
        if request.url.path == "/search_stat/_search":
            return httpx.Response(
                200,
                json={
                    "hits": {
                        "total": {"value": 1, "relation": "eq"},
                        "hits": [{
                            "_id": "10",
                            "sort": ["2026-08-17T04:00:00Z", 10],
                            "_source": {
                                "index_id": 10,
                                "product_id": 20,
                                "doc_id": 30,
                                "owner_user_id": 40,
                                "source_type": 0,
                                "sync_status": 1,
                                "original_name": "白色上衣主图.jpg",
                                "local_key": "images/a.jpg",
                            },
                        }],
                    }
                },
            )
        assert request.url.path == "/products/_search"
        # The product index has no row for this association any more (deleted or
        # not projected), so the admin list used to render an empty 商品名.
        return httpx.Response(200, json={"hits": {"hits": []}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    record = repo.image_search_image_items()["records"][0]

    assert record["productName"] == "白色上衣主图.jpg"
    assert record["originalName"] == "白色上衣主图.jpg"


def test_product_name_alias_field_and_blank_name_still_resolve():
    association = {
        "hits": {
            "total": {"value": 1, "relation": "eq"},
            "hits": [{
                "_id": "10",
                "sort": ["2026-08-17T04:00:00Z", 10],
                "_source": {
                    "index_id": 10,
                    "product_id": 20,
                    "sync_status": 1,
                    "original_name": "白色上衣主图.jpg",
                    "local_key": "images/a.jpg",
                },
            }],
        }
    }

    def run(product_source):
        def handler(request: httpx.Request) -> httpx.Response:
            if request.method == "GET":
                return httpx.Response(404)
            if request.url.path == "/search_stat/_search":
                return httpx.Response(200, json=association)
            assert request.url.path == "/products/_search"
            return httpx.Response(200, json={"hits": {"hits": [{"_source": product_source}]}})

        repo = SearchStatRepo(
            "https://es.test",
            client=httpx.Client(transport=httpx.MockTransport(handler)),
        )
        return repo.image_search_image_items()["records"][0]

    # The index is addressed through several id spellings already, so the name is
    # read the same way instead of depending on one exact field name.
    assert run({"id": 20, "product_name": "白色上衣"}).get("productName") == "白色上衣"
    assert run({"id": 20, "name": "   "}).get("productName") == "白色上衣主图.jpg"


def test_image_identity_filter_is_sent_to_es_and_allows_nickname_resolution():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append(body)
        return httpx.Response(200, json={
            "hits": {"total": {"value": 0}, "hits": []}
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_image_items(
        owner_user_ids=[9, 7, 9],
        nickname="alice",
    )

    filters = requests[0]["query"]["bool"]["filter"]
    assert {"terms": {"owner_user_id": [7, 9]}} in filters
    assert result["total"] == 0


def test_image_details_pagination_uses_unique_index_id_without_id_fielddata():
    search_requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(404)
        if request.url.path == "/search_stat/_search":
            body = json.loads(request.content)
            search_requests.append(body)
            index_id = 10 if "search_after" not in body else 9
            return httpx.Response(200, json={
                "hits": {
                    "total": {"value": 2, "relation": "eq"},
                    "hits": [{
                        "_id": str(index_id),
                        # 单键排序（index_id desc）时 ES 原样回一个元素的 sort 数组
                        "sort": [index_id],
                        "_source": {
                            "index_id": index_id,
                            "product_id": 20,
                            "doc_id": 30,
                            "owner_user_id": 40,
                            "source_type": 0,
                            "sync_status": 0,
                        },
                    }],
                }
            })
        return httpx.Response(200, json={
            "hits": {"hits": [{"_source": {
                "id": 20,
                "name": "商品",
                "status": 1,
                "deleted": 0,
            }}]}
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.image_search_image_items(page=2, size=1)

    assert result["records"][0]["indexId"] == 9
    # 排序只用自增唯一键 index_id（有 doc values）：既不需要 _id 的 fielddata，
    # 也不会因为 pending 行 sync_time 为空而把最新商品排到最后一页。
    assert [request["sort"] for request in search_requests] == [
        [{"index_id": "desc"}],
        [{"index_id": "desc"}],
    ]
    for request in search_requests:
        # 排序键里绝不出现 _id（它没有 doc values，用它排序会触发 fielddata 报错）
        for clause in request["sort"]:
            assert all(field != "_id" for field in clause), clause
    assert "search_after" not in search_requests[0]
    assert search_requests[1]["search_after"] == [10]


def test_image_details_use_completed_summary_instead_of_recounting_all_hits():
    search_requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "total_images": 20,
                "reconcile_complete": True,
                "projection_complete": True,
            }})
        if request.url.path == "/search_stat/_search":
            search_requests.append(json.loads(request.content))
            return httpx.Response(200, json={"hits": {"hits": []}})
        raise AssertionError("products must not be queried for an empty page")

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.image_search_image_items(page=1, size=5)

    assert result["total"] == 20
    assert result["records"] == []
    assert search_requests[0]["track_total_hits"] is False


def test_pending_image_details_sort_only_by_unique_index_id():
    search_requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "GET":
            return httpx.Response(200, json={"_source": {
                "doc_kind": "summary",
                "summary_scope": "global",
                "pending_images": 20_000_000,
                "reconcile_complete": True,
                "projection_complete": True,
            }})
        if request.url.path == "/search_stat/_search":
            body = json.loads(request.content)
            search_requests.append(body)
            index_id = 10 if "search_after" not in body else 9
            return httpx.Response(200, json={"hits": {"hits": [{
                "_id": str(index_id),
                "sort": [index_id],
                "_source": {
                    "index_id": index_id,
                    "product_id": 20,
                    "doc_id": 30,
                    "owner_user_id": 40,
                    "source_type": 0,
                    "sync_status": 0,
                },
            }]}})
        return httpx.Response(200, json={"hits": {"hits": [{"_source": {
            "id": 20,
            "name": "商品",
            "status": 1,
            "deleted": 0,
        }}]}})

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.image_search_image_items(page=2, size=1, status="pending")

    assert result["total"] == 20_000_000
    assert result["records"][0]["indexId"] == 9
    assert [request["sort"] for request in search_requests] == [
        [{"index_id": "desc"}],
        [{"index_id": "desc"}],
    ]
    assert search_requests[0]["track_total_hits"] is False
    assert search_requests[1]["search_after"] == [10]


def test_user_identity_filter_is_sent_to_es_before_pagination():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append(body)
        return httpx.Response(200, json={
            "aggregations": {
                "total_users": {"value": 0},
                "users": {"buckets": []},
            }
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_user_stats(
        owner_user_ids=[9, 7, 9],
        keyword="alice",
        date_type="today",
    )

    filters = requests[0]["query"]["bool"]["filter"]
    assert {"terms": {"owner_user_id": [7, 9]}} in filters
    assert result["total"] == 0


def test_image_identity_filter_is_sent_to_es_and_allows_nickname_resolution():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append(body)
        return httpx.Response(200, json={
            "hits": {"total": {"value": 0}, "hits": []}
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_image_items(
        owner_user_ids=[9, 7, 9],
        nickname="alice",
    )

    filters = requests[0]["query"]["bool"]["filter"]
    assert {"terms": {"owner_user_id": [7, 9]}} in filters
    assert result["total"] == 0


def test_image_product_name_filter_resolves_ids_from_products_before_search_stat():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append((request.url.path, body))
        if request.url.path == "/products/_search":
            # A lenient match: the analyzer tokenizes CJK names per character, so
            # "and" required every keyword character and matched nothing for a
            # slightly longer/shorter product name.
            assert body["query"] == {
                "match": {"name": {"query": "白色上衣", "operator": "or"}}
            }
            return httpx.Response(200, json={
                "hits": {
                    "total": {"value": 1, "relation": "eq"},
                    "hits": [{"_source": {"id": 20}}],
                }
            })
        assert request.url.path == "/search_stat/_search"
        return httpx.Response(200, json={
            "hits": {"total": {"value": 0, "relation": "eq"}, "hits": []}
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_image_items(keyword="白色上衣")

    assert [path for path, _body in requests] == [
        "/products/_search",
        "/search_stat/_search",
    ]
    filters = requests[1][1]["query"]["bool"]["filter"]
    assert {
        "bool": {
            "should": [
                {"match": {"original_name": "白色上衣"}},
                {"terms": {"product_id": [20]}},
            ],
            "minimum_should_match": 1,
        }
    } in filters
    assert result["statsSource"] == "search_stat"
    assert result["total"] == 0
    assert result["truncated"] is False
    assert result["matchedTotal"] == 1
    assert result["matchedTotalExact"] is True


def test_image_product_name_filter_truncates_overflow_instead_of_failing():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append((request.url.path, body))
        if request.url.path == "/products/_search":
            return httpx.Response(200, json={
                "hits": {
                    "total": {"value": 10001, "relation": "gte"},
                    "hits": [{"_source": {"id": 20}}],
                }
            })
        assert request.url.path == "/search_stat/_search"
        return httpx.Response(200, json={
            "hits": {"total": {"value": 7, "relation": "eq"}, "hits": []}
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    # A broad keyword must still render a relevance-ordered page instead of
    # turning the whole detail request into a 503.
    result = repo.image_search_image_items(keyword="商品")

    assert result["truncated"] is True
    assert result["matchedTotal"] == 10001
    assert result["matchedTotalExact"] is False
    assert result["total"] == 7
    filters = requests[1][1]["query"]["bool"]["filter"]
    assert {
        "bool": {
            "should": [
                {"match": {"original_name": "商品"}},
                {"terms": {"product_id": [20]}},
            ],
            "minimum_should_match": 1,
        }
    } in filters


# ---------------------------------------------------------------------------
# 搜图统计回归（2026-09-23）
#
# 背景（甲方反馈）：
#   1) 小程序「搜图统计」里搜不到内容 —— 纯数字关键字（货号/条码常常就是数字）
#      只被当成商品 ID 精确匹配，商品名恰好是 "123456" 的商品一条都搜不出来。
#   2) 列表头部全是「未同步」 —— 商品索引的 createTime 是东八区墙上时间，
#      search_stat 的 sync_time 是 UTC，旧实现把两者都当 UTC 比较，
#      未同步商品凭空多出 8 小时，永远排在刚同步成功的商品前面。
# ---------------------------------------------------------------------------


def test_product_stats_numeric_keyword_also_matches_text_fields():
    """纯数字关键字必须同时做「商品 ID 精确匹配」和「名称/条码文本匹配」。"""
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requests.append((request.url.path, body))
        if request.url.path.endswith("/products/_search"):
            return httpx.Response(200, json={
                "hits": {
                    "total": {"value": 1, "relation": "eq"},
                    "hits": [{"_source": {
                        "id": 588, "name": "123456",
                        "createTime": "2026-09-20T04:19:28.000",
                    }}],
                }
            })
        # search_stat 复合聚合：该商品有 3 张图、全部同步成功。
        return httpx.Response(200, json={
            "aggregations": {"products": {"buckets": [{
                "key": {"pid": 588},
                "doc_count": 3,
                "success": {"doc_count": 3},
                "pending": {"doc_count": 0},
                "failed": {"doc_count": 0},
                "syncing": {"doc_count": 0},
                "last_sync": {"value_as_string": "2026-09-20T04:20:00.000Z"},
                "last_attempt": {"value_as_string": "2026-09-20T04:20:00.000Z"},
                "recent_failure": {"hit": {"hits": {"hits": []}}},
            }]}}
        })

    repo = SearchStatRepo(
        "https://es.test",
        shop_product_alias="products",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )

    result = repo.image_search_product_stats(1054, 1, 10, None, "123456")

    # 旧实现这里只发 {"term": {"id": 123456}}，商品名 = "123456" 的商品搜不出来。
    catalog_filter = requests[0][1]["query"]["bool"]["filter"]
    assert {
        "bool": {
            "should": [
                {"term": {"id": 123456}},
                {"match": {"name": {"query": "123456", "operator": "or"}}},
                {"match": {"description": {"query": "123456", "operator": "or"}}},
                {"match": {"barcode": {"query": "123456", "operator": "or"}}},
                {"match": {"productCode": {"query": "123456", "operator": "or"}}},
            ],
            "minimum_should_match": 1,
        }
    } in catalog_filter
    assert result["total"] == 1
    assert result["records"][0]["productId"] == 588
    assert result["keywordResolvedBy"] == "product_id+shop_product_catalog"


def test_product_sort_key_aligns_catalog_create_time_with_utc_sync_time():
    """刚同步成功的商品必须排在「刚创建但还没同步」的商品前面。"""
    # 同一卖家、同一天：商品索引 createTime 是东八区墙上时间（23:29），
    # search_stat 的 lastSyncTime 是 UTC（15:36Z = 本地 23:36），同步更晚。
    synced = {
        "productId": 746224,
        "lastSyncTime": "2026-09-23T15:36:54.908Z",
        "createTime": "2026-09-23T23:29:09.000",
    }
    never_synced = {
        "productId": 735409,
        "lastSyncTime": None,
        "createTime": "2026-09-23T23:19:21.000",
    }

    assert (
        SearchStatRepo._product_sort_key(synced)
        > SearchStatRepo._product_sort_key(never_synced)
    )


def test_parse_datetime_honours_assume_tz():
    """不带时区的时间按 assume_tz 解释；带 Z 的按 UTC。"""
    repo_cls = SearchStatRepo
    local = repo_cls._parse_datetime(
        "2026-09-23T23:19:21.000", assume_tz=repo_cls.CATALOG_TZ
    )
    assert local == datetime(2026, 9, 23, 15, 19, 21, tzinfo=timezone.utc)
    utc = repo_cls._parse_datetime("2026-09-23T15:19:21.000Z")
    assert utc == local