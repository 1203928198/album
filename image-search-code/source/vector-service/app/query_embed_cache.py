"""查询图像素级嵌入缓存：同一张图（或它的裁剪变体）重复搜索时不再重复跑 CLIP。

为什么值得做
------------
CLIP 推理 P50 约 260ms/次，是"上传到返回 5 秒"（甲方第8条）里的大头。而业务上
**同一张图被反复搜索是常态**：

* 用户上传截图 → 返回若干候选区域 → 点其中一个候选再搜，
  前端会**重新上传同一张图**并带上 ``query_variant``；
* 用户返回再搜一次、或同一张图在多个入口被搜。

原实现每次都要为整图 + 各裁剪变体重新推理（N 个变体就是 N×260ms）。
本模块用「整图规范像素的 sha256 + 变体名」做键缓存嵌入向量，
第二次起直接命中，**这一路 CLIP 调用降到 0**。

为什么可以缓存
--------------
CLIP 推理是**确定性**的：同一张图同一变体，输出向量逐位一致（不像生成式模型有随机性），
所以缓存不会改变检索结果，只省时间。TTL + LRU 上限保证内存可控。

键为什么用"整图哈希 + 变体名"而不是"裁剪图哈希"
------------------------------------------------
变体都是同一张整图的裁剪，用整图哈希算一次即可；再逐个哈希裁剪图既慢又重复计算。
"""

from __future__ import annotations

import hashlib
import threading
import time
from collections import OrderedDict
from typing import Any, Dict, Iterable, List, Sequence, Tuple

# 默认上限：一条嵌入向量按 512 维 float32 估约 2KB，512 条约 1MB，可忽略不计。
DEFAULT_MAX_ENTRIES = 512
# 默认 TTL：15 分钟。截图/相册场景的重复搜索通常集中在几分钟内。
DEFAULT_TTL_SECONDS = 900.0


def image_cache_key(image: Any) -> str:
    """由图像像素算出稳定键（与文件名、上传时间无关）。

    用规范像素（同 ``canonicalize_image_pixels`` 的口径）的 sha256：
    只有像素完全一致才算同一张图，避免"相近但不相同"的图错误命中。
    """
    try:
        from .image_safety import canonicalize_image_pixels

        canonical = canonicalize_image_pixels(image)
    except Exception:
        canonical = image
    if canonical.mode != "RGB":
        canonical = canonical.convert("RGB")
    digest = hashlib.sha256(canonical.tobytes()).hexdigest()
    return digest[:32]


class QueryEmbedCache:
    """线程安全的小型 LRU + TTL 缓存（FastAPI 的同步嵌入调用跑在线程池里）。"""

    def __init__(self, max_entries: int = DEFAULT_MAX_ENTRIES, ttl_seconds: float = DEFAULT_TTL_SECONDS):
        self._max_entries = max(1, int(max_entries))
        self._ttl = max(1.0, float(ttl_seconds))
        self._items: "OrderedDict[str, Tuple[float, Any]]" = OrderedDict()
        self._lock = threading.Lock()
        self.hits = 0
        self.misses = 0

    def get_many(self, keys: Sequence[str]) -> Tuple[Dict[str, Any], List[int]]:
        """返回 (命中的键→向量, 未命中的下标列表)。"""
        found: Dict[str, Any] = {}
        missing: List[int] = []
        now = time.monotonic()
        with self._lock:
            for index, key in enumerate(keys):
                entry = self._items.get(key)
                if entry is None:
                    missing.append(index)
                    continue
                expires_at, vector = entry
                if expires_at <= now:
                    del self._items[key]
                    missing.append(index)
                    continue
                self._items.move_to_end(key)
                found[key] = vector
                self.hits += 1
            self.misses += len(missing)
        return found, missing

    def put(self, key: str, vector: Any) -> None:
        expires_at = time.monotonic() + self._ttl
        with self._lock:
            self._items[key] = (expires_at, vector)
            self._items.move_to_end(key)
            while len(self._items) > self._max_entries:
                self._items.popitem(last=False)

    def clear(self) -> None:
        with self._lock:
            self._items.clear()

    def stats(self) -> Dict[str, Any]:
        with self._lock:
            total = self.hits + self.misses
            return {
                "entries": len(self._items),
                "hits": self.hits,
                "misses": self.misses,
                "hitRate": (self.hits / total) if total else 0.0,
            }


# 进程级单例：与 deps 解耦，避免为它改动 main.py/deps 的装配顺序。
QUERY_EMBED_CACHE = QueryEmbedCache()


def build_keys(base_key: str, variant_names: Iterable[str]) -> List[str]:
    return [f"{base_key}:{name}" for name in variant_names]
