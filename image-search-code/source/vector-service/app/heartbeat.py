"""worker 心跳发射器：把"刷新心跳文件"从批次主循环里彻底解耦。

问题
----
``app/healthcheck.py`` 的判活只看心跳文件 mtime 的年龄（compose 里
``--timeout-seconds 180``）。原实现只在主循环每轮开头 ``_heartbeat()`` 一次，
所以**一轮批次的耗时直接就是心跳间隔**：线上实测 CDN 取图 + CLIP + Qdrant/ES 批量写，
在 swap 已用 3.6GB 的宿主机上能让一轮跑到 4~5 分钟（worker 日志有 13:43:44 → 13:48:15
的 4.5 分钟空档）。于是 worker 明明在正常工作，docker health 却变成 ``unhealthy``
（``FailingStreak`` 反复累计，管理端页面在"运行中/心跳超时"之间来回跳）。

做法
----
把 touch 放进一个**独立守护线程**，按固定间隔（默认 25s，远小于 180s 阈值）刷新，
与主循环的推进**完全无关**：无论一次批次被阻塞多久，心跳都照常刷新。
主循环里原有的 ``_heartbeat()`` 调用保留（多刷几次无害，且保证"刚启动就有心跳文件"）。

取舍（重要，别把它当成"主循环还活着"的证明）
--------------------------------------------
解耦之后，心跳新鲜 **只** 代表"发射线程还活着"，不再等价于"批次主循环还在推进"。
主循环若真死锁，容器仍会被判 healthy。要恢复"主循环真死"的判活能力，
正确做法是再加一个**只由主循环写**的第二心跳文件，用更长的超时（如 900s）单独判定，
而不是退回"让主循环自己 touch 心跳"——那正是本模块要修掉的病根。
"""

from __future__ import annotations

import logging
import time
from threading import Event, Thread
from typing import Any, Callable, Dict, Optional

logger = logging.getLogger(__name__)

#: 默认刷新间隔。必须显著小于 healthcheck 的 ``--timeout-seconds``（线上 180s）：
#: 25s 给到 7 次容错，同时把 touch 的系统调用开销压到可忽略。
DEFAULT_HEARTBEAT_INTERVAL_SECONDS = 25.0
MIN_HEARTBEAT_INTERVAL_SECONDS = 5.0
MAX_HEARTBEAT_INTERVAL_SECONDS = 60.0


def resolve_heartbeat_interval_seconds(value: Any = None) -> float:
    """把配置值夹到 ``[5, 60]`` 秒；非正值/非法值回落到默认 25s。"""
    try:
        seconds = float(value)
    except (TypeError, ValueError):
        seconds = DEFAULT_HEARTBEAT_INTERVAL_SECONDS
    if not seconds > 0:
        seconds = DEFAULT_HEARTBEAT_INTERVAL_SECONDS
    return min(
        MAX_HEARTBEAT_INTERVAL_SECONDS,
        max(MIN_HEARTBEAT_INTERVAL_SECONDS, seconds),
    )


class HeartbeatEmitter:
    """在独立守护线程里按固定间隔调用 ``heartbeat``（默认 = worker 的 ``_heartbeat``）。

    :param heartbeat: 无参可调用对象（touch 心跳文件）
    :param interval_seconds: 刷新间隔（会被 :func:`resolve_heartbeat_interval_seconds` 夹取）
    :param name: 线程名，便于 ``top -H`` / 日志定位
    """

    def __init__(
        self,
        heartbeat: Callable[[], None],
        interval_seconds: Any = DEFAULT_HEARTBEAT_INTERVAL_SECONDS,
        *,
        name: str = "vector-worker-heartbeat",
    ) -> None:
        self._heartbeat = heartbeat
        self._interval = resolve_heartbeat_interval_seconds(interval_seconds)
        self._name = name
        self._stop = Event()
        self._thread: Optional[Thread] = None
        self._lock = Event()  # 仅用于 start() 的幂等判定
        self.ticks = 0
        self.errors = 0
        self.started_at: Optional[float] = None
        self.last_tick_at: Optional[float] = None
        self.last_error: Optional[str] = None

    @property
    def interval_seconds(self) -> float:
        return self._interval

    def start(self) -> bool:
        """启动发射线程（幂等）。返回是否由本次调用真正启动。"""
        if self._lock.is_set():
            return False
        self._lock.set()
        self._stop.clear()
        self.started_at = time.monotonic()
        thread = Thread(target=self._run, name=self._name, daemon=True)
        self._thread = thread
        thread.start()
        logger.info(
            "worker heartbeat emitter started interval_seconds=%.1f thread=%s",
            self._interval,
            self._name,
        )
        return True

    def stop(self, timeout: float = 2.0) -> None:
        """请求停止并等待线程退出（幂等）。"""
        self._stop.set()
        thread = self._thread
        if thread is not None and thread.is_alive():
            thread.join(timeout=max(0.0, float(timeout)))
        self._lock.clear()
        self._thread = None

    def emit_once(self) -> bool:
        """刷新一次心跳；异常只记日志/计数，绝不向上抛（不能让心跳把主流程弄死）。"""
        try:
            self._heartbeat()
            self.ticks += 1
            self.last_tick_at = time.monotonic()
            return True
        except Exception as exc:  # pragma: no cover - 依赖文件系统异常
            self.errors += 1
            self.last_error = f"{type(exc).__name__}: {exc}"
            # 只在前几次和每 100 次失败时打日志，避免磁盘只读这类故障把日志刷爆
            if self.errors <= 3 or self.errors % 100 == 0:
                logger.warning(
                    "worker heartbeat emit failed errors=%s detail=%s",
                    self.errors,
                    self.last_error,
                )
            return False

    def stats(self) -> Dict[str, Any]:
        return {
            "interval_seconds": self._interval,
            "running": bool(self._thread is not None and self._thread.is_alive()),
            "ticks": self.ticks,
            "errors": self.errors,
            "last_tick_at": self.last_tick_at,
            "last_error": self.last_error,
        }

    def _run(self) -> None:
        # 先立刻发一次：保证容器一起来就有新鲜心跳，不必等第一个间隔。
        while not self._stop.is_set():
            self.emit_once()
            self._stop.wait(self._interval)
