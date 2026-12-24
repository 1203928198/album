"""需求8 冷启动回归：启动预热真的覆盖"解码 + 区域提议"这条 CPU 路径，且永不阻塞启动。

背景：``maybe_warmup_embedder`` / ``maybe_warmup_qdrant``（app/main.py）只预热 CLIP 与
Qdrant，没有覆盖 Pillow 解码、exif 转正、numpy 内容投影（propose_regions）与整图像素
sha256；而这台机 swap 常用 2.5~3.6GB，空闲/重建后的首次搜图实测 7.13s（历史最坏 37.3s）。

本文件证明：
1. 启用时真的跑过各阶段（encode/decode/orient/pixel_key/region_key/regions/region_cache）
   并且真的产出区域（不是空转）；
2. 关闭时不做任何事（测试里的 SimpleNamespace settings 没有该字段 → 默认不跑）；
3. 任何一步失败都只记日志、返回 None，绝不让启动失败；
4. create_app 注册的 startup 回调按 ``should_warmup_embedder`` 的策略开关。
"""

from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.api import ApiDeps, create_app
from app.query_warmup import maybe_warmup_query_path

EXPECTED_STAGES = (
    "encode",
    "decode",
    "orient",
    "pixel_key",
    "region_key",
    "regions",
    "region_cache",
)


def test_warmup_runs_every_stage_and_actually_proposes_regions():
    settings = SimpleNamespace(search_query_variant_max=4)

    result = maybe_warmup_query_path(settings, enabled=True, width=400, height=600)

    assert result is not None
    assert set(EXPECTED_STAGES) <= set(result["stages"])
    assert result["regions"] >= 1, "预热必须真的跑出区域，否则等于没热"
    assert result["size"] == "400x600"
    assert result["pixel_key"], "预热必须算过一次整图 sha256（嵌入缓存/区域缓存共用）"
    assert result["elapsed_ms"] > 0


def test_warmup_disabled_is_a_noop():
    settings = SimpleNamespace(search_query_variant_max=4)
    assert maybe_warmup_query_path(settings, enabled=False) is None


def test_warmup_failure_never_breaks_startup(monkeypatch, caplog):
    def boom(*args, **kwargs):
        raise RuntimeError("no jpeg encoder in this image")

    monkeypatch.setattr("app.query_warmup._build_warmup_jpeg", boom)

    result = maybe_warmup_query_path(SimpleNamespace(), enabled=True)

    assert result is None
    assert "query path startup warmup failed" in caplog.text


def _client(**settings_overrides):
    settings = SimpleNamespace(
        api_max_concurrency=4,
        api_queue_size=16,
        api_node_ip="test",
        api_version="warmup-test",
        canonical_enabled=False,
        search_query_variant_max=4,
    )
    for key, value in settings_overrides.items():
        setattr(settings, key, value)
    return TestClient(
        create_app(
            ApiDeps(
                mysql_repo=SimpleNamespace(ping=lambda: None),
                qdrant_repo=SimpleNamespace(
                    ping=lambda: None, ensure_collection=lambda: None
                ),
                embedder=SimpleNamespace(),
                worker=SimpleNamespace(),
                settings=settings,
            )
        )
    )


def test_startup_hook_runs_query_warmup_only_when_policy_allows(monkeypatch):
    calls = []
    monkeypatch.setattr(
        "app.query_warmup.maybe_warmup_query_path",
        lambda settings, enabled=True: calls.append(enabled),
    )

    # 测试用的 settings 没有 service_mode/embedding_warmup_enabled → 策略判定为 disabled
    # （回调仍然被注册并执行，但 enabled=False → maybe_warmup_query_path 内部直接返回）
    with _client():
        pass
    assert calls == [False]

    # api 模式 + EMBEDDING_WARMUP_ENABLED=true → 真正预热
    with _client(service_mode="api", embedding_warmup_enabled=True, sync_worker_paused=False):
        pass
    assert calls == [False, True]

    # worker 暂停态（SYNC_WORKER_PAUSED=true）按既有策略不预热
    with _client(service_mode="worker", embedding_warmup_enabled=True, sync_worker_paused=True):
        pass
    assert calls == [False, True, False]
