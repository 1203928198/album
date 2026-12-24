"""周期保温的回归测试。

覆盖三件事：
1. 间隔解析（关闭、默认、夹取上下限、坏值回退）——配置写错不能让保温变成"每分钟烧一次 CPU"；
2. 单次 tick 的成功/失败记账——**失败必须只计数、绝不抛出**（否则线程会死，保温静默失效）；
3. 线程调度：到点执行、收到停止信号后退出，且 `running` 状态正确回落。
"""

from __future__ import annotations

import logging
import time

from app.keep_warm import (
    DEFAULT_KEEP_WARM_INTERVAL_SECONDS,
    MAX_KEEP_WARM_INTERVAL_SECONDS,
    MIN_KEEP_WARM_INTERVAL_SECONDS,
    KeepWarmState,
    resolve_keep_warm_interval_seconds,
    run_keep_warm_tick,
    start_keep_warm_thread,
)

LOGGER = logging.getLogger("test.keep_warm")


class FakeStopEvent:
    """只实现 `wait()` 的停止信号：按脚本返回，避免测试真的等 240 秒。"""

    def __init__(self, results):
        self._results = list(results)
        self.waits = []

    def wait(self, timeout=None):  # noqa: D401 - 与 threading.Event 同签名
        self.waits.append(timeout)
        if self._results:
            return self._results.pop(0)
        return True


def test_interval_disabled_and_bad_values():
    assert resolve_keep_warm_interval_seconds(240, enabled=False) == 0.0
    assert resolve_keep_warm_interval_seconds(0, enabled=True) == 0.0
    assert resolve_keep_warm_interval_seconds(-5, enabled=True) == 0.0
    assert resolve_keep_warm_interval_seconds("0") == 0.0


def test_interval_defaults_and_clamps():
    assert resolve_keep_warm_interval_seconds(None) == DEFAULT_KEEP_WARM_INTERVAL_SECONDS
    assert resolve_keep_warm_interval_seconds("") == DEFAULT_KEEP_WARM_INTERVAL_SECONDS
    assert resolve_keep_warm_interval_seconds("not-a-number") == DEFAULT_KEEP_WARM_INTERVAL_SECONDS
    assert resolve_keep_warm_interval_seconds("900") == 900.0
    # 太小会持续烧 CPU、太大起不到保温作用，两端都必须夹住
    assert resolve_keep_warm_interval_seconds(1) == MIN_KEEP_WARM_INTERVAL_SECONDS
    assert resolve_keep_warm_interval_seconds(999999) == MAX_KEEP_WARM_INTERVAL_SECONDS


def test_tick_records_success_and_captures_dict_result():
    state = KeepWarmState()
    run_keep_warm_tick(
        lambda: {"query_path_ms": 12.5, "embedding": True, "qdrant": True},
        state,
        interval_seconds=240.0,
        logger=LOGGER,
    )
    assert state.ticks == 1
    assert state.failures == 0
    assert state.last_error is None
    assert state.last_started_at is not None
    assert state.extra["embedding"] is True
    assert state.last_elapsed_ms >= 0.0
    snapshot = state.snapshot()
    assert snapshot["enabled"] is True
    assert snapshot["ticks"] == 1
    assert snapshot["interval_seconds"] == 240.0


def test_tick_records_failure_without_raising():
    state = KeepWarmState()

    def boom():
        raise RuntimeError("qdrant is down")

    # 关键：不能抛出去 —— 抛出去线程就死了，保温会静默失效
    run_keep_warm_tick(boom, state, interval_seconds=240.0, logger=LOGGER)

    assert state.ticks == 0
    assert state.failures == 1
    assert "qdrant is down" in (state.last_error or "")


def test_start_returns_none_when_disabled_or_interval_zero():
    state = KeepWarmState()
    assert start_keep_warm_thread(lambda: None, 240, enabled=False, state=state) is None
    assert state.interval_seconds == 0.0
    assert state.running is False

    state2 = KeepWarmState()
    assert start_keep_warm_thread(lambda: None, 0, enabled=True, state=state2) is None
    assert state2.snapshot()["enabled"] is False

    # 非 callable 的 warm_once 也不能起线程（否则会在后台每 4 分钟报一次错）
    state3 = KeepWarmState()
    assert start_keep_warm_thread(None, 240, enabled=True, state=state3) is None


def test_thread_ticks_then_stops_on_signal():
    calls = []
    state = KeepWarmState()
    stop = FakeStopEvent([False, True])  # 第一次：到点执行一次；第二次：退出

    thread = start_keep_warm_thread(
        lambda: calls.append(1) or {"ok": True},
        "240",
        enabled=True,
        stop_event=stop,
        logger=LOGGER,
        first_delay_seconds=0,
        state=state,
    )
    assert thread is not None
    thread.join(timeout=5)
    assert not thread.is_alive()

    assert calls == [1]
    assert state.ticks == 1
    assert state.failures == 0
    assert state.running is False
    assert state.interval_seconds == 240.0
    # 第一个等待用的是 first_delay_seconds=0，之后按生效间隔等待
    assert stop.waits[0] == 0.0
    assert stop.waits[1] == 240.0


def test_thread_survives_a_failing_tick():
    state = KeepWarmState()
    attempts = []

    def flaky():
        attempts.append(1)
        raise RuntimeError("transient")

    stop = FakeStopEvent([False, False, True])
    thread = start_keep_warm_thread(
        flaky,
        "60",
        enabled=True,
        stop_event=stop,
        logger=LOGGER,
        first_delay_seconds=0,
        state=state,
    )
    assert thread is not None
    thread.join(timeout=5)
    assert not thread.is_alive()
    assert len(attempts) == 2  # 失败之后仍在下一轮继续尝试
    assert state.failures == 2
    assert state.ticks == 0


def test_thread_is_daemon_and_named():
    stop = FakeStopEvent([True])
    thread = start_keep_warm_thread(
        lambda: None,
        "120",
        enabled=True,
        stop_event=stop,
        logger=LOGGER,
        first_delay_seconds=0,
    )
    assert thread is not None
    try:
        assert thread.daemon is True
        assert thread.name == "image-search-keep-warm"
    finally:
        thread.join(timeout=5)


def test_snapshot_shape_is_stable_for_health_endpoint():
    state = KeepWarmState()
    stop = FakeStopEvent([True])
    thread = start_keep_warm_thread(
        lambda: None, "300", enabled=True, stop_event=stop, logger=LOGGER, state=state
    )
    assert thread is not None
    thread.join(timeout=5)
    assert set(state.snapshot()) == {
        "enabled",
        "interval_seconds",
        "running",
        "ticks",
        "failures",
        "last_elapsed_ms",
        "last_started_at",
        "last_error",
    }
    # 未跑过任何 tick 时不能出现"负的耗时"这类坏数据
    assert state.snapshot()["last_elapsed_ms"] >= 0.0
    time.sleep(0)
