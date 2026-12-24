"""查询图候选区域（``propose_regions``）的复用缓存 + 单请求记忆。

为什么值得做
------------
``propose_regions``（``app/query_regions.py``）是纯 numpy 的内容分析：背景色众数估计 +
行/列投影。在 1440×1920 的截图上实测单次 **70~115ms**（容器内基准见
``F:\\AI\\DP\\_b_py\\micro_primitives.out.txt``），而它**每请求被调用了 3 次**：

* ``/search*`` 入口的 ``query_variant`` 校验一次（结果被丢弃，只为 400 分支）；
* 检索内部 ``_search_variants`` / ``_search_canonical_embedding_candidates`` → ``_query_image_variants`` 一次；
* 响应组装 ``_query_image_variant_regions`` 一次。

三处输入完全相同（同一张请求图、同一 ``max_variants``、实现里没有随机数），
所以后两次是**纯重复计算**。同一张图被重复搜索（上传截图 → 点候选再搜）时，
每一轮又是 3 次。

本模块提供两层复用，**都不改变任何输出**（同一张图 → 逐字节相同的区域列表）：

1. :class:`QueryRegionCache`：进程级 LRU + TTL 缓存，键 = 整图规范像素的 sha256
   （复用 ``query_embed_cache.image_cache_key``）+ ``max_variants``；
2. :class:`QueryRegionMemo`：**单请求内**的记忆（由 ``app/api.py`` 的中间件按请求创建），
   命中时连 sha256 都不必再算 → 每请求 3 次降到 1 次。

为什么缓存是安全的
------------------
* 键用「像素 sha256 + max_variants」，不用文件名/大小/上传时间：只有像素完全一致才命中。
  ``image_cache_key`` 内部先 ``ImageOps.exif_transpose`` 再转 RGB，与
  ``_query_image_variant_boxes`` 喂给 ``propose_regions`` 的口径**一致**，
  所以「EXIF 旋转过的同一张图」也会正确命中同一份区域；
* ``propose_regions`` 自身就声明"确定性：同一张图两次调用结果逐字节一致"
  （前端 ``query_variant`` / ``candidateId`` 依赖服务端重算能匹配上），因此缓存不改变检索结果；
* 区域列表本身极小（≤6 个 4 元组），LRU 上限保证内存可忽略。
"""

from __future__ import annotations

import threading
import time
from collections import OrderedDict
from typing import Any, Dict, List, Optional, Tuple

try:  # 包内导入
    from .query_embed_cache import image_cache_key
except ImportError:  # 直接以脚本方式运行本目录时
    from query_embed_cache import image_cache_key

Box = Tuple[int, int, int, int]

# 默认上限：一条区域列表 ≤6 个 4 元组，512 条仍是 KB 级。
DEFAULT_MAX_ENTRIES = 512
# 默认 TTL：15 分钟，与嵌入缓存保持一致（截图/相册场景的重复搜索集中在几分钟内）。
DEFAULT_TTL_SECONDS = 900.0


def region_cache_key(base_key: str, max_variants: int) -> str:
    """由「整图像素 sha256」+「变体上限」拼出区域缓存键。

    :param base_key: ``query_embed_cache.image_cache_key(image)`` 的返回值
        （按原图像素算的规范 sha256）。**不是**图像对象：调用方通常已经因为
        嵌入缓存需要算过这个值，直接复用可以省掉一次 8MB 图的 sha256（实测 45ms）。
    :param max_variants: 必须进键：它决定 ``propose_regions(max_regions=max_variants-1)``
        的返回条数，换一个上限就是另一份结果。同进程内它来自固定的 settings，
        但键里带上才能保证"改了配置不会命中旧结果"。
    """
    return f"{base_key}:r{max(0, int(max_variants))}"


def region_cache_key_for_image(image: Any, max_variants: int) -> str:
    """便捷入口：手里只有图像对象时用它（内部自己算一次整图 sha256）。

    api 的检索路径**不要**用它——那里一定已经因为 CLIP 嵌入缓存算过
    ``image_cache_key``，应当直接调 :func:`region_cache_key` 复用那份 sha256。
    """
    return region_cache_key(image_cache_key(image), max_variants)


class QueryRegionCache:
    """线程安全的小型 LRU + TTL 缓存（api 的检索跑在线程池里）。"""

    def __init__(
        self,
        max_entries: int = DEFAULT_MAX_ENTRIES,
        ttl_seconds: float = DEFAULT_TTL_SECONDS,
    ):
        self._max_entries = max(1, int(max_entries))
        self._ttl = max(1.0, float(ttl_seconds))
        self._items: "OrderedDict[str, Tuple[float, Tuple[Box, ...]]]" = OrderedDict()
        self._lock = threading.Lock()
        self.hits = 0
        self.misses = 0
        self.computes = 0

    def get(self, key: str) -> Optional[List[Box]]:
        now = time.monotonic()
        with self._lock:
            entry = self._items.get(key)
            if entry is None:
                self.misses += 1
                return None
            expires_at, boxes = entry
            if expires_at <= now:
                del self._items[key]
                self.misses += 1
                return None
            self._items.move_to_end(key)
            self.hits += 1
            return list(boxes)

    def put(self, key: str, boxes: Any) -> None:
        expires_at = time.monotonic() + self._ttl
        with self._lock:
            self._items[key] = (expires_at, tuple(tuple(box) for box in boxes))
            self._items.move_to_end(key)
            while len(self._items) > self._max_entries:
                self._items.popitem(last=False)

    def note_compute(self) -> None:
        """记一次真实的 ``propose_regions`` 计算（miss 之后）。"""
        with self._lock:
            self.computes += 1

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
                "computes": self.computes,
                "hitRate": (self.hits / total) if total else 0.0,
            }


class QueryRegionMemo:
    """单请求内的记忆：同一张图 + 同一 ``max_variants`` 只算一次。

    由 ``app/api.py`` 的 HTTP 中间件按请求创建（与既有的
    ``search_timing_context`` 同一套 ContextVar 机制），并交给
    ``_query_image_variant_boxes`` 使用。**不持有图像对象的强引用**：
    只记住 ``(id(image), width, height, max_variants)``，而请求期间调用方自己持有
    ``image``，因此 ``id()`` 在这段时间内不会被回收复用。
    """

    __slots__ = ("_variants", "_variants_identity", "_image_key", "_image_key_identity")

    def __init__(self) -> None:
        self._variants: Optional[Tuple[Tuple[str, Box], ...]] = None
        self._variants_identity: Optional[Tuple[int, int, int, int]] = None
        self._image_key: Optional[str] = None
        self._image_key_identity: Optional[Tuple[int, int, int]] = None

    @staticmethod
    def image_identity(image: Any) -> Tuple[int, int, int]:
        return (id(image), int(image.width), int(image.height))

    def get_variants(self, image: Any, max_variants: int) -> Optional[List[Tuple[str, Box]]]:
        identity = (
            id(image),
            int(image.width),
            int(image.height),
            int(max_variants),
        )
        if self._variants is None or self._variants_identity != identity:
            return None
        return list(self._variants)

    def put_variants(
        self,
        image: Any,
        max_variants: int,
        variants: Any,
    ) -> None:
        self._variants = tuple(variants)
        self._variants_identity = (
            id(image),
            int(image.width),
            int(image.height),
            int(max_variants),
        )

    def get_image_cache_key(self, image: Any) -> Optional[str]:
        """整图规范像素 sha256：区域缓存与嵌入缓存（``query_embed_cache``）共用一份。

        两处都需要同一个值，而算它要 ``exif_transpose`` + ``convert`` +
        ``tobytes`` + ``sha256``（8MB 图上实测 **45ms**，见证据文件），
        所以每请求只算一次。
        """
        if self._image_key is None or self._image_key_identity != self.image_identity(image):
            return None
        return self._image_key

    def put_image_cache_key(self, image: Any, value: str) -> None:
        self._image_key = value
        self._image_key_identity = self.image_identity(image)


# 进程级单例：与 deps 解耦，避免为它改动 main.py/deps 的装配顺序
# （与 query_embed_cache.QUERY_EMBED_CACHE 同样的做法）。
QUERY_REGION_CACHE = QueryRegionCache()
