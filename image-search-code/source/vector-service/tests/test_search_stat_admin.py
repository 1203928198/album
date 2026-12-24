import json
from datetime import datetime

import httpx

from app.search_stat_admin import SearchStatIndexAdmin


def test_admin_creates_strict_index_and_publishes_summaries():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if request.method == "HEAD":
            return httpx.Response(404)
        if request.method == "PUT":
            body = json.loads(request.content)
            assert body["mappings"]["dynamic"] == "strict"
            return httpx.Response(200, json={"acknowledged": True})
        lines = request.content.decode().strip().splitlines()
        assert len(lines) == 4
        assert json.loads(lines[1])["summary_scope"] == "global"
        assert json.loads(lines[3])["owner_user_id"] == 7
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    assert admin.ensure_index("search_stat_v1") is True
    written = admin.publish_reconcile_summary(
        "search_stat_v1",
        {
            "total_images": 10,
            "image_search_products": 3,
            "total_users": 1,
            "configured_users": 1,
            "complete": True,
            "users": [{"owner_user_id": 7, "total_images": 10, "complete": True}],
        },
    )
    assert written == 2
    assert [request.method for request in requests] == ["HEAD", "PUT", "POST"]


def test_admin_cannot_manage_an_unrelated_index():
    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(lambda _: httpx.Response(500))),
    )
    try:
        admin.ensure_index("products")
    except ValueError as error:
        assert "search_stat" in str(error)
    else:
        raise AssertionError("writer must be restricted to the search_stat family")


def test_admin_publishes_runtime_progress_without_product_data():
    def handler(request: httpx.Request) -> httpx.Response:
        lines = request.content.decode().strip().splitlines()
        action = json.loads(lines[0])
        document = json.loads(lines[1])
        assert action["index"]["_id"] == "runtime:progress"
        assert document["doc_kind"] == "runtime"
        assert document["historical_current_index_id"] == 250
        assert document["historical_state_update_time"] == "2026-08-17T07:42:55"
        assert document["worker_last_success_time"] == "2026-08-17T07:43:01"
        assert document["qdrant_vector_count"] == 95
        assert "product_name" not in document
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    written = admin.publish_runtime_progress(
        "search_stat_v1",
        historical={
            "sourceMaxIndexId": 1000,
            "minIndexId": 1,
            "sourceIndexCount": 1000,
            "currentIndexId": 250,
            "scannedIndexCount": 750,
            "progressPercent": 75,
            "completed": False,
            "stateUpdateTime": "2026-08-17 07:42:55",
            "lastSuccessfulSyncTime": "2026-08-17 07:43:01",
            "activeTaskCount": 3,
        },
        qdrant_vector_count=95,
        qdrant_valid_vector_count=95,
        historical_enabled=True,
        worker_last_success_time="2026-08-17 07:43:01",
    )
    assert written == 1


def test_admin_publishes_node_specific_worker_runtime():
    def handler(request: httpx.Request) -> httpx.Response:
        lines = request.content.decode().strip().splitlines()
        assert len(lines) == 4
        progress = json.loads(lines[1])
        worker_action = json.loads(lines[2])
        worker = json.loads(lines[3])
        assert progress["runtime_scope"] == "progress"
        assert worker_action["index"]["_id"].startswith("runtime:worker:")
        assert worker["runtime_scope"] == "worker"
        assert worker["worker_node_id"] == "secondary-test"
        assert worker["worker_processed_per_hour"] == 7200.0
        assert "product_name" not in worker
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    written = admin.publish_runtime_progress(
        "search_stat_v1",
        historical={},
        qdrant_vector_count=10,
        qdrant_valid_vector_count=10,
        historical_enabled=True,
        worker_last_success_time="2026-08-19T14:00:00+00:00",
        worker={
            "worker_node_id": "secondary-test",
            "worker_node_ip": "175.178.57.33",
            "worker_role": "secondary",
            "worker_processed_per_hour": 7200.0,
            "worker_started_time": "2026-08-19T13:00:00+00:00",
            "worker_last_heartbeat_time": "2026-08-19T14:00:05+00:00",
        },
    )
    assert written == 2


def test_admin_publishes_idempotent_worker_hour_documents():
    document_ids = []

    def handler(request: httpx.Request) -> httpx.Response:
        lines = request.content.decode().strip().splitlines()
        assert len(lines) == 4
        action = json.loads(lines[2])
        document = json.loads(lines[3])
        document_ids.append(action["index"]["_id"])
        assert document["runtime_scope"] == "worker_hour"
        assert document["worker_node_id"] == "secondary-test"
        assert document["worker_node_ip"] == "175.178.57.33"
        assert document["worker_hour_bucket"] == "2026-08-21T10:00:00+00:00"
        assert document["worker_hour_processed_count"] == 7200
        assert document["worker_hour_vector_completed_count"] == 3300
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    payload = {
        "worker_node_id": "secondary-test",
        "worker_node_ip": "175.178.57.33",
        "worker_role": "secondary",
        "worker_instance_id": "instance-1",
        "worker_hour_bucket": "2026-08-21T10:00:00+00:00",
        "worker_hour_processed_count": 7200,
        "worker_hour_vector_completed_count": 3300,
    }

    first = admin.publish_runtime_progress(
        "search_stat_v1",
        historical={},
        qdrant_vector_count=10,
        qdrant_valid_vector_count=10,
        historical_enabled=True,
        worker_last_success_time=None,
        worker_hours=[payload],
    )
    second = admin.publish_runtime_progress(
        "search_stat_v1",
        historical={},
        qdrant_vector_count=10,
        qdrant_valid_vector_count=10,
        historical_enabled=True,
        worker_last_success_time=None,
        worker_hours=[payload],
    )

    assert first == 2
    assert second == 2
    assert document_ids[0].startswith("runtime:worker-hour:")
    assert document_ids[0] == document_ids[1]


def test_admin_updates_mapping_for_an_existing_index():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if request.method == "HEAD":
            return httpx.Response(200)
        assert request.url.path == "/search_stat_v1/_mapping"
        body = json.loads(request.content)
        assert "worker_node_id" in body["properties"]
        assert "worker_node_ip" in body["properties"]
        assert "product_id" not in body["properties"]
        return httpx.Response(200, json={"acknowledged": True})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    assert admin.ensure_index("search_stat_v1") is False
    assert [request.method for request in requests] == ["HEAD", "PUT"]


def test_association_dates_are_serialized_as_iso8601():
    def handler(request: httpx.Request) -> httpx.Response:
        lines = request.content.decode().strip().splitlines()
        document = json.loads(lines[1])
        assert document["index_update_time"] == "2026-08-04T22:30:03"
        assert document["update_time"] == "2026-08-04T22:30:03"
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    written = admin.index_associations("search_stat_v1", [{
        "index_id": 1,
        "index_update_time": datetime(2026, 8, 4, 22, 30, 3),
        "update_time": "2026-08-04 22:30:03",
    }])

    assert written == 1


def test_completed_associations_update_details_and_summary_once():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if request.url.path == "/search_stat_v1/_mget":
            return httpx.Response(200, json={"docs": [{
                "_id": "association:7",
                "found": True,
                "_source": {
                    "owner_user_id": 11,
                    "sync_status": 0,
                },
            }]})
        lines = request.content.decode().strip().splitlines()
        return httpx.Response(200, json={"errors": False, "items": [
            {"update": {"status": 200}}
            for _ in range(len(lines) // 2)
        ]})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = admin.sync_completed_associations(
        "search_stat_v1",
        [{
            "index_id": 7,
            "product_id": 8,
            "doc_id": 9,
            "owner_user_id": 11,
            "embedding_id": 12,
            "content_sha256": "a" * 64,
        }],
        synced_at="2026-08-17 12:00:00",
    )

    assert result == {"updated": 1, "transitions": 1, "new_associations": 0}
    association_lines = requests[1].content.decode().strip().splitlines()
    association = json.loads(association_lines[1])["doc"]
    assert association["sync_status"] == 1
    assert association["embedding_status"] == 1
    assert association["sync_time"] == "2026-08-17T12:00:00"
    summary_lines = requests[2].content.decode().strip().splitlines()
    global_update = json.loads(summary_lines[1])
    user_update = json.loads(summary_lines[3])
    assert global_update["script"]["params"]["delta"] == {
        "success_images": 1,
        "pending_images": -1,
    }
    assert user_update["script"]["params"]["delta"] == {
        "success_images": 1,
        "pending_images": -1,
    }


def test_completed_association_retry_does_not_increment_summary_twice():
    requests = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if request.url.path == "/search_stat_v1/_mget":
            return httpx.Response(200, json={"docs": [{
                "_id": "association:7",
                "found": True,
                "_source": {"owner_user_id": 11, "sync_status": 1},
            }]})
        return httpx.Response(200, json={"errors": False, "items": []})

    admin = SearchStatIndexAdmin(
        "https://es.test",
        "writer",
        "secret",
        client=httpx.Client(transport=httpx.MockTransport(handler)),
    )
    result = admin.sync_completed_associations(
        "search_stat_v1",
        [{"index_id": 7, "owner_user_id": 11, "embedding_id": 12}],
        synced_at="2026-08-17T12:00:00Z",
    )

    assert result == {"updated": 1, "transitions": 0, "new_associations": 0}
    assert len(requests) == 2
