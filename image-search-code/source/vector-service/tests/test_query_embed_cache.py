"""query_embed_cache 的回归测试（需求8：重复搜索不再重复跑 CLIP）。

可用 pytest 跑，也可直接 python 运行。
"""

from __future__ import annotations

import os
import sys
import threading
import time

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "app"))

from query_embed_cache import QueryEmbedCache, build_keys, image_cache_key  # noqa: E402


def _image(color, size=(64, 64)):
    return Image.new("RGB", size, color)


def test_same_image_same_key():
    assert image_cache_key(_image("red")) == image_cache_key(_image("red"))


def test_different_pixels_different_key():
    assert image_cache_key(_image("red")) != image_cache_key(_image("blue"))


def test_key_is_content_based_not_object_based():
    """两张内容相同的独立对象必须同键（缓存才可能命中）。"""
    first = Image.new("RGB", (32, 32), (10, 20, 30))
    second = Image.new("RGB", (32, 32), (10, 20, 30))
    assert first is not second
    assert image_cache_key(first) == image_cache_key(second)


def test_first_call_misses_then_second_call_hits():
    """模拟 api.py 的真实调用形态：整图哈希 + 各变体名。"""
    cache = QueryEmbedCache()
    keys = build_keys(image_cache_key(_image("red")), ["full", "region_0_0_10_10", "region_0_10_10_20"])

    found, missing = cache.get_many(keys)
    assert found == {} and missing == [0, 1, 2], "首次应全部未命中"
    for index, key in enumerate(keys):
        cache.put(key, [float(index)])

    found, missing = cache.get_many(keys)
    assert missing == [], "第二次应全部命中（这一路 CLIP 调用降为 0）"
    assert [found[key] for key in keys] == [[0.0], [1.0], [2.0]]


def test_partial_hit_returns_only_missing_indexes():
    cache = QueryEmbedCache()
    cache.put("a:full", [1.0])
    found, missing = cache.get_many(["a:full", "a:other", "b:full"])
    assert found == {"a:full": [1.0]}
    assert missing == [1, 2]


def test_ttl_expiry_causes_miss():
    cache = QueryEmbedCache(ttl_seconds=1)
    cache.put("k", [1.0])
    assert cache.get_many(["k"])[1] == []
    time.sleep(1.05)
    assert cache.get_many(["k"])[1] == [0], "过期后必须重新计算，不能返回陈旧向量"


def test_lru_eviction_keeps_size_bounded():
    cache = QueryEmbedCache(max_entries=2)
    for name in ("a", "b", "c"):
        cache.put(name, [name])
    assert cache.stats()["entries"] == 2
    # 最早写入的 a 应被淘汰
    assert cache.get_many(["a"])[1] == [0]
    assert cache.get_many(["c"])[1] == []


def test_hit_rate_stats():
    cache = QueryEmbedCache()
    cache.put("k", [1.0])
    cache.get_many(["k"])
    cache.get_many(["nope"])
    stats = cache.stats()
    assert stats["hits"] == 1 and stats["misses"] == 1
    assert abs(stats["hitRate"] - 0.5) < 1e-9


def test_thread_safety_under_concurrency():
    cache = QueryEmbedCache(max_entries=64)
    errors = []

    def worker(offset):
        try:
            for i in range(200):
                key = f"k{(i + offset) % 32}"
                cache.get_many([key])
                cache.put(key, [float(i)])
        except Exception as error:  # pragma: no cover
            errors.append(error)

    threads = [threading.Thread(target=worker, args=(index,)) for index in range(8)]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    assert not errors, f"并发下不应抛异常：{errors}"
    assert cache.stats()["entries"] <= 64


if __name__ == "__main__":
    failures = 0
    for name, func in sorted(globals().items()):
        if name.startswith("test_") and callable(func):
            try:
                func()
                print(f"ok   - {name}")
            except AssertionError as error:
                failures += 1
                print(f"FAIL - {name}: {error}")
    print("query_embed_cache tests passed" if not failures else f"query_embed_cache: {failures} failed")
    sys.exit(1 if failures else 0)
