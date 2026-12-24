import json

import httpx

from app.search_stat_status_catchup import (
    _patch_batch,
    _refresh_image_summary_counts,
)


def test_patch_batch_updates_existing_and_counts_missing():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        return httpx.Response(200, json={
            "errors": True,
            "items": [
                {"update": {"status": 200}},
                {"update": {"status": 404, "error": {"type": "document_missing_exception"}}},
            ],
        })

    with httpx.Client(transport=httpx.MockTransport(handler)) as client:
        updated, missing = _patch_batch(
            client,
            "https://es.test",
            "search_stat_test_v1",
            [
                {"index_id": 7, "sync_status": 1, "embedding_id": 8},
                {"index_id": 9, "sync_status": 2, "error_type": "download"},
            ],
        )

    assert (updated, missing) == (1, 1)
    lines = requests[0].content.decode().strip().splitlines()
    assert json.loads(lines[0])["update"]["_id"] == "association:7"
    assert json.loads(lines[1])["doc"]["sync_status"] == 1


def test_refresh_summary_uses_exact_association_counts():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if request.url.path.endswith("/_search"):
            return httpx.Response(200, json={
                "hits": {"total": {"value": 10, "relation": "eq"}, "hits": []},
                "aggregations": {
                    "statuses": {"buckets": {
                        "pending": {"doc_count": 6},
                        "success": {"doc_count": 3},
                        "failed": {"doc_count": 1},
                    }},
                    "users": {"buckets": [{
                        "key": 11,
                        "doc_count": 10,
                        "statuses": {"buckets": {
                            "pending": {"doc_count": 6},
                            "success": {"doc_count": 3},
                            "failed": {"doc_count": 1},
                        }},
                    }]},
                },
            })
        return httpx.Response(200, json={"errors": False, "items": []})

    with httpx.Client(transport=httpx.MockTransport(handler)) as client:
        result = _refresh_image_summary_counts(
            client, "https://es.test", "search_stat_test_v1"
        )

    assert result == {
        "total_images": 10,
        "indexed_associations": 10,
        "success_images": 3,
        "pending_images": 6,
        "failed_images": 1,
    }
    lines = requests[1].content.decode().strip().splitlines()
    assert json.loads(lines[1])["doc"]["success_images"] == 3
    assert json.loads(lines[3])["doc"]["pending_images"] == 6
