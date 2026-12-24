"""图片大小采集与「图片大小优化」规则的**单一事实来源**。

需求背景（甲方 2026-09-19 原文）：
    ``2搜图同步向量图片大小优化最低（目前每个图片同步向量大小是多少kb）``

即两件事：
1. **优化**：向量化之前把过大的图按像素预算等比缩略（"优化到最低"），
   由 ``IMAGE_MAX_EMBED_PIXELS``（代码默认 4,000,000 ≈ 2000×2000）决定；
2. **可见**：管理端要能看到每张图片同步向量时的图片大小（KB），
   以及这张图到底有没有被缩略。

本模块只做两件纯计算的事，供 worker 采集与管理端展示共用同一套口径：

* :func:`resolve_embed_target` —— 给定原图宽高与像素预算，算出缩略后的目标宽高
  （``None`` 表示不需要缩略）。``app.embedding.ImageEmbedder`` 真实推理前用的是
  **同一个函数**，所以"管理端看到的缩略结果"与"推理时真正喂进模型的尺寸"不会漂移。
* :func:`measure_image` —— 把 worker 取图流程里**本就已经拿到**的字节与解码结果
  （``len(img_bytes)`` 与 ``image.size``）打包成 :class:`ImageSizeMetrics`，
  不额外再拉一次图、不多解码一次。
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Optional, Sequence, Tuple

#: 向量化输入像素上限的代码默认值，与 ``app.settings.Settings.image_max_embed_pixels``
#: （env ``IMAGE_MAX_EMBED_PIXELS``）保持一致：4,000,000 像素 ≈ 2000×2000。
DEFAULT_IMAGE_MAX_EMBED_PIXELS = 4_000_000

#: 落库用的列名（image_search_image_fact），采集与读取两侧共用，避免拼错。
IMAGE_SIZE_COLUMNS: Tuple[str, ...] = (
    "image_bytes",
    "image_width",
    "image_height",
    "embed_width",
    "embed_height",
    "embed_max_pixels",
)

__all__ = [
    "DEFAULT_IMAGE_MAX_EMBED_PIXELS",
    "IMAGE_SIZE_COLUMNS",
    "ImageSizeMetrics",
    "measure_image",
    "resolve_embed_target",
]


def resolve_embed_target(
    width: int,
    height: int,
    max_embed_pixels: int,
) -> Optional[Tuple[int, int]]:
    """按像素预算算出等比缩略目标；不需要缩略时返回 ``None``。

    与 ``ImageEmbedder.embed_pils`` 的既有算法完全一致：
    ``scale = sqrt(limit / (w*h))``，目标为 ``(max(1,int(w*scale)), max(1,int(h*scale)))``。
    """
    if width is None or height is None:
        return None
    try:
        width = int(width)
        height = int(height)
    except (TypeError, ValueError):
        return None
    if width <= 0 or height <= 0:
        return None
    try:
        limit = int(max_embed_pixels)
    except (TypeError, ValueError):
        limit = DEFAULT_IMAGE_MAX_EMBED_PIXELS
    limit = max(1, limit)
    if width * height <= limit:
        return None
    scale = (limit / float(width * height)) ** 0.5
    return (max(1, int(width * scale)), max(1, int(height * scale)))


@dataclass(frozen=True)
class ImageSizeMetrics:
    """一张图片"同步向量时的图片大小"事实集合（全部来自既有取图/解码流程）。

    * ``image_bytes``：原图字节数（下载后实测，管理端换算成 KB 展示）
    * ``image_width`` / ``image_height``：原图像素尺寸（解码后 ``image.size``）
    * ``embed_width`` / ``embed_height``：实际喂进 CLIP 前的缩略尺寸；
      ``None`` 表示**原图直接向量化**（未触发大小优化）
    * ``embed_max_pixels``：本次生效的像素预算（= 当时的 IMAGE_MAX_EMBED_PIXELS）
    """

    image_bytes: Optional[int] = None
    image_width: Optional[int] = None
    image_height: Optional[int] = None
    embed_width: Optional[int] = None
    embed_height: Optional[int] = None
    embed_max_pixels: Optional[int] = None

    @property
    def image_pixels(self) -> Optional[int]:
        if not self.image_width or not self.image_height:
            return None
        return int(self.image_width) * int(self.image_height)

    @property
    def size_optimized(self) -> Optional[bool]:
        """是否被「图片大小优化」缩略过。

        ``True`` = 已缩略（原图像素 > 预算）；``False`` = 原图直接向量化；
        ``None`` = 尺寸未知（历史行未采集）。
        """
        if self.image_width is None or self.image_height is None:
            return None
        return self.embed_width is not None and self.embed_height is not None

    def as_params(self) -> dict:
        """SQL 参数名 → 值（与 :data:`IMAGE_SIZE_COLUMNS` 一一对应）。"""
        return {
            "image_bytes": self.image_bytes,
            "image_width": self.image_width,
            "image_height": self.image_height,
            "embed_width": self.embed_width,
            "embed_height": self.embed_height,
            "embed_max_pixels": self.embed_max_pixels,
        }


def measure_image(
    image_bytes_size: Optional[int],
    size: Optional[Sequence[int]],
    max_embed_pixels: int,
) -> ImageSizeMetrics:
    """把取图流程里现成的数据打包成采集指标。

    :param image_bytes_size: ``len(img_bytes)``（下载得到的原始字节数）
    :param size: 解码后的 ``image.size``（``(width, height)``）
    :param max_embed_pixels: 当前生效的向量化像素预算
    """
    width: Optional[int] = None
    height: Optional[int] = None
    if size is not None and len(size) >= 2:
        try:
            width = int(size[0])
            height = int(size[1])
        except (TypeError, ValueError):
            width = None
            height = None

    target: Optional[Tuple[int, int]] = None
    if width and height:
        target = resolve_embed_target(width, height, max_embed_pixels)

    byte_count: Optional[int] = None
    if image_bytes_size is not None:
        try:
            byte_count = max(0, int(image_bytes_size))
        except (TypeError, ValueError):
            byte_count = None

    try:
        limit: Optional[int] = max(1, int(max_embed_pixels))
    except (TypeError, ValueError):
        limit = DEFAULT_IMAGE_MAX_EMBED_PIXELS

    return ImageSizeMetrics(
        image_bytes=byte_count,
        image_width=width,
        image_height=height,
        embed_width=target[0] if target else None,
        embed_height=target[1] if target else None,
        embed_max_pixels=limit if (width and height) else None,
    )
