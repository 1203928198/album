"""周期"保温"：让空闲后的第一搜不再支付冷启动代价。

为什么需要
----------
这台机上 ``swap`` 常用 2.5~3.6GB、空闲内存只剩 ~130MB，搜图请求量又很小
（2026-09-30 实测：``/health`` 的 ``query_regions`` 计数器在 3.3 天里只 compute 了 5 次，
即"几乎每次用户搜索都是长时间空闲后的第一搜"）。进程页被换出后，第一搜要重新
把 CLIP 权重、Pillow 解码表、Qdrant/ES 的页缓存读回内存：

* 历史最坏：服务端自记 ``total_ms=37321``（decode 8174ms / clip 3786ms / qdrant 1523ms / es 2213ms）；
* 现场实测（2026-09-30，公网直连 ``/api/product/searchByImage``）：
  本轮第一搜 **4.33s** → 同图再搜 0.94s → 0.53s → 0.42s；空闲 7 分钟后再搜 **1.30s** → 立刻重搜 0.24s。

也就是说：**用户感知的"搜图 3~4 秒"主要不是算力不够，而是"每一次都是冷查询"**。
启动时的 ``app/query_warmup.py`` 与 ``maybe_warmup_embedder`` / ``maybe_warmup_qdrant``
只解决了"进程刚起来那一次"，空闲一段时间后页缓存照样被换出去。

做法
----
一个守护线程，按固定间隔（默认 240s）重复执行"一次最小可用的真实查询路径"：
解码 + 区域提议 + 区域缓存 + CLIP 单张推理 + Qdrant 单点检索。
单次成本约 0.4~0.6s CPU（与启动预热同量级），4 核机上占比 ~0.2%，换来的是
用户侧从 3~4s 掉到 <1s。

安全性
------
* **不是就绪门槛**：任何 tick 失败只记日志 + 计数，绝不让 API 起不来、也绝不让线程死掉；
* 只用内存里合成的图（见 ``app/query_warmup.py``），**不落盘、不联网、不读商品数据**；
* 只做只读检索，不写 Qdrant/MySQL/ES；
* 线程是 ``daemon``，进程退出时不会被它挂住；
* 开关：``KEEP_WARM_ENABLED``（默认开）+ 复用 ``EMBEDDING_WARMUP_ENABLED`` 的策略
  （``app/runtime_policy.py``：api 模式 + 未暂停）；间隔 ``KEEP_WARM_INTERVAL_SECONDS``
  （``<=0`` 即关闭，夹取到 [30, 3600]）。
"""

from __future__ import annotations

import logging
from dataclasses import dataclass, field
from datetime import datetime, timezone
from threading import Event, Thread
from time import monotonic
from typing import Any, Callable, Dict, Optional

DEFAULT_KEEP_WARM_INTERVAL_SECONDS = 240.0
MIN_KEEP_WARM_INTERVAL_SECONDS = 30.0
MAX_KEEP_WARM_INTERVAL_SECONDS = 3600.0


def resolve_keep_warm_interval_seconds(
    raw: Any,
    *,
    enabled: bool = True,
    default: float = DEFAULT_KEEP_WARM_INTERVAL_SECONDS,
) -> float:
    """把配置解析成"生效间隔"；``0`` 表示不保温。

    * ``enabled=False`` → 0；
    * 解析不出来（None/空串/非数字）→ 用 ``default``；
    * ``<= 0`` → 0（显式关闭）；
    * 其余夹取到 ``[30, 3600]``：小于 30s 等于持续烧 CPU，大于 1 小时则起不到保温作用。
    """
    if not enabled:
        return 0.0
    if raw is None or (isinstance(raw, str) and not raw.strip()):
        value = float(default)
    else:
        try:
            value = float(raw)
        except (TypeError, ValueError):
            value = float(default)
    if value <= 0:
        return 0.0
    return max(MIN_KEEP_WARM_INTERVAL_SECONDS, min(MAX_KEEP_WARM_INTERVAL_SECONDS, value))


@dataclass
class KeepWarmState:
    """保温线程的可观测状态（挂在 ``/health`` 上，便于线上核对"到底在不在保温"）。"""

    interval_seconds: float = 0.0
    ticks: int = 0
    failures: int = 0
    last_elapsed_ms: float = 0.0
    last_started_at: Optional[str] = None
    last_error: Optional[str] = None
    running: bool = False
    extra: Dict[str, Any] = field(default_factory=dict)

    def snapshot(self) -> Dict[str, Any]:
        return {
            "enabled": self.interval_seconds > 0,
            "interval_seconds": self.interval_seconds,
            "running": self.running,
            "ticks": self.ticks,
            "failures": self.failures,
            "last_elapsed_ms": round(self.last_elapsed_ms, 1),
            "last_started_at": self.last_started_at,
            "last_error": self.last_error,
        }


def run_keep_warm_tick(
    warm_once: Callable[[], Any],
    state: KeepWarmState,
    *,
    interval_seconds: float = 0.0,
    logger: Optional[logging.Logger] = None,
) -> None:
    """执行**一次**保温并把结果记进 ``state``（异常只记录、不抛出）。

    单独抽出来是为了可测试：调度（多久一次）与"一次做什么"分开验证，
    测试无需真的等 240 秒。
    """
    log = logger or logging.getLogger(__name__)
    started_at = monotonic()
    state.last_started_at = datetime.now(timezone.utc).isoformat()
    if interval_seconds > 0:
        # 让"跑过一次 tick"本身就足以把 state 标成已启用（/health 的 enabled 由此推导）
        state.interval_seconds = float(interval_seconds)
    try:
        result = warm_once()
        state.ticks += 1
        state.last_error = None
        state.last_elapsed_ms = (monotonic() - started_at) * 1000.0
        if isinstance(result, dict):
            state.extra = dict(result)
        log.info(
            "keep warm tick interval_s=%.0f elapsed_ms=%.1f result=%s",
            interval_seconds,
            state.last_elapsed_ms,
            result,
        )
    except Exception as error:  # noqa: BLE001 - 保温失败绝不能终止线程
        state.failures += 1
        state.last_elapsed_ms = (monotonic() - started_at) * 1000.0
        state.last_error = f"{type(error).__name__}: {error}"
        log.exception("keep warm tick failed elapsed_ms=%.1f", state.last_elapsed_ms)


def start_keep_warm_thread(
    warm_once: Callable[[], Any],
    interval_seconds: Any,
    *,
    enabled: bool = True,
    stop_event: Optional[Event] = None,
    logger: Optional[logging.Logger] = None,
    first_delay_seconds: Optional[float] = None,
    state: Optional[KeepWarmState] = None,
) -> Optional[Thread]:
    """启动保温线程；未启用/参数不可用时返回 ``None``（调用方无需分支）。

    :param warm_once: 一次保温动作，返回任意可日志化对象；**允许抛异常**。
    :param interval_seconds: 配置原始值（字符串也接受），解析规则见
        :func:`resolve_keep_warm_interval_seconds`。
    :param first_delay_seconds: 首次 tick 的延迟，默认等于间隔
        （启动时的预热已经跑过一次，没必要立刻重复）。
    """
    interval = resolve_keep_warm_interval_seconds(interval_seconds, enabled=enabled)
    if interval <= 0 or not callable(warm_once):
        if state is not None:
            state.interval_seconds = 0.0
            state.running = False
        return None

    log = logger or logging.getLogger(__name__)
    stop = stop_event if stop_event is not None else Event()
    shared_state = state if state is not None else KeepWarmState()
    shared_state.interval_seconds = interval
    shared_state.running = True
    first_delay = interval if first_delay_seconds is None else max(0.0, float(first_delay_seconds))

    def _loop() -> None:
        delay = first_delay
        while not stop.wait(delay):
            delay = interval
            run_keep_warm_tick(
                warm_once,
                shared_state,
                interval_seconds=interval,
                logger=log,
            )
        shared_state.running = False

    thread = Thread(target=_loop, name="image-search-keep-warm", daemon=True)
    thread.start()
    log.info(
        "keep warm thread started interval_s=%.0f first_delay_s=%.0f",
        interval,
        first_delay,
    )
    return thread
