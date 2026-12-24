"""B3 回归：worker 心跳刷新与批次主循环彻底解耦。

背景：``app/healthcheck.py`` 的判活只看心跳文件 mtime 的年龄（compose 里 180s）。
原实现只在主循环每轮开头 ``_heartbeat()`` 一次，于是"一个大批次的耗时"就是心跳间隔：
线上 worker 日志出现过 4.5 分钟的空档（CDN 取图 + CLIP + Qdrant/ES 批量写，
宿主 swap 已用 3.6GB），容器因此被判 ``unhealthy`` 而反复抖动。

本文件证明：
1. 主循环被阻塞时，独立线程仍按固定间隔刷新心跳文件（mtime 持续推进）；
2. 心跳本身抛异常（例如磁盘只读）不会把主流程弄死，只计数；
3. start 幂等、stop 安全、非法的间隔会被夹取到 [5, 60]s；
4. ``run_forever`` 真的把发射器拉起来了（含 ``object.__new__`` 这种测试构造路径）。
"""

import time
from pathlib import Path

import pytest

from app import heartbeat as heartbeat_module
from app.heartbeat import (
    DEFAULT_HEARTBEAT_INTERVAL_SECONDS,
    HeartbeatEmitter,
    resolve_heartbeat_interval_seconds,
)
from app.sync_worker import SyncWorker


def _fast(monkeypatch, interval: float) -> float:
    """把最小间隔放开，让测试不必真等 5s。"""
    monkeypatch.setattr(heartbeat_module, "MIN_HEARTBEAT_INTERVAL_SECONDS", 0.01)
    return interval


# ⚠️ ``monkeypatch.setattr("app.sync_worker.time.sleep", ...)`` 打的是**全局 time 模块**，
# 所以被 patch 之后测试自己也不能再用 ``time.sleep``。下面这个别名在 patch 之前取好。
REAL_SLEEP = time.sleep


def test_heartbeat_stays_fresh_while_main_loop_is_blocked(monkeypatch, tmp_path: Path):
    interval = _fast(monkeypatch, 0.05)
    heartbeat_file = tmp_path / "worker.heartbeat"
    touched = []

    def heartbeat() -> None:
        heartbeat_file.parent.mkdir(parents=True, exist_ok=True)
        heartbeat_file.touch()
        touched.append(time.monotonic())

    emitter = HeartbeatEmitter(heartbeat, interval)
    # 主循环的第一轮会 touch 一次；这里先造出来，避免"线程还没跑到第一次 emit"的竞态
    heartbeat_file.parent.mkdir(parents=True, exist_ok=True)
    heartbeat_file.touch()
    assert emitter.start() is True

    # 模拟"主循环正在跑一个 4~5 分钟的大批次"：主线程什么都不做，只是观察文件
    observed = []
    deadline = time.monotonic() + 1.2
    while time.monotonic() < deadline:
        observed.append(heartbeat_file.stat().st_mtime_ns)
        time.sleep(0.05)
    emitter.stop()

    assert emitter.ticks >= 5, f"心跳线程没有按间隔刷新：ticks={emitter.ticks}"
    assert len(set(observed)) >= 3, "主循环被阻塞期间心跳文件 mtime 必须持续推进"
    assert emitter.errors == 0
    assert emitter.stats()["running"] is False


def test_emitter_start_is_idempotent_and_stop_is_safe(monkeypatch, tmp_path: Path):
    _fast(monkeypatch, 0.05)
    calls = []
    emitter = HeartbeatEmitter(lambda: calls.append(1), 0.05)
    assert emitter.start() is True
    assert emitter.start() is False  # 幂等
    emitter.stop()
    emitter.stop()  # 再 stop 不抛
    assert emitter.stats()["running"] is False


def test_heartbeat_errors_are_counted_not_raised(monkeypatch, caplog):
    _fast(monkeypatch, 0.02)

    def broken() -> None:
        raise OSError("read-only file system")

    emitter = HeartbeatEmitter(broken, 0.02)
    assert emitter.emit_once() is False
    assert emitter.errors == 1
    assert "OSError" in str(emitter.stats()["last_error"])
    assert emitter.ticks == 0


def test_interval_is_clamped_to_safe_bounds():
    assert resolve_heartbeat_interval_seconds(0) == DEFAULT_HEARTBEAT_INTERVAL_SECONDS
    assert resolve_heartbeat_interval_seconds(None) == DEFAULT_HEARTBEAT_INTERVAL_SECONDS
    assert resolve_heartbeat_interval_seconds("nonsense") == DEFAULT_HEARTBEAT_INTERVAL_SECONDS
    assert resolve_heartbeat_interval_seconds(1) == heartbeat_module.MIN_HEARTBEAT_INTERVAL_SECONDS
    assert resolve_heartbeat_interval_seconds(99999) == heartbeat_module.MAX_HEARTBEAT_INTERVAL_SECONDS
    assert resolve_heartbeat_interval_seconds(20) == 20.0
    # 默认值必须显著小于 compose healthcheck 的 180s 阈值（给足容错）
    assert DEFAULT_HEARTBEAT_INTERVAL_SECONDS <= 30.0


def test_sync_worker_wires_heartbeat_emitter_with_safe_default():
    worker = SyncWorker(
        mysql_repo=object(),
        qdrant_repo=object(),
        embedder=object(),
        auto_label_enabled=False,
        auto_label_candidates=[],
        image_base_url="http://files.test",
        image_path_prefix="/api/files/",
        connect_timeout=1,
        read_timeout=1,
        max_retries=1,
        max_item_failures=1,
        embed_batch_size=1,
        worker_node_id="heartbeat-test",
        worker_role="primary",
    )
    stats = worker.heartbeat_emitter_stats()
    assert stats["running"] is False  # 还没进 run_forever
    assert stats["interval_seconds"] == DEFAULT_HEARTBEAT_INTERVAL_SECONDS

    worker2 = SyncWorker(
        mysql_repo=object(),
        qdrant_repo=object(),
        embedder=object(),
        auto_label_enabled=False,
        auto_label_candidates=[],
        image_base_url="http://files.test",
        image_path_prefix="/api/files/",
        connect_timeout=1,
        read_timeout=1,
        max_retries=1,
        max_item_failures=1,
        embed_batch_size=1,
        worker_heartbeat_interval_seconds=15,
    )
    assert worker2.heartbeat_emitter_stats()["interval_seconds"] == 15.0


def test_run_forever_starts_the_decoupled_heartbeat(monkeypatch, tmp_path: Path):
    """暂停分支也必须拉起心跳线程（暂停态同样要过 healthcheck）。"""
    _fast(monkeypatch, 0.05)
    worker = object.__new__(SyncWorker)
    worker._worker_paused = True
    worker._worker_heartbeat_file = tmp_path / "worker.heartbeat"
    worker._worker_heartbeat_interval_seconds = 0.05

    def stop_after_first_sleep(_seconds: float) -> None:
        raise RuntimeError("stop-test-loop")

    monkeypatch.setattr("app.sync_worker.time.sleep", stop_after_first_sleep)

    with pytest.raises(RuntimeError, match="stop-test-loop"):
        worker.run_forever(
            interval_seconds=1,
            batch_size=1,
            max_errors_before_sleep=1,
            failed_batch_size=1,
        )

    assert worker._worker_heartbeat_file.is_file()
    deadline = time.monotonic() + 1.0
    while worker.heartbeat_emitter_stats()["ticks"] < 2 and time.monotonic() < deadline:
        REAL_SLEEP(0.05)
    stats = worker.heartbeat_emitter_stats()
    assert stats["running"] is True
    assert stats["ticks"] >= 2
    worker._heartbeat_emitter.stop()
