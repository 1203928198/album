"""取图/推理流水线重叠的**行为**测试（真实线程 + 有界队列，不连接任何后端）。

为什么单独一个文件：``app/pipeline_overlap.py`` 是纯标准库模块，因此这里可以在没有
torch/PIL/MySQL/Qdrant 的环境里直接验证"重叠真的发生了"，而不是只断言源码文本。

重点覆盖：
* 产出顺序与逐窗串行实现**逐条一致**（改成流水线不改变语义）；
* 生产者在消费者处理第 N 窗时就已经在准备第 N+1 窗（= 提速的全部来源，
  也是与改动前"先取一窗 → 再串行推理一窗"的唯一区别）；
* 预取深度是有界队列，消费者停住时生产者不会无限往前跑（内存上界）；
* 提前退出（异常/close）会停生产者并释放未被消费的已解码图片；
* ``prepare`` 抛错时，已取好的窗口不丢，异常原样交给调用方。
"""

import time
from threading import Event

import pytest

from app.pipeline_overlap import iter_prefetched_windows


def test_windows_are_yielded_in_order_with_their_payload():
    # 与"for window in windows: yield (window, prepare(window))"逐条一致。
    assert list(iter_prefetched_windows([1, 2, 3], lambda w: f"ready-{w}", depth=2)) == [
        (1, "ready-1"),
        (2, "ready-2"),
        (3, "ready-3"),
    ]
    assert list(iter_prefetched_windows([], lambda w: w)) == []


def test_producer_prefetches_next_window_without_waiting_for_the_consumer():
    """核心断言：生产者领先消费者。

    串行实现里，取第 2 窗必须等消费者把第 1 窗处理完（主循环才轮到下一次
    ``pool.map``）。这里消费者只取走第 1 窗、**不再请求任何东西**，
    生产者却已经进入第 2 窗——这正是取图与推理重叠的证据。
    """
    producer_gate = Event()
    prepared_windows = []

    def prepare(window):
        prepared_windows.append(window)
        if window == 2:
            assert producer_gate.wait(5.0), "生产者卡住了"
        return f"ready-{window}"

    pipeline = iter_prefetched_windows([1, 2, 3], prepare, depth=2)
    assert next(pipeline) == (1, "ready-1")
    assert _wait_until(lambda: len(prepared_windows) >= 2, timeout=5.0), prepared_windows
    assert prepared_windows[:2] == [1, 2], prepared_windows
    # 放行后被阻塞的第 2 窗，后续顺序不受影响。
    producer_gate.set()
    assert next(pipeline) == (2, "ready-2")
    assert next(pipeline) == (3, "ready-3")
    pipeline.close()


def test_prefetch_depth_is_a_hard_bound_on_unconsumed_windows():
    """消费者停住时，生产者最多领先 depth 窗（+1 窗正在投递）。

    这是内存上界：已解码位图数 ≈ (depth + 2) × 窗口，所以 depth 必须由
    "在飞图片预算"反推封顶（见 app/sync_tuning.resolve_sync_pipeline_prefetch_depth）。
    """
    prepared = []

    def prepare(window):
        prepared.append(window)
        return window

    pipeline = iter_prefetched_windows(range(1, 21), prepare, depth=3)
    assert next(pipeline) == (1, 1)
    time.sleep(0.3)  # 之后消费者完全不取
    # 队列里未消费的最多 3 窗（2、3、4），生产者手上还压着 1 窗（5）。
    assert prepared == [1, 2, 3, 4, 5], prepared
    assert len(prepared[1:]) == 3 + 1
    pipeline.close()


def test_early_close_releases_unconsumed_windows():
    discarded = []

    def prepare(window):
        return f"img-{window}"

    pipeline = iter_prefetched_windows(
        [1, 2, 3, 4], prepare, depth=3, on_discard=discarded.append
    )
    assert next(pipeline) == (1, "img-1")
    time.sleep(0.3)
    pipeline.close()

    # 已消费的第 1 窗不释放；队列里剩下的（最多 depth 个）必须全部释放。
    assert "img-1" not in discarded
    assert sorted(discarded) == ["img-2", "img-3", "img-4"]
    assert len(discarded) <= 3


def test_consumer_failure_stops_the_producer_and_releases_leftovers():
    discarded = []

    def prepare(window):
        return f"img-{window}"

    pipeline = iter_prefetched_windows(
        [1, 2, 3, 4, 5], prepare, depth=3, on_discard=discarded.append
    )
    try:
        with pytest.raises(ValueError, match="inference blew up"):
            for window, _prepared in pipeline:
                if window == 1:
                    raise ValueError("inference blew up")
    finally:
        pipeline.close()

    assert len(discarded) <= 3


def test_full_consumption_discards_nothing():
    discarded = []
    pipeline = iter_prefetched_windows(
        [1, 2, 3], lambda w: w, depth=2, on_discard=discarded.append
    )

    assert list(pipeline) == [(1, 1), (2, 2), (3, 3)]
    assert discarded == []


def test_prepare_failure_is_raised_after_already_queued_windows_are_consumed():
    def prepare(window):
        if window == 3:
            raise RuntimeError("download backend exploded")
        return f"ready-{window}"

    consumed = []
    with pytest.raises(RuntimeError, match="download backend exploded"):
        for item in iter_prefetched_windows([1, 2, 3, 4], prepare, depth=3):
            consumed.append(item)

    # 失败的那一窗不产出；排在它之前、已经取好的窗口**不会丢**。
    assert consumed == [(1, "ready-1"), (2, "ready-2")]


def test_close_returns_promptly_while_the_producer_is_blocked_on_a_full_queue():
    pipeline = iter_prefetched_windows(range(1, 200), lambda w: w, depth=2)
    assert next(pipeline) == (1, 1)
    time.sleep(0.2)  # 让生产者撞到满队列并阻塞在 put 上

    started_at = time.monotonic()
    pipeline.close()
    elapsed = time.monotonic() - started_at

    assert elapsed < 3.0, f"close 被满队列阻塞了 {elapsed:.2f}s"


def test_bogus_depth_is_normalized_to_at_least_one_window():
    # depth 由 sync_tuning 夹取；这里再兜一层，保证 >= 1（否则退化成串行）。
    pipeline = iter_prefetched_windows([1, 2], lambda w: w, depth=0)
    assert list(pipeline) == [(1, 1), (2, 2)]


def _wait_until(predicate, *, timeout: float) -> bool:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if predicate():
            return True
        time.sleep(0.01)
    return predicate()
