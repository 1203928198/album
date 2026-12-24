"""需求8 回归：``propose_regions`` 在单请求内只能算一次，同一张图重复请求不再重算。

背景：``/search/products`` 一次请求里有 **3 个** 调用点都会走到
``_query_image_variant_boxes()``（入口 query_variant 校验、检索内部、响应组装），
而单次 ``propose_regions`` 在 1440×1920 上是 70~115ms 的纯 CPU 工作
（容器内基准见 ``F:\\AI\\DP\\_b_py\\micro_primitives.out.txt``）。

本文件证明三层：
1. 破掉两层缓存 → 一次请求真的调用 3 次（这就是改动前的行为，作为基线）；
2. 两层都在 → 同一请求只调用 1 次；换一张不同内容的图必须重新算（键按像素 sha256）；
3. 输出必须与直接调用 ``propose_regions`` 的结果逐字节一致（缓存不改变检索结果，
   前端 ``query_variant`` / ``candidateId`` 依赖这个确定性）。
"""

from io import BytesIO
from types import SimpleNamespace

from fastapi.testclient import TestClient
from PIL import Image

from app.api import ApiDeps, create_app
from app.query_region_cache import QUERY_REGION_CACHE, QueryRegionMemo
from app.query_regions import propose_regions, propose_regions_call_count, region_id

# 两张内容不同的测试图（白底 + 纯色内容块，块高宽都 >= 120 才会被 propose_regions 采纳）
BLOCKS_A = ((40, 40, 360, 260), (40, 320, 360, 560))
BLOCKS_B = ((40, 40, 380, 200), (40, 260, 380, 420), (40, 460, 380, 580))
COLORS = ("red", "blue", "green", "orange", "purple")


def _image_bytes(blocks=BLOCKS_A, size=(400, 600)) -> bytes:
    image = Image.new("RGB", size, "white")
    for index, box in enumerate(blocks):
        image.paste(COLORS[index % len(COLORS)], box)
    buffer = BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


class FakeEmbedder:
    def embed_pils(self, images):
        return [[0.1, 0.2] for _ in images]

    def embed_pil(self, image):
        return [0.1, 0.2]


class FakeCanonicalQdrant:
    def ensure_collection(self):
        return None

    def search_unfiltered_batch(
        self, vectors, top_k, model_key=None, model_version=None, preprocess_version=None
    ):
        return [[{"id": 88, "score": 0.91, "payload": {}}] for _ in vectors]


class FakeLegacyQdrant:
    def search_batch(self, **kwargs):
        return [[] for _ in kwargs.get("vectors", [])]

    def search(self, **kwargs):
        return []


class FakeEsRepo:
    def resolve_products_by_embeddings(self, **kwargs):
        return [
            {
                "embedding_id": 88,
                "product_id": 5420643,
                "role": 0,
                "doc_id": 1,
                "matched_doc_id": 1,
                "matched_image_url": "https://img.test/indexed.jpg",
            }
        ]


def make_client(**overrides):
    settings = SimpleNamespace(
        search_query_variant_max=4,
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
        search_default_roles="0",
        search_role_score_weights="0:1.0",
        search_default_min_score=0.5,
        worker_stats_history_max_hours=720,
    )
    for key, value in overrides.items():
        setattr(settings, key, value)
    return TestClient(
        create_app(
            ApiDeps(
                mysql_repo=SimpleNamespace(),
                qdrant_repo=FakeLegacyQdrant(),
                embedder=FakeEmbedder(),
                worker=SimpleNamespace(),
                settings=settings,
                canonical_qdrant_repo=FakeCanonicalQdrant(),
                search_stat_repo=FakeEsRepo(),
            )
        )
    )


def _post_products(client, content, variant=None):
    url = "/search/products?top_k_images=10&top_k_products=5"
    if variant:
        url += f"&query_variant={variant}"
    return client.post(url, files={"file": ("query.png", content, "image/png")})


def _expected_region_ids(content, max_variants=4):
    image = Image.open(BytesIO(content)).convert("RGB")
    boxes = [
        box
        for box in propose_regions(image, max_regions=max_variants - 1)
        if box[2] - box[0] >= 120 and box[3] - box[1] >= 120
    ]
    return ["full", *[region_id(box) for box in boxes]], boxes


def test_search_products_calls_propose_regions_three_times_when_caches_are_off(monkeypatch):
    """基线：关掉请求级记忆 + 内容缓存，一次请求确实计算 3 次（= 改动前的行为）。"""
    QUERY_REGION_CACHE.clear()
    monkeypatch.setattr(QueryRegionMemo, "get_variants", lambda *args, **kwargs: None)
    monkeypatch.setattr(QueryRegionMemo, "put_variants", lambda *args, **kwargs: None)
    monkeypatch.setattr(QUERY_REGION_CACHE, "get", lambda *args, **kwargs: None)

    response = _post_products(make_client(), _image_bytes())
    assert response.status_code == 200

    before = propose_regions_call_count()
    _post_products(make_client(), _image_bytes(size=(420, 640)))
    assert propose_regions_call_count() - before == 3


def test_search_products_reuses_one_region_proposal_per_request():
    """两层缓存都在：一次请求 3 个调用点 → 只真正计算 1 次。"""
    QUERY_REGION_CACHE.clear()
    content = _image_bytes()
    expected_ids, expected_boxes = _expected_region_ids(content)
    assert len(expected_boxes) == 2, "测试图必须真的能propose出区域，否则这个用例等于没测"

    client = make_client()
    before = propose_regions_call_count()
    response = _post_products(client, content)
    assert response.status_code == 200
    assert propose_regions_call_count() - before == 1

    regions = response.json()["query_variant_regions"]
    assert [region["id"] for region in regions] == expected_ids
    assert [(r["left"], r["top"], r["right"], r["bottom"]) for r in regions] == [
        (0, 0, 400, 600),
        *expected_boxes,
    ]


def test_same_image_repeat_request_is_served_from_content_cache():
    """同一张图重复搜（上传截图 → 点候选再搜）：这一路 propose_regions 归零。"""
    QUERY_REGION_CACHE.clear()
    content = _image_bytes()
    client = make_client()

    first = _post_products(client, content)
    assert first.status_code == 200
    after_first = propose_regions_call_count()

    second = _post_products(client, content)
    assert second.status_code == 200
    assert propose_regions_call_count() == after_first
    assert first.json()["query_variant_regions"] == second.json()["query_variant_regions"]

    # 换一张**内容不同**的图必须重新计算（键是像素 sha256，不会误命中）
    third = _post_products(client, _image_bytes(blocks=BLOCKS_B))
    assert third.status_code == 200
    assert propose_regions_call_count() == after_first + 1
    assert third.json()["query_variant_regions"] != first.json()["query_variant_regions"]


def test_query_variant_selection_still_validates_and_filters_with_cache():
    """缓存不能改变 400 校验与 query_variant 过滤行为。"""
    QUERY_REGION_CACHE.clear()
    content = _image_bytes()
    client = make_client()

    regions = _post_products(client, content).json()["query_variant_regions"]
    selected_id = regions[1]["id"]

    ok = _post_products(client, content, variant=selected_id)
    assert ok.status_code == 200
    assert [region["id"] for region in ok.json()["query_variant_regions"]] == [selected_id]

    bad = _post_products(client, content, variant="region_1_2_3_4")
    assert bad.status_code == 400


def test_small_image_and_single_variant_never_propose_regions():
    """小图（任一边 < 160）与 max_variants=1：与改动前一样完全不跑 propose_regions。"""
    QUERY_REGION_CACHE.clear()
    small = _image_bytes(size=(32, 32))
    before = propose_regions_call_count()
    response = _post_products(make_client(), small)
    assert response.status_code == 200
    assert propose_regions_call_count() == before
    assert [r["id"] for r in response.json()["query_variant_regions"]] == ["full"]

    QUERY_REGION_CACHE.clear()
    before = propose_regions_call_count()
    response = _post_products(make_client(search_query_variant_max=1), _image_bytes())
    assert response.status_code == 200
    assert propose_regions_call_count() == before
    assert [r["id"] for r in response.json()["query_variant_regions"]] == ["full"]


def test_legacy_search_route_also_uses_one_region_proposal():
    """/search 是另一条入口（legacy 嵌入检索），同样只能算一次。"""
    QUERY_REGION_CACHE.clear()
    content = _image_bytes()
    client = make_client(canonical_enabled=False)
    before = propose_regions_call_count()
    response = client.post(
        "/search?top_k=10",
        files={"file": ("query.png", content, "image/png")},
    )
    assert response.status_code == 200
    assert propose_regions_call_count() - before == 1
