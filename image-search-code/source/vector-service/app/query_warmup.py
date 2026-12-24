"""启动时的"查询路径"预热：把解码 + 区域提议这条纯 CPU 路径先热一遍。

为什么需要
----------
这台测试机的冷启动代价极高：``free -m`` 显示 swap 已用 2.5~3.6GB、free 只剩 ~130MB，
进程页被换出后，**空闲/重建后的第一次搜图实测 7.13s，历史最坏 37.3s**
（服务端 ``total_ms=37321.8``，见 ``_修搜图速度与报错_20260923.md`` §2.4D）。
那个量级会直接撞穿 Java 侧 10s 的 ``httpCallTimeoutMs`` → 前端看到"图片搜索服务暂时不可用"。

已有的 ``EMBEDDING_WARMUP_ENABLED``（``app/main.py`` 的 ``maybe_warmup_embedder`` /
``maybe_warmup_qdrant``）只预热 CLIP 模型和 Qdrant 检索，**没有覆盖**：
Pillow 解码（libjpeg/PNG 解码表）、``ImageOps.exif_transpose``、``numpy`` 的
内容投影路径（``propose_regions``）、以及整图规范像素 sha256（``image_cache_key``）。
本模块把这一段补上，让第一个真实用户请求不必承担它。

做法
----
在内存里合成一张 1440×1920 的"截图样式"图（白底 + 三块纯色内容块，**不落盘、不联网**），
按真实请求的顺序跑一遍：编码 → 解码 → 转正 → 规范像素 sha256 → 区域提议 → 区域缓存读写。
每一步都计时并写日志，便于事后核对"启动时到底热了什么、花了多久"。

安全性
------
* **不是就绪门槛**：任何一步失败都只记日志，绝不让 API 起不来（与
  ``maybe_warmup_qdrant`` 的"warmup is an optimization, not a readiness gate"一致）；
* 不用真实商品图：不新增 CDN 流量、不依赖外部网络；
* 不写任何文件、不写任何外部系统，只做 CPU 计算与进程内缓存写入。
"""

from __future__ import annotations

import io
import logging
from time import monotonic
from typing import Any, Dict, Optional

# 与线上截图同一量级：1440×1920 是 predecessor 报告里 propose_regions 的基准尺寸。
DEFAULT_WARMUP_WIDTH = 1440
DEFAULT_WARMUP_HEIGHT = 1920

logger = logging.getLogger(__name__)


def _build_warmup_jpeg(width: int, height: int) -> bytes:
    """合成一张截图样式的 JPEG（白底 + 三块内容块），返回编码后的字节。

    内容块按**比例**布置而不是写死像素坐标，任何尺寸下都满足两个前提：
    ① 白底仍是面积上的众数（``propose_regions`` 用它估背景色）；
    ② 每块的两个边长都 ≥120px，能通过 ``_query_image_variant_boxes`` 的最小边过滤。
    否则预热就只是"跑了函数、没走分支"，等于没热。
    """
    import numpy as np
    from PIL import Image

    # (x0, y0, x1, y1) 的**比例**；合计约占画面 48%，白底仍为众数
    blocks = (
        (0.055, 0.070, 0.486, 0.312),
        (0.069, 0.365, 0.944, 0.625),
        (0.208, 0.677, 0.764, 0.938),
    )
    colors = ((30, 60, 200), (220, 40, 40), (20, 180, 90))
    arr = np.full((height, width, 3), 245, dtype=np.uint8)
    for (x0, y0, x1, y1), color in zip(blocks, colors):
        left, top = int(width * x0), int(height * y0)
        right, bottom = int(width * x1), int(height * y1)
        if right - left < 1 or bottom - top < 1:
            continue
        arr[top:bottom, left:right] = color
    buffer = io.BytesIO()
    Image.fromarray(arr).save(buffer, format="JPEG", quality=88)
    return buffer.getvalue()


def maybe_warmup_query_path(
    settings: Any,
    enabled: bool = True,
    *,
    width: int = DEFAULT_WARMUP_WIDTH,
    height: int = DEFAULT_WARMUP_HEIGHT,
) -> Optional[Dict[str, Any]]:
    """预热解码 + 区域提议路径；``enabled=False`` 时不做任何事。

    :return: ``{"elapsed_ms": float, "stages": {...}, "regions": int}``；未启用/失败时返回 ``None``。
    """
    if not enabled:
        return None
    stages: Dict[str, float] = {}
    started_at = monotonic()

    def _stage(name: str):
        return _StageTimer(stages, name)

    try:
        import numpy  # noqa: F401  # 提前把 numpy 的初始化（含线程池）跑掉
        from PIL import Image, ImageOps

        try:
            from .image_safety import canonicalize_image_pixels
            from .query_embed_cache import image_cache_key
            from .query_region_cache import QUERY_REGION_CACHE, region_cache_key
            from .query_regions import propose_regions
        except ImportError:  # 直接以脚本方式运行本目录时
            from image_safety import canonicalize_image_pixels
            from query_embed_cache import image_cache_key
            from query_region_cache import QUERY_REGION_CACHE, region_cache_key
            from query_regions import propose_regions

        with _stage("encode"):
            raw = _build_warmup_jpeg(int(width), int(height))

        with _stage("decode"):
            image = Image.open(io.BytesIO(raw))
            image.load()

        with _stage("orient"):
            oriented = ImageOps.exif_transpose(image)
            if oriented.mode != "RGB":
                oriented = oriented.convert("RGB")

        with _stage("pixel_key"):
            key = image_cache_key(image)
            canonicalize_image_pixels(image)

        # max_variants 用与线上同一个设置，保证预热走的就是真实那条路径
        max_variants = max(
            1,
            min(6, int(getattr(settings, "search_query_variant_max", 4) or 4)),
        )
        with _stage("regions"):
            regions = propose_regions(oriented, max_regions=max(0, max_variants - 1))

        with _stage("region_key"):
            # 走一遍真实的键生成（复用上面刚算过的整图 sha256 + max_variants）
            warmup_key = region_cache_key(key, max_variants) + ":warmup"

        with _stage("region_cache"):
            QUERY_REGION_CACHE.get(warmup_key)
            QUERY_REGION_CACHE.put(warmup_key, regions or [])

        elapsed_ms = (monotonic() - started_at) * 1000.0
        logger.info(
            "query path startup warmup complete elapsed_ms=%.1f regions=%s "
            "encode_ms=%.1f decode_ms=%.1f orient_ms=%.1f pixel_key_ms=%.1f "
            "region_key_ms=%.1f regions_ms=%.1f cache_ms=%.1f size=%sx%s",
            elapsed_ms,
            len(regions),
            stages.get("encode", 0.0),
            stages.get("decode", 0.0),
            stages.get("orient", 0.0),
            stages.get("pixel_key", 0.0),
            stages.get("region_key", 0.0),
            stages.get("regions", 0.0),
            stages.get("region_cache", 0.0),
            width,
            height,
        )
        return {
            "elapsed_ms": elapsed_ms,
            "stages": stages,
            "regions": len(regions),
            "size": f"{width}x{height}",
            "pixel_key": key,
        }
    except Exception:
        # 预热是优化，不是就绪门槛：失败绝不能让 API 起不来。
        logger.exception("query path startup warmup failed")
        return None


class _StageTimer:
    def __init__(self, stages: Dict[str, float], name: str) -> None:
        self._stages = stages
        self._name = name

    def __enter__(self) -> "_StageTimer":
        self._started_at = monotonic()
        return self

    def __exit__(self, *_exc: Any) -> bool:
        self._stages[self._name] = (monotonic() - self._started_at) * 1000.0
        return False
