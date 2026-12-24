"""OSS/CDN 反爬加固：取图响应既不能"只看状态码"，也不能把反爬页当坏图。

覆盖两块：

1. **可直接导入的纯逻辑**（``app/image_safety.py``）：Content-Type 守卫、
   ``NotImageResponseError``、Referer 解析、UA 默认值。这些是真跑代码的断言。
2. **Worker 侧接线**（``app/sync_worker.py``）：因为该模块存在**既有**装饰器缺陷
   （``sync_worker.py`` 里 ``@dataclass(frozen=True)`` 被套在函数 ``_image_download_proxy()``
   上，import 时抛 ``AttributeError: 'function' object has no attribute '__mro__'``），
   本卡决定**不修**该缺陷，所以这里沿用 ``tests/test_sync_throughput_contracts.py``
   的做法，只读源码文本做契约断言（明确 encoding="utf-8"，避免 Windows 上按 GBK 解码失败），
   并把"守卫必须发生在读取 body 之前"这类**顺序**要求也一并断言。
"""

from pathlib import Path

import pytest

from app.image_safety import (
    DEFAULT_IMAGE_DOWNLOAD_USER_AGENT,
    NotImageResponseError,
    ensure_image_response_content_type,
    is_image_content_type,
    normalize_content_type,
    resolve_image_download_referer,
)
from app.settings import Settings


APP = Path(__file__).parents[1] / "app"
SYNC_WORKER = APP / "sync_worker.py"
SEARCH_STAT_SCHEMA = APP / "search_stat_schema.py"
SEARCH_STAT_REPO = APP / "search_stat_repo.py"


def _read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def _method(source: str, name: str, next_name: str) -> str:
    return source.split(f"def {name}", 1)[1].split(f"def {next_name}", 1)[0]


# ---------------------------------------------------------------------------
# 1. Content-Type 守卫
# ---------------------------------------------------------------------------


@pytest.mark.parametrize(
    "content_type",
    [
        "image/jpeg",
        "image/png",
        "image/webp",
        "IMAGE/PNG",
        "image/jpeg; charset=binary",
        "  image/gif  ",
        "image/svg+xml",
    ],
)
def test_image_content_types_are_accepted(content_type):
    assert ensure_image_response_content_type(content_type, "https://cdn.example/a.jpg") == (
        content_type.split(";", 1)[0].strip().lower()
    )
    assert is_image_content_type(content_type) is True


@pytest.mark.parametrize(
    "content_type",
    [
        # 反爬/风控页的标准形态：HTTP 200 + text/html。
        "text/html",
        "text/html; charset=utf-8",
        "text/plain",
        "application/json",
        "application/octet-stream",
        # ⚠️ 缺失 Content-Type 也视为"不是图片"：200 + 无类型同样不能证明 body 是图片，
        # 而"在解码之前挡住"才是这个守卫存在的意义。
        None,
        "",
        "   ",
    ],
)
def test_non_image_content_types_are_rejected(content_type):
    with pytest.raises(NotImageResponseError):
        ensure_image_response_content_type(content_type, "https://cdn.example/a.jpg")


def test_antibot_error_is_a_distinct_category_with_actionable_message():
    with pytest.raises(NotImageResponseError) as excinfo:
        ensure_image_response_content_type("text/html; charset=utf-8", "https://oss.example/x.jpg")

    message = str(excinfo.value)
    # 消息里必须同时有"不是图片"与 content-type/URL，否则失败记录无法定位图源。
    assert "not an image" in message
    assert "text/html" in message
    assert "https://oss.example/x.jpg" in message
    # 必须是 ValueError 家族：Worker 的失败分类按异常类型与消息文本双重识别。
    assert isinstance(excinfo.value, ValueError)


def test_missing_content_type_error_message_marks_it_as_missing():
    with pytest.raises(NotImageResponseError) as excinfo:
        ensure_image_response_content_type(None, "https://oss.example/x.jpg")

    assert "<missing>" in str(excinfo.value)


def test_normalize_content_type_strips_parameters_and_case():
    assert normalize_content_type("Text/HTML; charset=UTF-8") == "text/html"
    assert normalize_content_type(None) == ""


# ---------------------------------------------------------------------------
# 2. 取图请求身份（UA + Referer）
# ---------------------------------------------------------------------------


def test_default_user_agent_is_a_real_browser_not_a_library():
    # 默认必须是浏览器 UA：非浏览器 UA 会被源图 CDN 判成爬虫（200 + text/html 反爬页）。
    assert DEFAULT_IMAGE_DOWNLOAD_USER_AGENT.startswith("Mozilla/5.0")
    assert "Chrome/" in DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
    for library_marker in ("python-httpx", "python-requests", "urllib", "aiohttp"):
        assert library_marker not in DEFAULT_IMAGE_DOWNLOAD_USER_AGENT.lower()


def test_settings_default_to_browser_user_agent_and_derived_referer():
    settings = Settings(mysql_dsn="mysql+pymysql://user:pass@localhost/test")

    assert settings.image_download_user_agent == DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
    # Referer 留空 = 由 IMAGE_BASE_URL 站点源推导（见 resolve_image_download_referer）。
    assert settings.image_download_referer == ""
    assert (
        resolve_image_download_referer(
            settings.image_download_referer, settings.image_base_url
        )
        == "http://127.0.0.1:9999/"
    )


def test_settings_accept_explicit_overrides():
    settings = Settings(
        mysql_dsn="mysql+pymysql://user:pass@localhost/test",
        image_download_user_agent="UA-FOR-TEST",
        image_download_referer="https://q.wwyxc.xyz/",
    )

    assert settings.image_download_user_agent == "UA-FOR-TEST"
    assert settings.image_download_referer == "https://q.wwyxc.xyz/"


def test_referer_defaults_to_image_base_url_origin():
    assert (
        resolve_image_download_referer("", "https://q.wwyxc.xyz/api/files/")
        == "https://q.wwyxc.xyz/"
    )


def test_explicit_referer_wins_over_derived_one():
    assert (
        resolve_image_download_referer("https://shop.example/", "https://q.wwyxc.xyz/api/")
        == "https://shop.example/"
    )


@pytest.mark.parametrize("image_base_url", ["", "   ", "not-a-url", "/api/files/"])
def test_referer_stays_empty_when_it_cannot_be_derived(image_base_url):
    # 推导不出 → 空串 → Worker 不发 Referer 头（= 改动前行为）。
    assert resolve_image_download_referer("", image_base_url) == ""


# ---------------------------------------------------------------------------
# 3. Worker 侧接线（源码契约：sync_worker.py 因既有装饰器缺陷无法 import）
# ---------------------------------------------------------------------------


def _download_body() -> str:
    return _method(
        _read(SYNC_WORKER), "_download_with_retries(", "_validate_download_url("
    )


def test_download_request_carries_configurable_browser_identity():
    body = _download_body()

    assert '"User-Agent": self._image_download_user_agent' in body
    assert 'headers["Referer"] = self._image_download_referer' in body
    # 只在解析出 Referer 时才发该头（空串不发 = 与改动前一致）。
    assert "if self._image_download_referer:" in body
    # 绝不能再硬编码 UA：那会让 IMAGE_DOWNLOAD_USER_AGENT 配了也不生效。
    assert "AppleWebKit/537.36 (KHTML, like Gecko) " not in body
    worker_source = _read(SYNC_WORKER)
    assert "image_download_user_agent: str = DEFAULT_IMAGE_DOWNLOAD_USER_AGENT" in worker_source
    assert "resolve_image_download_referer(" in worker_source
    assert "image_download_user_agent=settings.image_download_user_agent" in _read(
        APP / "main.py"
    )
    assert "image_download_referer=settings.image_download_referer" in _read(APP / "main.py")


def test_content_type_is_checked_before_any_body_byte_is_read():
    body = _download_body()
    guard_at = body.index("ensure_image_response_content_type(")
    read_at = body.index("r.iter_bytes()")

    # 关键顺序：守卫必须在读 body 之前 ⇒ 反爬页字节永远不会被读进内存，
    # 因此后续的解码/向量化/向量库写入都不可能发生。
    assert guard_at < read_at
    # 旧的"有 header 才校验、没有就放行"实现必须消失。
    assert "if content_type and not content_type.startswith(\"image/\")" not in body
    assert "unexpected content-type" not in _read(SYNC_WORKER)


def test_antibot_response_is_not_retried_at_download_level():
    body = _download_body()
    retry_guard = body.index("except NotImageResponseError:")
    generic = body.index("except Exception as e:")

    # 反爬页重试同一 URL 只会再拿一次同样的页面（白烧 CDN 配额）：
    # 必须在通用重试分支**之前**单独 raise。
    assert retry_guard < generic
    assert "raise" in body[retry_guard:generic]


def test_failure_classification_has_a_dedicated_not_image_category():
    source = _read(SYNC_WORKER)
    classify = _method(source, "_classify_failure(", "_record_failure_category(")

    assert "if isinstance(error, NotImageResponseError):" in classify
    assert 'return "not_image"' in classify
    # 消息文本兜底也要认（异常被包装成字符串时仍要分到 not_image，而不是 download）。
    assert '"not an image"' in classify
    # 分类白名单必须包含 not_image，否则会被降级成 "other"（统计上看不出来）。
    assert '"not_image"' in _method(source, "_record_failure_category(", "_failure_category_total(")


def test_not_image_is_counted_recorded_and_exposed():
    worker_source = _read(SYNC_WORKER)

    # ① 指标：worker 运行时文档里的独立计数（ES mapping 是 dynamic: strict，必须登记）。
    assert (
        '"worker_failure_not_image_total": self._failure_category_total("not_image")'
        in worker_source
    )
    assert '"worker_failure_not_image_total": {"type": "long"}' in _read(SEARCH_STAT_SCHEMA)
    # ② 管理端 API 字段（与 failureDecodeTotal 并列，便于运维区分"被反爬"与"图片坏了"）。
    assert '"failureNotImageTotal"' in _read(SEARCH_STAT_REPO)
    # ③ 失败队列表：error_type=not_image（两条消费路径都要有）。
    assert worker_source.count('"not_image"') >= 2
    assert worker_source.count('_record_item_failure(row, "not_image"') == 2
