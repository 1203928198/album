"""同步吞吐参数推导：限速（令牌桶）、认领批次、认领顺序与流水线重叠的纯函数计算。

本模块只依赖标准库，便于直接断言测试，也避免把推导逻辑埋进 Worker 构造器。

为什么限速不自动推导、批次要推导
--------------------------------
* 限速 ``SYNC_IMAGES_PER_SECOND`` 是**资源安全阀**：它直接决定 CPU 推理占用、图片下载并发
  与 Qdrant/MySQL 写压。生产机上通常还跑着 API/Qdrant/MySQL，自动取一个"吃满机器"的值
  会把整机打满并拖慢接口。所以它必须由运维按机器规格显式设定（见
  ``deploy/*/prod/.env.example`` 的"按机器规格配置"表）。
* 认领批次 ``SYNC_TASK_CLAIM_BATCH_SIZE`` 与限速、租约时长强耦合，必须**联动**改：
  - 批次过小：每轮固定开销（认领 UPDATE + 任务 SELECT + 租约续约）占比上升，
    限速调大也吃不满（每轮只有 batch 个任务可处理，处理完立即再认领，轮开销被放大）；
  - 批次过大：一轮处理时长超过租约 ``EMBEDDING_CLAIM_LEASE_SECONDS``，
    后段任务会被判"租约过期"反复重试，吞吐反而下降。
  因此提供 ``SYNC_TASK_CLAIM_SECONDS``（本轮想认领"多少秒的工作量"）：批次自动解析为
  ``限速 × 秒数``，并被"半个租约能处理完的任务量"硬性封顶。该开关缺省关闭（0），
  缺省行为与改动前完全一致。

本模块另外两个开关（都**默认关闭/保持现状**，见各自小节）：
``SYNC_CLAIM_ORDER``（认领顺序，默认 ``fifo`` = 改动前的先到先得）与
``SYNC_PIPELINE_*``（取图/推理流水线重叠，默认关闭 = 改动前的"先取一批再串行推理"）。
"""

from __future__ import annotations

import logging
import math

logger = logging.getLogger(__name__)

# 解析出的认领批次上限（同时约束单轮内存与 SQL 参数规模）；0/负数在设置层被夹到 1。
DEFAULT_CLAIM_BATCH_MAX = 5000


def resolve_burst_capacity(sync_images_per_second: float, embed_batch_size: int) -> int:
    """令牌桶容量（burst）。

    容量至少覆盖一次推理批 ``embed_batch_size``，否则一次 ``embed_pils`` 的令牌需求
    超过桶容量，会被拆成多段"取空 + 等待"，等于额外增加等待轮次；
    容量也不低于 1 秒的令牌量，保证短突发不必逐张等待。
    """
    rate = max(0.0, float(sync_images_per_second))
    return max(1, int(max(int(embed_batch_size), int(max(1.0, rate)))))


def resolve_claim_batch_size(
    *,
    explicit_batch_size: int,
    sync_task_claim_seconds: float,
    sync_images_per_second: float,
    lease_seconds: int,
    maximum: int = DEFAULT_CLAIM_BATCH_MAX,
) -> int:
    """解析单轮认领任务数。

    :param explicit_batch_size: ``SYNC_TASK_CLAIM_BATCH_SIZE`` 显式配置（始终 >= 1）
    :param sync_task_claim_seconds: ``SYNC_TASK_CLAIM_SECONDS``；``<= 0`` 表示关闭推导
    :param sync_images_per_second: ``SYNC_IMAGES_PER_SECOND``；``<= 0`` 表示限速关闭
    :param lease_seconds: ``EMBEDDING_CLAIM_LEASE_SECONDS``
    :param maximum: 解析结果上限（``SYNC_TASK_CLAIM_BATCH_MAX``）

    :return: 本轮认领任务数

    解析规则（保持"缺省不改变现有行为"）：

    1. ``sync_task_claim_seconds <= 0`` → 直接返回 ``explicit_batch_size``（改动前行为）。
    2. ``sync_images_per_second <= 0``（限速关闭）→ 无法从速率推导，返回 ``explicit_batch_size``；
       此时吞吐由 CPU 推理能力决定，运维应显式设定批次。
    3. 否则 ``target = ceil(限速 × 秒数)``，再夹到
       ``[1, min(maximum, floor(限速 × 租约 / 2))]``：租约上限保证即使租约续约线程失效，
       一轮认领的任务也能在半个租约内处理完，不会集体过期重试。
    """
    explicit = max(1, int(explicit_batch_size))
    claim_seconds = float(sync_task_claim_seconds)
    if claim_seconds <= 0:
        return explicit
    rate = max(0.0, float(sync_images_per_second))
    if rate <= 0:
        return explicit
    target = int(math.ceil(rate * claim_seconds))
    lease_task_ceiling = int(math.floor(rate * max(1, int(lease_seconds)) / 2.0))
    ceiling = max(1, min(max(1, int(maximum)), max(1, lease_task_ceiling)))
    return max(1, min(target, ceiling))


# =============================================================================
# 认领顺序（SYNC_CLAIM_ORDER）
# =============================================================================
#: ``SYNC_CLAIM_ORDER`` 取值：先到先得（**默认**，等价于改动前的行为）。
#: FIFO SQL 为套餐优先后 ``t.id ASC``，即同一套餐档位里最老的任务先被认领。
CLAIM_ORDER_FIFO = "fifo"

#: ``SYNC_CLAIM_ORDER`` 取值：新任务优先。
#: SQL 以 ``t.id DESC`` 为第一键，即全局最新任务优先，不会被历史高优先级任务挡住。
#: ⚠️ 风险：在**持续高到达**（新任务生成速度 ≥ 消费速度）时不收敛，老任务可能被无限期推后
#: （饿死/饥饿）。它是"积压 20 万条时要立刻看到新商品"的应急手段，
#: 而不是长期稳态配置；出现饥饿迹象就切回 ``fifo`` 兜底。
CLAIM_ORDER_NEWEST = "newest"

#: 默认认领顺序。取 ``fifo`` = 与改动前完全一致的先到先得，保证默认不改变现有行为。
DEFAULT_SYNC_CLAIM_ORDER = CLAIM_ORDER_FIFO

#: 配置值 -> ``t.id`` 方向字面量的唯一映射表（闭集，见下面的函数说明）。
_CLAIM_ORDER_SQL_DIRECTION = {
    CLAIM_ORDER_FIFO: "ASC",
    CLAIM_ORDER_NEWEST: "DESC",
}


def coerce_sync_claim_order(
    value: object,
    *,
    default: str = DEFAULT_SYNC_CLAIM_ORDER,
    log: logging.Logger | None = None,
) -> str:
    """把配置值规整为合法的认领顺序，非法值一律**不抛异常**。

    规则（任何一条都会 ``log.warning``，便于从启动日志发现配错）：

    1. 空值（``None``/``""``）-> 回落 ``default``（``fifo``）；
    2. 不在 ``{fifo, newest}`` 内的值（含 ``asc``/``desc``/``oldest`` 这类"看起来像"的写法）
       -> 回落 ``default``（``fifo``）。

    回落到 ``fifo`` 是**安全方向**：它是改动前的行为（真正的先到先得，不会让任何任务饿死），
    因此"配置写错"不会退化成可能造成饥饿的排序。想加速新任务必须显式写 ``newest``。

    :param value: 原始配置值（环境变量或直接构造 repo 时传入）
    :param default: 回落默认值，必须是合法取值
    :param log: 可注入的 logger，缺省用本模块 logger
    :return: ``"fifo"`` 或 ``"newest"``
    """
    emit = log if log is not None else logger
    normalized = str(value or "").strip().lower()
    if normalized in _CLAIM_ORDER_SQL_DIRECTION:
        return normalized
    emit.warning(
        "SYNC_CLAIM_ORDER=%r is not one of %s; falling back to %r "
        "(fifo keeps strict first-come-first-serve and cannot starve old tasks)",
        value,
        tuple(_CLAIM_ORDER_SQL_DIRECTION),
        default,
    )
    return default


def claim_order_sql_direction(order: object) -> str:
    """把认领顺序映射为 ``ORDER BY ... t.id`` 方向的**固定字面量**。

    与 :func:`app.seed_order_tuning.seed_order_sql_direction` 同构：``ASC``/``DESC``
    是语法关键字，不能被 SQL 绑定参数替代（写成 ``t.id * :dir`` 会让 MySQL 无法用主键顺序
    消除排序，在 20 万级积压队列上退化成 filesort）。因此这里用闭集白名单映射，
    调用方可以安全地把它 f-string 拼进 SQL（不存在注入面）。

    :param order: ``SYNC_CLAIM_ORDER`` 的已规整取值（未规整也可，会再兜底一次）
    :return: ``"ASC"``（fifo）或 ``"DESC"``（newest）
    """
    normalized = str(order or "").strip().lower()
    if normalized in _CLAIM_ORDER_SQL_DIRECTION:
        return _CLAIM_ORDER_SQL_DIRECTION[normalized]
    # 未规整/非法的输入按默认（fifo）方向处理，绝不回显输入本身。
    return _CLAIM_ORDER_SQL_DIRECTION[DEFAULT_SYNC_CLAIM_ORDER]


# =============================================================================
# 取图/推理流水线重叠（SYNC_PIPELINE_*）
# =============================================================================
#: ``SYNC_PIPELINE_OVERLAP_ENABLED`` 默认值。**必须是 false**：
#: false = 改动前的"先取一窗图 → 再串行推理这一窗"，行为与改动前逐条一致。
DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED = False

#: ``SYNC_PIPELINE_PREFETCH_DEPTH`` 默认值（可领先消费的窗口数，即流水线缓冲深度）。
DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH = 2

#: ``SYNC_PIPELINE_DOWNLOAD_WORKERS`` 默认值：``<=0`` 表示沿用 ``IMAGE_DOWNLOAD_CONCURRENCY``
#: （即与改动前的下载线程数完全一致）。
DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS = 0

#: 预取深度硬上限（窗口数）。再深只会多占内存，取图与推理的重叠度不再提升。
MAX_SYNC_PIPELINE_PREFETCH_DEPTH = 8

#: 取图线程硬上限。取图线程虽以 I/O 为主，但**解码（PIL）是 CPU 工作**，
#: 线程数超过 CLIP 可用核数（本机 ≈2.8）就会和推理抢核。
MAX_SYNC_PIPELINE_DOWNLOAD_WORKERS = 8

#: 流水线内"已解码待推理"图片数的硬上限。
#: 依据：容器 ``WORKER_MEMORY_LIMIT`` 上限 2560MiB，单进程 4 并发流峰值约 2064MiB；
#: 一张 2000x2000x3 的解码位图约 12MiB，因此把在流水线里同时持有的解码图限制在 32 张
#: （≈384MiB）以内，避免"预取深度 × 窗口"把内存顶穿。
MAX_SYNC_PIPELINE_INFLIGHT_IMAGES = 32


def coerce_sync_pipeline_overlap_enabled(
    value: object,
    *,
    default: bool = DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED,
) -> bool:
    """把 ``SYNC_PIPELINE_OVERLAP_ENABLED`` 规整为布尔值（默认 **false**）。

    pydantic 的 ``bool`` 字段本身接受 ``true/false/1/0/yes/no``；本函数额外把
    "空值/无法解析的值"统一落到 ``default``（false），确保配错时保持改动前行为。
    """
    if value is None or (isinstance(value, str) and not value.strip()):
        return bool(default)
    if isinstance(value, bool):
        return value
    normalized = str(value).strip().lower()
    if normalized in {"1", "true", "yes", "y", "on"}:
        return True
    if normalized in {"0", "false", "no", "n", "off"}:
        return False
    return bool(default)


def resolve_sync_pipeline_prefetch_depth(
    value: object,
    *,
    window_size: int = 1,
    maximum: int = MAX_SYNC_PIPELINE_PREFETCH_DEPTH,
    inflight_budget: int = MAX_SYNC_PIPELINE_INFLIGHT_IMAGES,
) -> int:
    """把 ``SYNC_PIPELINE_PREFETCH_DEPTH`` 夹进 ``[1, 上界]``。

    上界取两者最小：

    1. ``maximum``（生产取 ``MAX_SYNC_PIPELINE_PREFETCH_DEPTH``，测试可注入更小的值）；
    2. ``inflight_budget // window_size``——**内存保护的真正约束**：
       每多领先一个窗口，就多持有一窗"已解码待推理"的位图，所以深度由在飞图片预算反推
       （生产窗口 4 时上界为 32//4=8；窗口 16 时自动收紧到 2）。

    注意峰值不是"深度 × 窗口"：队列里最多 ``depth`` 窗，生产者手上还可能有 1 窗
    （已取好但还没投进满队列），消费者同时在推理 1 窗，因此**在飞解码图峰值
    ≈ (深度 + 2) × 窗口**（默认 depth=2、窗口 4 时 ≈16 张 ≈190MiB，仍远低于
    单进程 4 并发流的 2064MiB 观测峰值）。

    非法值（非数值/空值/``<=0``）回落 ``DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH``。

    :param value: ``SYNC_PIPELINE_PREFETCH_DEPTH`` 原始配置值
    :param window_size: 单个预取窗口的任务数（``max(IMAGE_DOWNLOAD_CONCURRENCY, EMBEDDING_BATCH_SIZE)``）
    :param maximum: 深度硬上限
    :param inflight_budget: 在飞图片数预算
    :return: ``[1, 上界]`` 内的整数
    """
    try:
        wanted = int(value)
    except (TypeError, ValueError):
        wanted = 0
    if isinstance(value, bool):
        wanted = 0
    if wanted <= 0:
        wanted = DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH
    window = max(1, int(window_size))
    try:
        budget = max(1, int(inflight_budget))
    except (TypeError, ValueError):
        budget = MAX_SYNC_PIPELINE_INFLIGHT_IMAGES
    inflight_ceiling = max(1, budget // window)
    hard_ceiling = max(1, int(maximum))
    return max(1, min(wanted, max(1, min(hard_ceiling, inflight_ceiling))))


def resolve_sync_pipeline_download_workers(
    value: object,
    *,
    fallback: int,
    maximum: int = MAX_SYNC_PIPELINE_DOWNLOAD_WORKERS,
) -> int:
    """把 ``SYNC_PIPELINE_DOWNLOAD_WORKERS`` 夹进 ``[1, maximum]``。

    ``<=0``/非法值 -> 沿用 ``fallback``（``IMAGE_DOWNLOAD_CONCURRENCY``），
    即开启流水线时**默认不改变下载并发**（线程数与改动前一致）。

    :param value: ``SYNC_PIPELINE_DOWNLOAD_WORKERS`` 原始配置值
    :param fallback: 回落值（``IMAGE_DOWNLOAD_CONCURRENCY``）
    :param maximum: 线程数硬上限
    :return: ``[1, maximum]`` 内的整数
    """
    try:
        wanted = int(value)
    except (TypeError, ValueError):
        wanted = 0
    if isinstance(value, bool):
        wanted = 0
    if wanted <= 0:
        try:
            wanted = max(1, int(fallback))
        except (TypeError, ValueError):
            wanted = 1
    return max(1, min(wanted, max(1, int(maximum))))
