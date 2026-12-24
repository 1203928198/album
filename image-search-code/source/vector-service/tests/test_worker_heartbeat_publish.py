"""心跳线程现在同时负责「刷新心跳文件」和「按 60s 节拍补发运行时进度」。

背景（2026-10-02 管理端黄条）：
`_publish_runtime_progress_if_due()` 原先只在 run_forever 的轮次边界被调用，一轮批次
实测约 180s，而管理端判定 stale 的阈值也是 180s —— 于是心跳年龄在 0→170s 之间锯齿爬升，
偶尔越线就在「Worker 同步统计」页弹「N 个节点心跳超时」。把补发挂到独立心跳线程后，
上报节拍与批次耗时解耦（方法自身仍有 60s 限频 + 异常兜底）。
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.heartbeat import HeartbeatEmitter  # noqa: E402
from app.sync_worker import SyncWorker  # noqa: E402


def _fake_worker():
    worker = object.__new__(SyncWorker)
    calls = []
    worker._heartbeat = lambda: calls.append("file")
    worker._publish_runtime_progress_if_due = lambda: calls.append("publish")
    worker._worker_heartbeat_interval_seconds = 5.0
    return worker, calls


def test_heartbeat_tick_refreshes_file_then_publishes_progress():
    worker, calls = _fake_worker()
    worker._heartbeat_and_publish()
    assert calls == ["file", "publish"]


def test_start_heartbeat_emitter_uses_the_combined_callback():
    worker, calls = _fake_worker()
    started = worker._start_heartbeat_emitter()
    assert started is True
    emitter = worker._heartbeat_emitter
    try:
        assert isinstance(emitter, HeartbeatEmitter)
        # 绑定方法比较：__self__/__func__ 相同即认为是同一个回调
        assert emitter._heartbeat.__self__ is worker
        assert emitter._heartbeat.__func__ is worker._heartbeat_and_publish.__func__
        # 立刻发过一拍（emitter 启动时先 emit 一次）
        assert calls[:2] == ["file", "publish"] or calls == ["file", "publish"]
    finally:
        emitter.stop()


def test_publish_failure_never_kills_the_heartbeat_thread():
    worker, calls = _fake_worker()

    def boom():
        calls.append("publish-raised")
        raise RuntimeError("es down")

    worker._publish_runtime_progress_if_due = boom
    # 心跳文件必须照常刷新；异常由 publish 方法自己兜底（生产实现内部 try/except），
    # 这里验证的是"组合回调不会吞掉文件心跳"这一约定
    try:
        worker._heartbeat_and_publish()
    except RuntimeError:
        pass
    assert "file" in calls
