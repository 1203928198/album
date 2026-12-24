"""取图路径的**行为**断言：反爬页（HTTP 200 + text/html）必须被挡在解码之前。

⚠️ 为什么这里要绕一下才能拿到 ``app.sync_worker``：

``app/sync_worker.py`` 有一个**既有**的装饰器缺陷——``@dataclass(frozen=True)`` 被套在
函数 ``_image_download_proxy()`` 上，于是任何 ``import app.sync_worker`` 都会在模块级抛
``AttributeError: 'function' object has no attribute '__mro__'``（``dataclasses`` 拿不到
``cls.__mro__``）。**本卡已决定不修该缺陷**，所以本文件在内存里只剥掉那一行装饰器再 exec，
**不改仓库里的任何文件**；若哪天缺陷被修好，本文件自动改走正常 import。

行为断言用 ``httpx.MockTransport``，不发真实网络请求：

* ``200 + text/html``（反爬/风控页）→ 抛 ``NotImageResponseError``，**且只有 1 次请求**
  （不在下载层重试，避免把 CDN 配额白烧 3 倍）；
* ``200 + 缺 Content-Type`` → 同样拒绝（"200 + 无类型"不能证明是图片）；
* ``200 + image/png`` → 正常返回字节，且请求带浏览器 UA + Referer；
* 非 200 的错误码仍走原有 ``httpx.HTTPStatusError`` 重试语义（行为不变）；
* 失败分类：``_classify_failure`` → ``not_image``，并计入 ``worker_failure_not_image_total``。
"""

import importlib
import re
import sys
import types
from pathlib import Path

import httpx
import pytest
from PIL import Image

from app.image_safety import (
    DEFAULT_IMAGE_DOWNLOAD_USER_AGENT,
    NotImageResponseError,
)


APP_DIR = Path(__file__).parents[1] / "app"
SYNC_WORKER_PATH = APP_DIR / "sync_worker.py"

ANTIBOT_HTML = (
    b"<!DOCTYPE html><html><head><title>Sorry, you have been blocked</title></head>"
    b"<body>Access denied by CDN anti-bot policy.</body></html>"
)
CDN_URL = "https://cdn.example/product/1.jpg"


def _load_sync_worker():
    """见模块 docstring：正常 import 优先；命中既有装饰器缺陷时在内存里剥掉它。"""
    module_name = "app.sync_worker"
    try:
        return importlib.import_module(module_name)
    except AttributeError:
        pass

    source = SYNC_WORKER_PATH.read_text(encoding="utf-8")
    patched, replaced = re.subn(
        r"@dataclass\(frozen=True\)\r?\ndef _image_download_proxy\(",
        "def _image_download_proxy(",
        source,
        count=1,
    )
    assert replaced == 1, (
        "sync_worker.py 的装饰器缺陷形态变了（或已被修复）：请核对 _image_download_proxy 前的装饰器"
    )
    module = types.ModuleType(module_name)
    module.__file__ = str(SYNC_WORKER_PATH)
    previous = sys.modules.get(module_name)
    sys.modules[module_name] = module
    try:
        exec(compile(patched, str(SYNC_WORKER_PATH), "exec"), module.__dict__)
    finally:
        # 不把打补丁的模块留在 sys.modules 里：否则同一次 pytest 会话中别的测试
        # （例如 tests/test_paused_worker_runtime.py）会因为"先跑了本文件"而导入成功，
        # 让测试结果取决于执行顺序。
        if previous is None:
            sys.modules.pop(module_name, None)
        else:
            sys.modules[module_name] = previous
    return module


@pytest.fixture(scope="module")
def sync_worker():
    return _load_sync_worker()


@pytest.fixture(scope="module")
def downloader(sync_worker):
    """用 ``object.__new__`` 起一个只带取图相关状态的 Worker（沿用仓库既有测试写法）。"""
    worker = object.__new__(sync_worker.SyncWorker)
    worker._max_retries = 2
    worker._image_download_max_bytes = 1024 * 1024
    worker._trusted_download_hosts = {"cdn.example"}
    worker._image_download_user_agent = DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
    worker._image_download_referer = "https://q.wwyxc.xyz/"
    return worker


def _client(handler) -> httpx.Client:
    return httpx.Client(transport=httpx.MockTransport(handler), timeout=5.0)


def _png_bytes() -> bytes:
    import io

    output = io.BytesIO()
    Image.new("RGB", (8, 8), (1, 2, 3)).save(output, format="PNG")
    return output.getvalue()


def test_antibot_html_page_is_rejected_before_decoding(downloader):
    requests: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        # 反爬页的标准形态：HTTP 200（不是 403/503）+ HTML body。
        return httpx.Response(
            200,
            headers={"content-type": "text/html; charset=utf-8"},
            content=ANTIBOT_HTML,
        )

    with _client(handler) as client:
        with pytest.raises(NotImageResponseError) as excinfo:
            downloader._download_with_retries(client, CDN_URL)

    message = str(excinfo.value)
    assert "not an image" in message
    assert "text/html" in message
    assert CDN_URL in message
    # 反爬页不重试：_max_retries=2 时普通失败会打 3 次，这里必须只有 1 次（不白烧配额）。
    assert len(requests) == 1


def test_missing_content_type_is_rejected_too(downloader):
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(200, content=ANTIBOT_HTML)

    with _client(handler) as client:
        with pytest.raises(NotImageResponseError):
            downloader._download_with_retries(client, CDN_URL)


def test_real_image_is_returned_and_request_carries_browser_identity(downloader):
    body = _png_bytes()
    requests: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        return httpx.Response(200, headers={"content-type": "image/png"}, content=body)

    with _client(handler) as client:
        assert downloader._download_with_retries(client, CDN_URL) == body

    assert len(requests) == 1
    sent = requests[0].headers
    assert sent["user-agent"] == DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
    assert sent["referer"] == "https://q.wwyxc.xyz/"
    assert sent["accept"].startswith("image/")


def test_referer_is_not_sent_when_it_could_not_be_resolved(downloader):
    requests: list[httpx.Request] = []
    original = downloader._image_download_referer
    downloader._image_download_referer = ""

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        return httpx.Response(200, headers={"content-type": "image/png"}, content=_png_bytes())

    try:
        with _client(handler) as client:
            downloader._download_with_retries(client, CDN_URL)
    finally:
        # 断言失败也要还原：downloader 是 module 级 fixture，不能污染后面的用例。
        downloader._image_download_referer = original

    # 空 Referer = 不发该头（与改动前行为一致）。
    assert "referer" not in requests[0].headers


def test_http_error_status_keeps_the_existing_retry_semantics(downloader):
    requests: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        return httpx.Response(404, headers={"content-type": "text/html"}, content=b"not found")

    with _client(handler) as client:
        with pytest.raises(httpx.HTTPStatusError):
            downloader._download_with_retries(client, CDN_URL)

    # 非 200 的失败语义**不变**：仍然重试到上限（1 + HTTP_MAX_RETRIES=2 = 3 次）。
    assert len(requests) == 3


def test_classify_failure_and_counter_use_the_dedicated_category(sync_worker):
    error = NotImageResponseError(
        "image response is not an image (possible cdn anti-bot page): "
        "content-type=text/html url=" + CDN_URL
    )

    assert sync_worker.SyncWorker._classify_failure(error) == "not_image"
    # 消息文本兜底（异常被包装成字符串时）也必须分到 not_image，而不是 download。
    assert sync_worker.SyncWorker._classify_failure(str(error)) == "not_image"
    # 只有 HTTP 层错误才落到 download，二者不混。
    assert sync_worker.SyncWorker._classify_failure(httpx.ConnectError("boom")) == "download"

    worker = object.__new__(sync_worker.SyncWorker)
    worker._record_failure_category("not_image")
    worker._record_failure_category("not_image")
    worker._record_failure_category("download")
    worker._worker_processed_total = 0
    worker._worker_advanced_total = 0
    worker._worker_vector_completed_total = 0
    worker._worker_failure_total = 0
    worker._worker_loop_error_total = 0
    worker._worker_started_monotonic = 0.0
    worker._worker_started_time = __import__("datetime").datetime.now(
        __import__("datetime").timezone.utc
    )
    worker._worker_instance_id = "instance-1"
    worker._worker_node_id = "node-1"
    worker._worker_node_ip = "10.0.0.1"
    worker._worker_role = "worker"
    worker._last_successful_sync_time = None
    worker._worker_sync_batch_size = 20
    worker._worker_sync_interval_seconds = 5
    worker._image_download_concurrency = 4
    worker._embed_batch_size = 4
    worker._sync_images_per_second = 8.0
    worker._sync_task_claim_batch_size = 20
    worker._sync_task_claim_seconds = 0.0
    worker._sync_pipeline_overlap_enabled = False
    worker._sync_pipeline_prefetch_depth = 2
    worker._sync_pipeline_download_workers = 4
    # _worker_runtime_document() 还会上报「主动暂停」标记（mapping 为 strict，
    # 键已登记在 app/search_stat_schema.py）。真实 Worker 在 __init__ 里一定会设置它，
    # 这里的 object.__new__ 替身必须补上，否则取属性就 AttributeError。
    worker._worker_paused = False
    worker._mysql = types.SimpleNamespace(claim_order="fifo")

    document = worker._worker_runtime_document()
    # 统计口径要能在 search_stat 的 worker 运行时文档里看出来（ES mapping 为 strict，
    # 键必须已登记在 app/search_stat_schema.py）。
    assert document["worker_failure_not_image_total"] == 2
    assert document["worker_failure_download_total"] == 1
