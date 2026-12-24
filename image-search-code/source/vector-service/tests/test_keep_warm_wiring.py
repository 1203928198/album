"""保温线程在 create_app 里的接线测试（不只是单元测试）。

要锁死的三件事：
1. `KEEP_WARM_ENABLED` / `KEEP_WARM_INTERVAL_SECONDS` 真的到达运行时；
2. 未配置（裸 SimpleNamespace，等于测试与旧部署）时**不会**偷偷起线程，且 `/health` 结构稳定；
3. worker 模式或 `EMBEDDING_WARMUP_ENABLED=false` 时不保温（与启动预热的策略一致）。
"""

from __future__ import annotations

import time
from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.api import ApiDeps, build_keep_warm_task, create_app


class OkRepo:
    def ping(self):
        return None

    def ensure_collection(self):
        return None


class RecordingRepo(OkRepo):
    def __init__(self):
        self.warmup_calls = []

    def warmup_search(self, vector, **kwargs):
        self.warmup_calls.append({"vector": list(vector), **kwargs})


class RecordingEmbedder:
    def __init__(self):
        self.batch_sizes = []

    def warmup(self, batch_size: int = 1):
        self.batch_sizes.append(batch_size)
        return [0.0] * 4


class NoopEmbedder:
    def warmup(self, batch_size: int = 1):
        return [0.0] * 4


def build_app(**overrides):
    settings = SimpleNamespace(
        api_max_concurrency=1,
        api_queue_size=1,
        api_node_ip="117.72.65.165",
        api_version="20260930-keep-warm-test",
        mysql_dsn="mysql+pymysql://user:pass@db/ht_db",
    )
    for key, value in overrides.items():
        setattr(settings, key, value)
    return create_app(
        ApiDeps(
            mysql_repo=OkRepo(),
            qdrant_repo=OkRepo(),
            embedder=NoopEmbedder(),
            worker=object(),
            settings=settings,
        )
    )


def test_health_reports_keep_warm_disabled_when_not_configured():
    # 这个分支就是"测试环境/旧部署"的形态：没有 keep_warm_* 字段 → 不保温，且 /health 仍稳定
    app = build_app()
    payload = TestClient(app).get("/health").json()
    assert payload["keep_warm"] == {"enabled": False, "running": False}


def test_keep_warm_disabled_by_explicit_switch():
    app = build_app(keep_warm_enabled=False, embedding_warmup_enabled=True)
    with TestClient(app) as client:
        payload = client.get("/health").json()
    assert payload["keep_warm"]["enabled"] is False
    assert payload["keep_warm"]["running"] is False


def test_keep_warm_disabled_when_interval_is_zero():
    app = build_app(
        keep_warm_enabled=True,
        keep_warm_interval_seconds=0,
        embedding_warmup_enabled=True,
    )
    with TestClient(app) as client:
        payload = client.get("/health").json()
    assert payload["keep_warm"]["enabled"] is False


def test_keep_warm_disabled_when_embedding_warmup_is_off():
    # 与启动预热共用同一套策略：EMBEDDING_WARMUP_ENABLED=false 时两者都不跑
    app = build_app(
        keep_warm_enabled=True,
        keep_warm_interval_seconds=240,
        embedding_warmup_enabled=False,
    )
    with TestClient(app) as client:
        payload = client.get("/health").json()
    assert payload["keep_warm"]["enabled"] is False


def test_keep_warm_starts_in_api_mode_and_is_visible_on_health():
    app = build_app(
        service_mode="api",
        keep_warm_enabled=True,
        keep_warm_interval_seconds=240,
        embedding_warmup_enabled=True,
        search_query_variant_max=4,
    )
    with TestClient(app) as client:
        payload = client.get("/health").json()["keep_warm"]
    assert payload["enabled"] is True
    assert payload["interval_seconds"] == 240.0
    assert payload["running"] is True
    # 首个 tick 默认等一个间隔（启动预热已经跑过一次），所以此刻还没有 tick
    assert payload["ticks"] == 0
    assert payload["failures"] == 0
    time.sleep(0)


def test_keep_warm_stays_off_in_worker_mode():
    app = build_app(
        service_mode="worker",
        sync_worker_paused=True,
        keep_warm_enabled=True,
        keep_warm_interval_seconds=240,
        embedding_warmup_enabled=True,
    )
    with TestClient(app) as client:
        payload = client.get("/health").json()["keep_warm"]
    assert payload["enabled"] is False


def test_keep_warm_task_warms_embedding_and_qdrant_even_in_read_only_mode():
    """一次保温必须真的热到 CLIP 与 Qdrant。

    回归的是：若按 ``qdrant_read_only``（生产 `.env` 里恒为 true）跳过 Qdrant 检索路径，
    保温就只热了"解码 + 区域提议"，而 Qdrant 的冷读恰恰是"空闲后第一搜"的一大块。
    """
    embedder = RecordingEmbedder()
    repo = RecordingRepo()
    deps = ApiDeps(
        mysql_repo=OkRepo(),
        qdrant_repo=repo,
        embedder=embedder,
        worker=object(),
        settings=SimpleNamespace(
            qdrant_read_only=True,
            search_query_variant_max=4,
            service_mode="api",
        ),
    )

    result = build_keep_warm_task(deps)()

    assert embedder.batch_sizes == [4]
    assert result["embedding"] is True
    assert result["qdrant"] is True
    assert len(repo.warmup_calls) == 1
    # 与启动预热同形：单点检索、带 payload
    assert repo.warmup_calls[0]["top_k"] == 1
    assert repo.warmup_calls[0]["batch_size"] == 1
    assert repo.warmup_calls[0]["with_payload"] is True
    # 查询路径（解码 + 区域提议）也要热到，并带回耗时
    assert result["query_path_ms"] >= 0.0
    assert "regions" in result


def test_keep_warm_task_uses_canonical_repo_when_canonical_is_active():
    embedder = RecordingEmbedder()
    legacy_repo = RecordingRepo()
    canonical_repo = RecordingRepo()
    deps = ApiDeps(
        mysql_repo=OkRepo(),
        qdrant_repo=legacy_repo,
        embedder=embedder,
        worker=object(),
        settings=SimpleNamespace(
            canonical_enabled=True,
            embedding_model_key="clip",
            embedding_model_version="clip-vit-base-patch32-v1",
            embedding_preprocess_version="v1",
            search_query_variant_max=2,
        ),
        canonical_qdrant_repo=canonical_repo,
    )

    result = build_keep_warm_task(deps)()

    assert result["qdrant"] is True
    assert legacy_repo.warmup_calls == []
    assert len(canonical_repo.warmup_calls) == 1
    assert canonical_repo.warmup_calls[0]["model_key"] == "clip"
    assert embedder.batch_sizes == [2]


def test_keep_warm_task_is_quiet_when_embedder_has_no_warmup():
    """embedder 不支持预热时不能抛异常（否则每 4 分钟报一次错）。"""
    deps = ApiDeps(
        mysql_repo=OkRepo(),
        qdrant_repo=RecordingRepo(),
        embedder=object(),
        worker=object(),
        settings=SimpleNamespace(search_query_variant_max=4),
    )

    result = build_keep_warm_task(deps)()

    assert result["embedding"] is False
    assert "qdrant" not in result
