"""播种顺序与播种批量的参数推导（纯标准库，便于直接断言测试）。

本模块只依赖标准库：既避免把推导逻辑埋进 ``MySqlRepo`` 的构造器里，
也保证"环境变量配错"和"直接构造 repo"两条路径行为一致
（与 ``app/stats_publish_tuning.py`` 的 ``coerce_*`` 用法同构）。

为什么需要这个开关
------------------
``MySqlRepo.enqueue_pending_index_tasks`` 把 ``image_search_image_fact`` 里
"需要同步"的行播种成 ``image_search_sync_task`` 任务。它是一条
``INSERT ... SELECT ... ORDER BY <方向> LIMIT n`` 的**有界**取数语句，
所以"ORDER BY 的方向"直接决定了**新商品多久能被排到**：

* ``oldest``（历史行为，``ORDER BY fact.index_id ASC``）：从最小 ``index_id``
  起 FIFO。``index_id`` 越大越新，因此新数据永远排在队尾。
  当 ``fact`` 表已积累到千万级、而播种游标仍停在很早的位置时，
  新商品必须等前面所有"更老的行"被消费完才轮到——按
  8.66 条/秒约等于数天，就是 2026-09 那个"新商品同步任务排不上队"的卡点。
* ``newest``（默认，``ORDER BY fact.index_id DESC``）：新数据优先，
  播种一次就能立刻命中 ``index_id`` 最大的那批行，新商品的入库→出图延迟
  从"数天"降到"一个播种周期"。

方向不能做成绑定参数
--------------------
``ORDER BY`` 的 ``ASC``/``DESC`` 是语法关键字，不能被 SQL 绑定参数替代；
若真的写成 ``ORDER BY fact.index_id DESC LIMIT :limit`` 之外的形式
（例如 ``ORDER BY (index_id * :dir)``）会让 MySQL 无法用索引顺序消除排序，
在千万级表上退化成 filesort。因此这里用**白名单**把配置值映射成
固定的 ``"ASC"`` / ``"DESC"`` 字面量，**绝不**把原始配置字符串拼进 SQL。
"""

from __future__ import annotations

import logging

logger = logging.getLogger(__name__)

#: ``SYNC_SEED_ORDER`` 取值：新数据优先（默认）。``ORDER BY fact.index_id DESC``。
SEED_ORDER_NEWEST = "newest"

#: ``SYNC_SEED_ORDER`` 取值：历史回填语义。``ORDER BY fact.index_id ASC``。
#: ⚠️ 会重演"新商品排在孤儿历史行后面"的卡点，只在明确要按 id 顺序回填历史时使用。
SEED_ORDER_OLDEST = "oldest"

#: 默认播种顺序。改为 ``newest`` 是本卡点的修复核心：让播种一次就命中最新数据。
DEFAULT_SYNC_SEED_ORDER = SEED_ORDER_NEWEST

#: 播种批量上限默认值。与 ``SYNC_TASK_CLAIM_BATCH_MAX`` 及
#: ``POST /sync/seed-pending`` 的 ``limit`` 上限（``le=5000``）保持一致，
#: 因此**不会**降低任何现存调用路径的批量（它们本来就 ≤5000），
#: 只是给"未来新增的调用方"和"手工脚本"加一道硬上限。
DEFAULT_SYNC_SEED_BATCH = 5000

#: 死信（``status = 4``）可被**重新认领**的终生尝试上限（``retry_count`` 口径）。
#:
#: 背景：2026-09-20 实测的"死信堵住队首"缺陷
#: ------------------------------------------------
#: ``MySqlRepo.enqueue_pending_index_tasks`` 是一条
#: ``INSERT ... SELECT ... ORDER BY fact.index_id <方向> LIMIT n`` 的**有界**取数：
#: 每轮只看到"最前面"的 n 行。而它的 ``ON DUPLICATE KEY UPDATE`` 此前**只重置**
#: ``status = 2``（已完成），**从不重置** ``status = 4``（永久失败死信）。于是当队首
#: 恰好是 n 条死信时：每轮都取到这 n 条 -> 每轮 0 行实质变更（只刷新 ``update_time``）
#: -> 排在它们**后面**、真正"还没有任务行"的行**永远轮不到**。
#: 实测（``ht_db``，``_test`` 命名空间）：可解析池 384 行 = 20 条死信
#: （``index_id`` 106,184,481–106,202,182，``retry_count = 8``，占满 ``LIMIT 20`` 的队首）
#: + 364 条"无任务行"；连续观测中那 20 条的 ``update_time`` 被 ``NOW()`` 反复刷新
#: 而 ``status`` 毫无变化，364 条一条都排不上。
#:
#: 为什么必须配"上限"，不能直接把 ``status = 4`` 重置为 0
#: ------------------------------------------------------
#: 死信的 ``retry_count`` 已经等于 ``SYNC_TASK_MAX_RETRIES``（默认 8），而
#: ``fail_sync_task`` 的终态判据是 ``retry_count + 1 >= max_retries``。因此"重置为 0"
#: 之后**每次重放只换到 1 次真实尝试**，随后立刻又被打回死信。若没有上限，播种器会
#: 每轮都把它捞回来 -> ``重置 -> 认领 -> 下载失败 -> 死信`` 无限打转，白白烧源图 CDN 配额
#: （这正是"无限重试打转"的风险）。
#: 所以这里以 ``retry_count`` 作为**终生**尝试计数（单调不减；播种器**绝不**把它清零）
#: 设一道天花板：只有 ``retry_count < 本值`` 的死信才会被重新认领；达到本值即**永久终态**，
#: 并被 ``NOT EXISTS`` 守卫排除出播种集合，从而把队首让给后面的行。
#:
#: 口径（可直接对外解释）
#: ----------------------
#: * ``SYNC_TASK_MAX_RETRIES``（默认 8）= 一条任务在**同一系列内**失败几次后成为死信；
#: * 本值（默认 16）= 一条死信在**终生**范围内允许的尝试次数上限。因此每条死信最多被
#:   "重放" ``16 - 8 = 8`` 次（每次重放只换 1 次真实尝试），随后永久终态、不再占用队首。
#: * 达到上限后如需人工重开，走管理端 ``reset_terminal_sync_tasks``
#:   （把 ``status = 4`` 置回 0 并把 ``retry_count`` 清零，于是又落回本上限之下）。
#:
#: ⚠️ 不变量：本值**必须严格大于** ``SYNC_TASK_MAX_RETRIES``。若小于或等于，
#: 死信的 ``retry_count`` 已 >= 本值，永远不会被重置，行为与修复前**完全一致**
#: （队首会重新被死信堵死）。默认 16 = 2 × 默认的 8，即"每条死信再给一个系列的尝试量"。
DEFAULT_DEAD_LETTER_MAX_RETRIES = 16

#: 死信**重生时间窗**（小时）：达到 ``DEFAULT_DEAD_LETTER_MAX_RETRIES`` 之后，
#: 一条死信必须"静默"满这么多小时才允许被再放一次。
#:
#: 背景：2026-09-24 诊断出的"永久排除整批 backlog"缺陷
#: ----------------------------------------------------
#: 上一版把``status = 4 且 retry_count >= 上限``的行**永久**排除出播种集合
#: （``NOT EXISTS`` 守卫），并把 UPK 分支同样关掉。目标是"别让死信堵住队首"，
#: 但副作用是：**这批行再也不可能被重放**，即使导致失败的是一次性外部原因
#: （源图 CDN 反爬 567 / 临时 404 / 超时）。实测口径下（``ht_db``，``_test``
#: 命名空间）``status = 4`` 共 12,015 条：``retry_count = 8`` 有 11,804 条、
#: ``retry_count = 16``（= 旧上限，即"永久终态"）有 211 条。这些行**是 backlog 里
#: 唯一已经有任务行的那批**，被永久排除后它们既不会被重放、也不会再产生任何
#: 新任务（task_key 是 ``index:<index_id>``，唯一键唯一）。
#:
#: 修法：把"永久终态"换成**有界重生** —— 两条门槛叠加，二者必须同时满足才永久终态：
#:   1. ``retry_count >= DEFAULT_DEAD_LETTER_REBIRTH_CEILING``（重生上限，终生口径）；
#:   2. 距离最后一次真实变更（``update_time``）不足 ``本值`` 小时（静默时间窗未满）。
#: 于是：
#:   * ``retry_count < 16``：立即重放（上一版语义，未变）；
#:   * ``16 <= retry_count < 24`` 且静默 ≥ 本值小时：**重生一次**（把 status 置回 0）；
#:   * ``retry_count >= 24``：永久终态，不再占用队首（上限挡住"无限重试"）。
#:
#: ⚠️ 为什么仍**不是**无限重试：
#: ``retry_count`` 在播种器里**永不清零**（单调递增的终生计数），而
#: ``fail_sync_task`` 每次失败都 ``retry_count + 1`` 并刷新 ``update_time``。
#: 所以每条死信最多再被重放 ``重生上限 - 立即门槛 = 8`` 次，且**每两次之间至少隔
#: 本值小时**；达到重生上限即永久终态。单条任务的重放热度上界因此是
#: ``8 次 / (8 × 本值 小时)``，不会打转烧源图 CDN 配额。
#:
#: ``update_time`` 被当作"最后一次真实变更时间"是安全的：早前的写放大修复
#: （见 ``mysql_repo.enqueue_pending_index_tasks`` 第 4 条）已经删掉了
#: ``ON DUPLICATE KEY UPDATE`` 里无条件的 ``update_time = NOW()``，因此被守卫
#: 排除的行**不会**因为"每轮被扫到"而刷新 ``update_time`` —— 静默计时不会被打断。
DEFAULT_DEAD_LETTER_REBIRTH_HOURS = 6

#: 死信**重生上限**（``retry_count`` 终生口径的硬天花板）：达到本值的死信永久终态，
#: 无论静默多久都不再重放。必须**严格大于** ``DEFAULT_DEAD_LETTER_MAX_RETRIES``，
#: 否则"重生"这一段等于没开（见 ``DEFAULT_DEAD_LETTER_REBIRTH_HOURS`` 的长注释）。
#: 默认 24 = 立即门槛 16 + 一个系列的尝试量 8，即"每条死信最多再重生 8 次"。
DEFAULT_DEAD_LETTER_REBIRTH_CEILING = 24

#: 配置值 -> SQL 方向的唯一映射表。取值域是闭集，见模块 docstring。
_SQL_DIRECTION_BY_ORDER = {
    SEED_ORDER_NEWEST: "DESC",
    SEED_ORDER_OLDEST: "ASC",
}


def coerce_sync_seed_order(
    value: object,
    *,
    default: str = DEFAULT_SYNC_SEED_ORDER,
    log: logging.Logger | None = None,
) -> str:
    """把配置值规整为合法的播种顺序，非法值一律**不抛异常**。

    规则（任何一条都会 ``log.warning``，便于从启动日志发现配错）：

    1. 空值（``None``/``""``）-> 回落 ``default``（``newest``）；
    2. 不在 ``{newest, oldest}`` 内的值（含 ``asc``/``desc`` 这类"看起来像"的写法）
       -> 回落 ``default``（``newest``）。

    回落到 ``newest`` 是**安全方向**：它保证"配置写错"也不会退化成
    把新商品排在孤儿历史行后面的旧行为。想按 id 顺序回填历史必须显式写 ``oldest``。

    :param value: 原始配置值（环境变量或直接构造 repo 时传入）
    :param default: 回落默认值，必须是合法取值
    :param log: 可注入的 logger，缺省用本模块 logger
    :return: ``"newest"`` 或 ``"oldest"``
    """
    emit = log if log is not None else logger
    normalized = str(value or "").strip().lower()
    if normalized in _SQL_DIRECTION_BY_ORDER:
        return normalized
    emit.warning(
        "SYNC_SEED_ORDER=%r is not one of %s; falling back to %r "
        "(newest keeps new products ahead of the historical orphan backlog)",
        value,
        tuple(_SQL_DIRECTION_BY_ORDER),
        default,
    )
    return default


def seed_order_sql_direction(order: object) -> str:
    """把播种顺序映射为 ``ORDER BY`` 方向的**固定字面量**。

    白名单闭集映射：任何输入都只会返回 ``"DESC"`` 或 ``"ASC"``，
    因此调用方可以安全地把它 f-string 拼进 SQL（不存在注入面）。

    :param order: ``SYNC_SEED_ORDER`` 的已规整取值（未规整也可，会再兜底一次）
    :return: ``"DESC"``（newest）或 ``"ASC"``（oldest）
    """
    normalized = str(order or "").strip().lower()
    if normalized in _SQL_DIRECTION_BY_ORDER:
        return _SQL_DIRECTION_BY_ORDER[normalized]
    # 未规整/非法的输入按默认方向处理，绝不回显输入本身。
    return _SQL_DIRECTION_BY_ORDER[DEFAULT_SYNC_SEED_ORDER]


def normalize_sync_seed_batch(
    value: object,
    *,
    default: int = DEFAULT_SYNC_SEED_BATCH,
) -> int:
    """把 ``SYNC_SEED_BATCH`` 本身规整为 ``>= 1`` 的整数。

    非数值/空值/``0``/负数一律回落 ``default``（而不是 1）：``SYNC_SEED_BATCH`` 是
    **上限**，配错时回落到"不起作用的上限"比回落到 1 安全——后者会把播种批量压到
    1 行/轮，等于静默让新商品又排不上队。

    ``0`` 必须走回落分支：``.env`` 里 ``SYNC_SEED_BATCH=0`` 的语义是"退回改动前的
    每轮播种口径"（见 ``sync_worker.py`` 的 ``seed_budget <= 0`` 分支）。旧实现
    ``max(1, int(0)) == 1`` 把"未配置"当成"上限 1"，于是
    ``resolve_sync_seed_batch(100, 0) == 1``——每 20 秒只播 1 行，约 180 条/小时，
    54.8 万条待同步要 127 天，正是甲方反馈的"下发任务没在动"。``0`` 是合法整数，
    走不到 ``except``，所以这个坑只能在 ``<= 0`` 上显式拦。

    :param value: ``SYNC_SEED_BATCH`` 原始配置值
    :param default: 回落默认值
    :return: ``>= 1`` 的整数
    """
    try:
        parsed = int(value)
    except (TypeError, ValueError):
        return max(1, int(default))
    if parsed <= 0:
        # 0 / 负数 = 未配置，回落到"不起作用的上限"
        return max(1, int(default))
    return parsed


def resolve_sync_seed_batch(limit: object, maximum: object = DEFAULT_SYNC_SEED_BATCH) -> int:
    """把单次播种批量夹到 ``[1, maximum]``。

    ``limit`` 是调用方（Worker 认领批量 / ``POST /sync/seed-pending`` /
    手工脚本）给出的期望批量；``maximum`` 是 ``SYNC_SEED_BATCH``。
    ``limit`` 非数值/空值按 1 处理，与改动前 ``max(1, int(limit))`` 的失败行为一致。

    :param limit: 期望播种行数
    :param maximum: 硬上限（``SYNC_SEED_BATCH``）
    :return: ``[1, normalize_sync_seed_batch(maximum)]`` 内的整数
    """
    ceiling = normalize_sync_seed_batch(maximum)
    try:
        wanted = int(limit)
    except (TypeError, ValueError):
        wanted = 1
    return max(1, min(wanted, ceiling))


def normalize_dead_letter_max_retries(
    value: object,
    *,
    default: int = DEFAULT_DEAD_LETTER_MAX_RETRIES,
) -> int:
    """把"死信终生尝试上限"规整为 ``>= 1`` 的整数。

    非数值/空值回落 ``default``（而不是 1）：回落 1 会让**所有**死信都无法被重新认领
    （``retry_count >= 1`` 恒成立），等于把本修复**静默关掉**、队首重新被死信堵死。
    这个"配错时的安全方向"与 ``normalize_sync_seed_batch`` 一致。

    :param value: 原始配置值 / 构造器入参
    :param default: 回落默认值（``DEFAULT_DEAD_LETTER_MAX_RETRIES``）
    :return: ``>= 1`` 的整数
    """
    try:
        return max(1, int(value))
    except (TypeError, ValueError):
        return max(1, int(default))


def normalize_dead_letter_rebirth_hours(
    value: object,
    *,
    default: int = DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
) -> int:
    """把"死信重生静默时间窗（小时）"规整为 ``>= 1`` 的整数。

    非数值/空值回落 ``default``（而不是 1）：回落 1 会把时间窗压到 1 小时，
    等于让死信几乎立刻可以重生、把"每两次重放之间至少隔 N 小时"这条限流
    **静默放开**。安全方向是"回落到不起作用的更严值"，与
    ``normalize_sync_seed_batch`` 的取舍一致。

    :param value: 原始配置值
    :param default: 回落默认值（``DEFAULT_DEAD_LETTER_REBIRTH_HOURS``）
    :return: ``>= 1`` 的整数（小时）
    """
    try:
        return max(1, int(value))
    except (TypeError, ValueError):
        return max(1, int(default))


def normalize_dead_letter_rebirth_ceiling(
    value: object,
    *,
    immediate_ceiling: object = DEFAULT_DEAD_LETTER_MAX_RETRIES,
    default: int = DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
) -> int:
    """把"死信重生上限"规整为**严格大于**立即门槛的整数。

    不变量（见 ``DEFAULT_DEAD_LETTER_REBIRTH_CEILING`` 注释）：重生上限必须
    ``> 立即门槛``，否则 ``retry_count < 重生上限`` 与 ``retry_count >= 立即门槛``
    不可能同时成立 —— 那就等于"重生"这一段被彻底关掉，行为回退成"永久终态"
    （= 本次要修的缺陷）。因此这里**强制抬到** ``立即门槛 + 1``：
    宁可多放一次，也不要因为配错而静默回到缺陷行为。

    :param value: 原始配置值
    :param immediate_ceiling: 立即重放门槛（``dead_letter_max_retries``）
    :param default: 回落默认值（``DEFAULT_DEAD_LETTER_REBIRTH_CEILING``）
    :return: ``>= immediate + 1`` 的整数
    """
    try:
        immediate = max(1, int(immediate_ceiling))
    except (TypeError, ValueError):
        immediate = max(1, int(DEFAULT_DEAD_LETTER_MAX_RETRIES))
    try:
        candidate = max(1, int(value))
    except (TypeError, ValueError):
        candidate = max(1, int(default))
    return max(candidate, immediate + 1)
