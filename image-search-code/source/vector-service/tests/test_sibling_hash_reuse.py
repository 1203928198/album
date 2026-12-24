"""下载前去重（2026-10-03 改动②）的单元测试。

背景：同一张图常被多个商品/索引行引用（实测全库 3.05 行/唯一内容、当前积压 2.76 行/图）。
改动前这些重复行必须**先下载**才能算出 content_sha256、然后才发现向量已存在 → 约 2/3 的
取图带宽白烧。本组用例覆盖：已知哈希的来源与护栏、预取的行为、以及"已知哈希命中已有向量
时**绝不下载**"这条核心承诺。
"""
import sys
from datetime import datetime, timezone
from pathlib import Path
from types import SimpleNamespace

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app import sync_worker as sw  # noqa: E402
from app.mysql_repo import ProductImageIndexRow, SiblingContentHash, SyncTaskRow  # noqa: E402

DOC_TIME = datetime(2026, 10, 2, 10, 0, tzinfo=timezone.utc)
PRODUCT_TIME = datetime(2026, 10, 2, 11, 0, tzinfo=timezone.utc)
SIBLING_HASH = "a" * 64


def make_row(**overrides):
    base = dict(
        index_id=1001,
        product_id=77,
        doc_id=555,
        role=0,
        sort_num=0,
        product_status=1,
        index_update_time=DOC_TIME,
        owner_user_id=9,
        source_type=1,
        storage_type=0,
        local_key="images/product/2026/10/02/x.jpg",
        cos_key=None,
        oss_key=None,
        sha256=None,
        mime_type="image/jpeg",
        ext="jpg",
        doc_status=1,
        doc_deleted=0,
        doc_update_time=DOC_TIME,
        effective_update_time=DOC_TIME,
        content_sha256=None,
        embedding_id=None,
        embedding_status=0,
        fact_needs_refresh=False,
        product_update_time=PRODUCT_TIME,
    )
    base.update(overrides)
    return ProductImageIndexRow(**base)


class FakeMysql:
    def __init__(self, sibling_map=None, claim_result=None, raise_on_prefetch=False):
        self.sibling_map = sibling_map or {}
        self.claim_result = claim_result
        self.raise_on_prefetch = raise_on_prefetch
        self.prefetch_calls = []
        self.claim_calls = []

    def sibling_content_hashes(self, doc_ids):
        self.prefetch_calls.append(list(doc_ids))
        if self.raise_on_prefetch:
            raise RuntimeError("db down")
        return {doc: self.sibling_map[doc] for doc in doc_ids if doc in self.sibling_map}

    def claim_embedding(self, **kwargs):
        self.claim_calls.append(kwargs)
        return self.claim_result


def make_worker(mysql, **overrides):
    worker = object.__new__(sw.SyncWorker)
    worker._mysql = mysql
    worker._allow_sibling_hash_reuse = overrides.get("allow", True)
    worker._sibling_content_hashes = {}
    worker._sibling_hash_reused_total = 0
    worker._sibling_hash_guard_missed_total = 0
    worker._source_sha256_trusted = overrides.get("trusted_source", False)
    worker._canonical_pixel_hash_enabled = False
    worker._embedding_model_key = "clip"
    worker._embedding_model_version = "v1"
    worker._embedding_preprocess_version = "v1"
    worker._embedding_claim_lease_seconds = 600
    worker._image_base_url = "https://img.example.com"
    worker._image_path_prefix = "/api/files/"
    worker._embedder = SimpleNamespace(expected_dim=512)
    return worker


def sibling(hash_=SIBLING_HASH, doc_time=DOC_TIME, product_time=PRODUCT_TIME):
    return SiblingContentHash(content_sha256=hash_, doc_update_time=doc_time,
                              product_update_time=product_time)


# ---------------------------------------------------------------- 哈希来源与护栏

def test_prefers_rows_own_content_sha256():
    worker = make_worker(FakeMysql())
    row = make_row(content_sha256="b" * 64, doc_update_time=DOC_TIME)
    worker._sibling_content_hashes = {555: sibling()}
    assert worker._known_content_sha256_for_row(row) == "b" * 64
    assert worker._sibling_hash_reused_total == 0  # 用不上兄弟行


def test_uses_sibling_hash_when_row_has_none():
    worker = make_worker(FakeMysql())
    worker._sibling_content_hashes = {555: sibling()}
    assert worker._known_content_sha256_for_row(make_row()) == SIBLING_HASH
    assert worker._sibling_hash_reused_total == 1


def test_guard_rejects_sibling_hash_when_doc_was_updated():
    worker = make_worker(FakeMysql())
    worker._sibling_content_hashes = {
        555: sibling(doc_time=datetime(2026, 10, 1, tzinfo=timezone.utc))
    }
    assert worker._known_content_sha256_for_row(make_row()) is None
    assert worker._sibling_hash_guard_missed_total == 1
    assert worker._sibling_hash_reused_total == 0


def test_guard_rejects_sibling_hash_when_product_was_updated():
    worker = make_worker(FakeMysql())
    worker._sibling_content_hashes = {
        555: sibling(product_time=datetime(2026, 9, 9, tzinfo=timezone.utc))
    }
    assert worker._known_content_sha256_for_row(make_row()) is None
    assert worker._sibling_hash_guard_missed_total == 1


def test_switch_off_disables_sibling_reuse():
    worker = make_worker(FakeMysql(), allow=False)
    worker._sibling_content_hashes = {555: sibling()}
    assert worker._known_content_sha256_for_row(make_row()) is None
    assert worker.sibling_hash_stats()["enabled"] is False


# ---------------------------------------------------------------- 预取行为

def test_prefetch_only_asks_for_rows_without_their_own_hash():
    mysql = FakeMysql(sibling_map={555: sibling()})
    worker = make_worker(mysql)
    rows = [
        make_row(index_id=1, doc_id=555),
        make_row(index_id=2, doc_id=556, content_sha256="c" * 64),
        make_row(index_id=3, doc_id=557),
    ]
    worker._load_sibling_content_hashes(rows)
    assert mysql.prefetch_calls == [[555, 557]]
    assert worker._sibling_content_hashes == {555: sibling()}


def test_prefetch_failure_degrades_to_no_sibling_hashes():
    mysql = FakeMysql(raise_on_prefetch=True)
    worker = make_worker(mysql)
    worker._load_sibling_content_hashes([make_row()])
    assert worker._sibling_content_hashes == {}


# ------------------------------------------------- 核心承诺：命中已有向量时绝不下载

def test_known_sibling_hash_hits_existing_vector_without_downloading():
    filled = {"reused": []}
    mysql = FakeMysql(
        sibling_map={555: sibling()},
        claim_result=(4242, 1, 987654, "lease-token", True),  # 已存在向量：status=1 + point_id
    )
    worker = make_worker(mysql)
    worker._load_sibling_content_hashes([make_row()])

    def boom(*args, **kwargs):
        filled["reused"].append("downloaded")
        raise AssertionError("命中已有向量时不允许下载")

    worker._download_with_retries = boom
    worker._reuse_canonical_point = lambda *a, **k: filled["reused"].append("reused") or True
    worker._is_doc_valid = lambda row: True
    worker._measure_image_size = lambda *a, **k: None

    class FakeClient:
        pass

    task = SyncTaskRow(
        id=1, task_key="index:1001", task_type="index", index_id=1001,
        product_id=77, doc_id=555, retry_count=0, lease_token="lease-token",
    )
    result = worker._prepare_canonical_row(FakeClient(), task, make_row())
    assert result is True
    assert "downloaded" not in filled["reused"], "命中已有向量却发生了下载"
    assert filled["reused"] == ["reused"]
    # 用来查库的哈希必须是兄弟行的哈希
    assert mysql.claim_calls and mysql.claim_calls[0]["content_sha256"] == SIBLING_HASH


def test_guard_miss_still_falls_back_to_download(monkeypatch):
    """护栏拦下兄弟哈希（doc 被改过）时，必须回落到"下载 + 自己算哈希"。"""
    downloaded = {"n": 0}
    mysql = FakeMysql(
        sibling_map={555: sibling(doc_time=datetime(2026, 1, 1, tzinfo=timezone.utc))},
        claim_result=(1, 0, None, "lease-token", True),
    )
    worker = make_worker(mysql)
    worker._load_sibling_content_hashes([make_row()])

    def fake_download(*args, **kwargs):
        downloaded["n"] += 1
        raise RuntimeError("停止在这里：证明已经进入下载路径")

    worker._download_with_retries = fake_download
    worker._is_doc_valid = lambda row: True
    worker._measure_image_size = lambda *a, **k: None

    class FakeClient:
        pass

    task = SyncTaskRow(
        id=1, task_key="index:1001", task_type="index", index_id=1001,
        product_id=77, doc_id=555, retry_count=0, lease_token="lease-token",
    )
    with pytest.raises(RuntimeError):
        worker._prepare_canonical_row(FakeClient(), task, make_row())
    assert downloaded["n"] == 1
    assert worker._sibling_hash_guard_missed_total == 1
