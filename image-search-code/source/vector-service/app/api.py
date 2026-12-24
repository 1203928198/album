from __future__ import annotations

from contextlib import contextmanager
from contextvars import ContextVar
from dataclasses import dataclass
from datetime import datetime, timezone
import io
import logging
import secrets
import socket
from threading import Event, Lock
from time import monotonic
from typing import Any, Dict, List, Optional, Tuple

from fastapi import BackgroundTasks, Body, Depends, FastAPI, File, Header, HTTPException, Query, UploadFile
from PIL import Image
from PIL import UnidentifiedImageError
from starlette.requests import Request
from starlette.responses import JSONResponse

from app.admission import AdmissionRejected, AsyncAdmissionController
from app.image_safety import canonicalize_image_pixels
from app.query_embed_cache import image_cache_key
from app.query_region_cache import QUERY_REGION_CACHE, QueryRegionMemo, region_cache_key
from app.query_regions import propose_regions, propose_regions_call_count, region_id
from app.utils import empty_search_result, parse_csv_ints, parse_role_score_weights

MAX_OWNER_USER_ID_FILTERS = 200


@dataclass
class ApiDeps:
    mysql_repo: Any
    qdrant_repo: Any
    embedder: Any
    worker: Any
    settings: Any
    canonical_qdrant_repo: Any = None
    search_stat_repo: Any = None


def build_keep_warm_task(deps: "ApiDeps") -> Any:
    """构造"一次保温"的调用目标（模块级函数，便于测试直接调用它并断言真的热了哪些东西）。

    一次保温 = 解码 + 区域提议 + 区域缓存（``app/query_warmup``）+ CLIP 单张（
    ``maybe_warmup_embedder``）+ Qdrant 单点检索（``maybe_warmup_qdrant``），
    与**启动预热走的是同一套实现**，避免"启动时热的是 A、运行期热的是 B"这种口径漂移。

    ⚠️ 刻意**不**判断 ``qdrant_read_only``：``warmup_search`` 是只读检索，
    而生产 ``.env`` 里 ``API_QDRANT_READ_ONLY=true`` 是常态 —— 一旦按它跳过，
    Qdrant 的冷读路径就永远热不起来，而这正是"空闲后第一搜要 1~4 秒"的主要来源之一。
    """

    def _keep_warm_once() -> Dict[str, Any]:
        result: Dict[str, Any] = {}
        try:
            from app.query_warmup import maybe_warmup_query_path
        except ImportError:  # pragma: no cover - 包导入失败时不影响业务
            maybe_warmup_query_path = None  # type: ignore[assignment]
        if maybe_warmup_query_path is not None:
            warmed = maybe_warmup_query_path(deps.settings, enabled=True)
            if isinstance(warmed, dict):
                result["query_path_ms"] = round(float(warmed.get("elapsed_ms", 0.0)), 1)
                result["regions"] = warmed.get("regions")
        try:
            from app.main import maybe_warmup_embedder, maybe_warmup_qdrant
        except ImportError:  # pragma: no cover
            return result
        batch_size = max(1, int(getattr(deps.settings, "search_query_variant_max", 4) or 4))
        vector = maybe_warmup_embedder(deps.embedder, True, batch_size=batch_size)
        result["embedding"] = vector is not None
        canonical_active = bool(
            deps.canonical_qdrant_repo is not None
            and (
                getattr(deps.settings, "canonical_enabled", False)
                or getattr(deps.settings, "canonical_dual_write", False)
            )
        )
        repo = deps.canonical_qdrant_repo if canonical_active else deps.qdrant_repo
        if vector is not None:
            maybe_warmup_qdrant(
                repo,
                vector,
                enabled=True,
                model_key=getattr(deps.settings, "embedding_model_key", None) if canonical_active else None,
                model_version=(
                    getattr(deps.settings, "embedding_model_version", None) if canonical_active else None
                ),
                preprocess_version=(
                    getattr(deps.settings, "embedding_preprocess_version", None)
                    if canonical_active
                    else None
                ),
                top_k=1,
                batch_size=1,
            )
            result["qdrant"] = True
        return result

    return _keep_warm_once


def create_app(deps: ApiDeps) -> FastAPI:
    api_version = str(
        getattr(deps.settings, "api_version", "1.0.0") or "1.0.0"
    ).strip()
    api_started_at = datetime.now(timezone.utc)
    api_started_monotonic = monotonic()
    app = FastAPI(title="Image Vector Service", version=api_version)
    stats_overview_cache_lock = Lock()
    stats_overview_cache: Dict[
        Tuple[str, Optional[str], Optional[str]], Tuple[float, Dict[str, Any]]
    ] = {}
    stats_overview_cache_ttl = max(
        0.0,
        float(getattr(deps.settings, "stats_overview_cache_ttl_seconds", 5.0)),
    )
    admission = AsyncAdmissionController(
        getattr(deps.settings, "api_max_concurrency", 4),
        getattr(deps.settings, "api_queue_size", 16),
    )
    logger = logging.getLogger(__name__)
    search_timing_context: ContextVar[Optional[Dict[str, float]]] = ContextVar(
        "image_search_timing_context",
        default=None,
    )
    # 需求8（单请求内不重复算 propose_regions）：与 search_timing_context 同一套机制，
    # 由下面的 HTTP 中间件按请求创建/回收。见 app/query_region_cache.py。
    query_region_memo: ContextVar[Optional[QueryRegionMemo]] = ContextVar(
        "image_query_region_memo",
        default=None,
    )

    def _api_node_ip() -> str:
        configured = str(
            getattr(deps.settings, "api_node_ip", "")
            or getattr(deps.settings, "worker_node_ip", "")
            or ""
        ).strip()
        if configured:
            return configured
        try:
            return socket.gethostbyname(socket.gethostname())
        except Exception:
            return ""

    def _api_runtime_metadata(ok: bool) -> Dict[str, Any]:
        heartbeat_at = datetime.now(timezone.utc)
        return {
            "status": "active" if ok else "error",
            "node_ip": _api_node_ip(),
            "version": api_version,
            "started_at": api_started_at.isoformat(),
            "uptime_seconds": max(0, int(monotonic() - api_started_monotonic)),
            "last_heartbeat_time": heartbeat_at.isoformat(),
        }

    def _parse_owner_user_ids(raw: Optional[str]) -> Optional[List[int]]:
        try:
            parsed = parse_csv_ints(raw)
        except Exception as exc:
            raise HTTPException(status_code=400, detail="invalid ownerUserIds") from exc
        if parsed is None:
            return None
        normalized = list(dict.fromkeys(parsed))
        if (
            len(normalized) > MAX_OWNER_USER_ID_FILTERS
            or any(value <= 0 for value in normalized)
        ):
            raise HTTPException(status_code=400, detail="invalid ownerUserIds")
        return normalized

    def _call_image_stats(method: str, **kwargs: Any) -> Dict[str, Any]:
        if deps.search_stat_repo is None:
            raise RuntimeError(
                "search_stat repository is not configured; "
                "management statistics will not fall back to MySQL"
            )
        # search_stat is the only source for management statistics. Never call
        # MySqlRepo.image_search_* here: those methods contain COUNT/GROUP BY
        # queries over the large association tables.
        return getattr(deps.search_stat_repo, method)(**kwargs)

    def _record_search_timing(stage: str, elapsed_ms: float) -> None:
        timings = search_timing_context.get()
        if timings is None:
            return
        timings[stage] = timings.get(stage, 0.0) + max(0.0, float(elapsed_ms))

    @contextmanager
    def _timed_search_stage(stage: str):
        started_at = monotonic()
        try:
            yield
        finally:
            _record_search_timing(stage, (monotonic() - started_at) * 1000.0)

    def _search_json_response(content: Dict[str, Any]) -> JSONResponse:
        with _timed_search_stage("serialize"):
            return JSONResponse(content=content)

    def _server_timing_header(timings: Dict[str, float]) -> str:
        ordered_stages = (
            "queue",
            "decode",
            "clip",
            "qdrant",
            "es_assoc",
            "es_product",
            "es",
            "mysql",
            "serialize",
            "total",
        )
        return ", ".join(
            f"{stage};dur={timings.get(stage, 0.0):.1f}"
            for stage in ordered_stages
        )

    def _clear_stats_overview_cache() -> None:
        with stats_overview_cache_lock:
            stats_overview_cache.clear()

    def _read_stats_overview(
        date_type: str,
        start_date: Optional[str],
        end_date: Optional[str],
    ) -> Dict[str, Any]:
        key = (date_type, start_date, end_date)

        def load() -> Dict[str, Any]:
            result = _call_image_stats(
                "image_search_overview",
                date_type=date_type,
                start_date=start_date,
                end_date=end_date,
            )
            result["qdrantStatsUrl"] = "/stats"
            _repo, canonical_active = _active_stats_repo()
            result["qdrantCollection"] = (
                deps.settings.canonical_collection
                if canonical_active
                else deps.settings.qdrant_collection
            )
            result["liveQdrantCountQueried"] = False
            return result

        if stats_overview_cache_ttl <= 0:
            return load()

        # 网络请求不能放在全局缓存锁内。旧实现会让不同日期范围的并发请求
        # 全部排队，某一次 ES 慢查询即可拖住整个统计页面。
        with stats_overview_cache_lock:
            now = monotonic()
            cached = stats_overview_cache.get(key)
            if cached is not None and cached[0] > now:
                return dict(cached[1])
        result = load()
        with stats_overview_cache_lock:
            stats_overview_cache[key] = (
                monotonic() + stats_overview_cache_ttl,
                dict(result),
            )
        return result

    @app.middleware("http")
    async def bounded_search_admission(request: Request, call_next):
        if not request.url.path.startswith("/search"):
            return await call_next(request)
        accepted_at = monotonic()
        try:
            async with admission.slot():
                timings: Dict[str, float] = {
                    "queue": (monotonic() - accepted_at) * 1000.0,
                }
                token = search_timing_context.set(timings)
                region_token = query_region_memo.set(QueryRegionMemo())
                try:
                    response = await call_next(request)
                    timings["total"] = (monotonic() - accepted_at) * 1000.0
                    response.headers["Server-Timing"] = _server_timing_header(timings)
                    logger.info(
                        "image_search_timing path=%s status=%s queue_ms=%.1f decode_ms=%.1f "
                        "clip_ms=%.1f qdrant_ms=%.1f es_assoc_ms=%.1f es_product_ms=%.1f "
                        "es_ms=%.1f mysql_ms=%.1f serialize_ms=%.1f total_ms=%.1f",
                        request.url.path,
                        response.status_code,
                        timings.get("queue", 0.0),
                        timings.get("decode", 0.0),
                        timings.get("clip", 0.0),
                        timings.get("qdrant", 0.0),
                        timings.get("es_assoc", 0.0),
                        timings.get("es_product", 0.0),
                        timings.get("es", 0.0),
                        timings.get("mysql", 0.0),
                        timings.get("serialize", 0.0),
                        timings.get("total", 0.0),
                    )
                    return response
                finally:
                    search_timing_context.reset(token)
                    query_region_memo.reset(region_token)
        except AdmissionRejected:
            return JSONResponse(
                status_code=429,
                content={"detail": "image search is busy, please retry shortly"},
                headers={"Retry-After": "1"},
            )

    def _require_management_token(
        supplied_token: Optional[str] = Header(None, alias="X-Image-Search-Admin-Token"),
    ) -> None:
        expected_token = str(getattr(deps.settings, "management_api_token", "") or "").strip()
        if not expected_token:
            # Destructive/expensive operations stay closed until deployment
            # explicitly provisions a service-to-service token.
            raise HTTPException(status_code=503, detail="management API token is not configured")
        if not supplied_token or not secrets.compare_digest(supplied_token, expected_token):
            raise HTTPException(status_code=401, detail="invalid management API token")

    def _require_maintenance_window() -> None:
        if not bool(getattr(deps.settings, "maintenance_operations_enabled", False)):
            raise HTTPException(status_code=503, detail="maintenance operations are disabled")

    def _warmup_query_path_at_startup() -> None:
        """需求8（冷启动）：进程起来后主动把"解码 + 区域提议"这条纯 CPU 路径热一遍。

        为什么需要：这台机上 swap 常用 2.5~3.6GB，空闲/重建后的第一次搜图实测 7.13s、
        历史最坏 37.3s —— 超过 Java 侧 10s 的 callTimeout 就变成用户看到的"服务暂时不可用"。
        已有的 ``maybe_warmup_embedder`` / ``maybe_warmup_qdrant``（app/main.py）只预热
        CLIP 与 Qdrant，**没有覆盖** Pillow 解码、exif 转正、numpy 内容投影与整图像素 sha256。

        开关复用同一套策略（``app/runtime_policy.py``）：api 模式 + ``EMBEDDING_WARMUP_ENABLED=true``。
        测试里用 SimpleNamespace 构造 settings（没有该字段）→ 默认 False → 不跑，行为不变。
        函数是**同步**的：Starlette 会把 sync 的 startup 回调放到线程池执行，
        因此在 CPU 上热一遍不会卡住事件循环。
        """
        try:
            from app.query_warmup import maybe_warmup_query_path
            from app.runtime_policy import should_warmup_embedder
        except ImportError:  # pragma: no cover - 包导入失败时不影响启动
            return
        mode = str(getattr(deps.settings, "service_mode", "api") or "api").strip().lower()
        enabled = should_warmup_embedder(
            mode,
            bool(getattr(deps.settings, "sync_worker_paused", False)),
            bool(getattr(deps.settings, "embedding_warmup_enabled", False)),
        )
        # 预热是优化不是就绪门槛：maybe_warmup_query_path 内部已经把异常全部吞掉。
        maybe_warmup_query_path(deps.settings, enabled=enabled)

    # 用 on_startup 列表而不是 @app.on_event("startup")：前者不会触发 FastAPI 的
    # "on_event is deprecated" 警告，且 sync 回调由 Starlette 放进线程池执行。
    app.router.on_startup.append(_warmup_query_path_at_startup)

    # 保温线程的状态与句柄（未启用时保持 None）。放在闭包里是为了让 /health 能直接读。
    keep_warm_state: Optional[Any] = None
    keep_warm_stop = Event()
    _keep_warm_once = build_keep_warm_task(deps)

    def _start_keep_warm_at_startup() -> None:
        """周期保温：空闲期间也定期热一遍查询路径，消除"空闲后第一搜 3~4 秒"。

        为什么单独做（而不是只靠启动预热）：2026-09-30 现场实测，早上那次首次搜索 4.33s、
        同图再搜 0.94s→0.42s，空闲 7 分钟后再搜 1.30s→0.23s —— 冷代价是按"空闲时长"回来的，
        而启动预热只覆盖进程刚起来的那一瞬间。详细归因见 ``app/keep_warm.py`` 的模块注释。

        开关：``KEEP_WARM_ENABLED``（默认 true，显式 false 关闭）+ 复用
        ``should_warmup_embedder``（api 模式 + ``EMBEDDING_WARMUP_ENABLED``）；间隔
        ``KEEP_WARM_INTERVAL_SECONDS``（默认 240s，夹取 [30, 3600]，``<=0`` 关闭）。
        线程是 daemon、失败只记日志，**不影响就绪与请求路径**。
        """
        nonlocal keep_warm_state
        try:
            from app.keep_warm import KeepWarmState, start_keep_warm_thread
            from app.runtime_policy import should_warmup_embedder
        except ImportError:  # pragma: no cover - 包导入失败时不影响启动
            return
        mode = str(getattr(deps.settings, "service_mode", "api") or "api").strip().lower()
        enabled = bool(getattr(deps.settings, "keep_warm_enabled", True)) and should_warmup_embedder(
            mode,
            bool(getattr(deps.settings, "sync_worker_paused", False)),
            bool(getattr(deps.settings, "embedding_warmup_enabled", False)),
        )
        keep_warm_state = KeepWarmState()
        start_keep_warm_thread(
            _keep_warm_once,
            getattr(deps.settings, "keep_warm_interval_seconds", None),
            enabled=enabled,
            stop_event=keep_warm_stop,
            state=keep_warm_state,
        )

    app.router.on_startup.append(_start_keep_warm_at_startup)

    def _active_stats_repo() -> Tuple[Any, bool]:
        canonical_active = bool(
            deps.canonical_qdrant_repo is not None
            and (
                getattr(deps.settings, "canonical_enabled", False)
                or getattr(deps.settings, "canonical_dual_write", False)
            )
        )
        return (deps.canonical_qdrant_repo if canonical_active else deps.qdrant_repo), canonical_active

    def _read_qdrant_counts(exact: bool = True) -> Tuple[Any, int, int, bool]:
        repo, canonical_active = _active_stats_repo()
        repo.ensure_collection()
        total = repo.count_points(exact=exact)
        valid = total if canonical_active else repo.count_valid_points(exact=exact)
        return repo, total, valid, canonical_active

    async def _read_query_image(file: UploadFile) -> Image.Image:
        with _timed_search_stage("decode"):
            max_bytes = max(1024, int(getattr(deps.settings, "image_upload_max_bytes", 20 * 1024 * 1024)))
            content = await file.read(max_bytes + 1)
            if not content:
                raise HTTPException(status_code=400, detail="empty file")
            if len(content) > max_bytes:
                raise HTTPException(status_code=413, detail="image file is too large")
            try:
                image = Image.open(io.BytesIO(content))
                width, height = image.size
                max_pixels = max(1, int(getattr(deps.settings, "image_max_pixels", 40_000_000)))
                if width <= 0 or height <= 0 or width * height > max_pixels:
                    raise HTTPException(status_code=413, detail="image dimensions are too large")
                image.load()
                if bool(getattr(deps.settings, "canonical_pixel_hash_enabled", False)):
                    image = canonicalize_image_pixels(image)
                return image
            except HTTPException:
                raise
            except (UnidentifiedImageError, OSError):
                raise HTTPException(status_code=400, detail="invalid image")

    def _embed_query_image(image: Image.Image) -> List[float]:
        try:
            with _timed_search_stage("clip"):
                return deps.embedder.embed_pil(image)
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"embed failed: {e}") from e

    def _embed_query_images(images: List[Image.Image]) -> List[List[float]]:
        try:
            with _timed_search_stage("clip"):
                return deps.embedder.embed_pils(images)
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"embed failed: {e}") from e

    def _query_image_max_variants() -> int:
        return max(1, min(6, int(getattr(deps.settings, "search_query_variant_max", 4) or 4)))

    def _query_image_cache_key(image: Image.Image) -> str:
        """整图规范像素 sha256（区域缓存与嵌入缓存共用，**每请求只算一次**）。

        ``image_cache_key`` 内部是 ``exif_transpose`` + ``convert("RGB")`` +
        ``tobytes()`` + ``sha256``，8MB 图上实测约 45ms；原实现里调用它的两处
        （区域缓存键、CLIP 嵌入缓存键）分别位于不同函数，每请求要各算一遍。
        这里用请求级记忆把两次合成一次。缓存值只依赖像素，所以不改变任何结果。
        """
        memo = query_region_memo.get()
        if memo is not None:
            cached = memo.get_image_cache_key(image)
            if cached is not None:
                return cached
        value = image_cache_key(image)
        if memo is not None:
            memo.put_image_cache_key(image, value)
        return value

    def _resolve_query_image_variant_boxes(
        image: Image.Image,
        max_variants: int,
    ) -> List[Tuple[str, Tuple[int, int, int, int]]]:
        """真正算一次候选框：内容缓存命中则直接返回（不跑 propose_regions）。"""
        # 内容缓存：同一张图（像素 sha256 相同）重复搜索时这一路降为 0 次 propose_regions。
        # 键必须用**原图**（转正后的对象每次调用都是新的，id 不稳定，无法用于请求级记忆）。
        #
        # 只有"确实需要做区域提议"时才去算 sha256：min(w,h) 在 exif_transpose 前后不变
        # （转正只会交换宽高/翻转），所以这里可以先判尺寸、再决定要不要算键——
        # 小图与 max_variants<=1 的路径保持"零额外开销"，与改动前完全一致。
        original_w, original_h = image.size
        cache_key: Optional[str] = None
        if max_variants > 1 and min(original_w, original_h) >= 160:
            cache_key = region_cache_key(_query_image_cache_key(image), max_variants)
            cached = QUERY_REGION_CACHE.get(cache_key)
            if cached is not None:
                return [(name, tuple(box)) for name, box in cached]

        # 需求7：旋转过的截图（EXIF Orientation）必须先转正，否则下面算出来的候选框整体错位。
        try:
            from PIL import ImageOps

            image = ImageOps.exif_transpose(image)
        except Exception:  # pragma: no cover - 转正失败不应影响搜索
            pass
        if image.mode != "RGB":
            image = image.convert("RGB")

        w, h = image.size
        variants: List[Tuple[str, Tuple[int, int, int, int]]] = [("full", (0, 0, w, h))]
        if w < 160 or h < 160:
            return variants

        QUERY_REGION_CACHE.note_compute()
        # 需求7：原先这里是按宽高比写死的百分比矩形（h*0.06 / h*0.55 / h*0.58 / h*0.68），
        # 四个框没有一个对准截图里的商品实体，默认检索又是这些框结果的并集，
        # 表现为"截图多图识别一塌糊涂"。改为基于图像内容（背景估计 + 行/列投影）提议区域，
        # 详见 vector-service/app/query_regions.py 与其回归测试 tests/test_query_regions.py。
        seen: set[Tuple[int, int, int, int]] = {(0, 0, w, h)}
        for box in propose_regions(image, max_regions=max_variants - 1):
            if len(variants) >= max_variants:
                break
            left, top, right, bottom = box
            left = max(0, min(w - 1, left))
            top = max(0, min(h - 1, top))
            right = max(left + 1, min(w, right))
            bottom = max(top + 1, min(h, bottom))
            if right - left < 120 or bottom - top < 120:
                continue
            normalized = (left, top, right, bottom)
            if normalized in seen:
                continue
            seen.add(normalized)
            variants.append((region_id(normalized), normalized))

        if cache_key is not None:
            QUERY_REGION_CACHE.put(cache_key, variants)
        return variants

    def _query_image_variant_boxes(image: Image.Image) -> List[Tuple[str, Tuple[int, int, int, int]]]:
        # 需求8（单请求内不重复算）：一次请求里本函数会被调用 3 次
        # （入口 query_variant 校验 / 检索内部 / 响应组装），输入完全相同。
        # 先查请求级记忆，命中直接返回；否则交给 _resolve_...（内部还有跨请求内容缓存）。
        # 返回的是新 list，避免调用方改动缓存内容。
        max_variants = _query_image_max_variants()
        memo = query_region_memo.get()
        if memo is not None:
            memoized = memo.get_variants(image, max_variants)
            if memoized is not None:
                return memoized
        variants = _resolve_query_image_variant_boxes(image, max_variants)
        if memo is not None:
            memo.put_variants(image, max_variants, variants)
        return list(variants)

    def _query_image_variants(
        image: Image.Image,
        query_variant: Optional[str] = None,
    ) -> List[Tuple[str, Image.Image]]:
        variants = [
            (name, image.crop(box))
            for name, box in _query_image_variant_boxes(image)
        ]
        selected = str(query_variant or "").strip()
        if not selected:
            return variants
        matched = [variant for variant in variants if variant[0] == selected]
        if not matched:
            raise HTTPException(status_code=400, detail="invalid query_variant")
        return matched

    def _query_image_variant_regions(
        image: Image.Image,
        query_variant: Optional[str] = None,
    ) -> List[Dict[str, Any]]:
        regions = [
            {
                "id": name,
                "left": box[0],
                "top": box[1],
                "right": box[2],
                "bottom": box[3],
            }
            for name, box in _query_image_variant_boxes(image)
        ]
        selected = str(query_variant or "").strip()
        if not selected:
            return regions
        matched = [region for region in regions if region["id"] == selected]
        if not matched:
            raise HTTPException(status_code=400, detail="invalid query_variant")
        return matched

    def _search_variants(
        image: Image.Image,
        top_k: int,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[List[int]] = None,
        roles: Optional[List[int]] = None,
        source_type: Optional[int] = None,
        source_types: Optional[List[int]] = None,
        product_status: Optional[int] = 1,
        query_variant: Optional[str] = None,
    ) -> Tuple[List[Dict[str, Any]], List[str]]:
        merged: Dict[Any, Dict[str, Any]] = {}
        variants = _query_image_variants(image, query_variant)
        variant_names = [variant_name for variant_name, _variant_image in variants]
        # 需求8（上传到返回 5 秒）：同一张图的重复搜索不再重复跑 CLIP。
        # 典型场景：上传截图 → 出候选 → 点某个候选再搜时前端会重传同一张图，
        # 旧实现要把整图 + 各裁剪变体全部重新推理（N×~260ms），缓存后这一路为 0。
        # CLIP 是确定性推理，缓存不改变检索结果。见 query_embed_cache.py。
        try:
            from .query_embed_cache import QUERY_EMBED_CACHE, build_keys, image_cache_key
        except ImportError:  # 直接以脚本方式运行时
            from query_embed_cache import QUERY_EMBED_CACHE, build_keys, image_cache_key

        cache_enabled = bool(getattr(deps.settings, "query_embed_cache_enabled", True))
        cache_keys: List[str] = []
        vectors: List[Any] = []
        if cache_enabled:
            cache_keys = build_keys(_query_image_cache_key(image), variant_names)
            cached_vectors, missing_indexes = QUERY_EMBED_CACHE.get_many(cache_keys)
            if missing_indexes:
                fresh = _embed_query_images([variants[i][1] for i in missing_indexes])
                if len(fresh) != len(missing_indexes):
                    raise HTTPException(
                        status_code=500,
                        detail=f"embed failed: got {len(fresh)} vectors for {len(missing_indexes)} variants",
                    )
                vectors = [None] * len(variants)
                for index, vector in zip(missing_indexes, fresh):
                    vectors[index] = vector
                    QUERY_EMBED_CACHE.put(cache_keys[index], vector)
                for index, key in enumerate(cache_keys):
                    if vectors[index] is None:
                        vectors[index] = cached_vectors[key]
            else:
                vectors = [cached_vectors[key] for key in cache_keys]
        else:
            vectors = _embed_query_images([variant_image for _variant_name, variant_image in variants])
        if len(vectors) != len(variants):
            raise HTTPException(status_code=500, detail=f"embed failed: got {len(vectors)} vectors for {len(variants)} variants")

        with _timed_search_stage("qdrant"):
            if hasattr(deps.qdrant_repo, "search_batch"):
                hit_batches = deps.qdrant_repo.search_batch(
                    vectors=vectors,
                    top_k=top_k,
                    owner_user_id=owner_user_id,
                    owner_user_ids=owner_user_ids,
                    roles=roles,
                    source_type=source_type,
                    source_types=source_types,
                    product_status=product_status,
                )
            else:
                hit_batches = [
                    deps.qdrant_repo.search(
                        vector=vector,
                        top_k=top_k,
                        owner_user_id=owner_user_id,
                        owner_user_ids=owner_user_ids,
                        roles=roles,
                        source_type=source_type,
                        source_types=source_types,
                        product_status=product_status,
                    )
                    for vector in vectors
                ]

        for variant_name, hits in zip(variant_names, hit_batches):
            for hit in hits:
                hit_id = hit.get("id")
                score = float(hit.get("score") or 0.0)
                prev = merged.get(hit_id)
                if prev is None or score > float(prev.get("score") or 0.0):
                    merged[hit_id] = {
                        **hit,
                        "score": score,
                        "query_variant": variant_name,
                }
        return sorted(merged.values(), key=lambda x: float(x.get("score") or 0.0), reverse=True)[:top_k], variant_names

    def _search_canonical_embedding_candidates(
        image: Image.Image,
        top_k: int,
        min_score: Optional[float] = None,
        query_variant: Optional[str] = None,
    ) -> Tuple[List[Dict[str, Any]], List[str]]:
        if deps.canonical_qdrant_repo is None:
            return [], []
        variants = _query_image_variants(image, query_variant)
        variant_names = [variant_name for variant_name, _variant_image in variants]
        # 需求8（上传到返回 5 秒）：同一张图的重复搜索不再重复跑 CLIP。
        # 典型场景：上传截图 → 出候选 → 点某个候选再搜时前端会重传同一张图，
        # 旧实现要把整图 + 各裁剪变体全部重新推理（N×~260ms），缓存后这一路为 0。
        # CLIP 是确定性推理，缓存不改变检索结果。见 query_embed_cache.py。
        try:
            from .query_embed_cache import QUERY_EMBED_CACHE, build_keys, image_cache_key
        except ImportError:  # 直接以脚本方式运行时
            from query_embed_cache import QUERY_EMBED_CACHE, build_keys, image_cache_key

        cache_enabled = bool(getattr(deps.settings, "query_embed_cache_enabled", True))
        cache_keys: List[str] = []
        vectors: List[Any] = []
        if cache_enabled:
            cache_keys = build_keys(_query_image_cache_key(image), variant_names)
            cached_vectors, missing_indexes = QUERY_EMBED_CACHE.get_many(cache_keys)
            if missing_indexes:
                fresh = _embed_query_images([variants[i][1] for i in missing_indexes])
                if len(fresh) != len(missing_indexes):
                    raise HTTPException(
                        status_code=500,
                        detail=f"embed failed: got {len(fresh)} vectors for {len(missing_indexes)} variants",
                    )
                vectors = [None] * len(variants)
                for index, vector in zip(missing_indexes, fresh):
                    vectors[index] = vector
                    QUERY_EMBED_CACHE.put(cache_keys[index], vector)
                for index, key in enumerate(cache_keys):
                    if vectors[index] is None:
                        vectors[index] = cached_vectors[key]
            else:
                vectors = [cached_vectors[key] for key in cache_keys]
        else:
            vectors = _embed_query_images([variant_image for _variant_name, variant_image in variants])
        if len(vectors) != len(variants):
            raise HTTPException(status_code=500, detail=f"embed failed: got {len(vectors)} vectors for {len(variants)} variants")
        with _timed_search_stage("qdrant"):
            deps.canonical_qdrant_repo.ensure_collection()
            batches = deps.canonical_qdrant_repo.search_unfiltered_batch(
                vectors,
                top_k,
                model_key=getattr(deps.settings, "embedding_model_key", None),
                model_version=getattr(deps.settings, "embedding_model_version", None),
                preprocess_version=getattr(deps.settings, "embedding_preprocess_version", None),
            )

        merged: Dict[int, Dict[str, Any]] = {}
        for (variant_name, _), hits in zip(variants, batches):
            for hit in hits:
                payload = hit.get("payload") or {}
                embedding_value = payload.get("embedding_id", hit.get("id"))
                if embedding_value is None:
                    continue
                try:
                    embedding_id = int(embedding_value)
                except Exception:
                    continue
                score = float(hit.get("score") or 0.0)
                previous = merged.get(embedding_id)
                if previous is None or score > previous["score"]:
                    merged[embedding_id] = {
                        "embedding_id": embedding_id,
                        "score": score,
                        "raw_score": score,
                        "query_variant": variant_name,
                    }
        candidates = sorted(merged.values(), key=lambda item: item["score"], reverse=True)[:top_k]
        if min_score is not None:
            candidates = [item for item in candidates if item["score"] >= float(min_score)]
        return candidates, variant_names

    def _record_product_match(
        by_product: Dict[int, Dict[str, Any]],
        product_id: int,
        role: int,
        raw_score: float,
        weighted_score: float,
        matched_image_url: Any,
        matched_doc_id: Any,
    ) -> None:
        prev = by_product.get(product_id)
        if prev is None:
            by_product[product_id] = {
                "product_id": product_id,
                "score": weighted_score,
                "raw_score": raw_score,
                "hit_count": 1,
                "roles": [role],
                "matched_image_url": matched_image_url,
                "matched_doc_id": matched_doc_id,
            }
            return

        prev["hit_count"] = int(prev["hit_count"]) + 1
        prev_score = float(prev["score"])
        prev_raw_score = float(prev["raw_score"])
        if raw_score > prev_raw_score or (raw_score == prev_raw_score and weighted_score > prev_score):
            prev["matched_image_url"] = matched_image_url
            prev["matched_doc_id"] = matched_doc_id
        prev["score"] = max(prev_score, weighted_score)
        prev["raw_score"] = max(prev_raw_score, raw_score)
        if role not in prev["roles"]:
            prev["roles"].append(role)

    def _sort_products(
        by_product: Dict[int, Dict[str, Any]],
        top_k_products: int,
    ) -> List[Dict[str, Any]]:
        return sorted(
            by_product.values(),
            key=lambda x: (x["score"], x["hit_count"]),
            reverse=True,
        )[: max(1, top_k_products)]

    def _products_from_canonical_embeddings(
        image: Image.Image,
        top_k_images: int,
        top_k_products: int,
        owner_user_ids: Optional[List[int]],
        roles: Optional[List[int]],
        source_types: Optional[List[int]],
        product_status: int,
        effective_min_score: Optional[float],
        role_weights: Dict[int, float],
        query_variant: Optional[str] = None,
    ) -> Tuple[List[Dict[str, Any]], List[str]]:
        if deps.canonical_qdrant_repo is None:
            return [], []

        resolver = deps.search_stat_repo
        timing_stage = "es"
        if resolver is None or not hasattr(resolver, "resolve_products_by_embeddings"):
            raise RuntimeError("ES product association resolver is not configured")

        candidates, variant_names = _search_canonical_embedding_candidates(
            image=image,
            top_k=top_k_images,
            min_score=effective_min_score,
            query_variant=query_variant,
        )
        if not candidates:
            return [], variant_names

        embedding_ids: List[int] = []
        score_by_embedding: Dict[int, float] = {}
        rank_by_embedding: Dict[int, int] = {}
        for rank, candidate in enumerate(candidates):
            embedding_id = int(candidate["embedding_id"])
            if embedding_id not in score_by_embedding:
                embedding_ids.append(embedding_id)
                rank_by_embedding[embedding_id] = rank
            score_by_embedding[embedding_id] = max(
                score_by_embedding.get(embedding_id, -1.0),
                float(candidate.get("score") or 0.0),
            )

        association_limit = min(
            10000,
            max(100, int(top_k_images) * 5, int(top_k_products) * 50),
        )
        with _timed_search_stage(timing_stage):
            associations = resolver.resolve_products_by_embeddings(
                embedding_ids=embedding_ids,
                owner_user_ids=owner_user_ids if owner_user_ids else None,
                product_status=product_status,
                roles=roles if roles else None,
                source_types=source_types if source_types else None,
                limit=association_limit,
                image_base_url=getattr(deps.settings, "image_base_url", ""),
                image_path_prefix=getattr(deps.settings, "image_path_prefix", "/api/files/"),
                timing_recorder=_record_search_timing,
            )

        by_product: Dict[int, Dict[str, Any]] = {}
        best_rank_by_product: Dict[int, int] = {}
        for row in associations:
            try:
                embedding_id = int(row.get("embedding_id"))
                product_id = int(row.get("product_id"))
            except Exception:
                continue
            raw_score = score_by_embedding.get(embedding_id)
            if raw_score is None:
                continue
            role = int(row.get("role") or 0)
            weighted_score = raw_score * role_weights.get(role, 1.0)
            previous_rank = best_rank_by_product.get(product_id, 1_000_000_000)
            current_rank = rank_by_embedding.get(embedding_id, 1_000_000_000)
            previous = by_product.get(product_id)
            _record_product_match(
                by_product,
                product_id=product_id,
                role=role,
                raw_score=raw_score,
                weighted_score=weighted_score,
                matched_image_url=row.get("matched_image_url"),
                matched_doc_id=row.get("matched_doc_id") or row.get("doc_id"),
            )
            if previous is None or current_rank < previous_rank:
                best_rank_by_product[product_id] = current_rank

        return sorted(
            by_product.values(),
            key=lambda x: (
                x["score"],
                x["hit_count"],
                -best_rank_by_product.get(int(x["product_id"]), 1_000_000_000),
            ),
            reverse=True,
        )[: max(1, top_k_products)], variant_names

    @app.get("/health")
    async def health() -> Dict[str, Any]:
        mysql_ok = True
        qdrant_ok = True
        try:
            deps.mysql_repo.ping()
        except Exception:
            mysql_ok = False
        try:
            deps.qdrant_repo.ensure_collection()
            deps.qdrant_repo.ping()
            if deps.canonical_qdrant_repo is not None:
                deps.canonical_qdrant_repo.ensure_collection()
                deps.canonical_qdrant_repo.ping()
        except Exception:
            qdrant_ok = False
        ok = mysql_ok and qdrant_ok
        return {
            "ok": ok,
            "mysql_ok": mysql_ok,
            "qdrant_ok": qdrant_ok,
            "admission": await admission.snapshot(),
            # 需求8（上传到返回提速）：区域提议去重的生效证据。
            # computes = 真正跑了 propose_regions 的次数（缓存未命中的那一次），
            # propose_regions_calls = 客户端侧看到的累计调用次数；
            # 两者之差就是被"请求级记忆 + 内容缓存"省掉的次数。
            # 见 app/query_region_cache.py 与 app/query_regions.py。
            "query_regions": {
                "cache": QUERY_REGION_CACHE.stats(),
                "propose_regions_calls": propose_regions_call_count(),
            },
            # 周期保温的生效证据：ticks 持续增长 = 空闲期间也在热查询路径
            # （"空闲后第一搜 3~4 秒"的根因与修法见 app/keep_warm.py）。
            "keep_warm": keep_warm_state.snapshot() if keep_warm_state is not None else {
                "enabled": False,
                "running": False,
            },
            **_api_runtime_metadata(ok),
        }

    @app.get("/stats")
    def stats(
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        exact = bool(getattr(deps.settings, "stats_qdrant_exact_counts_enabled", False))
        try:
            _repo, qdrant_points, valid_points, canonical_active = _read_qdrant_counts(exact=exact)
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"qdrant stats failed: {e}") from e
        return {
            "collection": deps.settings.canonical_collection if canonical_active else deps.settings.qdrant_collection,
            "canonical": canonical_active,
            "qdrant_points": qdrant_points,
            "valid_points": valid_points,
            "counts_exact": exact,
        }

    @app.get("/stats/seed-gap")
    def stats_seed_gap(
        sample: int = Query(2000, ge=100, le=20000),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """待同步 fact 行里"根本没有任务行"的抽样占比（下发通道是否卡住的可观测口径）。

        背景（2026-09-30 甲方反馈「下发任务未修复」）：管理端只显示"待同步"总数，看不到
        这些行有没有被下发。实测抽查（最新 5 万条）里 99.3% 没有任务行 —— 队列冻住，
        但页面上看不出来。本接口用**有界抽样**把这个缺口变成可观测数字：

        * ``missingTaskRatio`` 高（例如 >0.5）= 下发通道卡住（播种没跑 / 播种预算太小）；
        * 接近 0 = 下发正常（待同步行都已入队，只是还没处理）。

        为什么抽样：精确 COUNT 要在 1,100 万行 fact 与 700 万行任务表之间连接，
        实测 5 万行就要 ~10s。默认抽 2,000 行（与服务端默认播种顺序 newest 同口径）。

        这一项**不并入 ``/stats/overview``**：概览页每 5 秒被管理端轮询一次，塞进去会拖慢它。
        """
        repo = getattr(deps, "mysql_repo", None)
        if repo is None or not hasattr(repo, "seed_gap_sample"):
            raise HTTPException(status_code=503, detail="MySQL repository is not configured")
        try:
            return repo.seed_gap_sample(sample)
        except Exception as e:  # noqa: BLE001 - 统计失败要如实报错，不能静默返回 0
            raise HTTPException(status_code=500, detail=f"seed gap sample failed: {e}") from e

    @app.post("/stats/refresh")
    def refresh_stats(
        mode: str = Query("stats", pattern="^(stats|incremental)$"),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        if deps.search_stat_repo is None:
            raise HTTPException(
                status_code=503,
                detail=(
                    "search_stat repository is not configured; "
                    "MySQL statistics refresh is disabled"
                ),
            )
        _clear_stats_overview_cache()
        return {
            "scheduled": False,
            "in_progress": False,
            "mode": mode,
            "statsSource": "search_stat",
            "notice": "search_stat is updated incrementally; MySQL statistics refresh is disabled",
        }

    @app.post("/sync/seed-pending")
    def seed_pending_tasks(
        limit: int = Query(200, ge=1, le=5000),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        _require_maintenance_window()
        try:
            seeded = deps.worker.seed_incremental_tasks(limit=limit, force=True)
            return {"seeded": seeded, "limit": limit}
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"pending task seed failed: {e}") from e

    @app.get("/stats/overview")
    def stats_overview(
        dateType: str = Query("total"),
        startDate: Optional[str] = Query(None),
        endDate: Optional[str] = Query(None),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        try:
            return _read_stats_overview(dateType, startDate, endDate)
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"stats overview failed: {e}") from e

    @app.get("/stats/canonical")
    def canonical_stats(
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        if deps.search_stat_repo is None:
            raise HTTPException(
                status_code=503,
                detail="search_stat repository is not configured",
            )
        try:
            _repo, qdrant_points, valid_points, canonical_active = _read_qdrant_counts()
            result = deps.search_stat_repo.canonical_runtime_stats()
            result.update(
                {
                    "canonicalActive": canonical_active,
                    "qdrantVectorCount": qdrant_points,
                    "qdrantValidVectorCount": valid_points,
                    "qdrantCountSampleTime": datetime.now(timezone.utc).isoformat(),
                    "collection": deps.settings.canonical_collection if canonical_active else deps.settings.qdrant_collection,
                }
            )
            return result
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"canonical stats failed: {e}") from e

    @app.get("/stats/workers")
    def worker_stats(
        staleAfterSeconds: int = Query(180, ge=30, le=3600),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        if deps.search_stat_repo is None:
            raise HTTPException(
                status_code=503,
                detail="search_stat repository is not configured",
            )
        try:
            return deps.search_stat_repo.worker_stats(
                stale_after_seconds=staleAfterSeconds
            )
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"worker stats failed: {e}") from e

    @app.get("/stats/workers/history")
    def worker_stats_history(
        hours: int = Query(24, ge=1, le=8760),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        if deps.search_stat_repo is None:
            raise HTTPException(
                status_code=503,
                detail="search_stat repository is not configured",
            )
        max_hours = max(
            1,
            min(
                int(getattr(deps.settings, "worker_stats_history_max_hours", 720)),
                8760,
            ),
        )
        if hours > max_hours:
            raise HTTPException(
                status_code=422,
                detail=f"hours must not exceed {max_hours}",
            )
        try:
            return deps.search_stat_repo.worker_history(hours=hours)
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"worker history failed: {e}") from e

    @app.get("/stats/users/history")
    def owner_sync_history(
        ownerUserId: int = Query(..., gt=0),
        hours: int = Query(24, ge=1, le=720),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """Current seller's hourly sync history; never returns platform Worker totals."""
        if deps.search_stat_repo is None:
            raise HTTPException(
                status_code=503,
                detail="search_stat repository is not configured",
            )
        try:
            return deps.search_stat_repo.owner_sync_history(
                owner_user_id=ownerUserId,
                hours=hours,
            )
        except ValueError as e:
            raise HTTPException(status_code=400, detail=str(e)) from e
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"owner sync history failed: {e}") from e

    @app.post("/maintenance/gc-embeddings")
    def garbage_collect_embeddings(
        dry_run: bool = Query(True),
        retention_days: int = Query(30, ge=1, le=3650),
        limit: int = Query(500, ge=1, le=5000),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        _require_maintenance_window()
        if deps.canonical_qdrant_repo is None:
            raise HTTPException(status_code=503, detail="canonical collection is not configured")
        effective_retention = max(
            retention_days,
            int(getattr(deps.settings, "embedding_gc_retention_days", 30) or 30),
        )
        try:
            embedding_ids = deps.mysql_repo.find_orphan_embedding_ids(effective_retention, limit)
            if dry_run or not embedding_ids:
                return {
                    "dryRun": dry_run,
                    "retentionDays": effective_retention,
                    "candidateCount": len(embedding_ids),
                    "embeddingIds": embedding_ids,
                    "retiredCount": 0,
                }
            lease_token, claimed_ids = deps.mysql_repo.claim_orphan_embeddings_for_gc(
                effective_retention, limit
            )
            if not claimed_ids:
                return {
                    "dryRun": False,
                    "retentionDays": effective_retention,
                    "candidateCount": 0,
                    "retiredCount": 0,
                }
            try:
                deps.canonical_qdrant_repo.delete_points(claimed_ids)
            except Exception:
                # The point is known to still exist, so returning the DB row to
                # success is safe and lets a later GC attempt retry.
                deps.mysql_repo.abort_embedding_gc(claimed_ids, lease_token)
                raise
            # After Qdrant deletion, never restore status=success on a DB
            # failure. A status=4 row is intentionally left reconcilable rather
            # than claiming a deleted point is healthy.
            retired = deps.mysql_repo.complete_embedding_gc(claimed_ids, lease_token)
            return {
                "dryRun": False,
                "retentionDays": effective_retention,
                "candidateCount": len(claimed_ids),
                "retiredCount": retired,
            }
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"embedding gc failed: {e}") from e

    @app.get("/stats/users")
    def stats_users(
        page: int = Query(1),
        size: int = Query(20),
        keyword: Optional[str] = Query(None),
        ownerUserIds: Optional[str] = Query(None),
        status: Optional[str] = Query(None),
        dateType: str = Query("total"),
        startDate: Optional[str] = Query(None),
        endDate: Optional[str] = Query(None),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        parsed_owner_user_ids = _parse_owner_user_ids(ownerUserIds)
        try:
            return _call_image_stats(
                "image_search_user_stats",
                page=page,
                size=size,
                keyword=keyword,
                owner_user_ids=parsed_owner_user_ids,
                status=status,
                date_type=dateType,
                start_date=startDate,
                end_date=endDate,
            )
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"stats users failed: {e}") from e

    @app.get("/stats/images")
    def stats_images(
        page: int = Query(1),
        size: int = Query(20),
        userId: Optional[int] = Query(None),
        ownerUserIds: Optional[str] = Query(None),
        status: Optional[str] = Query(None),
        keyword: Optional[str] = Query(None),
        transferSourceType: Optional[str] = Query(None),
        nickname: Optional[str] = Query(None),
        dateType: str = Query("total"),
        startDate: Optional[str] = Query(None),
        endDate: Optional[str] = Query(None),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        parsed_owner_user_ids = _parse_owner_user_ids(ownerUserIds)
        try:
            return _call_image_stats(
                "image_search_image_items",
                page=page,
                size=size,
                user_id=userId,
                owner_user_ids=parsed_owner_user_ids,
                status=status,
                keyword=keyword,
                transfer_source_type=transferSourceType,
                nickname=nickname,
                date_type=dateType,
                start_date=startDate,
                end_date=endDate,
                image_base_url=deps.settings.image_base_url,
                image_path_prefix=deps.settings.image_path_prefix,
            )
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"stats images failed: {e}") from e

    @app.get("/stats/products")
    def stats_products(
        userId: int = Query(...),
        page: int = Query(1),
        size: int = Query(10),
        status: Optional[str] = Query(None),
        keyword: Optional[str] = Query(None),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """某个卖家的商品维度同步统计（小程序「同步状态」页列表数据源）。

        与 /stats/users、/stats/images 同属管理令牌保护的 search_stat 读接口，
        返回结构与它们保持一致（records/total/page/size/statsSource）。
        聚合 100% 走 ES；商品名 keyword 由商品索引解析（search_stat 没有商品名）。
        """
        try:
            if userId is None or int(userId) <= 0:
                raise HTTPException(status_code=400, detail="invalid userId")
            return _call_image_stats(
                "image_search_product_stats",
                user_id=int(userId),
                page=page,
                size=size,
                status=status,
                keyword=keyword,
            )
        except ValueError as e:
            raise HTTPException(status_code=400, detail=str(e)) from e
        except HTTPException:
            raise
        except RuntimeError as e:
            raise HTTPException(status_code=503, detail=str(e)) from e
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"stats products failed: {e}") from e

    @app.post("/sync/run-once")
    def sync_run_once(
        background: BackgroundTasks,
        batch_size: int = Query(200, ge=1, le=5000),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        _require_maintenance_window()
        def _run():
            if deps.settings.schema_auto_create_enabled:
                deps.mysql_repo.ensure_state_table()
            if deps.settings.canonical_enabled or deps.settings.canonical_dual_write:
                deps.mysql_repo.validate_canonical_schema()
            deps.qdrant_repo.ensure_collection()
            deps.worker.run_once(batch_size=batch_size)

        background.add_task(_run)
        return {"scheduled": True, "batch_size": batch_size}

    @app.post("/sync/retry-failed")
    def sync_retry_failed(
        index_ids: List[int] = Body(..., embed=True),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """Requeue terminal-failed canonical sync tasks (需求8 失败修复).

        Accepts a JSON body like {"index_ids": [123, 456]}. Only tasks that
        reached the permanent-failure terminal state (status=4, type='index')
        are reset to pending; returns how many rows were reset.
        """
        _require_maintenance_window()
        try:
            if not index_ids:
                return {"reset": 0, "requested": 0}
            reset = deps.mysql_repo.reset_terminal_sync_tasks(index_ids)
            return {"reset": reset, "requested": len(index_ids)}
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"retry failed tasks failed: {e}") from e

    @app.post("/sync/priority-users")
    def sync_priority_users_upsert(
        entries: List[Dict[str, Any]] = Body(..., embed=True),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """Grant/refresh sync queue priority for users (加速套餐 生效).

        Body: {"entries": [{"owner_user_id": 123, "level": 2, "expire_time": "2026-12-31 23:59:59"}]}
        expire_time may be omitted/null for no expiry.
        """
        _require_maintenance_window()
        try:
            updated = deps.mysql_repo.upsert_priority_users(entries or [])
            return {"updated": updated}
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"upsert priority users failed: {e}") from e

    @app.delete("/sync/priority-users")
    def sync_priority_users_remove(
        owner_user_ids: List[int] = Body(..., embed=True),
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """Revoke sync queue priority for users."""
        _require_maintenance_window()
        try:
            removed = deps.mysql_repo.remove_priority_users(owner_user_ids or [])
            return {"removed": removed}
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"remove priority users failed: {e}") from e

    @app.get("/sync/priority-users")
    def sync_priority_users_list(
        _authorized: None = Depends(_require_management_token),
    ) -> Dict[str, Any]:
        """List users currently granted sync queue priority."""
        try:
            users = deps.mysql_repo.list_priority_users()
            return {"total": len(users), "items": users}
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"list priority users failed: {e}") from e

    @app.post("/search")
    async def search(
        file: UploadFile = File(...),
        top_k: int = 10,
        min_score: Optional[float] = None,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[str] = None,
        source_type: Optional[int] = None,
        product_status: Optional[int] = 1,
        query_variant: Optional[str] = Query(None),
    ) -> JSONResponse:
        if top_k < 1 or top_k > 500:
            raise HTTPException(status_code=400, detail="top_k out of range (1-500)")
        if min_score is not None and (min_score < -1.0 or min_score > 1.0):
            raise HTTPException(status_code=400, detail="min_score out of range (-1.0 to 1.0)")
        image = await _read_query_image(file)
        _query_image_variant_regions(image, query_variant)

        try:
            parsed_owner_user_ids = parse_csv_ints(owner_user_ids)
        except Exception:
            raise HTTPException(status_code=400, detail="invalid owner_user_ids")

        try:
            hits, variant_names = _search_variants(
                image=image,
                top_k=top_k,
                owner_user_id=owner_user_id,
                owner_user_ids=parsed_owner_user_ids,
                source_type=source_type,
                product_status=product_status,
                query_variant=query_variant,
            )
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"search failed: {e}")

        if min_score is not None:
            hits = [h for h in hits if float(h.get("score") or 0.0) >= float(min_score)]
        return _search_json_response({
            "top_k": top_k,
            "min_score": min_score,
            "query_variants": variant_names,
            "query_variant_regions": _query_image_variant_regions(image, query_variant),
            "items": hits,
        })

    @app.post("/search/embeddings")
    async def search_embeddings(
        file: UploadFile = File(...),
        top_k: int = Query(100, ge=1, le=500),
        min_score: Optional[float] = Query(None),
        query_variant: Optional[str] = Query(None),
    ) -> JSONResponse:
        if deps.canonical_qdrant_repo is None:
            raise HTTPException(status_code=503, detail="canonical search is not enabled")
        if min_score is not None and (min_score < -1.0 or min_score > 1.0):
            raise HTTPException(status_code=400, detail="min_score out of range (-1.0 to 1.0)")
        image = await _read_query_image(file)
        _query_image_variant_regions(image, query_variant)
        try:
            candidates, variant_names = _search_canonical_embedding_candidates(
                image=image,
                top_k=top_k,
                min_score=min_score,
                query_variant=query_variant,
            )
        except HTTPException:
            raise
        except Exception as exc:
            logger.exception("canonical embedding search is unavailable")
            raise HTTPException(
                status_code=503,
                detail="vector search is temporarily unavailable",
            ) from exc
        return _search_json_response({
            "candidates": candidates,
            "model_version": getattr(deps.settings, "embedding_model_version", None),
            "query_variants": variant_names,
            "query_variant_regions": _query_image_variant_regions(image, query_variant),
        })

    @app.post("/search/products")
    async def search_products(
        file: UploadFile = File(...),
        visible_user_ids: Optional[str] = None,
        roles: Optional[str] = None,
        source_types: Optional[str] = None,
        top_k_images: int = 100,
        top_k_products: int = 20,
        product_status: int = 1,
        min_score: Optional[float] = None,
        query_variant: Optional[str] = Query(None),
    ) -> JSONResponse:
        if top_k_images < 1 or top_k_images > 1000:
            raise HTTPException(status_code=400, detail="top_k_images out of range (1-1000)")
        if top_k_products < 1 or top_k_products > 200:
            raise HTTPException(status_code=400, detail="top_k_products out of range (1-200)")
        if min_score is not None and (min_score < -1.0 or min_score > 1.0):
            raise HTTPException(status_code=400, detail="min_score out of range (-1.0 to 1.0)")
        try:
            ids = parse_csv_ints(visible_user_ids)
        except Exception:
            raise HTTPException(status_code=400, detail="invalid visible_user_ids")
        try:
            parsed_roles = parse_csv_ints(roles if roles is not None else deps.settings.search_default_roles)
        except Exception:
            raise HTTPException(status_code=400, detail="invalid roles")
        try:
            parsed_source_types = parse_csv_ints(source_types)
        except Exception:
            raise HTTPException(status_code=400, detail="invalid source_types")

        image = await _read_query_image(file)
        _query_image_variant_regions(image, query_variant)
        effective_min_score = min_score if min_score is not None else deps.settings.search_default_min_score
        role_weights = parse_role_score_weights(getattr(deps.settings, "search_role_score_weights", None))
        applied_filters = {
            "visible_user_ids": ids or [],
            "roles": parsed_roles if parsed_roles is not None else [],
            "source_types": parsed_source_types if parsed_source_types is not None else [],
            "product_status": product_status,
            "query_variant": str(query_variant or "").strip() or None,
        }

        products: List[Dict[str, Any]] = []
        canonical_error: Optional[Exception] = None
        if deps.canonical_qdrant_repo is not None:
            try:
                products, variant_names = _products_from_canonical_embeddings(
                    image=image,
                    top_k_images=top_k_images,
                    top_k_products=top_k_products,
                    owner_user_ids=ids,
                    roles=parsed_roles if parsed_roles else None,
                    source_types=parsed_source_types if parsed_source_types else None,
                    product_status=product_status,
                    effective_min_score=effective_min_score,
                    role_weights=role_weights,
                    query_variant=query_variant,
                )
                applied_filters["query_variants"] = variant_names
                applied_filters["search_mode"] = "canonical"
            except Exception as e:
                canonical_error = e

        if canonical_error is not None:
            raise HTTPException(status_code=500, detail=f"search failed: {canonical_error}") from canonical_error

        if not products:
            result = empty_search_result(
                "no_match",
                top_k_images=top_k_images,
                top_k_products=top_k_products,
                min_score=effective_min_score,
                applied_filters=applied_filters,
            )
            result["query_variant_regions"] = _query_image_variant_regions(image, query_variant)
            return _search_json_response(result)
        product_ids = [p["product_id"] for p in products]
        return _search_json_response({
            "top_k_images": top_k_images,
            "top_k_products": top_k_products,
            "min_score": effective_min_score,
            "product_ids": product_ids,
            "items": products,
            "empty": False,
            "empty_reason": None,
            "applied_filters": applied_filters,
            "query_variant_regions": _query_image_variant_regions(image, query_variant),
        })

    return app
