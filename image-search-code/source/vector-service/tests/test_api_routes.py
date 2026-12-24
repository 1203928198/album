from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.api import ApiDeps, create_app


class FakeEmbedder:
    def embed_pils(self, images):
        return [[0.1, 0.2] for _ in images]


class FakeCanonicalQdrant:
    def ensure_collection(self):
        return None

    def search_unfiltered_batch(
        self,
        vectors,
        top_k,
        model_key=None,
        model_version=None,
        preprocess_version=None,
    ):
        assert model_key == "clip"
        assert model_version == "model-v1"
        assert preprocess_version == "preprocess-v1"
        return [
            [
                {"id": 88, "score": 0.91, "payload": {}},
                {"id": 99, "score": 0.70, "payload": {}},
            ]
            for _ in vectors
        ]


def make_client(
    mysql_repo=None,
    qdrant_repo=None,
    canonical_qdrant_repo=None,
    search_stat_repo=None,
    **settings_overrides,
):
    settings = SimpleNamespace(
        search_query_variant_max=1,
        embedding_model_key="clip",
        embedding_model_version="model-v1",
        embedding_preprocess_version="preprocess-v1",
        api_max_concurrency=4,
        api_queue_size=16,
        maintenance_operations_enabled=False,
        management_api_token="",
        canonical_enabled=True,
        canonical_dual_write=False,
        canonical_collection="canonical-test",
        qdrant_collection="legacy-test",
        stats_overview_cache_ttl_seconds=0,
        image_base_url="",
        image_path_prefix="/api/files/",
        search_default_roles="0,1,2,3",
        search_role_score_weights="0:1.10,1:1.00,2:0.95",
        search_default_min_score=0.7,
        worker_stats_history_max_hours=720,
    )
    for key, value in settings_overrides.items():
        setattr(settings, key, value)
    app = create_app(
        ApiDeps(
            mysql_repo=mysql_repo or SimpleNamespace(),
            qdrant_repo=qdrant_repo or SimpleNamespace(),
            embedder=FakeEmbedder(),
            worker=SimpleNamespace(),
            settings=settings,
            canonical_qdrant_repo=canonical_qdrant_repo or FakeCanonicalQdrant(),
            search_stat_repo=search_stat_repo,
        )
    )
    return TestClient(app)


def test_search_embeddings_returns_internal_candidate_protocol():
    from io import BytesIO

    from PIL import Image

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    response = make_client().post(
        "/search/embeddings?top_k=100&min_score=0.8",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 200
    server_timing = response.headers["server-timing"]
    for stage in (
        "queue",
        "decode",
        "clip",
        "qdrant",
        "es_assoc",
        "es_product",
        "mysql",
        "serialize",
        "total",
    ):
        assert f"{stage};dur=" in server_timing
    body = response.json()
    assert body["model_version"] == "model-v1"
    assert body["candidates"] == [
        {
            "embedding_id": 88,
            "score": 0.91,
            "raw_score": 0.91,
            "query_variant": "full",
        }
    ]
    assert body["query_variant_regions"] == [
        {"id": "full", "left": 0, "top": 0, "right": 32, "bottom": 32}
    ]


def _screenshot_with_two_cards() -> bytes:
    """造一张"截图里有两块商品内容"的图：白底 + 上下两块噪声卡片。

    需求7 之后候选区域是按图像内容提议的，纯白图没有任何内容可切，
    因此这里必须用带内容的合成图，才能验证"能切出区域"这件事。
    """
    from io import BytesIO

    import numpy as np
    from PIL import Image

    canvas = np.full((900, 400, 3), 255, dtype=np.uint8)
    rng = np.random.default_rng(20260917)
    for top, bottom in ((80, 400), (470, 800)):
        block = np.tile(np.array([90, 150, 200], dtype=np.int16), (bottom - top, 340, 1))
        block = np.clip(block + rng.integers(-40, 41, size=(bottom - top, 340, 3)), 0, 255)
        canvas[top:bottom, 30:370, :] = block.astype(np.uint8)
    output = BytesIO()
    Image.fromarray(canvas).save(output, format="PNG")
    return output.getvalue()


def test_search_embeddings_returns_candidate_regions_for_screenshot():
    response = make_client(search_query_variant_max=4).post(
        "/search/embeddings?top_k=10",
        files={"file": ("screenshot.png", _screenshot_with_two_cards(), "image/png")},
    )

    assert response.status_code == 200
    regions = response.json()["query_variant_regions"]
    assert regions[0] == {"id": "full", "left": 0, "top": 0, "right": 400, "bottom": 900}
    # 需求7：候选区域改为按图像内容提议（背景估计 + 行/列投影），不再是写死的百分比矩形。
    # 这里断言结构而不是具体坐标：至少切出一块，且 id 形如 region_<left>_<top>_<right>_<bottom>。
    cropped = regions[1:]
    assert cropped, f"应至少切出一个内容区域，实际 {regions}"
    for region in cropped:
        assert region["id"].startswith("region_"), f"区域 id 应为内容派生：{region}"
        assert region["right"] > region["left"] and region["bottom"] > region["top"]


def test_search_embeddings_can_search_one_selected_screenshot_region():
    image_bytes = _screenshot_with_two_cards()
    first = make_client(search_query_variant_max=4).post(
        "/search/embeddings?top_k=10",
        files={"file": ("screenshot.png", image_bytes, "image/png")},
    )
    assert first.status_code == 200
    # 取第一次返回的其中一个内容区域 id。这里同时隐含断言了"确定性"：
    # 同一张图第二次上传必须算出同样的 id，否则下面这个请求会被判为未知区域。
    selected = first.json()["query_variant_regions"][1]["id"]

    response = make_client(search_query_variant_max=4).post(
        f"/search/embeddings?top_k=10&query_variant={selected}",
        files={"file": ("screenshot.png", image_bytes, "image/png")},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["query_variants"] == [selected]
    assert [region["id"] for region in body["query_variant_regions"]] == [selected]
    assert body["candidates"][0]["query_variant"] == selected


def test_search_embeddings_rejects_unknown_screenshot_region():
    from io import BytesIO

    from PIL import Image

    output = BytesIO()
    Image.new("RGB", (400, 900), "white").save(output, format="PNG")
    response = make_client(search_query_variant_max=4).post(
        "/search/embeddings?top_k=10&query_variant=missing-region",
        files={"file": ("screenshot.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 400
    assert response.json()["detail"] == "invalid query_variant"


def test_search_embeddings_returns_timed_service_unavailable_for_qdrant_failure():
    from io import BytesIO

    from PIL import Image

    class UnavailableCanonicalQdrant:
        def ensure_collection(self):
            raise TimeoutError("backend timeout")

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    response = make_client(canonical_qdrant_repo=UnavailableCanonicalQdrant()).post(
        "/search/embeddings?top_k=10",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 503
    assert response.json() == {"detail": "vector search is temporarily unavailable"}
    server_timing = response.headers["server-timing"]
    assert "clip;dur=" in server_timing
    assert "qdrant;dur=" in server_timing
    assert "total;dur=" in server_timing


def test_search_products_expands_canonical_embeddings_with_es_projection_even_if_setting_is_legacy():
    from io import BytesIO

    from PIL import Image

    class ProjectionRepo:
        def __init__(self):
            self.calls = []

        def resolve_products_by_embeddings(self, **kwargs):
            self.calls.append(kwargs)
            assert kwargs["embedding_ids"] == [88]
            assert kwargs["owner_user_ids"] == [525]
            assert kwargs["product_status"] == 1
            assert kwargs["roles"] == [0, 1, 2, 3]
            assert kwargs["source_types"] is None
            assert kwargs["limit"] >= 100
            return [
                {
                    "embedding_id": 88,
                    "product_id": 5420643,
                    "role": 0,
                    "doc_id": 6143591,
                    "matched_doc_id": 6143591,
                    "matched_image_url": "/api/files/images/product/indexed.jpg",
                }
            ]

    class LegacySearchMustNotRun:
        def search_batch(self, **kwargs):
            raise AssertionError("canonical product search should not query legacy payloads after a match")

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    repo = ProjectionRepo()
    response = make_client(
        mysql_repo=SimpleNamespace(
            resolve_products_by_embeddings=lambda **kwargs: (_ for _ in ()).throw(
                AssertionError("product association must never query MySQL")
            )
        ),
        qdrant_repo=LegacySearchMustNotRun(),
        search_stat_repo=repo,
        # A settings test double can still carry an obsolete value; the route
        # must remain ES-only and must not branch on it.
        stats_store="mysql",
    ).post(
        "/search/products?top_k_images=10&top_k_products=5&min_score=0.8&visible_user_ids=525",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["product_ids"] == [5420643]
    assert body["empty"] is False
    assert body["applied_filters"]["search_mode"] == "canonical"
    assert body["applied_filters"]["query_variants"] == ["full"]
    assert repo.calls
    item = body["items"][0]
    assert item["product_id"] == 5420643
    assert item["raw_score"] == 0.91
    assert abs(item["score"] - 1.001) < 0.000001
    assert item["roles"] == [0]
    assert item["matched_doc_id"] == 6143591
    assert item["matched_image_url"] == "/api/files/images/product/indexed.jpg"


def test_search_products_uses_es_projection_without_mysql_fallback():
    from io import BytesIO

    from PIL import Image

    class MysqlMustNotRun:
        def resolve_products_by_embeddings(self, **kwargs):
            raise AssertionError("ES mode must not fall back to MySQL")

    class EsProjectionRepo:
        def __init__(self):
            self.calls = []

        def resolve_products_by_embeddings(self, **kwargs):
            self.calls.append(kwargs)
            return [{
                "embedding_id": 88,
                "product_id": 5420643,
                "role": 0,
                "doc_id": 6143591,
                "matched_doc_id": 6143591,
                "matched_image_url": "https://img.test/indexed.jpg",
            }]

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    es_repo = EsProjectionRepo()
    response = make_client(
        mysql_repo=MysqlMustNotRun(),
        search_stat_repo=es_repo,
        stats_store="es",
    ).post(
        "/search/products?top_k_images=10&top_k_products=5&min_score=0.8",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 200
    assert response.json()["product_ids"] == [5420643]
    assert es_repo.calls
    assert "es;dur=" in response.headers["server-timing"]
    assert "mysql;dur=0.0" in response.headers["server-timing"]


def test_search_products_propagates_es_failure_without_mysql_fallback():
    from io import BytesIO

    from PIL import Image

    class MysqlMustNotRun:
        def resolve_products_by_embeddings(self, **kwargs):
            raise AssertionError("ES failure must not fall back to MySQL")

    class FailingEsProjectionRepo:
        def resolve_products_by_embeddings(self, **kwargs):
            raise RuntimeError("ES projection unavailable")

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    client = make_client(
        mysql_repo=MysqlMustNotRun(),
        search_stat_repo=FailingEsProjectionRepo(),
        stats_store="es",
    )

    response = client.post(
        "/search/products?top_k_images=10&top_k_products=5&min_score=0.8",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 500
    assert response.json()["detail"] == "search failed: ES projection unavailable"


def test_search_products_does_not_use_legacy_payload_when_es_has_no_match():
    from io import BytesIO

    from PIL import Image

    class MysqlMustNotRun:
        def resolve_products_by_embeddings(self, **kwargs):
            raise AssertionError("ES mode must not fall back to MySQL")

    class EmptyEsProjectionRepo:
        def resolve_products_by_embeddings(self, **kwargs):
            return []

    class LegacySearchMustNotRun:
        def search_batch(self, **kwargs):
            raise AssertionError("ES mode must not fall back to legacy product payloads")

    output = BytesIO()
    Image.new("RGB", (32, 32), "white").save(output, format="PNG")
    response = make_client(
        mysql_repo=MysqlMustNotRun(),
        qdrant_repo=LegacySearchMustNotRun(),
        search_stat_repo=EmptyEsProjectionRepo(),
        stats_store="es",
    ).post(
        "/search/products?top_k_images=10&top_k_products=5&min_score=0.8",
        files={"file": ("query.png", output.getvalue(), "image/png")},
    )

    assert response.status_code == 200
    assert response.json()["empty"] is True


def test_management_writes_are_closed_without_a_token():
    response = make_client().post("/sync/rebuild-facts")

    assert response.status_code == 404


def test_management_stats_are_closed_without_a_token():
    client = make_client()

    for path in (
        "/stats",
        "/stats/overview",
        "/stats/canonical",
        "/stats/workers",
        "/stats/workers/history",
        "/stats/users",
        "/stats/images",
    ):
        response = client.get(path)
        assert response.status_code == 503, path


def test_management_stats_forward_resolved_owner_user_ids():
    calls = []

    class StatsRepo:
        def image_search_user_stats(self, **kwargs):
            calls.append(("users", kwargs))
            return {"records": [], "total": 0}

        def image_search_image_items(self, **kwargs):
            calls.append(("images", kwargs))
            return {"records": [], "total": 0}

    client = make_client(
        search_stat_repo=StatsRepo(),
        management_api_token="test-token",
        stats_store="es",
    )
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    users = client.get("/stats/users?ownerUserIds=7,9", headers=headers)
    images = client.get(
        "/stats/images?ownerUserIds=7,9&nickname=alice",
        headers=headers,
    )

    assert users.status_code == 200
    assert images.status_code == 200
    assert calls[0][1]["owner_user_ids"] == [7, 9]
    assert calls[1][1]["owner_user_ids"] == [7, 9]
    assert calls[1][1]["nickname"] == "alice"


def test_mysql_stats_mode_never_reenables_management_fallback():
    calls = []

    class MysqlStatsRepo:
        def image_search_user_stats(self, **kwargs):
            calls.append(kwargs)
            return {"records": [], "total": 0}

    response = make_client(
        mysql_repo=MysqlStatsRepo(),
        management_api_token="test-token",
        stats_store="mysql",
    ).get(
        "/stats/users?keyword=alice&ownerUserIds=7,9",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 503
    assert "will not fall back to MySQL" in response.json()["detail"]
    assert calls == []


def test_management_stats_reject_invalid_owner_user_ids():
    client = make_client(management_api_token="test-token")
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    for path in ("/stats/users", "/stats/images"):
        response = client.get(f"{path}?ownerUserIds=7,bad", headers=headers)
        assert response.status_code == 400


def test_management_stats_reject_unsafe_owner_user_id_filters():
    client = make_client(management_api_token="test-token")
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    negative = client.get("/stats/users?ownerUserIds=-1", headers=headers)
    too_many = client.get(
        "/stats/users?ownerUserIds=" + ",".join(str(value) for value in range(1, 202)),
        headers=headers,
    )

    assert negative.status_code == 400
    assert too_many.status_code == 400


def test_worker_stats_are_read_from_search_stat():
    class WorkerStatsRepo:
        def worker_stats(self, stale_after_seconds):
            assert stale_after_seconds == 240
            return {"total": 2, "active": 2, "items": []}

    response = make_client(
        search_stat_repo=WorkerStatsRepo(),
        management_api_token="test-token",
    ).get(
        "/stats/workers?staleAfterSeconds=240",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 200
    assert response.json()["active"] == 2


def test_canonical_stats_are_read_from_search_stat_without_mysql_counters():
    class MysqlMustNotRun:
        def canonical_runtime_stats(self):
            raise AssertionError("canonical management statistics must not query MySQL")

    class CanonicalStatsRepo:
        def canonical_runtime_stats(self):
            return {
                "statsSource": "search_stat_runtime",
                "runtimeUpdateTime": "2026-08-24T08:00:00Z",
            }

    class CountableCanonicalQdrant(FakeCanonicalQdrant):
        def count_points(self, exact=True):
            return 123

    response = make_client(
        mysql_repo=MysqlMustNotRun(),
        search_stat_repo=CanonicalStatsRepo(),
        canonical_qdrant_repo=CountableCanonicalQdrant(),
        management_api_token="test-token",
    ).get(
        "/stats/canonical",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 200
    assert response.json()["statsSource"] == "search_stat_runtime"
    assert response.json()["qdrantVectorCount"] == 123


def test_worker_history_is_read_from_search_stat():
    class WorkerHistoryRepo:
        def worker_history(self, hours):
            assert hours == 24
            return {"hours": 24, "items": [{"processedCount": 11158}]}

    response = make_client(
        search_stat_repo=WorkerHistoryRepo(),
        management_api_token="test-token",
    ).get(
        "/stats/workers/history?hours=24",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 200
    assert response.json()["items"][0]["processedCount"] == 11158


def test_worker_history_rejects_ranges_beyond_configured_retention():
    response = make_client(
        search_stat_repo=SimpleNamespace(),
        management_api_token="test-token",
        worker_stats_history_max_hours=24,
    ).get(
        "/stats/workers/history?hours=25",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 422


def test_full_refresh_is_not_an_online_mode():
    client = make_client(management_api_token="test-token")
    response = client.post(
        "/stats/refresh?mode=full",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 422


def test_manual_seed_and_sync_stay_closed_outside_maintenance_window():
    client = make_client(management_api_token="test-token")
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    seed_response = client.post("/sync/seed-pending", headers=headers)
    run_once_response = client.post("/sync/run-once", headers=headers)

    assert seed_response.status_code == 503
    assert run_once_response.status_code == 503


def test_overview_reads_snapshot_without_live_qdrant_count():
    class SnapshotRepo:
        def image_search_overview(self, **kwargs):
            assert kwargs.get("qdrant_vector_count") is None
            assert kwargs.get("qdrant_valid_vector_count") is None
            return {"totalImages": 6_688_352, "statsSource": "image_search_snapshot"}

    class NoLiveCountQdrant(FakeCanonicalQdrant):
        def count_points(self, exact=True):
            raise AssertionError("overview must not query live Qdrant counts")

    response = make_client(
        search_stat_repo=SnapshotRepo(),
        canonical_qdrant_repo=NoLiveCountQdrant(),
        management_api_token="test-token",
    ).get(
        "/stats/overview",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 200
    assert response.json()["totalImages"] == 6_688_352
    assert response.json()["liveQdrantCountQueried"] is False


def test_overview_uses_short_singleflight_cache():
    calls = []

    class SnapshotRepo:
        def image_search_overview(self, **kwargs):
            calls.append(kwargs)
            return {"totalImages": 6_688_352}

    client = make_client(
        search_stat_repo=SnapshotRepo(),
        management_api_token="test-token",
        stats_overview_cache_ttl_seconds=60,
    )
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    first = client.get("/stats/overview?dateType=total", headers=headers)
    second = client.get("/stats/overview?dateType=total", headers=headers)

    assert first.status_code == 200
    assert second.status_code == 200
    assert calls == [{"date_type": "total", "start_date": None, "end_date": None}]


def test_stats_backfill_returns_service_unavailable_instead_of_scanning_facts():
    class BackfillingRepo:
        def image_search_overview(self, **kwargs):
            raise RuntimeError("incremental statistics backfill is not complete")

        def image_search_user_stats(self, **kwargs):
            raise RuntimeError("incremental statistics backfill is not complete")

        def image_search_image_items(self, **kwargs):
            raise RuntimeError("incremental statistics backfill is not complete")

    client = make_client(
        search_stat_repo=BackfillingRepo(),
        management_api_token="test-token",
    )
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    for path in ("/stats/overview", "/stats/users", "/stats/images"):
        response = client.get(path, headers=headers)
        assert response.status_code == 503
        assert "backfill is not complete" in response.json()["detail"]


def test_es_stats_failure_never_falls_back_to_mysql():
    class FailingSearchStatRepo:
        def image_search_overview(self, **kwargs):
            raise RuntimeError("search_stat unavailable")

    class MysqlMustNotRun:
        def image_search_overview(self, **kwargs):
            raise AssertionError("ES statistics must never fall back to MySQL")

    response = make_client(
        mysql_repo=MysqlMustNotRun(),
        search_stat_repo=FailingSearchStatRepo(),
        management_api_token="test-token",
        stats_store="es",
    ).get(
        "/stats/overview",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 503
    assert "search_stat unavailable" in response.json()["detail"]


def test_refresh_only_clears_search_stat_cache_without_mysql_work():
    calls = []

    class MysqlMustNotRun:
        def refresh_stats_snapshot(self, **kwargs):
            calls.append(kwargs)
            raise AssertionError("management refresh must not execute MySQL statistics")

    class NoIncrementalWorker:
        def refresh_incremental_facts(self):
            raise AssertionError("stats refresh must not scan incremental facts")

        def seed_incremental_tasks(self):
            raise AssertionError("stats refresh must not seed worker tasks")

    response = TestClient(
        create_app(
            ApiDeps(
                mysql_repo=MysqlMustNotRun(),
                qdrant_repo=SimpleNamespace(),
                embedder=FakeEmbedder(),
                worker=NoIncrementalWorker(),
                settings=SimpleNamespace(
                    management_api_token="test-token",
                    maintenance_operations_enabled=False,
                    api_max_concurrency=4,
                    api_queue_size=16,
                    canonical_enabled=True,
                    canonical_dual_write=False,
                    canonical_collection="canonical-test",
                    qdrant_collection="legacy-test",
                ),
                canonical_qdrant_repo=FakeCanonicalQdrant(),
                search_stat_repo=SimpleNamespace(),
            )
        )
    ).post(
        "/stats/refresh",
        headers={"X-Image-Search-Admin-Token": "test-token"},
    )

    assert response.status_code == 200
    assert response.json()["mode"] == "stats"
    assert response.json()["statsSource"] == "search_stat"
    assert calls == []


def test_management_stats_refuse_mysql_when_search_stat_is_unconfigured():
    class MysqlMustNotRun:
        def image_search_overview(self, **kwargs):
            raise AssertionError("management statistics must never query MySQL")

    client = make_client(
        mysql_repo=MysqlMustNotRun(),
        management_api_token="test-token",
        stats_store="mysql",
    )
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    overview = client.get("/stats/overview", headers=headers)
    refresh = client.post("/stats/refresh", headers=headers)

    assert overview.status_code == 503
    assert refresh.status_code == 503
    assert "will not fall back to MySQL" in overview.json()["detail"]
    assert "MySQL statistics refresh is disabled" in refresh.json()["detail"]


def test_management_stats_forward_resolved_owner_user_ids_to_es_only():
    calls = []

    class StatsRepo:
        def image_search_user_stats(self, **kwargs):
            calls.append(("users", kwargs))
            return {"records": [], "total": 0, "statsSource": "search_stat"}

        def image_search_image_items(self, **kwargs):
            calls.append(("images", kwargs))
            return {"records": [], "total": 0, "statsSource": "search_stat"}

    client = make_client(
        search_stat_repo=StatsRepo(),
        management_api_token="test-token",
        stats_store="es",
    )
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    users = client.get("/stats/users?ownerUserIds=7,9", headers=headers)
    images = client.get(
        "/stats/images?ownerUserIds=7,9&nickname=alice",
        headers=headers,
    )

    assert users.status_code == 200
    assert images.status_code == 200
    assert calls[0][1]["owner_user_ids"] == [7, 9]
    assert calls[1][1]["owner_user_ids"] == [7, 9]
    assert calls[1][1]["nickname"] == "alice"


def test_management_stats_reject_invalid_owner_user_id_filters():
    client = make_client(management_api_token="test-token")
    headers = {"X-Image-Search-Admin-Token": "test-token"}

    for path in ("/stats/users", "/stats/images"):
        invalid = client.get(f"{path}?ownerUserIds=7,bad", headers=headers)
        negative = client.get(f"{path}?ownerUserIds=-1", headers=headers)
        too_many = client.get(
            f"{path}?ownerUserIds=" + ",".join(str(value) for value in range(1, 202)),
            headers=headers,
        )
        assert invalid.status_code == 400
        assert negative.status_code == 400
        assert too_many.status_code == 400
