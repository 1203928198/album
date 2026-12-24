"""按来源的待同步数（甲方需求：一键转存待同步 / 批量转存待同步 / 自动转存 / 搬家待同步）。

原来 overview 只返回各来源的图片**总数**，管理端把这四个数字当「待同步」展示，
必然偏大（已同步的图片也被算进去）。这里锁三件事：

1. 聚合路径：同一次 overview 查询里按 source_type + sync_status=0 出数；
2. 快照路径：summary 文档没有状态分布，必须走一次轻量聚合，且进程内缓存；
3. 取不到 ≠ 0：聚合缺失或 ES 异常时 ``available=false``，页面显示「-」。
"""

import httpx

from app.search_stat_repo import SearchStatRepo


def _base_aggregations(source_pending=None):
    aggregations = {
        "success": {"doc_count": 7},
        "pending": {"doc_count": 2},
        "failed": {"doc_count": 1},
        "products": {"value": 3},
        "success_products": {"value": {"value": 2}},
        "pending_products": {"value": {"value": 1}},
        "failed_products": {"value": {"value": 0}},
        "unfinished_products": {"value": {"value": 1}},
        "users": {"value": 2},
        "pending_users": {"value": {"value": 1}},
        "failed_users": {"value": {"value": 0}},
        "unfinished_users": {"value": {"value": 1}},
        "unique_content": {"value": 6},
        "embedding_success": {"value": {"value": 6}},
        "pending_embeddings": {"value": {"value": 0}},
        "source_types": {
            "buckets": [
                {"key": 0, "doc_count": 1},
                {"key": 1, "doc_count": 5},
                {"key": 2, "doc_count": 3},
                {"key": 3, "doc_count": 1},
            ]
        },
        "failure_types": {"types": {"buckets": []}},
        "last_index_id": {"value": 99},
        "last_sync_time": {"value_as_string": "2026-08-15T12:00:00"},
        "snapshot_update_time": {"value_as_string": "2026-08-15T12:01:00"},
    }
    if source_pending is not None:
        aggregations["source_pending"] = {"buckets": source_pending}
    return aggregations


def test_overview_returns_pending_counts_per_transfer_source():
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.method == "POST"
        return httpx.Response(200, json={
            "hits": {"total": {"value": 10}},
            "aggregations": _base_aggregations(source_pending=[
                {"key": 1, "doc_count": 5, "pending": {"doc_count": 4}},
                {"key": 2, "doc_count": 3, "pending": {"doc_count": 2}},
                {"key": 3, "doc_count": 2, "pending": {"doc_count": 1}},
                {"key": 4, "doc_count": 1, "pending": {"doc_count": 0}},
            ]),
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview(date_type="today")

    stats = result["transferPendingStats"]
    assert stats["available"] is True
    assert stats["movePendingImages"] == 4
    assert stats["oneClickPendingImages"] == 2
    assert stats["batchPendingImages"] == 1
    assert stats["autoPendingImages"] == 0
    # 总数仍然保留在 transferImageStats，用于核对「总数 vs 待同步」
    assert result["transferImageStats"]["moveImages"] == 5


def test_overview_marks_source_pending_unavailable_when_aggregation_is_missing():
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(200, json={
            "hits": {"total": {"value": 10}},
            "aggregations": _base_aggregations(),
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = repo.image_search_overview(date_type="today")

    stats = result["transferPendingStats"]
    assert stats["available"] is False
    assert stats["oneClickPendingImages"] is None


def test_source_pending_counts_are_cached_and_fail_soft():
    calls = []

    def handler(request: httpx.Request) -> httpx.Response:
        calls.append(request.url.path)
        return httpx.Response(200, json={
            "aggregations": {"source_types": {"buckets": [
                {"key": 1, "doc_count": 7},
                {"key": 2, "doc_count": 3},
            ]}},
        })

    repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    assert repo._source_pending_counts() == {1: 7, 2: 3}
    # 15 秒 TTL 内第二次直接命中缓存，不再打 ES
    assert repo._source_pending_counts() == {1: 7, 2: 3}
    assert len(calls) == 1

    def broken(request: httpx.Request) -> httpx.Response:
        return httpx.Response(500)

    broken_repo = SearchStatRepo(
        "https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(broken)),
    )
    # ES 挂了必须返回 None，让页面显示「-」而不是「待同步 0 张」
    assert broken_repo._source_pending_counts() is None
