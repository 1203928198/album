"""取图（下载 + 解码）与推理（CLIP 向量化）的流水线重叠。

只依赖标准库：调度原语（有界队列 + 生产者线程）与业务解耦，便于直接跑线程级的
行为断言测试，而不需要 torch/PIL/MySQL。

问题：现状是"先取一窗图 → 再串行推理这一窗"
----------------------------------------------
``SyncWorker._run_canonical_once`` 的主循环形状是：

    for window in windows:
        results = download_pool.map(prepare, window)   # 阻塞到整窗取图完成
        for chunk in chunks(results, embed_batch_size):
            embed(chunk)                              # 串行 CPU 推理

两段严格串行，端到端单张耗时 = 取图 + 推理。本机（4 核 4G，同机 mysqld 常驻）实测：
纯取图上限 **7.37 张/秒**、纯推理上限 **29.6 张/秒**，而"取图 + 串行推理"生产实测只有
**4.0~4.5 张/秒**（取图占端到端耗时约 60%）。也就是说瓶颈在"两段不重叠"，
而不是推理算力。

做法：生产者线程预取，主线程推理
--------------------------------
生产者线程按窗口顺序取图（下载/解码走线程池，以 I/O 为主），把已就绪的结果放进
**有界队列**；消费者（主线程）从队列里取窗口做推理与落库：

    生产者线程: window0 → window1 → window2 ...（最多领先 ``depth`` 个窗口）
    消费者线程:            consume(window0) → consume(window1) ...

重叠后端到端单张耗时 ≈ ``max(取图, 推理)``，即吞吐上界由较慢的一段决定
（本机 ≈ 取图 7.37 张/秒），而不是两段之和（≈4.4 张/秒）。

为什么不让推理也并发（重要约束）
--------------------------------
* **总线程数应 ≈ CLIP 可用核数**（本机 ≈2.8：4 核里 mysqld 常驻吃 ~1.2 核）。
  所以这里是"1 个推理线程 + N 个 I/O 取图线程"，不是"每流一个推理线程"。
* ``EMBEDDING_TORCH_NUM_THREADS`` **不要按核数填 4**：同机争抢下 4 线程比 2 线程慢 **7 倍**
  （2026-09-18 生产事故：单张推理 121ms → 923ms，见
  ``runbooks/image-search-runtime-latency-20260827.md``）。多开推理线程会把同一事故
  换个形式复现。
* 取图线程虽以 I/O 为主，但**解码（PIL）是 CPU 工作**，因此线程数同样有硬上限
  （``MAX_SYNC_PIPELINE_DOWNLOAD_WORKERS``）。
* 容器内存上限 2560MiB，单进程 4 并发流峰值约 2064MiB：预取会让"已解码待推理"的位图
  同时在内存里存 **≈ (深度 + 2) × 窗口** 张（队列 ``depth`` 窗 + 生产者手上 1 窗 +
  消费者正在推理 1 窗），所以深度由 ``MAX_SYNC_PIPELINE_INFLIGHT_IMAGES`` 反推封顶，
  **不要无限加并发**。默认 depth=2、窗口 4 → ≈16 张（≈190MiB）。

回滚
----
``SYNC_PIPELINE_OVERLAP_ENABLED=false``（默认）时本模块完全不参与，主循环走
改动前的串行路径。
"""

from __future__ import annotations

import logging
from queue import Empty, Full, Queue
from threading import Event, Thread
from typing import Any, Callable, Iterable, Iterator, Optional, Tuple

logger = logging.getLogger(__name__)

#: 消费者等待生产者产出的轮询粒度（秒）。仅用于让 "stop" 能被及时观察到，
#: 不影响正常吞吐（有数据时 ``Queue.get`` 立即返回）。
_GET_POLL_SECONDS = 0.05
#: 生产者向已满队列投递时的等待粒度（秒）。
_PUT_POLL_SECONDS = 0.05
#: 生产者线程 join 超时（秒）。超时后不阻塞退出（线程是 daemon，且外层线程池
#: ``shutdown(wait=True)`` 仍会等待真正在跑的取图任务结束）。
_JOIN_TIMEOUT_SECONDS = 5.0

#: 队列里的结束哨兵（与任何合法窗口结果都不相等）。
_SENTINEL = object()


def iter_prefetched_windows(
    windows: Iterable[Any],
    prepare: Callable[[Any], Any],
    *,
    depth: int = 2,
    on_discard: Optional[Callable[[Any], None]] = None,
) -> Iterator[Tuple[Any, Any]]:
    """按顺序产出 ``(window, prepared)``，同时让 ``prepare`` 最多领先 ``depth`` 个窗口。

    语义与"直接 ``for window in windows: yield (window, prepare(window))``"完全一致
    （**顺序不变、异常语义不变**），唯一区别是 ``prepare`` 在**生产者线程**里执行，
    因此可以与消费者对上一个窗口的处理重叠。

    :param windows: 按顺序待处理的窗口（通常是 ``tasks`` 的定长切片）
    :param prepare: 取图/准备函数，签名 ``prepare(window) -> prepared``；
        它是阻塞式的（内部通常再用线程池并发下载），会被生产者线程串行调用
    :param depth: 队列容量 = 生产者最多领先的窗口数（``>=1``，调用方已由
        :func:`app.sync_tuning.resolve_sync_pipeline_prefetch_depth` 夹进上界）
    :param on_discard: 消费者提前结束（异常/生成器被 close）时，对队列里**未被消费**
        的 ``prepared`` 调用一次，用于释放已解码位图等资源
    :return: 生成器，逐个产出 ``(window, prepared)``

    错误处理：

    * ``prepare`` 抛出的异常**不会**丢掉已经产出的窗口——消费者会先消费完队列里已有的
      结果，再在取下一项时原样抛出该异常（由调用方的 ``try/except`` 决定如何处理）；
    * 消费者提前退出时，``finally`` 会置停止位、join 生产者、并对残留结果调用
      ``on_discard``。生产者在投递/取下一个窗口前后都会检查停止位，不会被有界队列卡死。
    """
    safe_depth = max(1, int(depth))
    queue: Queue = Queue(maxsize=safe_depth)
    stop = Event()
    failures: list[BaseException] = []

    def _discard(prepared: Any) -> None:
        if on_discard is None:
            return
        try:
            on_discard(prepared)
        except Exception:
            logger.exception("pipeline discard callback failed")

    def _produce() -> None:
        try:
            for window in windows:
                if stop.is_set():
                    return
                prepared = prepare(window)
                while not stop.is_set():
                    try:
                        queue.put((window, prepared), timeout=_PUT_POLL_SECONDS)
                        break
                    except Full:
                        continue
                else:
                    # 消费者已经退出：释放这一窗已准备的结果。
                    _discard(prepared)
                    return
        except BaseException as exc:  # noqa: BLE001 - 原样交给消费者重新抛出
            failures.append(exc)
            logger.exception("pipeline prefetch producer failed")
        finally:
            # 无论成功/失败/停止，都投一次哨兵让消费者能退出（不丢已产出的窗口）。
            while True:
                try:
                    queue.put(_SENTINEL, timeout=_PUT_POLL_SECONDS)
                    return
                except Full:
                    if stop.is_set():
                        return

    producer = Thread(target=_produce, name="worker-canonical-prefetch", daemon=True)
    producer.start()
    try:
        while True:
            item = queue.get()
            if item is _SENTINEL:
                break
            yield item
    finally:
        stop.set()
        producer.join(timeout=_JOIN_TIMEOUT_SECONDS)
        # 排空并释放未被消费的窗口（异常提前退出 / 调用方 close 时）。
        while True:
            try:
                item = queue.get_nowait()
            except Empty:
                break
            if item is _SENTINEL:
                continue
            _discard(item[1])
    if failures:
        raise failures[0]
