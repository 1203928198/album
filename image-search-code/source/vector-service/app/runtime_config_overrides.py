"""管理端「同步参数配置」→ Python 侧运行参数的落库覆盖（启动兜底 + 运行期热更）。

背景：管理端「同步参数配置」页（``system_config`` 分组 16）原本只暴露 **Java 侧** 8 个键，
而"搜图同步向量图片大小优化"的真正旋钮在 Python 侧（``IMAGE_MAX_EMBED_PIXELS`` 等），
且 Python 只从环境变量读，管理端连看都看不到（甲方 2026-09-19 需求 2 的直接卡点）。

本模块提供两段能力：

1. **启动兜底**（``apply_runtime_config_overrides``）：进程启动时读一次 ``system_config``，
   用库里的值覆盖同名环境变量/代码默认值。这样即使热更线程尚未跑第一轮，
   启动瞬间用的也是管理端保存的值，而不是镜像里的 env 默认。

2. **运行期热更**（``start_hot_config_refresher``）：后台守护线程按固定周期
   （默认 10 秒）重读这几个键，把变化同步到三处消费方——
   ``settings``（API 进程上传/解码时每次读）、``ImageEmbedder``（向量化像素预算）、
   ``SyncWorker``（下载字节上限与解码像素上限）。管理端点保存后**无需重建容器**，
   最迟一个刷新周期内生效。键被删除、值被清空或超出 :data:`HOT_IMAGE_CONFIG_BOUNDS`
   的安全区间时，回退到进程启动时的 env/代码默认值（见 :func:`record_env_defaults`），
   而不是"沿用上一次的值"——否则页面显示"未配置（默认 X）"、进程却跑旧值。

为什么可以热更而不会打坏在飞批次：这些值都是"每张图/每次请求"读一次的阈值
（下载前判字节数、解码前判像素数、推理前算缩放目标），不像模型或连接池那样
需要整体重建；改大改小只影响此后处理的图片，正在处理的那张仍用它读到的旧值，
天然是批次边界安全的。
"""

from __future__ import annotations

import logging
import math
import threading
import time
from typing import Any, Callable, Dict, Iterable, List, Optional, Sequence, Tuple

logger = logging.getLogger(__name__)

#: system_config 分组号：搜图同步/统计动态参数（与 Java SyncHotConfigService.CONFIG_GROUP 一致）
SYSTEM_CONFIG_GROUP = 16

#: (system_config 键, Settings 字段名, 对应环境变量名, "int"|"float")
#: key 名与环境变量名一一对应，便于管理端/运维对照。
RUNTIME_CONFIG_KEYS: Tuple[Tuple[str, str, str, str], ...] = (
    ("sync_image_max_embed_pixels", "image_max_embed_pixels", "IMAGE_MAX_EMBED_PIXELS", "int"),
    ("sync_image_max_pixels", "image_max_pixels", "IMAGE_MAX_PIXELS", "int"),
    ("sync_image_download_max_bytes", "image_download_max_bytes", "IMAGE_DOWNLOAD_MAX_BYTES", "int"),
    ("sync_image_upload_max_bytes", "image_upload_max_bytes", "IMAGE_UPLOAD_MAX_BYTES", "int"),
    ("sync_images_per_second", "sync_images_per_second", "SYNC_IMAGES_PER_SECOND", "float"),
)

HOT_WORKER_CONFIG_KEYS: Tuple[Tuple[str, str, str], ...] = (
    ("sync_interval_seconds", "sync_interval_seconds", "int"),
    ("sync_batch_size", "sync_batch_size", "int"),
    ("sync_task_claim_batch_size", "sync_task_claim_batch_size", "int"),
    ("sync_images_per_second", "sync_images_per_second", "float"),
)

#: 运行期热更的图片阈值参数（``settings`` 字段名 / 环境变量名 / 类型）。
#:
#: 刻意不含 ``sync_images_per_second``：改速率还要重建令牌桶，由 ``SyncWorker``
#: 的批次边界热更逻辑（``_refresh_hot_config``）单独处理，两处各管一段互不重复。
HOT_IMAGE_CONFIG_KEYS: Tuple[Tuple[str, str, str, str], ...] = (
    ("sync_image_max_embed_pixels", "image_max_embed_pixels", "IMAGE_MAX_EMBED_PIXELS", "int"),
    ("sync_image_max_pixels", "image_max_pixels", "IMAGE_MAX_PIXELS", "int"),
    ("sync_image_download_max_bytes", "image_download_max_bytes", "IMAGE_DOWNLOAD_MAX_BYTES", "int"),
    ("sync_image_upload_max_bytes", "image_upload_max_bytes", "IMAGE_UPLOAD_MAX_BYTES", "int"),
)

#: 热更线程默认刷新周期（秒）。管理端保存后最迟这么久生效。
DEFAULT_HOT_CONFIG_REFRESH_SECONDS = 10.0

#: 每个图片阈值的**安全区间**，与 Java 侧 ``SyncHotConfigServiceImpl.PYTHON_PARAMS``
#: 的 ``Meta(min, max)`` 逐项对齐。
#:
#: 为什么 Python 侧还要再校验一遍：管理端接口并不是唯一写库路径——DBA 直接改库、
#: 运维脚本、以后新增的配置入口都会落到 ``system_config``。这里不设防，就等于把
#: "单图下载上限"交给任意值：写成 1 会让所有图片同步失败，写成 10^12 则等于没有上限
#: （取图无界 → 内存/带宽打满）。超界一律按"非法"处理：回退启动默认并记限频 warning。
HOT_IMAGE_CONFIG_BOUNDS: Dict[str, Tuple[int, int]] = {
    "sync_image_max_embed_pixels": (10_000, 100_000_000),
    "sync_image_max_pixels": (1_000_000, 1_000_000_000),
    "sync_image_download_max_bytes": (1024, 536_870_912),
    "sync_image_upload_max_bytes": (1024, 536_870_912),
}

#: 启动时（覆盖前）各字段的 env/代码默认值快照的属性名，供运行期"清空/删行/非法值"回退。
#:
#: 刻意存在 ``settings.__dict__`` 上而不是模块级字典：模块级字典只能用 ``id(settings)``
#: 当键，而对象被回收后 id 会被复用；快照随 Settings 实例一起走生命周期最稳。
#: 直接写 ``__dict__`` 是因为 pydantic v2 对未声明字段的 ``setattr`` 会抛 ValueError。
_SNAPSHOT_ATTR = "_runtime_config_env_defaults"

#: warning 限频表（key → 上次打印的 monotonic 时间）。热更线程每 10 秒一轮，
#: 不限频的话一个坏值就能把日志刷满。
_WARN_AT: Dict[str, float] = {}
_WARN_THROTTLE_SECONDS = 60.0

__all__ = [
    "RUNTIME_CONFIG_KEYS",
    "HOT_WORKER_CONFIG_KEYS",
    "HOT_IMAGE_CONFIG_KEYS",
    "HOT_IMAGE_CONFIG_BOUNDS",
    "DEFAULT_HOT_CONFIG_REFRESH_SECONDS",
    "SYSTEM_CONFIG_GROUP",
    "apply_runtime_config_overrides",
    "apply_hot_image_config",
    "coerce_runtime_value",
    "fetch_hot_image_config",
    "record_env_defaults",
    "start_hot_config_refresher",
]


def _warn_throttled(key: str, message: str, *args: Any) -> None:
    """同一 key 每 ``_WARN_THROTTLE_SECONDS`` 秒最多打一条 warning。"""
    now = time.monotonic()
    last = _WARN_AT.get(key)
    if last is not None and now - last < _WARN_THROTTLE_SECONDS:
        return
    _WARN_AT[key] = now
    logger.warning(message, *args)


def record_env_defaults(settings: Any) -> None:
    """在启动覆盖**之前**抓一份 env/代码默认值，供运行期回退使用。

    只记录第一次：同一进程里重复调用 ``apply_runtime_config_overrides`` 时，
    settings 上可能已经是库里的值，再抓快照就会把"库值"错当成默认值。
    """
    state = getattr(settings, "__dict__", None)
    if state is None or _SNAPSHOT_ATTR in state:
        return
    state[_SNAPSHOT_ATTR] = {
        field: getattr(settings, field, None)
        for _config_key, field, _env, _kind in RUNTIME_CONFIG_KEYS
    }


def _env_defaults(settings: Any) -> Dict[str, Any]:
    state = getattr(settings, "__dict__", None) or {}
    return state.get(_SNAPSHOT_ATTR) or {}


def _coerce_bounded(config_key: str, kind: str, raw: Any) -> Optional[Any]:
    """解析 + 安全区间校验；任一不满足返回 ``None``（调用方按"非法"回退默认）。"""
    value = coerce_runtime_value(kind, raw)
    if value is None:
        return None
    bounds = HOT_IMAGE_CONFIG_BOUNDS.get(config_key)
    if bounds is not None and not (bounds[0] <= value <= bounds[1]):
        return None
    return value



def fetch_hot_worker_config(settings: Any) -> Dict[str, Any]:
    """Read the Worker values that are safe to switch at a batch boundary."""
    from sqlalchemy import create_engine, text

    keys = [item[0] for item in HOT_WORKER_CONFIG_KEYS]
    placeholders = ", ".join(f":k{i}" for i in range(len(keys)))
    params = {f"k{i}": key for i, key in enumerate(keys)}
    engine = create_engine(settings.mysql_dsn, pool_pre_ping=True,
                           connect_args={"connect_timeout": int(settings.mysql_connect_timeout)})
    try:
        with engine.connect() as conn:
            rows = conn.execute(text("SELECT config_key, config_value FROM system_config "
                                     f"WHERE config_key IN ({placeholders})"), params).mappings().all()
    finally:
        engine.dispose()
    kinds = {key: kind for key, _field, kind in HOT_WORKER_CONFIG_KEYS}
    result: Dict[str, Any] = {}
    for row in rows:
        key = str(row["config_key"])
        value = coerce_runtime_value(kinds[key], row["config_value"])
        if value is not None:
            result[key] = value
    return result


def coerce_runtime_value(kind: str, raw: Any) -> Optional[Any]:
    """按类型解析配置值；非法/非正数/非有限数返回 ``None``（调用方回退 env/默认并记 warning）。"""
    if raw is None:
        return None
    text = str(raw).strip()
    if not text:
        return None
    try:
        if kind == "float":
            value: Any = float(text)
            # ``float("nan")`` / ``float("inf")`` 都能解析成功，但会让所有阈值比较失真
            # （nan 与任何数比较都为 False，会一路穿过后面的 ``<= 0`` 检查）。
            if not math.isfinite(value):
                return None
        else:
            # 统一走 float 再取整：``int("1e9")`` 会 ValueError，但运维/脚本把像素数
            # 写成科学计数法是常见写法，这里不该把它当成非法值静默丢掉。
            value = int(float(text))
    except (TypeError, ValueError, OverflowError):
        return None
    if value <= 0:
        return None
    return value


def _fetch_rows_for(settings: Any, keys: Sequence[str]) -> Sequence[Dict[str, Any]]:
    """按给定 ``config_key`` 集合直查 ``system_config``（短连接、只读、失败即抛给上层兜底）。"""
    from sqlalchemy import create_engine, text  # 局部导入：未走本路径时不引入额外依赖

    if not keys:
        return []
    placeholders = ", ".join(f":k{i}" for i in range(len(keys)))
    params = {f"k{i}": key for i, key in enumerate(keys)}
    engine = create_engine(
        settings.mysql_dsn,
        pool_pre_ping=True,
        connect_args={"connect_timeout": int(settings.mysql_connect_timeout)},
    )
    try:
        with engine.connect() as conn:
            return list(
                conn.execute(
                    text(
                        "SELECT config_key, config_value FROM system_config "
                        f"WHERE config_key IN ({placeholders})"
                    ),
                    params,
                ).mappings()
            )
    finally:
        engine.dispose()


def _fetch_rows(settings: Any) -> Sequence[Dict[str, Any]]:
    """直查 ``system_config``（启动兜底用：读 ``RUNTIME_CONFIG_KEYS`` 全部键）。"""
    return _fetch_rows_for(settings, [item[0] for item in RUNTIME_CONFIG_KEYS])


def fetch_hot_image_config(settings: Any) -> Dict[str, Any]:
    """读取可在运行期热更的图片阈值参数（``HOT_IMAGE_CONFIG_KEYS``）。

    与 :func:`fetch_hot_worker_config` 一样是"短连接、失败即抛"，由调用方兜底；
    只返回**解析成功且落在安全区间内**的键。非法值不放进结果，由
    :func:`apply_hot_image_config` 回退启动默认——这样"库里被写成 1 或 10^12"
    不会把正在跑的服务带崩。
    """
    keys = [item[0] for item in HOT_IMAGE_CONFIG_KEYS]
    rows = _fetch_rows_for(settings, keys)
    kinds = {key: kind for key, _field, _env, kind in HOT_IMAGE_CONFIG_KEYS}
    result: Dict[str, Any] = {}
    for row in rows:
        try:
            mapping = row._mapping if hasattr(row, "_mapping") else row
            key = str(mapping["config_key"])
            raw = mapping["config_value"]
        except Exception:  # noqa: BLE001 - 单行畸形不影响其它键
            continue
        value = _coerce_bounded(key, kinds.get(key, "int"), raw)
        if value is None:
            _warn_throttled(
                key,
                "system_config 热更值非法或超出安全区间 %s，已回退启动默认: key=%s value=%r",
                HOT_IMAGE_CONFIG_BOUNDS.get(key),
                key,
                raw,
            )
            continue
        result[key] = value
    return result


def apply_hot_image_config(
    settings: Any,
    values: Dict[str, Any],
    embedder: Any = None,
    worker: Any = None,
) -> List[str]:
    """把热更值同步到三处消费方，返回实际变更的 ``config_key`` 列表。

    三处消费方各读各的，必须一起改，否则会出现"管理端显示已生效、某个环节仍用旧值"：

    * ``settings``：``app/api.py`` 的上传字节上限、解码像素上限是**每次请求**读
      ``deps.settings``，改这里即对后续请求生效；
    * ``ImageEmbedder``：向量化像素预算在构造时被拷成 ``_max_embed_pixels``，
      且 ``max_embed_pixels`` 是只读 property，故通过其 setter 写入；
    * ``SyncWorker``：下载字节上限与解码像素上限同样在构造时被拷成实例变量，
      下载/解码路径读的是实例变量而非 settings。

    任何一处写入失败只记 warning 并继续，绝不因为某个消费方不存在而中断整轮热更
    （例如纯 API 进程没有运行中的 worker）。

    ``values`` 里**缺失的键**（库里没这行、被清空、或是非法/超界值被 fetch 过滤掉）
    会回退到 :func:`record_env_defaults` 抓的启动默认值，而不是"保持上一次的值"——
    否则管理端把输入框清空后，页面显示"未配置（代码默认 X）"，运行中的进程却仍在用
    上一次保存的旧值，直到重启才对齐。
    """
    changed: List[str] = []
    defaults = _env_defaults(settings)
    for config_key, field_name, env_name, _kind in HOT_IMAGE_CONFIG_KEYS:
        value = values.get(config_key)
        reverting = value is None
        if reverting:
            value = defaults.get(field_name)
            # 没有默认值快照（例如单测直接调用本函数）：没有可回退的目标，保持现状。
            if value is None:
                continue
        applied = False

        # 1) settings：API 进程每次请求都读，改这里即生效
        try:
            previous = getattr(settings, field_name, None)
            if previous != value:
                setattr(settings, field_name, value)
                logger.info(
                    "图片阈值%s（settings）: %s=%r（原 %r，env %s）",
                    "回退启动默认" if reverting else "热更生效",
                    field_name,
                    value,
                    previous,
                    env_name,
                )
                applied = True
        except Exception as exc:  # noqa: BLE001
            logger.warning("图片阈值热更写入 settings 失败: %s=%r: %s", field_name, value, exc)

        # 2) ImageEmbedder：向量化像素预算
        if field_name == "image_max_embed_pixels" and embedder is not None:
            try:
                if getattr(embedder, "max_embed_pixels", None) != value:
                    set_embed = getattr(embedder, "set_max_embed_pixels", None)
                    if callable(set_embed):
                        set_embed(value)
                    else:
                        embedder._max_embed_pixels = max(1, int(value))
                    applied = True
            except Exception as exc:  # noqa: BLE001
                logger.warning("图片阈值热更写入 embedder 失败: %r: %s", value, exc)

        # 3) SyncWorker：下载字节上限 / 解码像素上限
        if field_name in ("image_download_max_bytes", "image_max_pixels") and worker is not None:
            attr = f"_{field_name}"
            try:
                if getattr(worker, attr, None) != value:
                    setattr(worker, attr, value)
                    applied = True
            except Exception as exc:  # noqa: BLE001
                logger.warning("图片阈值热更写入 worker 失败: %s=%r: %s", attr, value, exc)

        if applied:
            changed.append(config_key)
    return changed


def start_hot_config_refresher(
    settings: Any,
    embedder: Any = None,
    worker: Any = None,
    interval_seconds: float = DEFAULT_HOT_CONFIG_REFRESH_SECONDS,
) -> Optional[threading.Thread]:
    """启动后台守护线程，周期性把 ``system_config`` 的图片阈值同步到运行中的对象。

    设计取舍：

    * **不阻塞启动**：线程 daemon=True，首轮延迟一个周期再跑（启动瞬间的值已由
      :func:`apply_runtime_config_overrides` 兜底），DB 连不上也不会拖慢服务起来；
    * **失败保留旧值**：任何异常只记 warning，绝不把已生效的值回退成 0/默认；
    * **无变更不打日志**：只有真的改到值才 info 一行，避免 10 秒一条把日志刷满。
    """
    interval = max(1.0, float(interval_seconds))

    def _loop() -> None:
        while True:
            time.sleep(interval)
            try:
                values = fetch_hot_image_config(settings)
            except Exception as exc:  # noqa: BLE001 - 读库失败沿用当前值
                logger.warning(
                    "热更线程读取 system_config 失败，沿用当前值: %s: %s",
                    type(exc).__name__,
                    exc,
                )
                continue
            # 注意：**不能**因为 values 为空就跳过。空字典意味着"库里没这些行 / 值被清空 /
            # 值非法被 fetch 过滤"，此时 apply 需要把运行值回退到启动默认；
            # 早退会让"管理端清空配置后进程仍在用旧值"的缺陷重新出现（端到端验证时踩到过）。
            try:
                changed = apply_hot_image_config(settings, values, embedder=embedder, worker=worker)
            except Exception as exc:  # noqa: BLE001 - 单轮失败不影响下一轮
                logger.warning("热更线程应用参数失败: %s: %s", type(exc).__name__, exc)
                continue
            if changed:
                logger.info("图片阈值热更完成，变更键: %s", ", ".join(changed))

    thread = threading.Thread(target=_loop, name="hot-config-refresher", daemon=True)
    thread.start()
    logger.info("热更线程已启动: 每 %.0f 秒同步图片阈值参数（无需重建容器）", interval)
    return thread


def apply_runtime_config_overrides(
    settings: Any,
    fetch: Optional[Callable[[Any], Iterable[Any]]] = None,
) -> List[str]:
    """把 ``system_config`` 里已保存的图片大小/限速参数覆盖到 ``settings`` 上。

    :param settings: ``app.settings.Settings`` 实例（就地修改）
    :param fetch: 测试注入用；默认直连 MySQL 读取
    :return: 实际生效的 system_config 键列表（用于启动日志核对）
    """
    reader = fetch or _fetch_rows
    # 先抓默认值快照（必须在任何 setattr 之前），供运行期"清空/删行"回退。
    record_env_defaults(settings)
    try:
        rows = list(reader(settings))
    except Exception as exc:  # noqa: BLE001 - 任何读取失败都不许影响启动
        logger.warning(
            "读取 system_config 图片大小参数失败，沿用 env/默认值: %s: %s",
            type(exc).__name__,
            exc,
        )
        return []

    by_key: Dict[str, Any] = {}
    for row in rows:
        try:
            mapping = row._mapping if hasattr(row, "_mapping") else row
            key = str(mapping["config_key"])
            by_key[key] = mapping["config_value"]
        except Exception:  # noqa: BLE001 - 单行畸形不影响其它键
            continue

    applied: List[str] = []
    for config_key, field_name, env_name, kind in RUNTIME_CONFIG_KEYS:
        raw = by_key.get(config_key)
        if raw is None:
            continue
        value = _coerce_bounded(config_key, kind, raw)
        if value is None:
            logger.warning(
                "system_config 值非法或超出安全区间 %s，已回退 env/默认: key=%s value=%r env=%s",
                HOT_IMAGE_CONFIG_BOUNDS.get(config_key),
                config_key,
                raw,
                env_name,
            )
            continue
        previous = getattr(settings, field_name, None)
        if previous == value:
            applied.append(config_key)
            continue
        setattr(settings, field_name, value)
        logger.info(
            "图片大小参数按 system_config 覆盖（管理端「同步参数配置」保存值）: %s=%r "
            "覆盖 %s=%r（env %s）",
            field_name,
            value,
            field_name,
            previous,
            env_name,
        )
        applied.append(config_key)
    return applied
