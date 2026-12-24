from __future__ import annotations

import hashlib
import io
from urllib.parse import urlparse

from PIL import Image, ImageOps


class ImageTooLargeError(ValueError):
    """Raised when decoding an image would exceed the configured pixel budget."""


# =============================================================================
# 取图响应的 Content-Type 守卫（OSS/CDN 反爬加固）
# =============================================================================
#: 允许继续读取 body 并交给 PIL 解码的响应类型前缀。只有 ``image/*`` 才算图片。
IMAGE_CONTENT_TYPE_PREFIX = "image/"

#: 取图请求的默认浏览器 UA（可用 ``IMAGE_DOWNLOAD_USER_AGENT`` 覆盖）。
#: ⚠️ 默认值必须是**真实浏览器** UA，不能是 ``python-httpx/1.x`` 这类库标识：
#: 源图 CDN（腾讯 EdgeOne）会对非浏览器 UA 返回 ``HTTP 200 + text/html`` 的反爬页，
#: 这个响应在"只看状态码"的实现里会被当成**下载成功**，直到 PIL 解码阶段才失败——
#: 白烧一次 CDN 配额 + 一次解码的 CPU，还把"被反爬"记成普通的"坏图片"。
DEFAULT_IMAGE_DOWNLOAD_USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/125.0.0.0 Safari/537.36"
)


class NotImageResponseError(ValueError):
    """``HTTP 200``，但响应体不是图片（典型：CDN 反爬/风控页伪装成 200）。

    为什么必须单列为一类失败（而不是并进 ``download`` 或 ``decode``）：

    * 反爬页会伪装成 ``200 + text/html``，"下载成功"是假象——只校验状态码的实现会带着
      HTML 字节进 PIL，白白消耗 CDN 配额与解码算力（本机解码是 CPU 工作）；
    * 它**不是**图片本身的问题：重试同一个 URL 通常只会再拿一次反爬页，因此必须能被单独
      统计/告警（``error_type=not_image``、``worker_failure_not_image_total``），
      而不是混进 ``invalid_image``/``decode_failed`` 里被当成"坏图片"；
    * 反爬页的字节**绝不能进入向量化路径**——在读取 body 之前就失败，是"绝不写入向量库"
      这一保证的实现方式（不返回字节，后续不会解码、不会向量化、不会 upsert）。
    """


def normalize_content_type(value: object) -> str:
    """把 ``Content-Type`` 规整为小写、去掉参数：``text/html; charset=utf-8`` -> ``text/html``。"""
    return str(value or "").split(";", 1)[0].strip().lower()


def is_image_content_type(value: object) -> bool:
    """``Content-Type`` 是否为图片类型（``image/*``）。"""
    return normalize_content_type(value).startswith(IMAGE_CONTENT_TYPE_PREFIX)


def ensure_image_response_content_type(content_type: object, url: str = "") -> str:
    """校验取图响应的 ``Content-Type``：**必须是 image/\\***，否则抛 :class:`NotImageResponseError`。

    ⚠️ **缺失** ``Content-Type`` 也按"非图片"处理。旧实现是"有 header 才校验、没有就放行"，
    但 ``200 + 无类型`` 同样不能证明 body 是图片，而在**解码之前**挡住它才是本函数的意义
    （改动前那种响应会一路走到 PIL 才失败）。若某个图源确实不返回 ``Content-Type``，
    会立刻体现为 ``worker_failure_not_image_total`` 上升（只影响该图源条目的重试，
    不会污染向量库）；真遇到时按 file:line 定位该图源再单独放宽，不要整体退回"只信状态码"。

    :param content_type: 响应头 ``Content-Type``（可为 ``None``）
    :param url: 实际请求的 URL，仅用于日志/失败记录定位
    :return: 规整后的 content-type（一定是 ``image/`` 开头）
    """
    normalized = normalize_content_type(content_type)
    if normalized.startswith(IMAGE_CONTENT_TYPE_PREFIX):
        return normalized
    raise NotImageResponseError(
        "image response is not an image "
        f"(possible cdn anti-bot page): content-type={normalized or '<missing>'} url={url or '<unknown>'}"
    )


def resolve_image_download_referer(configured: str, image_base_url: str = "") -> str:
    """解析取图请求的 ``Referer``（反爬缓解的第二半：UA + Referer 一起构成浏览器形态）。

    优先级：

    1. 显式配置的 ``IMAGE_DOWNLOAD_REFERER``（原样使用）；
    2. 留空时由 ``IMAGE_BASE_URL`` 的**站点源**推导：``https://q.wwyxc.xyz/api/files/``
       -> ``https://q.wwyxc.xyz/``。这等于"从本站点页面发出的图片请求"，与真实浏览器
       行为一致，也避免把某个环境的域名硬编码进代码；
    3. 两者都拿不到（空 URL / 非 http(s)）时返回空串 = 不发该头，与改动前行为一致。

    :param configured: ``IMAGE_DOWNLOAD_REFERER`` 原值
    :param image_base_url: ``IMAGE_BASE_URL``（用于推导默认站点 Referer）
    :return: 要发送的 Referer，或空串（表示不发）
    """
    value = str(configured or "").strip()
    if value:
        return value
    parsed = urlparse(str(image_base_url or "").strip())
    if parsed.scheme in {"http", "https"} and parsed.hostname:
        return f"{parsed.scheme}://{parsed.netloc}/"
    return ""


def decode_image_limited(img_bytes: bytes, max_pixels: int) -> Image.Image:
    image = Image.open(io.BytesIO(img_bytes))
    width, height = image.size
    pixel_limit = max(1, int(max_pixels))
    if width <= 0 or height <= 0:
        image.close()
        raise ValueError(f"image dimensions must be positive: {width}x{height}")
    if width * height > pixel_limit:
        image.close()
        raise ImageTooLargeError(
            f"image dimensions exceed pixel limit: {width}x{height} > {pixel_limit}"
        )
    image.load()
    return image


def canonicalize_image_pixels(image: Image.Image) -> Image.Image:
    oriented = ImageOps.exif_transpose(image)
    if oriented.mode != "RGB":
        oriented = oriented.convert("RGB")
    oriented.load()
    return oriented


def pixel_sha256(image: Image.Image, rows_per_chunk: int = 128) -> str:
    normalized = ImageOps.exif_transpose(image)
    has_alpha = "A" in normalized.getbands() or "transparency" in normalized.info
    target_mode = "RGBA" if has_alpha else "RGB"
    if normalized.mode != target_mode:
        normalized = normalized.convert(target_mode)
    normalized.load()
    width, height = normalized.size
    digest = hashlib.sha256()
    digest.update(b"booss-lossless-pixels-v1\0")
    digest.update(target_mode.encode("ascii"))
    digest.update(b"\0")
    digest.update(width.to_bytes(8, "big", signed=False))
    digest.update(height.to_bytes(8, "big", signed=False))
    chunk_rows = max(1, int(rows_per_chunk))
    for top in range(0, height, chunk_rows):
        bottom = min(height, top + chunk_rows)
        digest.update(normalized.crop((0, top, width, bottom)).tobytes())
    return digest.hexdigest()


def validate_download_url(
    url: str,
    allowed_hosts: set[str],
) -> None:
    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"} or not parsed.hostname:
        raise ValueError("image URL must use http or https")
    if parsed.username or parsed.password:
        raise ValueError("image URL credentials are not allowed")

    host = parsed.hostname.lower().rstrip(".")
    for allowed in allowed_hosts:
        normalized = allowed.lower().rstrip(".")
        if normalized.startswith("*."):
            normalized = normalized[1:]
        if host == normalized or (normalized.startswith(".") and host.endswith(normalized)):
            return
    raise ValueError(f"image host is not in the configured allowlist: {host}")
