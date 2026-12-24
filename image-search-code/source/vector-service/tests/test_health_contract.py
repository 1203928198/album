from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.api import ApiDeps, create_app


class FailingRepo:
    def ping(self):
        raise RuntimeError("mysql+pymysql://secret-user:secret-pass@db/internal")

    def ensure_collection(self):
        raise RuntimeError("qdrant-api-key=secret")


def test_health_does_not_disclose_backend_errors():
    app = create_app(
        ApiDeps(
            mysql_repo=FailingRepo(),
            qdrant_repo=FailingRepo(),
            embedder=object(),
            worker=object(),
            settings=SimpleNamespace(
                api_max_concurrency=1,
                api_queue_size=1,
                api_node_ip="117.72.65.165",
                api_version="20260830-test",
            ),
        )
    )

    response = TestClient(app).get("/health")
    assert response.status_code == 200
    payload = response.json()
    assert payload["ok"] is False
    assert payload["mysql_ok"] is False
    assert payload["qdrant_ok"] is False
    assert payload["admission"] == {
        "concurrency": 1,
        "queue_size": 1,
        "active": 0,
        "waiting": 0,
    }
    assert payload["status"] == "error"
    assert payload["node_ip"] == "117.72.65.165"
    assert payload["version"] == "20260830-test"
    assert payload["started_at"].endswith("+00:00")
    assert payload["last_heartbeat_time"].endswith("+00:00")
    assert payload["uptime_seconds"] >= 0
