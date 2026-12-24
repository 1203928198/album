from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, date, time, timedelta
from typing import Any, Dict, Iterable, List, Optional, Sequence, Tuple
import logging
import secrets

from sqlalchemy import create_engine
from sqlalchemy.engine import Engine

from app.canonical_embedding import normalize_sha256
from app.image_size import IMAGE_SIZE_COLUMNS, ImageSizeMetrics
from app.seed_order_tuning import (
    DEFAULT_DEAD_LETTER_MAX_RETRIES,
    DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
    DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
    DEFAULT_SYNC_SEED_BATCH,
    DEFAULT_SYNC_SEED_ORDER,
    coerce_sync_seed_order,
    normalize_dead_letter_max_retries,
    normalize_dead_letter_rebirth_ceiling,
    normalize_dead_letter_rebirth_hours,
    normalize_sync_seed_batch,
    resolve_sync_seed_batch,
    seed_order_sql_direction,
)
from app.stats_rollup import IncrementalStatsRollup
from app.sync_tuning import (
    CLAIM_ORDER_NEWEST,
    DEFAULT_SYNC_CLAIM_ORDER,
    claim_order_sql_direction,
    coerce_sync_claim_order,
)
from app.table_namespace import get_table_name, text


logger = logging.getLogger(__name__)


def _safe_rollback(conn) -> None:
    """回滚连接上可能存在的隐式/失败事务，失败只记 debug 日志。

    用途：集群级播种锁的 fail-open 分支与 finally 释放分支 —— 这两处**必须**
    把连接恢复到可继续下发语句的状态，否则 ``RELEASE_LOCK`` 会因为"事务已中止"
    而跟着失败。回滚本身出错（连接已关闭 / 替身不支持）不应影响主流程。
    """
    try:
        conn.rollback()
    except Exception:  # noqa: BLE001 - 回滚失败不影响主流程
        logger.debug("seed lock rollback failed", exc_info=True)



#: 增量 fact 同步时每个多行 ``INSERT ... ON DUPLICATE KEY UPDATE`` 语句拼多少行。
#: 逐行 upsert 每批最多 10,000 次 round-trip（见
#: ``refresh_image_search_image_fact_incremental``），合并后降到
#: ``ceil(batch / 本值)`` 次；同时每行的 SQL 文本是定长拼接，
#: 不会把 ``max_allowed_packet`` 推高（默认 200 行 ≈ 30KB）。
_FACT_UPSERT_CHUNK = 200


@dataclass(frozen=True)
class SysDocRow:
    id: int
    owner_user_id: int
    source_type: Optional[int]
    storage_type: int
    local_key: Optional[str]
    cos_key: Optional[str]
    oss_key: Optional[str]
    sha256: Optional[str]
    mime_type: Optional[str]
    ext: Optional[str]
    status: int
    deleted: int
    update_time: datetime


@dataclass(frozen=True)
class ProductImageIndexRow:
    index_id: int
    product_id: int
    doc_id: int
    role: int
    sort_num: int
    product_status: int
    index_update_time: datetime

    owner_user_id: int
    source_type: Optional[int]
    storage_type: int
    local_key: Optional[str]
    cos_key: Optional[str]
    oss_key: Optional[str]
    sha256: Optional[str]
    mime_type: Optional[str]
    ext: Optional[str]
    doc_status: int
    doc_deleted: int
    doc_update_time: datetime

    effective_update_time: datetime
    content_sha256: Optional[str] = None
    embedding_id: Optional[int] = None
    embedding_status: int = 0
    fact_needs_refresh: bool = True
    product_update_time: Optional[datetime] = None


@dataclass(frozen=True)
class SiblingContentHash:
    """同一 `doc_id` 下「已入库兄弟行」的内容哈希及其时间戳（用于下载前去重）。"""

    content_sha256: str
    doc_update_time: Optional[datetime]
    product_update_time: Optional[datetime]


@dataclass(frozen=True)
class SyncTaskRow:
    id: int
    task_key: str
    task_type: str
    index_id: Optional[int]
    product_id: Optional[int]
    doc_id: Optional[int]
    retry_count: int
    lease_token: str


class MySqlRepo:
    VIDEO_EXTENSIONS_SQL = "'mp4', 'mov', 'm4v', 'avi', '3gp', 'webm', 'mpeg', 'mpg', 'quicktime'"
    VIDEO_EXTENSIONS = {"mp4", "mov", "m4v", "avi", "3gp", "webm", "mpeg", "mpg", "quicktime"}

    def __init__(
        self,
        mysql_dsn: str,
        state_table: str,
        job_name: str,
        connect_timeout: float = 3.0,
        failure_table: str = "vector_sync_failed_item",
        incremental_stats_enabled: bool = False,
        seed_order: str = DEFAULT_SYNC_SEED_ORDER,
        seed_batch: int = DEFAULT_SYNC_SEED_BATCH,
        claim_order: str = DEFAULT_SYNC_CLAIM_ORDER,
        dead_letter_max_retries: int = DEFAULT_DEAD_LETTER_MAX_RETRIES,
        dead_letter_rebirth_hours: int = DEFAULT_DEAD_LETTER_REBIRTH_HOURS,
        dead_letter_rebirth_ceiling: int = DEFAULT_DEAD_LETTER_REBIRTH_CEILING,
    ):
        self._engine: Engine = create_engine(
            mysql_dsn,
            pool_pre_ping=True,
            pool_recycle=3600,
            connect_args={"connect_timeout": int(connect_timeout)},
        )
        self._state_table = get_table_name(state_table)
        self._job_name = job_name
        self._failure_table = get_table_name(failure_table)
        self._priority_user_table = get_table_name("vector_sync_priority_user")
        self._stats_rollup = IncrementalStatsRollup(self._engine, job_name)
        self._incremental_stats_enabled = bool(incremental_stats_enabled)
        # 播种顺序/批量：与 settings.py 共用同一个 coerce/resolve，
        # 保证"环境变量配错"和"直接构造 repo"两条路径行为一致。
        self._seed_order = coerce_sync_seed_order(seed_order, log=logger)
        self._seed_batch = normalize_sync_seed_batch(seed_batch)
        # 认领顺序（SYNC_CLAIM_ORDER）：fifo（默认，先到先得，= 改动前行为）/
        # newest（全局新任务优先）。见 claim_sync_tasks。
        self._claim_order = coerce_sync_claim_order(claim_order, log=logger)
        self._claim_order_direction = claim_order_sql_direction(self._claim_order)
        # 死信（status=4）终生尝试上限。见 app/seed_order_tuning.py 的长注释：
        # 必须严格大于 SYNC_TASK_MAX_RETRIES，否则死信永远不会被重新认领
        # （= 修复前的行为，队首会被死信堵死）。
        self._dead_letter_max_retries = normalize_dead_letter_max_retries(
            dead_letter_max_retries
        )
        # 死信的**有界重生**：静默时间窗 + 重生上限（2026-09-24 修，
        # "永久排除整批 backlog"缺陷）。见 app/seed_order_tuning.py 的长注释：
        # 达到立即门槛后必须静默满 `dead_letter_rebirth_hours` 小时才允许再放一次，
        # 且终生 retry_count 达到 `dead_letter_rebirth_ceiling` 即永久终态。
        self._dead_letter_rebirth_hours = normalize_dead_letter_rebirth_hours(
            dead_letter_rebirth_hours
        )
        self._dead_letter_rebirth_ceiling = normalize_dead_letter_rebirth_ceiling(
            dead_letter_rebirth_ceiling,
            immediate_ceiling=self._dead_letter_max_retries,
        )
        # 集群级播种锁名（2026-10-03）：按任务表名区分，避免不同环境（test/prod）互斥。
        # GET_LOCK 的名字上限 64 字符，这里截断保平安。
        self._seed_lock_name = ("vector_seed:" + get_table_name("image_search_sync_task"))[:64]
        # 图片大小采集列（image_bytes/image_width/... ，见 app/image_size.py）是**可选**列：
        # 迁移 migrations/002_image_fact_image_size.sql 未执行时不能写，否则整条采集 SQL 报错。
        # 惰性探测一次并缓存（None = 尚未探测），探测失败按"不可用"处理，不影响同步主流程。
        self._image_size_columns_available: Optional[bool] = None

    def seed_gap_sample(self, sample_limit: int = 2000) -> Dict[str, Any]:
        """抽查"待同步 fact 行里到底有多少根本没有任务行"（**有界抽样**，不扫全表）。

        为什么需要（2026-09-30 甲方反馈"下发任务未修复"）
        --------------------------------------------------
        实测：待同步 fact 行 548,230 条，取**最新的 5 万条**去 join 任务表，49,639 条（99.3%）
        **没有任何任务行**，361 条是死信；而管理端页面上只显示"待同步"总数，看不到
        "这些行根本没被下发"。于是"下发任务没在动"只能靠手工 SQL 才发现。

        为什么是抽样而不是精确 COUNT
        ---------------------------
        精确统计要在 1,100 万行 fact（其中 54.8 万待同步）与 700 万行任务表之间做连接；
        实测 5 万行抽样就要 ~10s，全量会让接口不可用。这里固定按 ``index_id DESC`` 取
        **最新 N 行**做有界抽样（与服务端默认的播种顺序 ``newest`` 同口径），返回计数与占比，
        调用方据此判断"下发通道是否卡住"（占比高 = 卡住；占比接近 0 = 下发正常）。

        :param sample_limit: 抽样行数（``[100, 20000]``，默认 2000）
        :return: ``{"sampleLimit", "sampled", "missingTask", "deadLetter", "completed",
            "missingTaskRatio", "factTable", "taskTable"}``
        """
        safe_limit = max(100, min(int(sample_limit or 2000), 20000))
        fact_table = get_table_name("image_search_image_fact")
        task_table = get_table_name("image_search_sync_task")
        sql = f"""
SELECT COUNT(*) AS sampled,
       SUM(CASE WHEN t.id IS NULL THEN 1 ELSE 0 END) AS missing_task,
       SUM(CASE WHEN t.status = 4 THEN 1 ELSE 0 END) AS dead_letter,
       SUM(CASE WHEN t.status = 2 THEN 1 ELSE 0 END) AS completed
FROM (
    SELECT index_id
    FROM {fact_table}
    WHERE sync_status = 0
    ORDER BY index_id DESC
    LIMIT :sample_limit
) f
LEFT JOIN {task_table} t ON t.task_key = CONCAT('index:', f.index_id)
"""
        with self._engine.connect() as conn:
            row = conn.execute(text(sql), {"sample_limit": safe_limit}).mappings().first()
        sampled = int((row or {}).get("sampled") or 0)
        missing = int((row or {}).get("missing_task") or 0)
        dead_letter = int((row or {}).get("dead_letter") or 0)
        completed = int((row or {}).get("completed") or 0)
        return {
            "sampleLimit": safe_limit,
            "sampled": sampled,
            "missingTask": missing,
            "deadLetter": dead_letter,
            "completed": completed,
            "missingTaskRatio": round(missing / sampled, 4) if sampled else 0.0,
            "factTable": fact_table,
            "taskTable": task_table,
        }

    def image_size_columns_available(self) -> bool:
        """``image_search_image_fact`` 是否已具备图片大小采集列（只探测一次并缓存）。"""
        cached = getattr(self, "_image_size_columns_available", None)
        if cached is not None:
            return bool(cached)
        table = get_table_name("image_search_image_fact")
        available = False
        expected = list(IMAGE_SIZE_COLUMNS)
        placeholders = ", ".join(f":c{i}" for i in range(len(expected)))
        probe_params: Dict[str, object] = {"table": table}
        probe_params.update({f"c{i}": name for i, name in enumerate(expected)})
        try:
            with self._engine.connect() as conn:
                rows = conn.execute(
                    text(
                        f"""
SELECT COLUMN_NAME
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = :table
  AND COLUMN_NAME IN ({placeholders})
"""
                    ),
                    probe_params,
                ).scalars().all()
            available = len({str(name) for name in rows}) == len(expected)
        except Exception as exc:  # noqa: BLE001 - 探测失败只是"不采集"，不能影响同步
            logger.warning(
                "探测图片大小采集列失败，本次不采集图片大小: %s: %s", type(exc).__name__, exc
            )
            available = False
        self._image_size_columns_available = available
        if not available:
            logger.warning(
                "image_search_image_fact 缺少图片大小采集列（%s.image_bytes/image_width/"
                "image_height/embed_width/embed_height/embed_max_pixels）：本轮不同步图片大小，"
                "管理端「商品图片明细」的图片大小列会是空的。"
                "请执行 migrations/002_image_fact_image_size.sql（ADD COLUMN，可为 INSTANT）后重启 Worker。",
                table,
            )
        return available

    @staticmethod
    def _image_size_bind_params(metrics: Optional[ImageSizeMetrics]) -> Dict[str, object]:
        """一行图片大小采集列的绑定值。

        本次没采集到（``metrics is None``，例如复用既有 embedding、没有下载）时给出
        六个 NULL —— 配合下面 SET 段里的 ``COALESCE(新值, 旧值)``，语义正好是
        **"这次不知道就什么都不改"**，绝不会把已经有的数字抹掉。
        """
        if metrics is None:
            return {column: None for column in IMAGE_SIZE_COLUMNS}
        return metrics.as_params()

    def _image_size_set_suffix(
        self,
        metrics_per_row: Sequence[Optional[ImageSizeMetrics]],
        alias: str = "",
    ) -> str:
        """给 UPDATE 的 SET 段追加六列图片大小；返回 ``""`` 表示这条语句不写这几列。

        ``metrics_per_row`` 是本语句**每一行**的采集结果（单行方法传 1 元素序列）。
        只要有任何一行采集到，六列就一起进 SET；没采集到的行绑定 NULL，由
        ``COALESCE`` 保留旧值。全部都没采集到、或列不存在（迁移 002 未执行）时返回
        空串，生成的 SQL 与改动前逐字一致。

        拼接方式：本方法返回值形如 ``,\\n    fact.image_bytes = COALESCE(...)``，
        直接贴在一个**不带尾逗号**的赋值之后（``fact.error_message = NULL``），
        因此空串时不会留下悬空逗号。
        """
        if not any(item is not None for item in metrics_per_row):
            return ""
        if not self.image_size_columns_available():
            return ""
        prefix = f"{alias}." if alias else ""
        assignments = [
            f"    {prefix}{column} = COALESCE(:{column}, {prefix}{column})"
            for column in IMAGE_SIZE_COLUMNS
        ]
        return ",\n" + ",\n".join(assignments)

    @property
    def claim_order(self) -> str:
        """当前生效的认领顺序（``fifo``/``newest``），供启动日志与核对用。"""
        return self._claim_order

    @property
    def claim_order_direction(self) -> str:
        """认领排序里 ``t.id`` 的方向字面量（``ASC``/``DESC``），供配置核对用。"""
        return self._claim_order_direction

    @property
    def seed_order(self) -> str:
        """当前生效的播种顺序（``newest``/``oldest``），供启动日志与核对用。"""
        return self._seed_order

    @property
    def seed_batch(self) -> int:
        """当前生效的单次播种行数硬上限（``SYNC_SEED_BATCH``）。"""
        return self._seed_batch

    @property
    def dead_letter_max_retries(self) -> int:
        """死信（``status=4``）**立即重放**的终生尝试门槛（``retry_count`` 口径）。

        只有 ``retry_count < 本值`` 的死信会被播种器**立即**重置回 ``status = 0``。
        达到本值的死信进入"重生"档：还要同时满足静默时间窗
        （``dead_letter_rebirth_hours``）与重生上限（``dead_letter_rebirth_ceiling``），
        见 ``app/seed_order_tuning.DEFAULT_DEAD_LETTER_MAX_RETRIES``。
        """
        return self._dead_letter_max_retries

    @property
    def dead_letter_rebirth_hours(self) -> int:
        """死信达到 ``dead_letter_max_retries`` 后允许重生所需的**静默小时数**。

        ``status = 4`` 的行最后一次真实变更（``update_time``）满本值小时未被播种器
        改动过，且 ``retry_count < dead_letter_rebirth_ceiling``，才会被再放一次。
        见 ``app/seed_order_tuning.DEFAULT_DEAD_LETTER_REBIRTH_HOURS``。
        """
        return self._dead_letter_rebirth_hours

    @property
    def dead_letter_rebirth_ceiling(self) -> int:
        """死信**重生上限**（终生 ``retry_count`` 硬天花板）。

        ``retry_count >= 本值`` 的死信永久终态，静默多久都不再重放，并被
        ``NOT EXISTS`` 守卫排除出播种集合（不再占用队首）。恒满足
        ``本值 > dead_letter_max_retries``（构造时强制），否则重生这一段等于没开。
        见 ``app/seed_order_tuning.DEFAULT_DEAD_LETTER_REBIRTH_CEILING``。
        """
        return self._dead_letter_rebirth_ceiling

    @staticmethod
    def _dead_letter_replay_window_sql(qualifier: str) -> str:
        """「死信重放窗口」谓词 —— 守卫与 ``ON DUPLICATE KEY UPDATE`` **共用同一份文本**。

        两者必须逐字一致，否则会出现上一版那种"守卫放行了、UPDATE 没重置"的组合：
        被放行的死信只是每轮占住 ``ORDER BY ... LIMIT n`` 的队首名额、逐列毫无变化，
        后面的行仍然永远轮不到（= 死信堵住队首）。

        条件（``qualifier`` 为表限定前缀，取值只能是代码里的字面量）::

            retry_count < :dead_letter_max_retries
            OR ( retry_count < :dead_letter_rebirth_ceiling
                 AND update_time <= NOW() - INTERVAL :dead_letter_rebirth_hours HOUR )

        即"未达立即门槛"直接放行；"已达立即门槛但未达重生上限且静默已满"重生放行；
        其余（已达重生上限，或静默未满）一律不放行。
        """
        return (
            f"{qualifier}retry_count < :dead_letter_max_retries\n"
            f"        OR (\n"
            f"          {qualifier}retry_count < :dead_letter_rebirth_ceiling\n"
            f"          AND {qualifier}update_time <=\n"
            f"              DATE_SUB(NOW(), INTERVAL :dead_letter_rebirth_hours HOUR)\n"
            f"        )"
        )

    def incremental_stats_ready(self) -> bool:
        if not getattr(self, "_incremental_stats_enabled", False):
            return False
        rollup = getattr(self, "_stats_rollup", None)
        return bool(rollup and rollup.is_ready())

    def sync_incremental_stats(self, index_ids: Iterable[int]) -> int:
        if not getattr(self, "_incremental_stats_enabled", False):
            return 0
        rollup = getattr(self, "_stats_rollup", None)
        if rollup is None:
            return 0
        try:
            return rollup.sync_index_ids(index_ids)
        except Exception:
            logger.exception("incremental statistics projection update failed")
            return 0

    def _mark_incremental_stats_dirty(self, conn: Any, index_ids: Iterable[int]) -> None:
        if not getattr(self, "_incremental_stats_enabled", False):
            return
        values = sorted({int(value) for value in index_ids if value is not None})
        if not values:
            return
        conn.execute(
            text(
                """
INSERT INTO image_search_stats_dirty_index(job_name, index_id, generation)
VALUES(:job_name, :index_id, 1)
ON DUPLICATE KEY UPDATE generation = generation + 1, update_time = NOW()
"""
            ),
            [
                {"job_name": self._job_name, "index_id": index_id}
                for index_id in values
            ],
        )

    def backfill_incremental_stats(self, batch_size: int = 500) -> Dict[str, Any]:
        if not getattr(self, "_incremental_stats_enabled", False):
            return {"processed": 0, "ready": False, "schemaReady": False, "disabled": True}
        rollup = getattr(self, "_stats_rollup", None)
        if rollup is None:
            return {"processed": 0, "ready": False, "schemaReady": False}
        return rollup.backfill_once(batch_size)

    def ensure_canonical_schema(self) -> None:
        """Create the additive canonical tables used by the optional v2 worker.

        The production migration file remains the source of truth; this method
        only makes local/dev startup safe and intentionally does not ALTER the
        large fact table.
        """
        with self._engine.begin() as conn:
            conn.execute(text("""
CREATE TABLE IF NOT EXISTS image_search_embedding (
  id BIGINT NOT NULL AUTO_INCREMENT,
  content_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  model_key VARCHAR(128) NOT NULL,
  model_version VARCHAR(64) NOT NULL,
  preprocess_version VARCHAR(64) NOT NULL,
  vector_dim INT NOT NULL,
  qdrant_point_id BIGINT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  lease_token VARCHAR(64) NULL,
  lease_until DATETIME NULL,
  retry_count INT NOT NULL DEFAULT 0,
  last_error VARCHAR(500) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_embedding_content_model (content_sha256, model_key, model_version, preprocess_version),
  KEY idx_embedding_status_lease (status, lease_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
"""))
            conn.execute(text("""
CREATE TABLE IF NOT EXISTS image_search_sync_task (
  id BIGINT NOT NULL AUTO_INCREMENT,
  task_key VARCHAR(160) NOT NULL,
  task_type VARCHAR(32) NOT NULL DEFAULT 'index',
  index_id BIGINT NULL,
  product_id BIGINT NULL,
  doc_id BIGINT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  event_version BIGINT NOT NULL DEFAULT 1,
  claimed_version BIGINT NULL,
  lease_token VARCHAR(64) NULL,
  lease_until DATETIME NULL,
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_time DATETIME NULL,
  last_error VARCHAR(500) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_image_search_sync_task_key (task_key),
  KEY idx_image_search_sync_task_claim (task_type, status, next_retry_time, lease_until, id),
  KEY idx_image_search_sync_task_index_event (index_id, task_type, id),
  KEY idx_image_search_sync_task_lease_fetch (lease_token, status, task_type, index_id, id),
  KEY idx_image_search_sync_task_cleanup (status, update_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
"""))

    def validate_canonical_schema(self) -> None:
        required_columns = {
            "image_search_embedding": {
                "id", "content_sha256", "model_key", "model_version", "preprocess_version",
                "vector_dim", "qdrant_point_id", "status", "lease_token", "lease_until",
                "retry_count", "last_error", "create_time", "update_time",
            },
            "image_search_sync_task": {
                "id", "task_key", "task_type", "index_id", "product_id", "doc_id",
                "status", "event_version", "claimed_version", "lease_token", "lease_until", "retry_count", "next_retry_time",
                "last_error", "create_time", "update_time",
            },
            "image_search_fact_sync_state": {"job_name", "last_update_time", "last_id", "update_time"},
            "image_search_image_fact": {"content_sha256", "embedding_id", "embedding_status"},
        }
        required_indexes = {
            "image_search_embedding": {
                "uk_embedding_content_model",
                "idx_embedding_status_lease",
            },
            "image_search_sync_task": {
                "uk_image_search_sync_task_key",
                "idx_image_search_sync_task_claim",
                "idx_image_search_sync_task_index_event",
                "idx_image_search_sync_task_lease_fetch",
                "idx_image_search_sync_task_cleanup",
            },
            "image_search_image_fact": {
                "idx_image_fact_embedding_scope",
                "idx_image_fact_content_sha256",
            },
        }
        with self._engine.begin() as conn:
            rows = conn.execute(
                text(
                    """
SELECT TABLE_NAME, COLUMN_NAME
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
    'image_search_embedding',
    'image_search_sync_task',
    'image_search_fact_sync_state',
    'image_search_image_fact'
  )
"""
                )
            ).mappings().all()
            index_rows = conn.execute(
                text(
                    """
SELECT TABLE_NAME, INDEX_NAME
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
    'image_search_embedding',
    'image_search_sync_task',
    'image_search_image_fact'
  )
"""
                )
            ).mappings().all()
        actual: Dict[str, set[str]] = {}
        for row in rows:
            actual.setdefault(str(row["TABLE_NAME"]), set()).add(str(row["COLUMN_NAME"]))
        actual_indexes: Dict[str, set[str]] = {}
        for row in index_rows:
            actual_indexes.setdefault(str(row["TABLE_NAME"]), set()).add(str(row["INDEX_NAME"]))
        missing = []
        for table_name, columns in required_columns.items():
            effective_table_name = get_table_name(table_name)
            for column_name in sorted(columns - actual.get(effective_table_name, set())):
                missing.append(f"{effective_table_name}.{column_name}")
        for table_name, indexes in required_indexes.items():
            effective_table_name = get_table_name(table_name)
            for index_name in sorted(indexes - actual_indexes.get(effective_table_name, set())):
                missing.append(f"{effective_table_name}.{index_name}")
        if missing:
            raise RuntimeError(
                "canonical schema is not ready; apply the reviewed migrations first: " + ", ".join(missing)
            )

    def purge_terminal_sync_tasks(
        self,
        retention_days: int,
        limit: int = 500,
        max_batches: int = 10,
        minimum_interval_seconds: int = 3600,
    ) -> int:
        """Delete old terminal tasks once per database-wide interval."""
        safe_retention_days = max(1, int(retention_days))
        safe_limit = max(1, min(int(limit), 5000))
        safe_max_batches = max(1, min(int(max_batches), 100))
        safe_interval_seconds = max(300, int(minimum_interval_seconds))
        task_table = get_table_name("image_search_sync_task")
        lock_name = f"image-search-cleanup:{task_table}"[:64]
        state_job_name = f"cleanup:{task_table}"[:64]

        with self._engine.connect() as conn:
            acquired = conn.execute(
                text("SELECT GET_LOCK(:lock_name, 0)"),
                {"lock_name": lock_name},
            ).scalar()
            conn.commit()
            if int(acquired or 0) != 1:
                return 0

            try:
                due = conn.execute(
                    text(
                        """
SELECT CASE
         WHEN last_update_time IS NULL
           OR last_update_time <= TIMESTAMPADD(SECOND, -:interval_seconds, NOW())
         THEN 1 ELSE 0
       END
FROM image_search_fact_sync_state
WHERE job_name = :job_name
LIMIT 1
"""
                    ),
                    {
                        "interval_seconds": safe_interval_seconds,
                        "job_name": state_job_name,
                    },
                ).scalar()
                conn.commit()
                if due is not None and int(due) != 1:
                    return 0

                total_deleted = 0
                for _ in range(safe_max_batches):
                    result = conn.execute(
                        text(
                            """
DELETE FROM image_search_sync_task
WHERE status IN (2, 4)
  AND update_time < DATE_SUB(NOW(), INTERVAL :retention_days DAY)
ORDER BY status, update_time, id
LIMIT :limit
"""
                        ),
                        {
                            "retention_days": safe_retention_days,
                            "limit": safe_limit,
                        },
                    )
                    deleted = int(result.rowcount or 0)
                    conn.commit()
                    total_deleted += deleted
                    if deleted < safe_limit:
                        break

                conn.execute(
                    text(
                        """
INSERT INTO image_search_fact_sync_state(job_name, last_update_time, last_id)
VALUES(:job_name, NOW(), 0)
ON DUPLICATE KEY UPDATE last_update_time = VALUES(last_update_time),
                        last_id = 0,
                        update_time = NOW()
"""
                    ),
                    {"job_name": state_job_name},
                )
                conn.commit()
                return total_deleted
            except Exception:
                conn.rollback()
                raise
            finally:
                try:
                    conn.execute(
                        text("SELECT RELEASE_LOCK(:lock_name)"),
                        {"lock_name": lock_name},
                    )
                    conn.commit()
                except Exception:
                    conn.rollback()
                    logger.exception("failed to release sync task cleanup lock")

    def purge_completed_sync_tasks(self, retention_days: int, limit: int = 500) -> int:
        """Backward-compatible alias for callers deployed before dead-letter retention."""
        return self.purge_terminal_sync_tasks(retention_days, limit)

    def claim_embedding(
        self,
        content_sha256: str,
        model_key: str,
        model_version: str,
        preprocess_version: str,
        vector_dim: int,
        lease_seconds: int,
    ) -> Tuple[int, int, Optional[int], str, bool]:
        """Atomically create/find an embedding and claim its lease if needed."""
        lease_token = secrets.token_hex(16)
        safe_lease_seconds = max(1, int(lease_seconds))
        with self._engine.begin() as conn:
            conn.execute(
                text("""
INSERT INTO image_search_embedding(
  content_sha256, model_key, model_version, preprocess_version, vector_dim,
  status, lease_token, lease_until
) VALUES(
  :sha256, :model_key, :model_version, :preprocess_version, :vector_dim,
  0, :lease_token, DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND)
)
ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
"""),
                {
                    "sha256": content_sha256,
                    "model_key": model_key,
                    "model_version": model_version,
                    "preprocess_version": preprocess_version,
                    "vector_dim": vector_dim,
                    "lease_token": lease_token,
                    "lease_seconds": safe_lease_seconds,
                },
            )
            row = conn.execute(
                text("""
SELECT id, status, qdrant_point_id, lease_token,
       CASE WHEN lease_until IS NOT NULL AND lease_until > NOW() THEN 1 ELSE 0 END AS lease_active
FROM image_search_embedding
WHERE content_sha256 = :sha256
  AND model_key = :model_key
  AND model_version = :model_version
  AND preprocess_version = :preprocess_version
FOR UPDATE
"""),
                {
                    "sha256": content_sha256,
                    "model_key": model_key,
                    "model_version": model_version,
                    "preprocess_version": preprocess_version,
                },
            ).mappings().one()
            status = int(row["status"] or 0)
            if status == 1:
                return int(row["id"]), status, row["qdrant_point_id"], "", False
            active_lease = bool(
                status in (0, 4)
                and row["lease_token"]
                and row["lease_token"] != lease_token
                and row["lease_active"]
            )
            if active_lease:
                return int(row["id"]), status, row["qdrant_point_id"], "", False
            conn.execute(
                text("""
UPDATE image_search_embedding
SET status = 0,
    lease_token = :lease_token,
    lease_until = DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND),
    update_time = NOW()
WHERE id = :id
"""),
                {"id": int(row["id"]), "lease_token": lease_token, "lease_seconds": safe_lease_seconds},
            )
            return int(row["id"]), status, row["qdrant_point_id"], lease_token, True

    def reopen_embedding_if_point_missing(self, embedding_id: int, qdrant_point_id: int) -> bool:
        """Return a successful DB row to retryable state when Qdrant lost its point."""
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    """
UPDATE image_search_embedding
SET status = 2,
    qdrant_point_id = NULL,
    lease_token = NULL,
    lease_until = NULL,
    last_error = 'qdrant point missing',
    update_time = NOW()
WHERE id = :id AND status = 1 AND qdrant_point_id = :point_id
"""
                ),
                {"id": embedding_id, "point_id": qdrant_point_id},
            )
            return int(result.rowcount or 0) == 1

    def complete_embedding(self, embedding_id: int, lease_token: str, qdrant_point_id: int) -> bool:
        with self._engine.begin() as conn:
            result = conn.execute(
                text("""
UPDATE image_search_embedding
SET status = 1, qdrant_point_id = :point_id, lease_token = NULL,
    lease_until = NULL, last_error = NULL, update_time = NOW()
WHERE id = :id AND lease_token = :lease_token
"""),
                {"id": embedding_id, "lease_token": lease_token, "point_id": qdrant_point_id},
            )
            return int(result.rowcount or 0) == 1

    def complete_embeddings_and_attach_indexes_batch(
        self,
        items: List[Tuple[int, str, int, str, Optional[ImageSizeMetrics]]],
    ) -> int:
        """Atomically complete embeddings and attach their current fact rows.

        Each tuple is ``(embedding_id, lease_token, index_id, content_sha256)``，并可选地在
        第 5 位带一个 :class:`ImageSizeMetrics`（canonical Worker 走的就是 5 元组；
        只按 4 元组传值的旧调用方/测试仍然照旧工作）。

        为什么需要它：canonical 分支过去**完全没有**写 ``image_bytes/image_width/
        image_height/embed_width/embed_height/embed_max_pixels``，所以本环境
        （``CANONICAL_ENABLED=true``）里图片大小列一直是 0 行非空。现在把
        「本次取图/解码顺带量到的图片大小」和「标记该行同步完成」放进同一条
        UPDATE —— 不额外拉图、不额外解码，也不放弃原子性。

        A partial lease/fact match rolls the whole transaction back so callers
        can safely retry without guessing which rows committed.
        """
        if not items:
            return 0
        metrics_per_row: List[Optional[ImageSizeMetrics]] = []
        params = []
        for item in items:
            embedding_id, lease_token, index_id, content_sha256 = item[:4]
            metrics = item[4] if len(item) > 4 else None
            metrics_per_row.append(metrics)
            row_params: Dict[str, object] = {
                "embedding_id": int(embedding_id),
                "lease_token": lease_token,
                "index_id": int(index_id),
                "sha256": content_sha256,
            }
            row_params.update(self._image_size_bind_params(metrics))
            params.append(row_params)
        size_set_suffix = self._image_size_set_suffix(metrics_per_row, alias="fact")
        with self._engine.begin() as conn:
            embeddings = conn.execute(
                text(
                    """
UPDATE image_search_embedding
SET status = 1,
    qdrant_point_id = :embedding_id,
    lease_token = NULL,
    lease_until = NULL,
    last_error = NULL,
    update_time = NOW()
WHERE id = :embedding_id AND status = 0 AND lease_token = :lease_token
"""
                ),
                params,
            )
            if int(embeddings.rowcount or 0) != len(params):
                raise RuntimeError("embedding lease expired during batch completion")

            facts = conn.execute(
                text(
                    f"""
UPDATE image_search_image_fact fact
JOIN image_search_embedding embedding
  ON embedding.id = :embedding_id AND embedding.status = 1
SET fact.content_sha256 = :sha256,
    fact.embedding_id = :embedding_id,
    fact.embedding_status = 1,
    fact.sync_status = 1,
    fact.qdrant_point_id = :embedding_id,
    fact.sync_time = NOW(),
    fact.last_attempt_time = NOW(),
    fact.error_type = NULL,
    fact.error_message = NULL{size_set_suffix}
WHERE fact.index_id = :index_id
  AND (fact.content_sha256 IS NULL OR fact.content_sha256 = :sha256)
  AND fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
"""
                ),
                params,
            )
            if int(facts.rowcount or 0) != len(params):
                raise RuntimeError("image fact changed during batch completion")
            self._mark_incremental_stats_dirty(
                conn, [int(item[2]) for item in items]
            )
        return len(params)

    def fail_embedding(self, embedding_id: int, lease_token: str, error_message: str) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text("""
UPDATE image_search_embedding
SET status = 2, retry_count = retry_count + 1, last_error = :error,
    lease_token = NULL, lease_until = NULL, update_time = NOW()
WHERE id = :id AND lease_token = :lease_token
"""),
                {"id": embedding_id, "lease_token": lease_token, "error": (error_message or "")[:500]},
            )

    def enqueue_pending_index_tasks(self, limit: int, order: Optional[str] = None) -> int:
        """Seed the durable task queue from pending fact rows.

        The unique task key makes this safe when several workers seed at the
        same time. Source-write integrations can enqueue the same key eagerly;
        this feeder remains a recovery/backfill path.

        两个关键设计（见 ``app/seed_order_tuning.py`` 的模块 docstring）：

        1. **只播种"能解析"的行**。``JOIN sys_product_doc_index`` +
           ``JOIN sys_product`` + ``JOIN sys_doc`` + ``p.deleted = 0`` 的存在性过滤，
           使"已存在 fact 行"的播种集合与 worker 侧 ``fetch_product_image_index_rows``
           真正能产出向量的集合对齐 (mysql_repo.py:1266-1308)。差集（源行/产品/文档
           已被物理删除）会让 worker 落到 "row is None" 分支
           (sync_worker.py:793-798) —— 只标记完成、不产向量，属纯白跑。
           （严格说不是"恰好相等"：worker 侧用 ``RIGHT JOIN sys_product_doc_index``，
           fact 行缺失时也会返回 pdi 行；那种行不在本播种集合里，因为本语句由 fact
           驱动。对齐的是"fact 行存在"这个子集，也就是唯一能产出向量的子集。）
           注意这里**不**过滤 ``d.deleted``：``fetch_product_image_index_rows`` 也只做
           存在性 JOIN 不过滤 ``d.deleted``，过滤掉反而会让 fact 的 doc_deleted
           永远停在 0（陈旧），所以保留原语义。
        2. **排序方向可配置**。``order`` 缺省取构造时的 ``SYNC_SEED_ORDER``：
           ``newest`` -> ``fact.index_id DESC``（默认，新数据优先），
           ``oldest`` -> ``fact.index_id ASC``（改动前的历史 FIFO 语义）。
           方向只能由 ``seed_order_sql_direction`` 的白名单映射产生，
           返回固定的 ``"DESC"``/``"ASC"`` 字面量，不拼接任何原始配置字符串。
        3. **死信（``status = 4``）可以被重新认领，但有界**（2026-09-20 修"堵队首"，
           2026-09-24 修"永久排除整批 backlog"）。
           本语句是**有界**取数（``ORDER BY ... LIMIT n``），每轮只看到最前面的 n 行，
           所以一旦队首被 n 条死信占满，排在它们后面的行**永远轮不到**
           ——这就是"死信堵住队首"缺陷（实测：384 行可解析池里，20 条死信占满
           ``LIMIT 20`` 的队首，下面 364 条一条都排不上）。
           修法分两半，共用同一份"死信重放窗口"谓词
           （``_dead_letter_replay_window_sql``，守卫与 UPK 逐字一致）：

           * ``ON DUPLICATE KEY UPDATE`` 把**在重放窗口内**的死信重置为 ``status = 0``
             （并清 ``last_error`` / 租约 / ``next_retry_time``），于是它们能重新被 worker 认领；
           * ``NOT EXISTS`` 守卫把**不在重放窗口内**的死信排除出播种集合，
             于是它们不再占用队首，后面的行能排上来。

           **重放窗口**（2026-09-24 起，替换掉原先"``retry_count >= 上限`` 即永久排除"）::

             retry_count < :dead_letter_max_retries            -- ① 立即重放
             OR ( retry_count < :dead_letter_rebirth_ceiling   -- ② 有界重生
                  AND update_time <= NOW() - INTERVAL :dead_letter_rebirth_hours HOUR )

           为什么必须加 ②③：原实现的"永久排除"把 backlog 里**唯一已经有任务行**的那批
           死信彻底冻结（实测 ``_test`` 命名空间：``status = 4`` 共 12,015 条 =
           ``retry_count = 8`` 的 11,804 条 + ``retry_count = 16``（旧上限）的 211 条）。
           它们的 ``task_key`` 唯一（``index:<index_id>``），既不会被重放、也不会再产生
           新任务行 —— 一次性外部原因（源图 CDN 反爬 / 临时 404 / 超时）造成的失败
           因此永远没有第二次机会。

           **为什么仍不是无限重试**：``retry_count`` 在这里是**终生**计数，
           播种器**绝不**清零；``fail_sync_task`` 每次失败都 ``retry_count + 1``
           并刷新 ``update_time``。于是每条死信最多再被重放
           ``dead_letter_rebirth_ceiling - dead_letter_max_retries``（默认 8）次，
           且相邻两次之间至少隔 ``dead_letter_rebirth_hours``（默认 6）小时；
           达到重生上限即永久终态。单条任务的重放热度上界
           ``8 次 / 48 小时``，不会出现"重置 -> 认领 -> 下载失败 -> 死信"的无限打转。

           **``update_time`` 作为"最后一次真实变更时间"是可用的**：见第 4 条，
           UPK 里已删掉无条件的 ``update_time = NOW()``，所以被守卫排除的行不会因为
           "每轮被扫到"而刷新时间戳，静默计时不会被打断。

           **赋值顺序为什么是安全的**：``ON DUPLICATE KEY UPDATE`` 的赋值按
           从左到右求值，且表限定名读到的可能是"已被前面赋值改过"的值。本语句里
           ``status`` 是**最后一个**赋值，所以前面所有 ``image_search_sync_task.status``
           读到的都是**旧**值（这是原实现就依赖的排布，未改）。
           ``retry_count`` 的赋值在 ``lease_token``/``lease_until`` **之后**、
           在 ``next_retry_time``/``last_error``/``status`` **之前**，
           这三处对 ``image_search_sync_task.retry_count`` 的比较读到的可能是新值；
           但由于 ``retry_count`` 的赋值对 ``status = 4`` 的行走 ``ELSE`` 分支
           （= 值不变），而"重置"分支又要求 ``status = 4``（读的是旧值），
           两种求值顺序的结果**逐行相同**，不存在顺序依赖。
           ``update_time`` 本语句**不赋值**（见第 4 条），所以窗口谓词读到的
           ``update_time`` 在任何求值顺序下都是数据库里的旧值 —— 同样安全。

           **未改动**：游标语义、``ORDER BY`` 方向映射、``LIMIT``/批量上限、
           队列高水位、``GET_LOCK`` 非阻塞单飞锁都不受影响。

        4. **不再无条件写 ``update_time``**（2026-09-23 修，性能）。
           ``ON DUPLICATE KEY UPDATE`` 里原先固定带 ``update_time = NOW()``，
           于是**每一轮**播种都会把所有命中的已存在行重写一遍：即使这一轮
           ``status`` / ``next_retry_time`` / ``last_error`` / ``retry_count`` /
           租约五处算下来逐列都没变，``update_time`` 也必然变成新值 —— 行被真正
           修改，undo/redo 与所有二级索引的维护全部照做。播种器每
           ``SYNC_INTERVAL_SECONDS``（默认 5s）跑一次、每次都取 ``ORDER BY
           fact.index_id DESC LIMIT n`` 的队首，所以被命中的就是**同一批最新行**，
           形成稳定不变的写放大。

           ``update_time`` 列本身是 ``DEFAULT CURRENT_TIMESTAMP ON UPDATE
           CURRENT_TIMESTAMP``，所以**删掉显式赋值**后：真正有列变化的冲突行仍会
           自动盖上时间戳（对外行为不变，清理任务用的 ``(status, update_time,
           id)`` 保留窗口口径也不变），而逐列都没变的冲突行退化成 InnoDB 的
           no-op update —— 不产生新行版本、不写 undo/redo、不维护二级索引。
        """
        direction = seed_order_sql_direction(
            self._seed_order if order is None else order
        )
        safe_limit = resolve_sync_seed_batch(limit, self._seed_batch)
        # 2026-10-03 集群级播种锁（GET_LOCK，非阻塞）：
        # 播种是「INSERT ... SELECT ... ON DUPLICATE KEY UPDATE + NOT EXISTS」的重语句，
        # 多节点同时为**同一批 pending 行**播种时，会在 uk_task_key 与二级索引上互相等锁。
        # 线上实测：单条播种 INSERT 阻塞 120s，并把本节点的认领/完成 UPDATE 一起堵死，
        # 全平台吞吐从 2 万/小时掉到 0。这里抢不到锁就跳过本轮（由持有者把活干完），
        # 抢到则干完立刻释放 —— 既不阻塞、也不会两个节点同时写同一批 key。
        with self._engine.connect() as conn:
            try:
                got = conn.execute(
                    text("SELECT GET_LOCK(:name, 0)"), {"name": self._seed_lock_name}
                ).scalar()
                # SQLAlchemy 2.0 的 ``Connection`` 在**第一条语句**后会自动开启事务
                # （autobegin）。此时若再 ``with conn.begin():`` 会抛
                # ``InvalidRequestError: This connection has already initialized a
                # SQLAlchemy Transaction() object via begin() or autobegin`` ——
                # 线上实测（2026-10-04）：节点一旦走到播种分支就每轮
                # ``ERROR app.sync_worker sync run failed``，播种/认领全程停摆。
                # 所以这里显式 ``commit()`` 收掉这一小段，让播种语句落在自己的事务里。
                conn.commit()
            except Exception:
                # 失败放行（fail-open）：锁只是"降低多节点播种竞争"的优化，不是正确性前提。
                # 老版本 MySQL / 代理 / 测试替身不支持 GET_LOCK 时，行为必须与改动前一致。
                logger.warning("seed lock unavailable; seeding without cluster lock", exc_info=True)
                _safe_rollback(conn)
                got = 1
            if not got:
                logger.info("seed skipped: another node holds the cluster seed lock")
                return 0
            result = None
            try:
                result = conn.execute(
                    text(f"""
INSERT INTO image_search_sync_task(
  task_key, task_type, index_id, product_id, doc_id, status, next_retry_time
)
SELECT CONCAT('index:', fact.index_id), 'index', fact.index_id, fact.product_id, fact.doc_id,
       0, NOW()
FROM image_search_image_fact fact
JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
WHERE fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
  AND COALESCE(p.deleted, 0) = 0
  AND (fact.sync_status IN (0, 2) OR fact.embedding_status IN (0, 2))
  AND NOT EXISTS (
    SELECT 1
    FROM image_search_sync_task stuck
    WHERE stuck.task_type = 'index'
      AND stuck.index_id = fact.index_id
      AND stuck.status = 4
      AND NOT (
        {self._dead_letter_replay_window_sql('stuck.')}
      )
  )
ORDER BY fact.index_id {direction}
LIMIT :limit
ON DUPLICATE KEY UPDATE
  product_id = VALUES(product_id),
  doc_id = VALUES(doc_id),
  lease_token = CASE
    WHEN image_search_sync_task.status = 4
     AND (
       {self._dead_letter_replay_window_sql('image_search_sync_task.')}
     ) THEN NULL
    ELSE image_search_sync_task.lease_token
  END,
  lease_until = CASE
    WHEN image_search_sync_task.status = 4
     AND (
       {self._dead_letter_replay_window_sql('image_search_sync_task.')}
     ) THEN NULL
    ELSE image_search_sync_task.lease_until
  END,
  retry_count = CASE WHEN image_search_sync_task.status = 2 THEN 0 ELSE image_search_sync_task.retry_count END,
  next_retry_time = CASE
    WHEN image_search_sync_task.status = 2 THEN NOW()
    WHEN image_search_sync_task.status = 4
     AND (
       {self._dead_letter_replay_window_sql('image_search_sync_task.')}
     ) THEN NOW()
    ELSE image_search_sync_task.next_retry_time
  END,
  last_error = CASE
    WHEN image_search_sync_task.status = 2 THEN NULL
    WHEN image_search_sync_task.status = 4
     AND (
       {self._dead_letter_replay_window_sql('image_search_sync_task.')}
     ) THEN NULL
    ELSE image_search_sync_task.last_error
  END,
  status = CASE
    WHEN image_search_sync_task.status = 2 THEN 0
    WHEN image_search_sync_task.status = 4
     AND (
       {self._dead_letter_replay_window_sql('image_search_sync_task.')}
     ) THEN 0
    ELSE image_search_sync_task.status
  END
"""),
                    {
                        "limit": safe_limit,
                        "dead_letter_max_retries": self._dead_letter_max_retries,
                        "dead_letter_rebirth_ceiling": self._dead_letter_rebirth_ceiling,
                        "dead_letter_rebirth_hours": self._dead_letter_rebirth_hours,
                    },
                )
                conn.commit()
            finally:
                # 先回滚（清理可能失败的事务状态），再释放锁并提交 ——
                # GET_LOCK 是**会话级**锁，即便这里释放失败，连接关闭时 MySQL 也会自动释放。
                _safe_rollback(conn)
                try:
                    conn.execute(
                        text("SELECT RELEASE_LOCK(:name)"), {"name": self._seed_lock_name}
                    )
                    conn.commit()
                except Exception:
                    logger.exception("release seed lock failed")
            return int(result.rowcount or 0) if result is not None else 0

    #: 索引行兜底播种在 image_search_fact_sync_state 里的 job_name。
    #: 与 fact 扫描的水位行分开存，互不干扰（新增键不需要改表结构）。
    INDEX_ROW_SEED_JOB_NAME = "index_row_seed"

    def enqueue_index_row_tasks(self, limit: int, min_index_id: int = 0) -> int:
        """把「有索引行、却没有 fact 行」的行直接播成同步任务（索引行兜底播种）。

        输入：
            limit         单次最多播种多少行（内部再夹到 1..10000）
            min_index_id  首次运行时从哪个 index_id 起扫；0 表示从当前最大 id 开始
                          （即只兜"未来新增"，不回扫 1.03 亿行历史）
        输出：本次新插入的任务数（已存在的任务键不计入）。

        【为什么需要这个方法（2026-11-01 实测）】
        原来的播种器 enqueue_pending_index_tasks 完全由 image_search_image_fact 驱动，
        而 fact 行只能由两条路产生：①worker 处理任务时 upsert；②管理端全量重建。
        于是形成闭环 **fact → task → fact**：任何绕过 Java 发布器写入的索引行
        （批量导库、搬家批量补索引、外部同步服务建的商品）既没有任务、也没有 fact，
        系统里任何环节都看不到它。实测 2026-11-01：
          * 当天新增索引行 889,888 行，其中 879,062 行没有 fact 行（98.8%）；
          * 这 879,062 行里只有 4,652 行有任务，**874,410 行零任务零 fact**；
          * 对照：同日 source_type=4（自动转存，走 Java 发布器）的 4,614 行 100% 有任务
            → 证明不是全局开关问题，而是那条写入路径漏了发布。
        本方法直接扫源表补任务，不依赖 fact 行，把这个结构性的洞补上。

        【为什么不复用 enqueue_pending_index_tasks】
        那条语句的 FROM 是 fact 表，且它的 ON DUPLICATE KEY UPDATE 会把命中的
        status=2/死信行重置（为 fact 积压设计）。本方法与它**互不重复**：
        这里 LEFT JOIN fact 且只取 fact 为 NULL 的行，即 fact 播种完全覆盖不到的集合。

        【安全设计】
        1. 用 **INSERT IGNORE**：已存在的任务键（含进行中 status=1、已完成 status=2、
           死信 status=4）一个字节都不改 —— 兜底播种绝不能把在飞的任务打回队列；
        2. 按 index_id 升序限量（主键顺序，无 filesort），并推进水位，进程重启不重扫；
        3. 只取在架商品（p.deleted=0）；已删商品的索引行留给 worker 的 skip 分支；
        4. 单条语句只处理 ≤ limit 行，避免在 1.03 亿行源表上产生长事务。
        """
        safe_limit = max(1, min(int(limit), 10000))
        job_name = self.INDEX_ROW_SEED_JOB_NAME
        with self._engine.begin() as conn:
            cursor = conn.execute(
                text(
                    """
SELECT last_id
FROM image_search_fact_sync_state
WHERE job_name = :job_name
FOR UPDATE
"""
                ),
                {"job_name": job_name},
            ).mappings().first()
            if cursor is None:
                # 首次运行：确定起点。
                # 起点 0 → 取当前最大 id（只兜"从现在起新写入"的数据，不回扫历史）；
                # 起点 >0 → 按调用方指定的 id 起扫（补某一段历史缺口时用）。
                anchor_id = int(min_index_id or 0)
                if anchor_id <= 0:
                    anchor_id = int(
                        conn.execute(
                            text("SELECT COALESCE(MAX(id), 0) FROM sys_product_doc_index")
                        ).scalar()
                        or 0
                    )
                conn.execute(
                    text(
                        """
INSERT INTO image_search_fact_sync_state(job_name, last_update_time, last_id, update_time)
VALUES(:job_name, NOW(), :anchor_id, NOW())
ON DUPLICATE KEY UPDATE last_id = VALUES(last_id), update_time = NOW()
"""
                    ),
                    {"job_name": job_name, "anchor_id": anchor_id},
                )
                watermark = anchor_id
            else:
                watermark = int(cursor["last_id"] or 0)

            # 取一批候选：水位之后、在架商品、且**没有 fact 行**的索引行。
            # LEFT JOIN fact 走 fact.index_id 的唯一键，单行等值查找，不会全表扫。
            candidates = conn.execute(
                text(
                    """
SELECT pdi.id AS index_id, pdi.product_id, pdi.doc_id
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
LEFT JOIN image_search_image_fact fact ON fact.index_id = pdi.id
WHERE pdi.id > :watermark
  AND COALESCE(p.deleted, 0) = 0
  AND fact.index_id IS NULL
ORDER BY pdi.id ASC
LIMIT :limit
"""
                ),
                {"watermark": watermark, "limit": safe_limit},
            ).mappings().all()
            if not candidates:
                # 没有候选：说明水位之后的索引行都已具备 fact 行（或被过滤掉）。
                # 必须把水位推到当前最大 id，否则下一轮会从同一个起点重扫这段
                # 区间——在 1.03 亿行的源表上，这等于每 60s 做一次长扫描。
                conn.execute(
                    text(
                        """
UPDATE image_search_fact_sync_state
SET last_id = GREATEST(
      last_id,
      (SELECT COALESCE(MAX(id), 0) FROM sys_product_doc_index)
    ),
    update_time = NOW()
WHERE job_name = :job_name
"""
                    ),
                    {"job_name": job_name},
                )
                return 0

            # 拼一条多值 INSERT IGNORE：已存在任务键的行被跳过（不改任何已有状态）。
            # task_key 与 Java 发布器/Python 播种器保持同一格式 `index:<index_id>`，
            # 三者共用 uk_task_key，天然幂等。
            values = ",".join(
                "(:k_%d, 'index', :i_%d, :p_%d, :d_%d, 0, NOW())" % (i, i, i, i)
                for i in range(len(candidates))
            )
            params = {}
            for i, row in enumerate(candidates):
                params["k_%d" % i] = "index:%s" % row["index_id"]
                params["i_%d" % i] = int(row["index_id"])
                params["p_%d" % i] = int(row["product_id"])
                params["d_%d" % i] = int(row["doc_id"])
            result = conn.execute(
                text(
                    """
INSERT IGNORE INTO image_search_sync_task(
  task_key, task_type, index_id, product_id, doc_id, status, next_retry_time
) VALUES
"""
                    + values
                ),
                params,
            )

            # 推进水位：本轮候选的最大 id 即下一轮的起点（即使有行被 IGNORE 跳过，
            # 也已经"看过"了，不需要再看）。
            max_index_id = max(int(row["index_id"]) for row in candidates)
            conn.execute(
                text(
                    """
UPDATE image_search_fact_sync_state
SET last_id = GREATEST(last_id, :max_index_id),
    last_update_time = NOW(),
    update_time = NOW()
WHERE job_name = :job_name
"""
                ),
                {"max_index_id": max_index_id, "job_name": job_name},
            )
            return int(result.rowcount or 0)

    def enqueue_historical_backfill_tasks(
        self,
        job_name: str,
        batch_size: int,
        queue_high_watermark: int,
        min_index_id: int = 1,
    ) -> int:
        """Seed a historical keyset slice of ``sys_product_doc_index``.

        游标语义（不改动）：``last_id`` 从 ``MAX(id)`` 起按 ``id DESC`` 递减，
        每轮取一窗并把游标推进到"本窗最小 id - 1"，``id <= :cursor`` 因此永不重复
        扫描已扫过的区间；``id < min_index_id`` 或本窗无行时把 ``last_id`` 归零
        （= 该 job 视为扫完）。批量上限仍是 ``batch_size``（钳到 5000）与
        队列高水位 ``queue_high_watermark``。

        **可解析性过滤（本方法此前缺失，是纯白跑的根因）**：本 feeder 直接按游标
        从 ``sys_product_doc_index`` 取行，而 worker 侧真正的取材语句
        ``fetch_product_image_index_rows`` (mysql_repo.py:1334-1376) 是
        ``RIGHT JOIN sys_product_doc_index`` + ``JOIN sys_doc`` + ``JOIN sys_product``
        + ``COALESCE(p.deleted, 0) = 0``。两侧不一致时，源行/产品/文档已被物理删除的
        ``pdi`` 行也会被灌进队列，worker 认领后落到 ``row is None`` 分支
        (sync_worker.py:879-884) —— 只 ``mark_missing_index_invalid`` + 标记任务完成，
        不产向量、不写 ES，属纯白跑。
        这里补齐与 ``enqueue_pending_index_tasks`` (mysql_repo.py:630-694) **逐字相同**
        的存在性过滤，使"灌入的任务"与"能真正产出向量的行"对齐。
        同样**不**过滤 ``d.deleted``：worker 侧也只做存在性 JOIN，
        过滤掉反而会让 fact 的 ``doc_deleted`` 永远停在 0（陈旧）。
        """
        safe_batch_size = max(1, min(int(batch_size), 5000))
        safe_high_watermark = max(safe_batch_size, int(queue_high_watermark))
        safe_min_index_id = max(1, int(min_index_id))
        state_job_name = (job_name or "sys_product_image_vector_backfill_v2")[:64]
        state_table = get_table_name("image_search_fact_sync_state")
        lock_name = f"image-search-backfill:{state_table}:{state_job_name}"[:64]

        # Only one Worker may feed a historical job at a time.  The lock is
        # connection-scoped and non-blocking so replicas immediately continue
        # consuming queued tasks instead of waiting on the cursor row.
        with self._engine.connect() as conn:
            acquired = conn.execute(
                text("SELECT GET_LOCK(:lock_name, 0)"),
                {"lock_name": lock_name},
            ).scalar()
            conn.commit()
            if int(acquired or 0) != 1:
                return 0

            try:
                conn.execute(
                    text(
                        """
INSERT IGNORE INTO image_search_fact_sync_state(job_name, last_update_time, last_id)
SELECT :job_name, NOW(), COALESCE(MAX(id), 0)
FROM sys_product_doc_index
"""
                    ),
                    {"job_name": state_job_name},
                )
                state = conn.execute(
                    text(
                        """
SELECT last_id
FROM image_search_fact_sync_state
WHERE job_name = :job_name
FOR UPDATE
"""
                    ),
                    {"job_name": state_job_name},
                ).mappings().first()
                cursor = int((state or {}).get("last_id") or 0)
                if cursor < safe_min_index_id:
                    conn.commit()
                    return 0

                active_tasks = int(
                    conn.execute(
                        text(
                            """
SELECT COUNT(*)
FROM image_search_sync_task
WHERE task_type = 'index'
  AND status IN (0, 1, 3)
"""
                        )
                    ).scalar()
                    or 0
                )
                available = min(safe_batch_size, safe_high_watermark - active_tasks)
                if available <= 0:
                    conn.commit()
                    return 0

                rows = conn.execute(
                    text(
                        """
SELECT pdi.id, pdi.product_id, pdi.doc_id
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
WHERE pdi.id <= :cursor
  AND pdi.id >= :min_index_id
  AND COALESCE(p.deleted, 0) = 0
ORDER BY pdi.id DESC
LIMIT :limit
"""
                    ),
                    {
                        "cursor": cursor,
                        "min_index_id": safe_min_index_id,
                        "limit": available,
                    },
                ).mappings().all()
                if not rows:
                    conn.execute(
                        text(
                            """
UPDATE image_search_fact_sync_state
SET last_id = 0, update_time = NOW()
WHERE job_name = :job_name
"""
                        ),
                        {"job_name": state_job_name},
                    )
                    conn.commit()
                    return 0

                conn.execute(
                    text(
                        """
INSERT INTO image_search_sync_task(
  task_key, task_type, index_id, product_id, doc_id, status, next_retry_time
) VALUES(
  :task_key, 'index', :index_id, :product_id, :doc_id, 0, NOW()
)
ON DUPLICATE KEY UPDATE
  product_id = VALUES(product_id),
  doc_id = VALUES(doc_id),
  update_time = image_search_sync_task.update_time
"""
                    ),
                    [
                        {
                            "task_key": f"index:{int(row['id'])}",
                            "index_id": int(row["id"]),
                            "product_id": int(row["product_id"]),
                            "doc_id": int(row["doc_id"]),
                        }
                        for row in rows
                    ],
                )
                next_cursor = int(rows[-1]["id"]) - 1
                conn.execute(
                    text(
                        """
UPDATE image_search_fact_sync_state
SET last_id = :next_cursor, update_time = NOW()
WHERE job_name = :job_name
"""
                    ),
                    {"job_name": state_job_name, "next_cursor": max(0, next_cursor)},
                )
                conn.commit()
                return len(rows)
            except Exception:
                conn.rollback()
                raise
            finally:
                try:
                    conn.execute(
                        text("SELECT RELEASE_LOCK(:lock_name)"),
                        {"lock_name": lock_name},
                    )
                    conn.commit()
                except Exception:
                    conn.rollback()
                    logger.exception("failed to release historical backfill lock")

    def historical_backfill_overview(
        self,
        job_name: str,
        min_index_id: int = 1,
    ) -> Dict[str, Any]:
        """Read the lightweight historical cursor without scanning image rows."""
        state_job_name = (job_name or "sys_product_image_vector_backfill_v2")[:64]
        safe_min_index_id = max(1, int(min_index_id))
        with self._engine.connect() as conn:
            source_max_index_id = int(
                conn.execute(
                    text("SELECT COALESCE(MAX(id), 0) FROM sys_product_doc_index")
                ).scalar()
                or 0
            )
            state = conn.execute(
                text(
                    """
SELECT last_id, update_time
FROM image_search_fact_sync_state
WHERE job_name = :job_name
"""
                ),
                {"job_name": state_job_name},
            ).mappings().first()
            active_task_count = int(
                conn.execute(
                    text(
                        """
SELECT COUNT(*)
FROM image_search_sync_task
WHERE task_type = 'index' AND status IN (0, 1, 3)
"""
                    )
                ).scalar()
                or 0
            )

        cursor = int((state or {}).get("last_id") or 0)
        source_index_count = max(0, source_max_index_id - safe_min_index_id + 1)
        if state is None:
            scanned_index_count = 0
            progress_percent = 0.0
        elif cursor <= 0:
            scanned_index_count = source_index_count
            progress_percent = 100.0
        else:
            scanned_index_count = max(
                0, min(source_index_count, source_max_index_id - cursor)
            )
            progress_percent = (
                100.0
                if source_index_count == 0
                else round(scanned_index_count * 100.0 / source_index_count, 4)
            )
        return {
            "jobName": state_job_name,
            "sourceMaxIndexId": source_max_index_id,
            "minIndexId": safe_min_index_id,
            "sourceIndexCount": source_index_count,
            "currentIndexId": cursor,
            "scannedIndexCount": scanned_index_count,
            "progressPercent": progress_percent,
            "completed": state is not None and cursor <= 0,
            "stateUpdateTime": (state or {}).get("update_time"),
            "activeTaskCount": active_task_count,
            "countingMode": "source_primary_key_range",
        }

    def claim_sync_tasks(self, limit: int, lease_seconds: int) -> List[SyncTaskRow]:
        token = secrets.token_hex(16)
        safe_limit = max(1, int(limit))
        safe_lease_seconds = max(1, int(lease_seconds))
        with self._engine.begin() as conn:
            # 排序有两种明确语义：
            #   fifo（默认）：先加速套餐、再 level、最后最旧任务，保持既有服务等级；
            #   newest：先按全局任务 id 倒序，避免历史高优先级任务持续挡住刚保存的图片。
            # (prio.owner_user_id IS NULL) 对普通用户恒为 1、加速用户恒为 0，
            # 所以第二个排序键只在加速用户之间生效：普通用户的相对顺序仍完全由 t.id 决定，
            # 不受 level 影响；level 为 NULL 只可能出现在第一键已分离的普通用户组内。
            #
            # newest 模式下，套餐键只作为理论上的确定性兜底（任务 id 是主键，不会并列）。
            # 这样该模式才符合“新图片优先验证”的实际含义；旧任务仍可通过切回 fifo 处理。
            # 方向经 claim_order_sql_direction 白名单映射为固定字面量（只有 ASC/DESC），
            # 不存在把配置字符串拼进 SQL 的注入面；也不要改成绑定参数（t.id * :dir 那种写法
            # 会让 MySQL 无法用主键顺序消除排序，在积压队列上退化成 filesort）。
            #
            # ⚠️ 认领必须拆步，不能合并成一条多表 UPDATE：排序键里有两个来自 JOIN
            # 的列（prio.owner_user_id / prio.level），而 MySQL 的**多表 UPDATE
            # （UPDATE ... JOIN ...）不允许 ORDER BY + LIMIT**，会直接报
            #   (1221, 'Incorrect usage of UPDATE and ORDER BY')
            # 该报错与 SYNC_CLAIM_ORDER 取值无关（两种方向都会报），后果是 worker
            # 每个周期 "sync run failed"、一条任务都领不到（心跳仍是 healthy，极隐蔽）。
            # 因此照旧镜像 bbcb54a 的三步式：
            #   ① 【只读】用同一条优先级谓词选出候选 id（ORDER BY 出现在 SELECT 上合法）；
            #   ② 【加锁】只对①选出的那 ≤limit 个 id 做**主键范围**加锁读 + 复检谓词；
            #   ③ 按这些 id 做**单表** UPDATE 打上租约（无 JOIN、无 ORDER BY、无 LIMIT）。
            #
            # ⚠️ 为什么①必须**不带** FOR UPDATE（2026-09-23 修，锁竞争）：
            # 改动前这条候选 SELECT 自己带 `FOR UPDATE SKIP LOCKED`。而 `FOR UPDATE`
            # 锁住的是**执行计划实际读到的每一行**，不是"最终 LIMIT 返回的那几行"——
            # ①的 ORDER BY 前两个键来自 JOIN（prio.*），任何索引都无法消除排序，
            # MySQL 必须先把候选全部扫出来、filesort 之后才能应用 LIMIT，
            # 于是**整段候选区间被 X 锁住**。117 实测（2026-09-23）：
            #   information_schema.innodb_trx: 一条认领语句 trx_rows_locked=196,907（另一时刻 357,650）
            #   performance_schema.data_locks: idx_image_search_sync_task_claim 上 GRANTED X 记录锁 119,174 个
            #   SHOW ENGINE INNODB STATUS: 两条认领语句**互相死锁**（一方持 473 个行锁、另一方等 38 秒）
            #   INNODB_METRICS lock_deadlocks=315；慢日志出现 Lock_time 1.09s~1.79s
            #   Innodb_row_lock_time_max=50,747ms（= innodb_lock_wait_timeout 上限）
            # 当时 pending ≈282K 行，等于**每个认领周期把整条待办队列锁一遍**，
            # 其它 worker 与业务会话全部排队等锁。
            # 把宽扫描挪进**非锁定一致性读**（①，MVCC，零行锁）之后，只有②这一小段
            # 持有行锁：锁足迹从 ~20 万行降到 ≤limit 行。②按**主键升序**取锁，与③
            # 的 PK 扫序一致，并发认领之间不再形成交叉等待（死锁的前提就是取锁顺序不一致）。
            claim_direction = self._claim_order_direction
            priority_order = "(prio.owner_user_id IS NULL) ASC, prio.level DESC"
            if self._claim_order == CLAIM_ORDER_NEWEST:
                # ``t.id`` is the unique primary key, so no two rows can tie on
                # the first ordering key.  Joining the product and priority
                # tables in newest mode therefore cannot affect the result; it
                # only turns a 16-row PK scan into a multi-million-row join and
                # filesort.  Keep the expensive priority joins exclusively for
                # FIFO mode where they actually determine service order.
                candidate_joins = ""
                candidate_order = f"t.id {claim_direction}"
            else:
                candidate_joins = f"""
LEFT JOIN sys_product_doc_index pdi
       ON pdi.id = t.index_id
LEFT JOIN sys_product prod
       ON prod.id = pdi.product_id
LEFT JOIN {self._priority_user_table} prio
       ON prio.owner_user_id = prod.create_user_id
      AND (prio.expire_time IS NULL OR prio.expire_time > NOW())
"""
                candidate_order = f"{priority_order}, t.id {claim_direction}"
            # 可认领谓词：①（只读窗口）与②（加锁复检）必须逐字一致，故只写一份。
            # 保留"status = 1 但租约已过期 → 可重认领"这一支，否则过期租约的任务永久漏掉。
            claimable_predicate = """
  (
    t.status IN (0, 3)
    OR (t.status = 1 AND t.lease_until IS NOT NULL AND t.lease_until < NOW())
  )
  AND t.task_type = 'index'
  AND t.index_id IS NOT NULL
  AND (t.next_retry_time IS NULL OR t.next_retry_time <= NOW())
"""
            # ⚠️ 加速优先的 owner 解析路径（2026-09-24 修，覆盖率缺陷）：
            #
            # 改动前这里按 `image_search_image_fact.owner_user_id` 解析 owner。但本文件
            # 所有语句都经 `app/table_namespace.text()`，测试命名空间下
            # `IMAGE_SEARCH_TABLE_SUFFIX=_test` 会把事实表改写成
            # `image_search_image_fact_test`。而**绝大多数待领任务还没有 `_test` 事实行**
            # （事实行由 worker 处理成功后才写），于是 `fact.owner_user_id` 为 NULL →
            # `prio` 关联不上 → 第一排序键恒为 1 → 加速用户的任务排不到队首。
            # 117 实测（2026-09-24，`_test` 命名空间）：203,885 条可认领任务里只有
            # **142 条**能解析出 owner ⇒ 甲方"买了加速没效果"的观感就是这里来的。
            #
            # 修法：owner 一律改走**源库**（不受 `table_namespace` 改写影响）
            # `sys_product.create_user_id`，经 `sys_product_doc_index` 按 `t.index_id` 关联。
            # 这与 worker 取材时真正使用的关系一致（`fetch_product_image_index_rows`
            # 也是 `pdi` + `sys_product`），是"任务对应哪张图、该图属于谁"的权威口径。
            # 同一实测口径下可解析 owner 的任务数：142 → **198,442**。
            #
            # ⚠️ 两个 JOIN 必须都是 **LEFT** JOIN，不能退化成 INNER：
            # `pdi` / `sys_product` 行缺失（源行或商品已被物理删除）的任务**仍然是
            # 可认领的**（改动前 `fact` 也是 LEFT JOIN，这类任务只是"没有 owner、
            # 排最后"）。改成 INNER 会把它们从候选里彻底摘掉 → 永远领不到 →
            # 长久留在 `status IN (0,1,3)` 里把队列高水位顶死。LEFT JOIN 下
            # `prod.create_user_id` 为 NULL → `prio.owner_user_id` 为 NULL →
            # 与改动前同样排在普通用户组内，判等语义完全一致。
            #
            # fifo 仍是“加速用户 → level → 最旧任务”；newest 则是全局最新任务优先。
            # 可认领谓词（含过期租约重认领那一支）、
            # ②的加锁复检、③的单表 UPDATE 与防重复认领的租约机制也全部未动。
            candidate_rows = conn.execute(
                text(f"""
SELECT t.id
FROM image_search_sync_task t
{candidate_joins}
WHERE 1 = 1 AND {claimable_predicate}
ORDER BY {candidate_order}
LIMIT :limit
"""),
                {"limit": safe_limit},
            ).scalars().all()
            if not candidate_rows:
                # 没有候选时提前返回：既省掉一次空 IN () 的 UPDATE，也让空队列周期
                # 立刻提交事务释放（本就没有加锁的行）。
                return []

            claim_params: Dict[str, Any] = {
                "token": token,
                "lease_seconds": safe_lease_seconds,
            }
            candidate_placeholders = []
            for index, row_id in enumerate(candidate_rows):
                key = f"claim_id_{index}"
                claim_params[key] = int(row_id)
                candidate_placeholders.append(f":{key}")
            # ② 加锁复检（行锁只在这里出现）：`t.id IN (...)` 是主键等值点查，
            # 计划只读这 ≤limit 行，`FOR UPDATE SKIP LOCKED` 因此只在这 ≤limit 行上
            # 取 X 锁；已被别的 worker 抢先锁住的行被 SKIP LOCKED 跳过。
            # 加锁读在 RR 下读的是**最新已提交**版本（不是①的快照），所以这里复检
            # 谓词是必要的：①不加锁，期间这些行可能已被别人认领/推进。
            locked_ids = conn.execute(
                text(f"""
SELECT t.id
FROM image_search_sync_task t
WHERE t.id IN ({','.join(candidate_placeholders)})
  AND 1 = 1 AND {claimable_predicate}
ORDER BY t.id ASC
FOR UPDATE SKIP LOCKED
"""),
                claim_params,
            ).scalars().all()
            if not locked_ids:
                return []

            claim_params = {
                "token": token,
                "lease_seconds": safe_lease_seconds,
            }
            claim_placeholders = []
            for index, row_id in enumerate(sorted(int(value) for value in locked_ids)):
                key = f"claim_id_{index}"
                claim_params[key] = row_id
                claim_placeholders.append(f":{key}")
            # 单表 UPDATE，**绝不加 ORDER BY/LIMIT**（多表才需要排序，这里候选已经排好序）。
            # 也不在这里重复 status IN (0, 3)：谓词里还包含"status = 1 但租约已过期"的
            # 重认领路径，重复加 status 条件会把这类行永久漏掉。独占性由②的行锁保证。
            conn.execute(
                text(f"""
UPDATE image_search_sync_task
SET status = 1,
    claimed_version = event_version,
    lease_token = :token,
    lease_until = DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND),
    update_time = NOW()
WHERE id IN ({','.join(claim_placeholders)})
"""),
                claim_params,
            )
            rows = conn.execute(
                text("""
SELECT id, task_key, task_type, index_id, product_id, doc_id, retry_count, lease_token
FROM image_search_sync_task
WHERE lease_token = :token
  AND status = 1
  AND task_type = 'index'
  AND index_id IS NOT NULL
ORDER BY id
"""),
                {"token": token},
            ).mappings().all()
        return [
            SyncTaskRow(
                id=int(row["id"]),
                task_key=str(row["task_key"]),
                task_type=str(row["task_type"]),
                index_id=int(row["index_id"]) if row["index_id"] is not None else None,
                product_id=int(row["product_id"]) if row["product_id"] is not None else None,
                doc_id=int(row["doc_id"]) if row["doc_id"] is not None else None,
                retry_count=int(row["retry_count"] or 0),
                lease_token=str(row["lease_token"]),
            )
            for row in rows
        ]

    def renew_sync_task_leases(self, tasks: List[SyncTaskRow], lease_seconds: int) -> int:
        if not tasks:
            return 0
        safe_lease_seconds = max(1, int(lease_seconds))
        params: Dict[str, Any] = {"lease_seconds": safe_lease_seconds}
        tuples = []
        for index, task in enumerate(tasks):
            params[f"id_{index}"] = int(task.id)
            params[f"task_key_{index}"] = task.task_key
            params[f"lease_token_{index}"] = task.lease_token
            tuples.append(
                f"(:id_{index}, :task_key_{index}, :lease_token_{index})"
            )
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
UPDATE image_search_sync_task
SET lease_until = DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND), update_time = NOW()
WHERE status = 1
  AND (id, task_key, lease_token) IN ({','.join(tuples)})
"""
                ),
                params,
            )
        return int(result.rowcount or 0)

    def renew_embedding_leases(self, items: List[Tuple[int, str]], lease_seconds: int) -> int:
        if not items:
            return 0
        safe_lease_seconds = max(1, int(lease_seconds))
        params: Dict[str, Any] = {"lease_seconds": safe_lease_seconds}
        tuples = []
        for index, (embedding_id, lease_token) in enumerate(items):
            params[f"id_{index}"] = int(embedding_id)
            params[f"lease_token_{index}"] = lease_token
            tuples.append(f"(:id_{index}, :lease_token_{index})")
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
UPDATE image_search_embedding
SET lease_until = DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND), update_time = NOW()
WHERE status = 0
  AND (id, lease_token) IN ({','.join(tuples)})
"""
                ),
                params,
            )
        return int(result.rowcount or 0)

    def complete_sync_task(self, task_id: int, task_key: str, lease_token: str) -> bool:
        with self._engine.begin() as conn:
            completed = conn.execute(
                text("""
UPDATE image_search_sync_task
SET status = CASE WHEN claimed_version = event_version THEN 2 ELSE 0 END,
    next_retry_time = CASE WHEN claimed_version = event_version THEN next_retry_time ELSE NOW() END,
    retry_count = CASE WHEN claimed_version = event_version THEN retry_count ELSE 0 END,
    lease_token = NULL,
    lease_until = NULL,
    claimed_version = NULL,
    last_error = NULL,
    update_time = NOW()
WHERE id = :id
  AND task_key = :task_key
  AND status = 1
  AND lease_token = :lease_token
"""),
                {"id": task_id, "task_key": task_key, "lease_token": lease_token},
            )
            return int(completed.rowcount or 0) == 1

    def complete_sync_tasks_batch(self, tasks: List[SyncTaskRow]) -> int:
        """Complete one claimed task batch in a single atomic transaction."""
        if not tasks:
            return 0
        params = [
            {
                "id": int(task.id),
                "task_key": task.task_key,
                "lease_token": task.lease_token,
            }
            for task in tasks
        ]
        with self._engine.begin() as conn:
            completed = conn.execute(
                text(
                    """
UPDATE image_search_sync_task
SET status = CASE WHEN claimed_version = event_version THEN 2 ELSE 0 END,
    next_retry_time = CASE WHEN claimed_version = event_version THEN next_retry_time ELSE NOW() END,
    retry_count = CASE WHEN claimed_version = event_version THEN retry_count ELSE 0 END,
    lease_token = NULL,
    lease_until = NULL,
    claimed_version = NULL,
    last_error = NULL,
    update_time = NOW()
WHERE id = :id
  AND task_key = :task_key
  AND status = 1
  AND lease_token = :lease_token
"""
                ),
                params,
            )
            if int(completed.rowcount or 0) != len(params):
                raise RuntimeError("sync task lease expired during batch completion")
        return len(params)

    def defer_sync_task(
        self,
        task_id: int,
        task_key: str,
        lease_token: str,
        reason: str,
        retry_after_seconds: int = 10,
    ) -> bool:
        """Release healthy peer contention without consuming a retry."""
        safe_retry_after_seconds = max(1, int(retry_after_seconds))
        with self._engine.begin() as conn:
            deferred = conn.execute(
                text(
                    """
UPDATE image_search_sync_task
SET status = CASE WHEN claimed_version <> event_version THEN 0 ELSE 3 END,
    next_retry_time = CASE
      WHEN claimed_version <> event_version THEN NOW()
      ELSE DATE_ADD(NOW(), INTERVAL :retry_after_seconds SECOND)
    END,
    retry_count = CASE WHEN claimed_version <> event_version THEN 0 ELSE retry_count END,
    lease_token = NULL,
    lease_until = NULL,
    last_error = CASE WHEN claimed_version <> event_version THEN NULL ELSE :reason END,
    claimed_version = NULL,
    update_time = NOW()
WHERE id = :id
  AND task_key = :task_key
  AND status = 1
  AND lease_token = :lease_token
"""
                ),
                {
                    "id": int(task_id),
                    "task_key": task_key,
                    "lease_token": lease_token,
                    "retry_after_seconds": safe_retry_after_seconds,
                    "reason": (reason or "temporarily deferred")[:500],
                },
            )
        return int(deferred.rowcount or 0) == 1

    def defer_sync_tasks_bulk(
        self,
        items: List[Tuple[int, str, str]],
        reason: str,
        retry_after_seconds: int = 1800,
    ) -> int:
        """批量把一批任务退回队列（不消耗 retry_count），用于「源站封禁」整批让路。

        输入：
            items                [(task_id, task_key, lease_token), ...]
            reason               写进 last_error 的原因（截断到 500 字符）
            retry_after_seconds  冷却到期后多少秒重新可认领（内部钳到 1..3600）
        返回：
            实际被改写的行数（租约已被别的 Worker 抢走/状态已变的行不会被改写）。

        与单条 defer_sync_task 的差异只有"合并往返"：SQL 语义完全一致（同样的
        status=3、claimed_version 比对、retry_count 不动、租约清空），
        但用 executemany 把 N 条并进一次网络往返。

        为什么需要（2026-11-01 实测）：
            熔断打开后，一轮 2000 条任务几乎全指向被封域名。逐条 defer 会变成
            2000 次独立事务往返（实测吞吐被压到约 67 条/秒），队列推进极慢，
            后面本可成功同步的图片被"饿死"。合并往返后可把同一轮降到个位数往返。
        """
        safe_retry_after_seconds = max(1, min(int(retry_after_seconds or 1), 3600))
        if not items:
            return 0
        params = [
            {
                "id": int(task_id),
                "task_key": str(task_key),
                "lease_token": str(lease_token),
                "retry_after_seconds": safe_retry_after_seconds,
                "reason": (reason or "temporarily deferred")[:500],
            }
            for task_id, task_key, lease_token in items
        ]
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    """
UPDATE image_search_sync_task
SET status = CASE WHEN claimed_version <> event_version THEN 0 ELSE 3 END,
    next_retry_time = CASE
      WHEN claimed_version <> event_version THEN NOW()
      ELSE DATE_ADD(NOW(), INTERVAL :retry_after_seconds SECOND)
    END,
    retry_count = CASE WHEN claimed_version <> event_version THEN 0 ELSE retry_count END,
    lease_token = NULL,
    lease_until = NULL,
    last_error = CASE WHEN claimed_version <> event_version THEN NULL ELSE :reason END,
    claimed_version = NULL,
    update_time = NOW()
WHERE id = :id
  AND task_key = :task_key
  AND status = 1
  AND lease_token = :lease_token
"""
                ),
                params,
            )
        rowcount = int(result.rowcount or 0) if result is not None else 0
        # 部分驱动在 executemany 下返回 -1，此时保守地按"全部成功"计，日志里能对上任务数。
        return rowcount if rowcount >= 0 else len(params)

    def fail_sync_task(
        self,
        task_id: int,
        task_key: str,
        lease_token: str,
        error_message: str,
        retry_after_seconds: int = 60,
        max_retries: int = 8,
    ) -> None:
        safe_retry_after_seconds = max(1, int(retry_after_seconds))
        with self._engine.begin() as conn:
            conn.execute(
                text("""
UPDATE image_search_sync_task
SET status = CASE
      WHEN claimed_version <> event_version THEN 0
      WHEN retry_count + 1 >= :max_retries THEN 4
      ELSE 3
    END,
    next_retry_time = CASE
      WHEN claimed_version <> event_version THEN NOW()
      WHEN retry_count + 1 >= :max_retries THEN NULL
      ELSE DATE_ADD(NOW(), INTERVAL :retry_after_seconds SECOND)
    END,
    retry_count = CASE WHEN claimed_version <> event_version THEN 0 ELSE retry_count + 1 END,
    lease_token = NULL,
    lease_until = NULL,
    last_error = CASE WHEN claimed_version <> event_version THEN NULL ELSE :error END,
    claimed_version = NULL,
    update_time = NOW()
WHERE id = :id AND task_key = :task_key AND lease_token = :lease_token
"""),
                {
                    "id": task_id,
                    "task_key": task_key,
                    "lease_token": lease_token,
                    "retry_after_seconds": safe_retry_after_seconds,
                    "max_retries": max(1, int(max_retries)),
                    "error": (error_message or "")[:500],
                },
            )

    def reset_terminal_sync_tasks(self, index_ids: List[int]) -> int:
        """Requeue terminal (status=4) canonical sync tasks for retry.

        Management-facing "fix failed" operation: only rows that reached the
        permanent-failure terminal state (status=4, task_type='index') are
        reset back to pending (0) with retries cleared.  Already-active or
        deferred tasks are left untouched.
        """
        if not index_ids:
            return 0
        ids = list(dict.fromkeys(int(value) for value in index_ids))
        params = {f"id_{i}": value for i, value in enumerate(ids)}
        placeholders = ",".join(f":id_{i}" for i in range(len(ids)))
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
UPDATE image_search_sync_task
SET status = 0,
    event_version = event_version + 1,
    claimed_version = NULL,
    lease_token = NULL,
    lease_until = NULL,
    retry_count = 0,
    next_retry_time = NOW(),
    last_error = NULL,
    update_time = NOW()
WHERE task_type = 'index'
  AND status = 4
  AND index_id IN ({placeholders})
"""
                ),
                params,
            )
            return int(result.rowcount or 0)

    def upsert_priority_users(
        self,
        entries: List[dict],
    ) -> int:
        """Insert/refresh priority sync users (加速套餐). entry keys:
        owner_user_id(int), level(int), expire_time(str|None 'YYYY-MM-DD HH:MM:SS').
        """
        if not entries:
            return 0
        values = []
        params: Dict[str, Any] = {}
        for i, entry in enumerate(entries):
            owner_user_id = int(entry.get("owner_user_id") or 0)
            if owner_user_id <= 0:
                continue
            level = max(1, int(entry.get("level") or 1))
            expire_value = entry.get("expire_time")
            params[f"owner_{i}"] = owner_user_id
            params[f"level_{i}"] = level
            params[f"expire_{i}"] = expire_value
            values.append(
                f"(:owner_{i}, :level_{i}, :expire_{i})"
            )
        if not values:
            return 0
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
INSERT INTO {self._priority_user_table}(owner_user_id, level, expire_time)
VALUES {','.join(values)}
ON DUPLICATE KEY UPDATE
  level = VALUES(level),
  expire_time = VALUES(expire_time),
  update_time = NOW()
"""
                ),
                params,
            )
            return int(result.rowcount or 0)

    def remove_priority_users(self, owner_user_ids: List[int]) -> int:
        if not owner_user_ids:
            return 0
        ids = list(dict.fromkeys(int(value) for value in owner_user_ids))
        params = {f"owner_{i}": value for i, value in enumerate(ids)}
        placeholders = ",".join(f":owner_{i}" for i in range(len(ids)))
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"DELETE FROM {self._priority_user_table} "
                    f"WHERE owner_user_id IN ({placeholders})"
                ),
                params,
            )
            return int(result.rowcount or 0)

    def list_priority_users(self) -> List[Dict[str, Any]]:
        with self._engine.begin() as conn:
            rows = conn.execute(
                text(
                    f"SELECT owner_user_id, level, expire_time FROM "
                    f"{self._priority_user_table} ORDER BY owner_user_id"
                )
            ).mappings().all()
        return [
            {
                "owner_user_id": int(row["owner_user_id"]),
                "level": int(row["level"] or 1),
                "expire_time": (
                    row["expire_time"].isoformat()
                    if row["expire_time"] is not None else None
                ),
            }
            for row in rows
        ]

    def fetch_product_image_index_rows(self, index_ids: List[int]) -> List[ProductImageIndexRow]:
        if not index_ids:
            return []
        params = {f"id_{i}": int(value) for i, value in enumerate(index_ids)}
        placeholders = ",".join(f":id_{i}" for i in range(len(index_ids)))
        sql = text(
            f"""
SELECT
  pdi.id AS index_id, pdi.product_id, pdi.doc_id, pdi.role, pdi.sort_num,
  pdi.product_status, pdi.update_time AS index_update_time,
  p.create_user_id AS owner_user_id, COALESCE(p.source_type, 9) AS source_type,
  d.storage_type, d.local_key, d.cos_key, d.oss_key, d.sha256, d.mime_type, d.ext,
  d.status AS doc_status, d.deleted AS doc_deleted,
  d.update_time AS doc_update_time,
  p.update_time AS product_update_time,
  GREATEST(pdi.update_time, d.update_time, p.update_time) AS effective_update_time,
  fact.content_sha256, fact.embedding_id, fact.embedding_status,
  CASE
    WHEN fact.index_id IS NULL THEN 1
    WHEN fact.product_id <> pdi.product_id OR fact.doc_id <> pdi.doc_id THEN 1
    WHEN fact.owner_user_id <> p.create_user_id THEN 1
    WHEN COALESCE(fact.source_type, 9) <> COALESCE(p.source_type, 9) THEN 1
    WHEN NOT (
      CONVERT(fact.ext USING utf8mb4) COLLATE utf8mb4_unicode_ci
      <=> CONVERT(d.ext USING utf8mb4) COLLATE utf8mb4_unicode_ci
    ) THEN 1
    WHEN fact.product_deleted <> 0 OR fact.doc_deleted <> COALESCE(d.deleted, 0) THEN 1
    WHEN NOT (fact.index_update_time <=> pdi.update_time) THEN 1
    WHEN NOT (fact.product_update_time <=> p.update_time) THEN 1
    WHEN NOT (fact.doc_update_time <=> d.update_time) THEN 1
    ELSE 0
  END AS fact_needs_refresh
FROM image_search_image_fact fact
RIGHT JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id
JOIN sys_doc d ON d.id = pdi.doc_id
JOIN sys_product p ON p.id = pdi.product_id
WHERE pdi.id IN ({placeholders})
  AND COALESCE(p.deleted, 0) = 0
"""
        )
        with self._engine.begin() as conn:
            rows = conn.execute(sql, params).mappings().all()
        return [self._product_image_index_from_mapping(row) for row in rows]

    def sibling_content_hashes(self, doc_ids: List[int]) -> Dict[int, "SiblingContentHash"]:
        """按 doc_id 取「已入库兄弟行」的内容哈希（2026-10-03 下载前去重）。

        背景：同一张图经常被多个商品/多个 `index_id` 引用（实测全库 3.05 行/唯一内容、
        当前积压 2.76 行/图）。这些重复行在改动前必须**先下载**才能算出 content_sha256，
        然后才发现向量已存在 → 约 2/3 的取图带宽白烧。

        本方法让 worker 在处理某行之前，就能知道"同一个 doc 的另一个索引行已经把这张图
        入库过、且当时算出的哈希是 X"——因为那个哈希是**我们自己**下载后算的，可信度不需要
        依赖源表（源表 `sys_doc.sha256` 实测 781 万行里只有 2,863 行有值）。

        取数口径：同一 `doc_id` 下**已成功入库（embedding_status=1）且 content_sha256 非空**
        的最新一行（`MAX(index_id)`），连同它的 `doc_update_time` / `product_update_time`
        一起返回，调用方据此做一致性护栏（时间戳变了说明文件可能被换过，不能复用）。
        """
        unique_ids = sorted({int(value) for value in doc_ids if value is not None})
        if not unique_ids:
            return {}
        fact_table = get_table_name("image_search_image_fact")
        result: Dict[int, SiblingContentHash] = {}
        chunk_size = 500
        for start in range(0, len(unique_ids), chunk_size):
            chunk = unique_ids[start:start + chunk_size]
            params = {f"doc_{i}": value for i, value in enumerate(chunk)}
            placeholders = ",".join(f":doc_{i}" for i in range(len(chunk)))
            sql = text(
                f"""
SELECT fact.doc_id, fact.content_sha256, fact.doc_update_time, fact.product_update_time
FROM {fact_table} fact
JOIN (
  SELECT doc_id, MAX(index_id) AS index_id
  FROM {fact_table}
  WHERE doc_id IN ({placeholders})
    AND embedding_status = 1
    AND content_sha256 IS NOT NULL
    AND content_sha256 <> ''
  GROUP BY doc_id
) picked ON picked.index_id = fact.index_id
"""
            )
            with self._engine.begin() as conn:
                rows = conn.execute(sql, params).mappings().all()
            for row in rows:
                digest = normalize_sha256(row["content_sha256"])
                if not digest:
                    continue
                result[int(row["doc_id"])] = SiblingContentHash(
                    content_sha256=digest,
                    doc_update_time=row["doc_update_time"],
                    product_update_time=row["product_update_time"],
                )
        return result

    @staticmethod
    def _product_image_index_from_mapping(row: Any) -> ProductImageIndexRow:
        return ProductImageIndexRow(
            index_id=int(row["index_id"]),
            product_id=int(row["product_id"]),
            doc_id=int(row["doc_id"]),
            role=int(row["role"] or 0),
            sort_num=int(row["sort_num"] or 0),
            product_status=int(row["product_status"] or 0),
            index_update_time=row["index_update_time"],
            owner_user_id=int(row["owner_user_id"]),
            source_type=int(row["source_type"]) if row["source_type"] is not None else None,
            storage_type=int(row["storage_type"] or 0),
            local_key=row["local_key"],
            cos_key=row["cos_key"],
            oss_key=row["oss_key"],
            sha256=row["sha256"],
            mime_type=row["mime_type"],
            ext=row["ext"],
            doc_status=int(row["doc_status"] or 0),
            doc_deleted=int(row["doc_deleted"] or 0),
            doc_update_time=row["doc_update_time"],
            effective_update_time=row["effective_update_time"],
            content_sha256=row.get("content_sha256"),
            embedding_id=int(row["embedding_id"]) if row.get("embedding_id") is not None else None,
            embedding_status=int(row.get("embedding_status") or 0),
            fact_needs_refresh=bool(row.get("fact_needs_refresh", 1)),
            product_update_time=row.get("product_update_time"),
        )

    @classmethod
    def _looks_like_video(cls, value: Optional[str]) -> bool:
        normalized = (value or "").strip().lower().split("?", 1)[0].split("#", 1)[0].rstrip("/")
        if not normalized:
            return False
        extension = normalized.rsplit(".", 1)[-1].lstrip(".")
        return extension in cls.VIDEO_EXTENSIONS

    def upsert_fact_from_source_row(
        self,
        row: ProductImageIndexRow,
        source_sha256_trusted: bool = False,
    ) -> None:
        """Materialize one task's source relation before canonical processing.

        Online Java writers publish the durable task in the same transaction as
        the product-index mutation. This bounded one-row upsert keeps the fact
        table current without enabling the expensive three-table watermark
        scanner on every worker.
        """
        content_sha256 = normalize_sha256(row.sha256) if source_sha256_trusted else None
        is_video = int(
            self._looks_like_video(row.ext)
            or self._looks_like_video(row.oss_key)
            or self._looks_like_video(row.local_key)
            or self._looks_like_video(row.cos_key)
        )
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    """
INSERT INTO image_search_image_fact(
  index_id, product_id, doc_id, owner_user_id, source_type, ext, is_video,
  product_deleted, doc_deleted, index_update_time, product_update_time,
  doc_update_time, content_sha256, embedding_status, sync_status
) VALUES(
  :index_id, :product_id, :doc_id, :owner_user_id, :source_type, :ext, :is_video,
  0, :doc_deleted, :index_update_time, :effective_update_time,
  :doc_update_time, :content_sha256, 0,
  CASE WHEN :doc_deleted = 1 OR :is_video = 1 OR :source_type = 9 THEN 3 ELSE 0 END
)
ON DUPLICATE KEY UPDATE
  embedding_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.embedding_id END,
  embedding_status = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0 ELSE image_search_image_fact.embedding_status END,
  qdrant_point_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.qdrant_point_id END,
  content_sha256 = COALESCE(VALUES(content_sha256), image_search_image_fact.content_sha256),
  product_id = VALUES(product_id), doc_id = VALUES(doc_id),
  owner_user_id = VALUES(owner_user_id), source_type = VALUES(source_type),
  ext = VALUES(ext), is_video = VALUES(is_video),
  product_deleted = 0, doc_deleted = VALUES(doc_deleted),
  index_update_time = VALUES(index_update_time),
  product_update_time = VALUES(product_update_time),
  doc_update_time = VALUES(doc_update_time),
  sync_status = CASE
    WHEN VALUES(doc_deleted) = 1 OR VALUES(is_video) = 1 OR VALUES(source_type) = 9 THEN 3
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0
    WHEN image_search_image_fact.sync_status = 3 THEN 0
    ELSE image_search_image_fact.sync_status END
"""
                ),
                {
                    "index_id": row.index_id,
                    "product_id": row.product_id,
                    "doc_id": row.doc_id,
                    "owner_user_id": row.owner_user_id,
                    "source_type": row.source_type if row.source_type is not None else 9,
                    "ext": row.ext,
                    "is_video": is_video,
                    "doc_deleted": row.doc_deleted,
                    "index_update_time": row.index_update_time,
                    "effective_update_time": row.product_update_time or row.effective_update_time,
                    "doc_update_time": row.doc_update_time,
                    "content_sha256": content_sha256,
                },
            )
            self._mark_incremental_stats_dirty(conn, [row.index_id])
        self.sync_incremental_stats([row.index_id])

    def attach_embedding_to_indexes(
        self,
        index_ids: List[int],
        content_sha256: str,
        embedding_id: int,
        metrics: Optional[ImageSizeMetrics] = None,
    ) -> int:
        """把已存在的 embedding 挂到给定 fact 行上（canonical 复用分支）。

        ``metrics`` 只在**本次确实下载并解码过这张图**时由调用方传入；为 None 时
        SQL 里六列绑定 NULL，配合 COALESCE 保留库中旧值。
        """
        if not index_ids:
            return 0
        params: Dict[str, object] = {f"id_{i}": int(value) for i, value in enumerate(index_ids)}
        params.update({"sha256": content_sha256, "embedding_id": embedding_id})
        params.update(self._image_size_bind_params(metrics))
        size_set_suffix = self._image_size_set_suffix([metrics], alias="fact")
        placeholders = ",".join(f":id_{i}" for i in range(len(index_ids)))
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
UPDATE image_search_image_fact fact
JOIN image_search_embedding embedding
  ON embedding.id = :embedding_id AND embedding.status = 1
SET fact.content_sha256 = :sha256,
    fact.embedding_id = :embedding_id,
    fact.embedding_status = 1,
    fact.sync_status = 1,
    fact.qdrant_point_id = :embedding_id,
    fact.sync_time = NOW(),
    fact.last_attempt_time = NOW(),
    fact.error_type = NULL,
    fact.error_message = NULL{size_set_suffix}
WHERE fact.index_id IN ({placeholders})
  AND (fact.content_sha256 IS NULL OR fact.content_sha256 = :sha256)
  AND fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
"""
                ),
                params,
            )
            updated = int(result.rowcount or 0)
            self._mark_incremental_stats_dirty(conn, index_ids)
        self.sync_incremental_stats(index_ids)
        return updated

    def attach_embedding_to_matching_content(
        self,
        content_sha256: str,
        embedding_id: int,
        batch_size: int = 500,
        *,
        metrics: Optional[ImageSizeMetrics] = None,
    ) -> int:
        """把同一 content_sha256 的其它引用行一起标记完成。

        ``metrics`` 是**关键字参数**（第三位 ``batch_size`` 是既有位置参数，不能占）。
        同 content_sha256 ⇒ 同一张图 ⇒ 字节数与宽高完全一致，所以调用方可以把
        本次下载到的那一份 metrics 直接扇出给这些行，同样不额外拉图。
        为 None 时六列绑定 NULL，由 COALESCE 保留旧值。
        """
        updated = 0
        safe_batch_size = max(1, min(int(batch_size), 1000))
        size_set_suffix = self._image_size_set_suffix([metrics], alias="fact")
        after_index_id = 0
        while True:
            with self._engine.begin() as conn:
                ids = conn.execute(
                    text(
                        """
SELECT fact.index_id
FROM image_search_image_fact fact
WHERE fact.content_sha256 = :sha256
  AND fact.index_id > :after_index_id
  AND fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
  AND (fact.embedding_id IS NULL OR fact.embedding_id <> :embedding_id OR fact.embedding_status <> 1)
ORDER BY fact.index_id
LIMIT :limit
"""
                    ),
                    {
                        "sha256": content_sha256,
                        "embedding_id": embedding_id,
                        "after_index_id": after_index_id,
                        "limit": safe_batch_size,
                    },
                ).scalars().all()
                index_ids = [int(value) for value in ids]
                if not index_ids:
                    return updated
                params = {f"id_{i}": value for i, value in enumerate(index_ids)}
                params["embedding_id"] = embedding_id
                params.update(self._image_size_bind_params(metrics))
                placeholders = ",".join(f":id_{i}" for i in range(len(index_ids)))
                result = conn.execute(
                    text(
                        f"""
UPDATE image_search_image_fact fact
JOIN image_search_embedding embedding
  ON embedding.id = :embedding_id AND embedding.status = 1
SET fact.embedding_id = :embedding_id,
    fact.embedding_status = 1,
    fact.sync_status = 1,
    fact.qdrant_point_id = :embedding_id,
    fact.sync_time = NOW(),
    fact.last_attempt_time = NOW(),
    fact.error_type = NULL,
    fact.error_message = NULL{size_set_suffix}
WHERE fact.index_id IN ({placeholders})
"""
                    ),
                    params,
                )
                updated += int(result.rowcount or 0)
                after_index_id = index_ids[-1]
                self._mark_incremental_stats_dirty(conn, index_ids)
            self.sync_incremental_stats(index_ids)

    def matching_content_rows(
        self,
        content_sha256: str,
        after_index_id: int = 0,
        limit: int = 500,
    ) -> List[ProductImageIndexRow]:
        """Load one keyset page of active references for legacy dual-write.

        A popular image can be referenced by far more than 5,000 product-index
        rows.  Keyset pagination avoids silently truncating those references and
        keeps each MySQL/Qdrant batch bounded.
        """
        with self._engine.begin() as conn:
            rows = conn.execute(
                text(
                    """
SELECT
  pdi.id AS index_id, pdi.product_id, pdi.doc_id, pdi.role, pdi.sort_num,
  pdi.product_status, pdi.update_time AS index_update_time,
  p.create_user_id AS owner_user_id, COALESCE(p.source_type, 9) AS source_type,
  d.storage_type, d.local_key, d.cos_key, d.oss_key, d.sha256, d.mime_type, d.ext,
  d.status AS doc_status, d.deleted AS doc_deleted,
  d.update_time AS doc_update_time,
  GREATEST(pdi.update_time, d.update_time, p.update_time) AS effective_update_time,
  fact.content_sha256, fact.embedding_id, fact.embedding_status
FROM image_search_image_fact fact
JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id
JOIN sys_doc d ON d.id = pdi.doc_id
JOIN sys_product p ON p.id = pdi.product_id
WHERE fact.content_sha256 = :sha256
  AND fact.index_id > :after_index_id
  AND fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
ORDER BY fact.index_id
LIMIT :limit
"""
                ),
                {
                    "sha256": content_sha256,
                    "after_index_id": max(0, int(after_index_id)),
                    "limit": max(1, min(int(limit), 1000)),
                },
            ).mappings().all()
        return [self._product_image_index_from_mapping(row) for row in rows]

    def resolve_products_by_embeddings(
        self,
        embedding_ids: List[int],
        owner_user_ids: Optional[List[int]] = None,
        product_status: Optional[int] = 1,
        roles: Optional[List[int]] = None,
        source_types: Optional[List[int]] = None,
        limit: int = 1000,
        image_base_url: str = "",
        image_path_prefix: str = "/api/files/",
    ) -> List[Dict[str, Any]]:
        """Expand canonical embedding ids into product image matches.

        Canonical Qdrant points intentionally carry only embedding metadata, so
        product/owner visibility is resolved from the durable MySQL projection at
        request time.
        """
        normalized_embedding_ids = list(dict.fromkeys(int(value) for value in (embedding_ids or []) if value is not None))
        if not normalized_embedding_ids:
            return []
        normalized_embedding_ids = normalized_embedding_ids[:1000]
        params: Dict[str, Any] = {
            f"embedding_id_{i}": value
            for i, value in enumerate(normalized_embedding_ids)
        }
        conditions = [
            f"f.embedding_id IN ({','.join(f':embedding_id_{i}' for i in range(len(normalized_embedding_ids)))})",
            "f.product_deleted = 0",
            "f.doc_deleted = 0",
            "f.is_video = 0",
            "f.source_type <> 9",
            "f.sync_status = 1",
        ]

        if owner_user_ids:
            normalized_owner_user_ids = list(dict.fromkeys(int(value) for value in owner_user_ids if value is not None))[:5000]
            if normalized_owner_user_ids:
                params.update({f"owner_user_id_{i}": value for i, value in enumerate(normalized_owner_user_ids)})
                conditions.append(
                    f"f.owner_user_id IN ({','.join(f':owner_user_id_{i}' for i in range(len(normalized_owner_user_ids)))})"
                )
        if product_status is not None:
            params["product_status"] = int(product_status)
            conditions.append("pdi.product_status = :product_status")
        if roles:
            normalized_roles = list(dict.fromkeys(int(value) for value in roles if value is not None))[:20]
            if normalized_roles:
                params.update({f"role_{i}": value for i, value in enumerate(normalized_roles)})
                conditions.append(f"pdi.role IN ({','.join(f':role_{i}' for i in range(len(normalized_roles)))})")
        if source_types:
            normalized_source_types = list(dict.fromkeys(int(value) for value in source_types if value is not None))[:20]
            if normalized_source_types:
                params.update({f"source_type_{i}": value for i, value in enumerate(normalized_source_types)})
                conditions.append(
                    f"f.source_type IN ({','.join(f':source_type_{i}' for i in range(len(normalized_source_types)))})"
                )

        safe_limit = max(1, min(int(limit), 10000))
        params["limit"] = safe_limit
        where_sql = "\n  AND ".join(conditions)
        with self._engine.begin() as conn:
            rows = [
                dict(row)
                for row in conn.execute(
                    text(
                        f"""
SELECT
  f.embedding_id,
  f.index_id,
  f.product_id,
  f.owner_user_id,
  f.doc_id,
  pdi.role,
  pdi.product_status,
  f.source_type,
  f.product_deleted,
  f.doc_deleted,
  f.sync_status,
  d.local_key AS localKey,
  d.cos_key AS cosKey,
  d.oss_key AS ossKey
FROM image_search_image_fact f
JOIN sys_product_doc_index pdi ON pdi.id = f.index_id
LEFT JOIN sys_doc d ON d.id = f.doc_id
WHERE {where_sql}
ORDER BY f.embedding_id, f.product_id, f.index_id
LIMIT :limit
"""
                    ),
                    params,
                ).mappings().all()
            ]

        for row in rows:
            row["matched_doc_id"] = row.get("doc_id")
            row["matched_image_url"] = self._build_image_url(row, image_base_url, image_path_prefix)
        return rows

    def mark_missing_index_invalid(self, index_id: int) -> None:
        """Close a tombstoned relation whose source index row was hard-deleted."""
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    """
UPDATE image_search_image_fact
SET product_deleted = 1,
    doc_deleted = 1,
    embedding_status = 3,
    sync_status = 3,
    last_attempt_time = NOW(),
    error_type = NULL,
    error_message = NULL,
    update_time = NOW()
WHERE index_id = :index_id
"""
                ),
                {"index_id": index_id},
            )
            self._mark_incremental_stats_dirty(conn, [index_id])
        self.sync_incremental_stats([index_id])

    @property
    def engine(self) -> Engine:
        return self._engine

    def canonical_runtime_stats(self) -> Dict[str, Any]:
        """Fail closed: management statistics must come from search_stat/Qdrant."""
        raise RuntimeError(
            "MySQL canonical statistics are disabled; read search_stat and Qdrant instead"
        )

    def find_orphan_embedding_ids(self, retention_days: int, limit: int) -> List[int]:
        with self._engine.begin() as conn:
            rows = conn.execute(
                text(
                    """
SELECT embedding.id
FROM image_search_embedding embedding
WHERE embedding.status = 1
  AND embedding.update_time < DATE_SUB(NOW(), INTERVAL :retention_days DAY)
  AND NOT EXISTS (
    SELECT 1
    FROM image_search_image_fact fact
    WHERE fact.embedding_id = embedding.id
      AND fact.product_deleted = 0
      AND fact.doc_deleted = 0
      AND fact.sync_status = 1
  )
ORDER BY embedding.id
LIMIT :limit
"""
                ),
                {
                    "retention_days": max(1, int(retention_days)),
                    "limit": max(1, min(int(limit), 5000)),
                },
            ).scalars().all()
        return [int(value) for value in rows]

    def claim_orphan_embeddings_for_gc(
        self,
        retention_days: int,
        limit: int,
        lease_seconds: int = 600,
    ) -> Tuple[str, List[int]]:
        token = secrets.token_hex(16)
        with self._engine.begin() as conn:
            rows = conn.execute(
                text(
                    """
SELECT embedding.id
FROM image_search_embedding embedding
WHERE embedding.status = 1
  AND embedding.update_time < DATE_SUB(NOW(), INTERVAL :retention_days DAY)
  AND NOT EXISTS (
    SELECT 1
    FROM image_search_image_fact fact
    WHERE fact.embedding_id = embedding.id
      AND fact.product_deleted = 0
      AND fact.doc_deleted = 0
      AND fact.sync_status = 1
  )
ORDER BY embedding.id
LIMIT :limit
FOR UPDATE
"""
                ),
                {
                    "retention_days": max(1, int(retention_days)),
                    "limit": max(1, min(int(limit), 5000)),
                },
            ).scalars().all()
            ids = [int(value) for value in rows]
            if ids:
                params = {f"id_{i}": value for i, value in enumerate(ids)}
                params.update(
                    {
                        "token": token,
                        "lease_seconds": max(60, int(lease_seconds)),
                    }
                )
                placeholders = ",".join(f":id_{i}" for i in range(len(ids)))
                conn.execute(
                    text(
                        f"""
UPDATE image_search_embedding
SET status = 4,
    lease_token = :token,
    lease_until = DATE_ADD(NOW(), INTERVAL :lease_seconds SECOND),
    update_time = NOW()
WHERE id IN ({placeholders}) AND status = 1
"""
                    ),
                    params,
                )
        return token, ids

    def complete_embedding_gc(self, embedding_ids: List[int], lease_token: str) -> int:
        return self._finish_embedding_gc(embedding_ids, lease_token, success=True)

    def abort_embedding_gc(self, embedding_ids: List[int], lease_token: str) -> int:
        return self._finish_embedding_gc(embedding_ids, lease_token, success=False)

    def _finish_embedding_gc(self, embedding_ids: List[int], lease_token: str, success: bool) -> int:
        if not embedding_ids:
            return 0
        params = {f"id_{i}": int(value) for i, value in enumerate(embedding_ids)}
        params["token"] = lease_token
        placeholders = ",".join(f":id_{i}" for i in range(len(embedding_ids)))
        if success:
            assignments = (
                "status = 3, qdrant_point_id = NULL, lease_token = NULL, lease_until = NULL, "
                "last_error = 'garbage collected after retention period', update_time = NOW()"
            )
        else:
            assignments = "status = 1, lease_token = NULL, lease_until = NULL, update_time = NOW()"
        with self._engine.begin() as conn:
            result = conn.execute(
                text(
                    f"""
UPDATE image_search_embedding
SET {assignments}
WHERE id IN ({placeholders}) AND status = 4 AND lease_token = :token
"""
                ),
                params,
            )
            return int(result.rowcount or 0)

    def image_search_overview(
        self,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
        qdrant_vector_count: Optional[int] = None,
        qdrant_valid_vector_count: Optional[int] = None,
    ) -> Dict[str, Any]:
        if not self._stats_rollup.schema_ready():
            raise RuntimeError("incremental statistics schema is not installed")
        rollup_ready = self.incremental_stats_ready()
        if not rollup_ready:
            raise RuntimeError("incremental statistics backfill is not complete")
        range_start: Optional[datetime] = None
        range_end: Optional[datetime] = None
        if not self._is_total_range(date_type):
            range_start, range_end = self._resolve_time_range(date_type, start_date, end_date)
        rollup_row = self._stats_rollup.overview(range_start, range_end)
        with self._engine.begin() as conn:
            watermark = self._get_watermark(conn)
            product_stats = self._get_product_stats(conn)
            row = self._map_rollup_overview(rollup_row)
            snapshot = self._get_snapshot_qdrant_stats(conn)
            row["qdrantVectorCount"] = snapshot.get("qdrantVectorCount")
            row["qdrantValidVectorCount"] = snapshot.get("qdrantValidVectorCount")
            if self._is_total_range(date_type):
                completed_task_time = self._get_latest_completed_sync_task_time(conn)
                if completed_task_time is not None and (
                    row.get("lastSyncTime") is None
                    or completed_task_time > row["lastSyncTime"]
                ):
                    row["lastSyncTime"] = completed_task_time

            total = self._long(row.get("totalImages"))
            unique_content_count = self._long(row.get("uniqueContentCount"))
            success = self._long(row.get("successImages"))
            pending = self._long(row.get("pendingImages"))
            failed = self._long(row.get("failedImages"))
            if qdrant_vector_count is not None:
                row["qdrantVectorCount"] = qdrant_vector_count
            if qdrant_valid_vector_count is not None:
                row["qdrantValidVectorCount"] = qdrant_valid_vector_count
            qdrant_count = row.get("qdrantVectorCount")
            gap_base = unique_content_count if unique_content_count > 0 else total
            row["syncGapImages"] = None if qdrant_count is None else gap_base - int(qdrant_count)

            result: Dict[str, Any] = {
                "jobName": self._job_name,
                "statsSource": "incremental_rollup",
                "rollupReady": rollup_ready,
                "dateType": date_type or "total",
                "snapshotUpdateTime": row.get("snapshotUpdateTime"),
                "lastUpdateTime": watermark.get("last_update_time"),
                "stateUpdateTime": row.get("lastSyncTime"),
                "watermarkStateUpdateTime": watermark.get("update_time"),
                "lastId": self._long(watermark.get("last_id")),
                "totalImages": total,
                "shouldSyncImages": total,
                "scannedImages": success + failed,
                "watermarkScannedImages": success + failed,
                "successImages": success,
                "pendingImages": pending,
                "watermarkPendingImages": pending,
                "afterWatermarkImages": pending,
                "failedImages": failed,
                "totalProducts": self._long(product_stats.get("totalProducts")),
                "activeProducts": self._long(product_stats.get("activeProducts")),
                "imageSearchProducts": self._long(row.get("imageSearchProducts")),
                "successProducts": self._long(row.get("successProducts")),
                "pendingProducts": self._long(row.get("pendingProducts")),
                "failedProducts": self._long(row.get("failedProducts")),
                "totalWatermark": self._long(row.get("lastIndexId")),
                "currentWatermark": self._long(watermark.get("last_id")),
                "totalUsers": self._long(row.get("totalUsers")),
                "completedUsers": self._long(row.get("completedUsers")),
                "remainingUsers": self._long(row.get("remainingUsers")),
                "failedUsers": self._long(row.get("failedUsers")),
                "progressPercent": row.get("progressPercent") if row.get("progressPercent") is not None else (100 if total == 0 else round(success * 100.0 / total, 2)),
                "qdrantVectorCount": row.get("qdrantVectorCount"),
                "qdrantValidVectorCount": row.get("qdrantValidVectorCount"),
                "syncGapImages": row.get("syncGapImages"),
                "imageReferenceCount": total,
                "uniqueContentCount": unique_content_count,
                "embeddingSuccessCount": self._long(row.get("embeddingSuccessCount")),
                "pendingEmbeddingCount": self._long(row.get("pendingEmbeddingCount")),
                "realPendingVectorImages": self._long(row.get("pendingEmbeddingCount")),
                "dedupeSavedCount": self._long(row.get("dedupeSavedCount")),
                "dedupeRate": row.get("dedupeRate"),
                "lastSyncTime": row.get("lastSyncTime"),
                "failureStats": ([{"errorType": "failed", "count": failed}] if failed > 0 else []),
                "failureStatsSource": "snapshot",
            }
            transfer_stats = {
                "totalImages": total,
                "normalImages": self._long(row.get("normalImages")),
                "moveImages": self._long(row.get("moveImages")),
                "oneClickTransferImages": self._long(row.get("oneClickTransferImages")),
                "batchTransferImages": self._long(row.get("batchTransferImages")),
                "autoTransferImages": self._long(row.get("autoTransferImages")),
                "manualPublishImages": self._long(row.get("manualPublishImages")),
            }
            result["transferImageStats"] = transfer_stats
            result.update(self._build_health_status(total, pending, failed, result.get("syncGapImages"), None))
            return result

    def image_search_user_stats(
        self,
        page: int = 1,
        size: int = 20,
        keyword: Optional[str] = None,
        status: Optional[str] = None,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
    ) -> Dict[str, Any]:
        safe_page = self._safe_page(page)
        safe_size = self._safe_size(size)
        if not self._stats_rollup.schema_ready():
            raise RuntimeError("incremental statistics schema is not installed")
        if not self.incremental_stats_ready():
            raise RuntimeError("incremental statistics backfill is not complete")
        start = end = None
        if not self._is_total_range(date_type):
            start, end = self._resolve_time_range(date_type, start_date, end_date)
        return self._stats_rollup.user_stats(
            safe_page, safe_size, keyword, status, start, end
        )

    def image_search_image_items(
        self,
        page: int = 1,
        size: int = 20,
        user_id: Optional[int] = None,
        status: Optional[str] = None,
        keyword: Optional[str] = None,
        transfer_source_type: Optional[str] = None,
        nickname: Optional[str] = None,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
        image_base_url: str = "",
        image_path_prefix: str = "/api/files/",
    ) -> Dict[str, Any]:
        safe_page = self._safe_page(page)
        safe_size = self._safe_size(size)
        rollup_ready = self.incremental_stats_ready()
        if not self._stats_rollup.schema_ready():
            raise RuntimeError("incremental statistics schema is not installed")
        if not rollup_ready:
            raise RuntimeError("incremental statistics backfill is not complete")
        base_table = "image_search_stats_index_projection"
        fact_where = " WHERE f.job_name = :job_name "
        params: Dict[str, Any] = {"job_name": self._job_name}
        filter_time_sql = "f.bucket_hour"
        effective_time_sql = "COALESCE(raw.index_update_time, raw.create_time)"
        joined_where = ""
        if user_id is not None:
            fact_where += " AND f.owner_user_id = :user_id "
            params["user_id"] = user_id
        if keyword:
            joined_where += " AND (CAST(f.product_id AS CHAR) LIKE :keyword OR CAST(raw.doc_id AS CHAR) LIKE :keyword OR p.name LIKE :keyword OR p.description LIKE :keyword OR d.original_name LIKE :keyword) "
            params["keyword"] = f"%{keyword.strip()}%"
        if nickname:
            joined_where += " AND (u.nickname LIKE :nickname OR u.username LIKE :nickname) "
            params["nickname"] = f"%{nickname.strip()}%"
        source_type = self._parse_source_type_filter(transfer_source_type)
        if source_type is not None:
            fact_where += " AND f.source_type = :source_type "
            params["source_type"] = source_type
        if status and status.lower() == "pending":
            fact_where += " AND f.sync_status = 0 "
        elif status and status.lower() == "failed":
            fact_where += " AND f.sync_status = 2 "
        elif status and status.lower() in ("success", "synced"):
            fact_where += " AND f.sync_status = 1 "
        if not self._is_total_range(date_type):
            start, end = self._resolve_time_range(date_type, start_date, end_date)
            fact_where += f" AND {filter_time_sql} >= :start_time AND {filter_time_sql} < :end_time "
            params["start_time"] = start
            params["end_time"] = end

        joined_from_sql = f"""
 FROM {base_table} f
 JOIN image_search_image_fact raw ON raw.index_id = f.index_id
 LEFT JOIN sys_product p ON p.id = f.product_id
 LEFT JOIN sys_doc d ON d.id = raw.doc_id
 LEFT JOIN sys_user u ON u.id = f.owner_user_id
"""
        with self._engine.begin() as conn:
            use_snapshot_total = (
                not joined_where
                and user_id is None
                and source_type is None
                and not status
                and self._is_total_range(date_type)
            )
            if use_snapshot_total:
                snapshot_table = "image_search_stats_snapshot_rollup" if rollup_ready else "image_search_stats_snapshot"
                total = self._scalar(
                    conn,
                    f"SELECT total_images FROM {snapshot_table} WHERE job_name = :job_name",
                    {"job_name": self._job_name},
                )
            elif joined_where:
                total = self._bounded_count(conn, joined_from_sql + fact_where + joined_where, params)
            else:
                total = self._bounded_count(conn, f" FROM {base_table} f" + fact_where, params)
            list_params = {**params, "limit": safe_size, "offset": (safe_page - 1) * safe_size}
            if joined_where:
                list_from_sql = joined_from_sql + fact_where + joined_where
                list_order_sql = " ORDER BY f.index_id DESC LIMIT :limit OFFSET :offset"
            else:
                list_from_sql = (
                    f" FROM (SELECT * FROM {base_table} f"
                    + fact_where
                    + " ORDER BY f.index_id DESC LIMIT :limit OFFSET :offset) f"
                    + " JOIN image_search_image_fact raw ON raw.index_id = f.index_id"
                    + " LEFT JOIN sys_product p ON p.id = f.product_id"
                    + " LEFT JOIN sys_doc d ON d.id = raw.doc_id"
                    + " LEFT JOIN sys_user u ON u.id = f.owner_user_id"
                )
                list_order_sql = " ORDER BY f.index_id DESC"
            records = [
                dict(row)
                for row in conn.execute(
                    text(
                        f"""
SELECT f.index_id AS indexId, f.product_id AS productId,
       CASE WHEN p.name IS NOT NULL AND p.name != '' THEN p.name WHEN p.description IS NOT NULL AND p.description != '' THEN SUBSTRING_INDEX(p.description, '\n', 1) ELSE NULL END AS productName,
       raw.doc_id AS docId, f.owner_user_id AS ownerUserId, u.nickname, u.username, d.original_name AS originalName,
       d.mime_type AS mimeType, raw.ext AS ext, d.local_key AS localKey, d.cos_key AS cosKey, d.oss_key AS ossKey,
       f.source_type AS sourceType,
       CASE f.source_type WHEN 1 THEN 'move' WHEN 2 THEN 'one_click_transfer' WHEN 3 THEN 'batch_transfer' WHEN 4 THEN 'auto_transfer' WHEN 5 THEN 'manual_publish' WHEN 9 THEN 'old' ELSE 'normal' END AS transferSourceType,
       CASE f.source_type WHEN 1 THEN '搬家商品' WHEN 2 THEN '一键转存' WHEN 3 THEN '批量转存' WHEN 4 THEN '自动转存' WHEN 5 THEN '手动发布' WHEN 9 THEN '旧商品' ELSE '普通商品' END AS transferSourceText,
       {effective_time_sql} AS effectiveUpdateTime,
       CASE f.sync_status WHEN 1 THEN 'success' WHEN 2 THEN 'failed' ELSE 'pending' END AS syncStatus,
       raw.error_type AS errorType, raw.error_message AS errorMessage, raw.last_attempt_time AS lastFailTime
"""
                        + list_from_sql
                        + list_order_sql
                    ),
                    list_params,
                ).mappings().all()
            ]
        for row in records:
            row["imageUrl"] = self._build_image_url(row, image_base_url, image_path_prefix)
        total_value, total_exact = total if isinstance(total, tuple) else (int(total or 0), True)
        return self._page_result(records, total_value, safe_page, safe_size, total_exact=total_exact)

    def _video_condition_sql(self) -> str:
        return f"""
(
  LOWER(TRIM(BOTH '.' FROM COALESCE(d.ext, ''))) IN ({self.VIDEO_EXTENSIONS_SQL})
  OR LOWER(TRIM(BOTH '.' FROM SUBSTRING_INDEX(
    SUBSTRING_INDEX(COALESCE(d.oss_key, d.local_key, d.cos_key, ''), '?', 1),
    '.', -1
  ))) IN ({self.VIDEO_EXTENSIONS_SQL})
)
"""

    def ensure_state_table(self) -> None:
        ddl = f"""
CREATE TABLE IF NOT EXISTS {self._state_table} (
  job_name VARCHAR(64) PRIMARY KEY,
  last_update_time DATETIME NULL,
  last_id BIGINT NULL,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        failure_ddl = f"""
CREATE TABLE IF NOT EXISTS {self._failure_table} (
  index_id BIGINT PRIMARY KEY,
  job_name VARCHAR(64) NOT NULL,
  product_id BIGINT NULL,
  doc_id BIGINT NULL,
  owner_user_id BIGINT NULL,
  error_type VARCHAR(64) NOT NULL,
  error_message VARCHAR(1000) NULL,
  retry_count INT NOT NULL DEFAULT 0,
  first_fail_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_fail_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_job_retry (job_name, retry_count),
  KEY idx_owner (owner_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        priority_ddl = f"""
CREATE TABLE IF NOT EXISTS {self._priority_user_table} (
  owner_user_id BIGINT PRIMARY KEY,
  level TINYINT NOT NULL DEFAULT 1,
  expire_time DATETIME NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        stats_ddl = """
CREATE TABLE IF NOT EXISTS vector_sync_stats_snapshot (
  job_name VARCHAR(64) PRIMARY KEY,
  total_images BIGINT NOT NULL DEFAULT 0,
  total_watermark BIGINT NOT NULL DEFAULT 0,
  pending_images BIGINT NOT NULL DEFAULT 0,
  failed_images BIGINT NOT NULL DEFAULT 0,
  total_products BIGINT NOT NULL DEFAULT 0,
  pending_products BIGINT NOT NULL DEFAULT 0,
  total_users BIGINT NOT NULL DEFAULT 0,
  remaining_users BIGINT NOT NULL DEFAULT 0,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        hourly_stats_ddl = """
CREATE TABLE IF NOT EXISTS vector_sync_stats_hourly (
  job_name VARCHAR(64) NOT NULL,
  bucket_hour DATETIME NOT NULL,
  total_images BIGINT NOT NULL DEFAULT 0,
  total_watermark BIGINT NOT NULL DEFAULT 0,
  pending_images BIGINT NOT NULL DEFAULT 0,
  failed_images BIGINT NOT NULL DEFAULT 0,
  total_products BIGINT NOT NULL DEFAULT 0,
  pending_products BIGINT NOT NULL DEFAULT 0,
  total_users BIGINT NOT NULL DEFAULT 0,
  remaining_users BIGINT NOT NULL DEFAULT 0,
  normal_images BIGINT NOT NULL DEFAULT 0,
  batch_transfer_images BIGINT NOT NULL DEFAULT 0,
  auto_transfer_images BIGINT NOT NULL DEFAULT 0,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (job_name, bucket_hour),
  KEY idx_bucket_hour (bucket_hour)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        fact_state_ddl = """
CREATE TABLE IF NOT EXISTS image_search_fact_sync_state (
  job_name VARCHAR(64) PRIMARY KEY,
  last_update_time DATETIME NULL,
  last_id BIGINT NULL,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        product_stats_ddl = """
CREATE TABLE IF NOT EXISTS product_stats_summary (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  stat_key VARCHAR(64) NOT NULL,
  total_products BIGINT NOT NULL DEFAULT 0,
  active_products BIGINT NOT NULL DEFAULT 0,
  inactive_products BIGINT NOT NULL DEFAULT 0,
  deleted_products BIGINT NOT NULL DEFAULT 0,
  normal_products BIGINT NOT NULL DEFAULT 0,
  move_products BIGINT NOT NULL DEFAULT 0,
  one_click_transfer_products BIGINT NOT NULL DEFAULT 0,
  batch_transfer_products BIGINT NOT NULL DEFAULT 0,
  auto_transfer_products BIGINT NOT NULL DEFAULT 0,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_stat_key (stat_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        image_fact_ddl = """
CREATE TABLE IF NOT EXISTS image_search_image_fact (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  index_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  doc_id BIGINT NOT NULL,
  owner_user_id BIGINT NOT NULL,
  source_type TINYINT NOT NULL DEFAULT 9,
  ext VARCHAR(32) NULL,
  is_video TINYINT NOT NULL DEFAULT 0,
  product_deleted TINYINT NOT NULL DEFAULT 0,
  doc_deleted TINYINT NOT NULL DEFAULT 0,
  content_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  embedding_id BIGINT NULL,
  embedding_status TINYINT NOT NULL DEFAULT 0,
  sync_status TINYINT NOT NULL DEFAULT 0,
  qdrant_point_id VARCHAR(128) NULL,
  index_update_time DATETIME NULL,
  product_update_time DATETIME NULL,
  doc_update_time DATETIME NULL,
  sync_time DATETIME NULL,
  last_attempt_time DATETIME NULL,
  error_type VARCHAR(64) NULL,
  error_message VARCHAR(500) NULL,
  image_bytes BIGINT NULL COMMENT '原图字节数（下载后实测；管理端换算 KB 展示）',
  image_width INT NULL COMMENT '原图像素宽度（解码后实测）',
  image_height INT NULL COMMENT '原图像素高度（解码后实测）',
  embed_width INT NULL COMMENT '向量化输入宽度；NULL=原图直接向量化（未触发图片大小优化）',
  embed_height INT NULL COMMENT '向量化输入高度；NULL=原图直接向量化（未触发图片大小优化）',
  embed_max_pixels INT NULL COMMENT '本次生效的向量化像素预算（当时的 IMAGE_MAX_EMBED_PIXELS）',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_index_id (index_id),
  KEY idx_status (sync_status),
  KEY idx_owner_status (owner_user_id, sync_status),
  KEY idx_product (product_id),
  KEY idx_doc (doc_id),
  KEY idx_image_fact_embedding_scope (embedding_id, owner_user_id, product_deleted, doc_deleted, sync_status),
  KEY idx_image_fact_content_sha256 (content_sha256, index_id),
  KEY idx_source_type (source_type),
  KEY idx_pool (product_deleted, doc_deleted, is_video),
  KEY idx_update_time (index_update_time),
  KEY idx_image_items_latest (product_deleted, doc_deleted, is_video, index_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        image_snapshot_ddl = """
CREATE TABLE IF NOT EXISTS image_search_stats_snapshot (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_name VARCHAR(64) NOT NULL,
  total_images BIGINT NOT NULL DEFAULT 0,
  success_images BIGINT NOT NULL DEFAULT 0,
  pending_images BIGINT NOT NULL DEFAULT 0,
  failed_images BIGINT NOT NULL DEFAULT 0,
  image_search_products BIGINT NOT NULL DEFAULT 0,
  success_products BIGINT NOT NULL DEFAULT 0,
  pending_products BIGINT NOT NULL DEFAULT 0,
  failed_products BIGINT NOT NULL DEFAULT 0,
  total_users BIGINT NOT NULL DEFAULT 0,
  completed_users BIGINT NOT NULL DEFAULT 0,
  remaining_users BIGINT NOT NULL DEFAULT 0,
  failed_users BIGINT NOT NULL DEFAULT 0,
  normal_images BIGINT NOT NULL DEFAULT 0,
  move_images BIGINT NOT NULL DEFAULT 0,
  one_click_transfer_images BIGINT NOT NULL DEFAULT 0,
  batch_transfer_images BIGINT NOT NULL DEFAULT 0,
  auto_transfer_images BIGINT NOT NULL DEFAULT 0,
  manual_publish_images BIGINT NOT NULL DEFAULT 0,
  qdrant_vector_count BIGINT NULL,
  qdrant_valid_vector_count BIGINT NULL,
  sync_gap_images BIGINT NULL,
  unique_content_count BIGINT NOT NULL DEFAULT 0,
  embedding_success_count BIGINT NOT NULL DEFAULT 0,
  pending_embedding_count BIGINT NOT NULL DEFAULT 0,
  dedupe_saved_count BIGINT NOT NULL DEFAULT 0,
  dedupe_rate DECIMAL(8,4) NOT NULL DEFAULT 0,
  last_index_id BIGINT NULL,
  last_sync_time DATETIME NULL,
  progress_percent DECIMAL(6,2) NOT NULL DEFAULT 0,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_job_name (job_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        image_hourly_ddl = """
CREATE TABLE IF NOT EXISTS image_search_stats_hourly (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_name VARCHAR(64) NOT NULL,
  bucket_hour DATETIME NOT NULL,
  total_images BIGINT NOT NULL DEFAULT 0,
  success_images BIGINT NOT NULL DEFAULT 0,
  pending_images BIGINT NOT NULL DEFAULT 0,
  failed_images BIGINT NOT NULL DEFAULT 0,
  image_search_products BIGINT NOT NULL DEFAULT 0,
  total_users BIGINT NOT NULL DEFAULT 0,
  normal_images BIGINT NOT NULL DEFAULT 0,
  move_images BIGINT NOT NULL DEFAULT 0,
  one_click_transfer_images BIGINT NOT NULL DEFAULT 0,
  batch_transfer_images BIGINT NOT NULL DEFAULT 0,
  auto_transfer_images BIGINT NOT NULL DEFAULT 0,
  manual_publish_images BIGINT NOT NULL DEFAULT 0,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_job_hour (job_name, bucket_hour),
  KEY idx_bucket_hour (bucket_hour)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        image_user_ddl = """
CREATE TABLE IF NOT EXISTS image_search_user_stats (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_name VARCHAR(64) NOT NULL,
  owner_user_id BIGINT NOT NULL,
  total_images BIGINT NOT NULL DEFAULT 0,
  success_images BIGINT NOT NULL DEFAULT 0,
  pending_images BIGINT NOT NULL DEFAULT 0,
  failed_images BIGINT NOT NULL DEFAULT 0,
  image_search_products BIGINT NOT NULL DEFAULT 0,
  success_products BIGINT NOT NULL DEFAULT 0,
  pending_products BIGINT NOT NULL DEFAULT 0,
  failed_products BIGINT NOT NULL DEFAULT 0,
  normal_images BIGINT NOT NULL DEFAULT 0,
  move_images BIGINT NOT NULL DEFAULT 0,
  one_click_transfer_images BIGINT NOT NULL DEFAULT 0,
  batch_transfer_images BIGINT NOT NULL DEFAULT 0,
  auto_transfer_images BIGINT NOT NULL DEFAULT 0,
  manual_publish_images BIGINT NOT NULL DEFAULT 0,
  latest_sync_time DATETIME NULL,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_job_user (job_name, owner_user_id),
  KEY idx_pending (pending_images),
  KEY idx_failed (failed_images)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"""
        with self._engine.begin() as conn:
            self._ensure_product_source_columns(conn)
            conn.execute(text(ddl))
            conn.execute(text(failure_ddl))
            conn.execute(text(priority_ddl))
            conn.execute(text(stats_ddl))
            conn.execute(text(hourly_stats_ddl))
            conn.execute(text(fact_state_ddl))
            conn.execute(text(product_stats_ddl))
            conn.execute(text(image_fact_ddl))
            conn.execute(text(image_snapshot_ddl))
            conn.execute(text(image_hourly_ddl))
            conn.execute(text(image_user_ddl))
            self._ensure_index(
                conn,
                "image_search_image_fact",
                "idx_image_items_latest",
                "product_deleted, doc_deleted, is_video, index_id",
            )
            conn.execute(
                text(
                    f"""
DELETE f
FROM {self._failure_table} f
JOIN sys_doc d ON d.id = f.doc_id
WHERE {self._video_condition_sql()}
"""
                )
            )
            conn.execute(
                text(
                    f"""
INSERT INTO {self._state_table}(job_name, last_update_time, last_id)
VALUES (:job_name, :last_update_time, :last_id)
ON DUPLICATE KEY UPDATE job_name = job_name
"""
                ),
                {"job_name": self._job_name, "last_update_time": datetime(1970, 1, 1), "last_id": 0},
            )
            conn.execute(
                text(
                    """
INSERT INTO image_search_fact_sync_state(job_name, last_update_time, last_id)
VALUES (:job_name, :last_update_time, :last_id)
ON DUPLICATE KEY UPDATE job_name = job_name
"""
                ),
                {"job_name": self._job_name, "last_update_time": datetime.now(), "last_id": 0},
            )

    def _ensure_product_source_columns(self, conn) -> None:
        source_type_exists = conn.execute(
            text(
                """
SELECT COUNT(*)
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'sys_product'
  AND COLUMN_NAME = 'source_type'
"""
            )
        ).scalar_one()
        if int(source_type_exists or 0) == 0:
            conn.execute(
                text(
                    """
ALTER TABLE sys_product
ADD COLUMN source_type TINYINT NOT NULL DEFAULT 9 COMMENT '来源类型：0普通 1搬家 2一键转存 3批量转存 4自动转存 9旧商品'
"""
                )
            )
        source_product_id_exists = conn.execute(
            text(
                """
SELECT COUNT(*)
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'sys_product'
  AND COLUMN_NAME = 'source_product_id'
"""
            )
        ).scalar_one()
        if int(source_product_id_exists or 0) == 0:
            conn.execute(
                text(
                    """
ALTER TABLE sys_product
ADD COLUMN source_product_id VARCHAR(128) NULL COMMENT '来源商品ID，本库商品ID或外部商品ID'
"""
                )
            )

    def _ensure_index(self, conn, table_name: str, index_name: str, columns_sql: str) -> None:
        exists = conn.execute(
            text(
                """
SELECT COUNT(*)
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = :table_name
  AND INDEX_NAME = :index_name
"""
            ),
            {"table_name": table_name, "index_name": index_name},
        ).scalar_one()
        if int(exists or 0) == 0:
            conn.execute(text(f"ALTER TABLE {table_name} ADD INDEX {index_name} ({columns_sql})"))

    def refresh_stats_snapshot(
        self,
        refresh_facts: bool = False,
        qdrant_vector_count: Optional[int] = None,
        qdrant_valid_vector_count: Optional[int] = None,
        lock_timeout_seconds: int = 0,
    ) -> bool:
        if refresh_facts:
            raise ValueError(
                "online full statistics rebuild is disabled; use an offline maintenance migration"
            )
        lock_name = f"vector_stats_refresh:{self._job_name}"
        with self._engine.connect() as lock_conn:
            acquired = lock_conn.execute(
                text("SELECT GET_LOCK(:lock_name, :timeout_seconds)"),
                {"lock_name": lock_name, "timeout_seconds": max(0, int(lock_timeout_seconds))},
            ).scalar_one()
            if int(acquired or 0) != 1:
                return False
            try:
                self.refresh_qdrant_snapshot_only(qdrant_vector_count, qdrant_valid_vector_count)
                return True
            finally:
                lock_conn.execute(
                    text("SELECT RELEASE_LOCK(:lock_name)"),
                    {"lock_name": lock_name},
                )

    def refresh_qdrant_snapshot_only(
        self,
        qdrant_vector_count: Optional[int],
        qdrant_valid_vector_count: Optional[int],
    ) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    """
UPDATE image_search_stats_snapshot snapshot
LEFT JOIN (
  SELECT MAX(update_time) AS completed_task_time
  FROM image_search_sync_task
  WHERE task_type = 'index' AND status = 2
) completed_task ON 1 = 1
SET snapshot.qdrant_vector_count = COALESCE(:qdrant_vector_count, snapshot.qdrant_vector_count),
    snapshot.qdrant_valid_vector_count = COALESCE(:qdrant_valid_vector_count, snapshot.qdrant_valid_vector_count),
    sync_gap_images = CASE
      WHEN :qdrant_vector_count IS NULL THEN snapshot.sync_gap_images
      WHEN snapshot.unique_content_count > 0 THEN snapshot.unique_content_count - :qdrant_vector_count
      ELSE snapshot.total_images - :qdrant_vector_count
    END,
    snapshot.last_sync_time = CASE
      WHEN completed_task.completed_task_time IS NULL THEN snapshot.last_sync_time
      WHEN snapshot.last_sync_time IS NULL OR completed_task.completed_task_time > snapshot.last_sync_time
        THEN completed_task.completed_task_time
      ELSE snapshot.last_sync_time
    END,
    snapshot.update_time = NOW()
WHERE snapshot.job_name = :job_name
"""
                ),
                {
                    "job_name": self._job_name,
                    "qdrant_vector_count": qdrant_vector_count,
                    "qdrant_valid_vector_count": qdrant_valid_vector_count,
                },
            )
            conn.execute(
                text(
                    """
UPDATE image_search_stats_snapshot_rollup
SET update_time = NOW()
WHERE job_name = :job_name
"""
                ),
                {"job_name": self._job_name},
            )

    def refresh_product_stats_summary(self) -> None:
        sql = text(
            """
INSERT INTO product_stats_summary(
  stat_key, total_products, active_products, inactive_products, deleted_products,
  normal_products, move_products, one_click_transfer_products, batch_transfer_products, auto_transfer_products
)
SELECT
  'total' AS stat_key,
  COALESCE(SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END), 0) AS total_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END), 0) AS active_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND status <> 1 THEN 1 ELSE 0 END), 0) AS inactive_products,
  COALESCE(SUM(CASE WHEN deleted = 1 THEN 1 ELSE 0 END), 0) AS deleted_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND COALESCE(source_type, 9) = 0 THEN 1 ELSE 0 END), 0) AS normal_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND COALESCE(source_type, 9) = 1 THEN 1 ELSE 0 END), 0) AS move_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND COALESCE(source_type, 9) = 2 THEN 1 ELSE 0 END), 0) AS one_click_transfer_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND COALESCE(source_type, 9) = 3 THEN 1 ELSE 0 END), 0) AS batch_transfer_products,
  COALESCE(SUM(CASE WHEN deleted = 0 AND COALESCE(source_type, 9) = 4 THEN 1 ELSE 0 END), 0) AS auto_transfer_products
FROM sys_product
ON DUPLICATE KEY UPDATE
  total_products = VALUES(total_products),
  active_products = VALUES(active_products),
  inactive_products = VALUES(inactive_products),
  deleted_products = VALUES(deleted_products),
  normal_products = VALUES(normal_products),
  move_products = VALUES(move_products),
  one_click_transfer_products = VALUES(one_click_transfer_products),
  batch_transfer_products = VALUES(batch_transfer_products),
  auto_transfer_products = VALUES(auto_transfer_products)
"""
        )
        with self._engine.begin() as conn:
            conn.execute(sql)

    def refresh_image_search_image_fact(self) -> None:
        video_condition = self._video_condition_sql()
        sql = text(
            f"""
INSERT INTO image_search_image_fact (
  index_id, product_id, doc_id, owner_user_id, source_type, ext, is_video,
  product_deleted, doc_deleted, index_update_time, product_update_time,
  doc_update_time, content_sha256, embedding_status, sync_status
)
SELECT
  pdi.id,
  pdi.product_id,
  pdi.doc_id,
  p.create_user_id,
  COALESCE(p.source_type, 9),
  d.ext,
  CASE
    WHEN {video_condition}
    THEN 1 ELSE 0
  END,
  COALESCE(p.deleted, 0),
  COALESCE(d.deleted, 0),
  pdi.update_time,
  p.update_time,
  d.update_time,
  d.sha256,
  0,
  CASE
    WHEN COALESCE(p.deleted, 0) = 1
      OR COALESCE(d.deleted, 0) = 1
      OR COALESCE(p.source_type, 9) = 9
      OR {video_condition}
    THEN 3 ELSE 0
  END
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
ON DUPLICATE KEY UPDATE
  embedding_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.embedding_id END,
  embedding_status = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0 ELSE image_search_image_fact.embedding_status END,
  qdrant_point_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.qdrant_point_id END,
  sync_status = CASE
    WHEN VALUES(product_deleted) = 1 OR VALUES(doc_deleted) = 1 OR VALUES(is_video) = 1 OR VALUES(source_type) = 9 THEN 3
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0
    WHEN image_search_image_fact.sync_status = 3 THEN 0
    ELSE image_search_image_fact.sync_status END,
  content_sha256 = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id) THEN VALUES(content_sha256)
    WHEN VALUES(content_sha256) IS NOT NULL THEN VALUES(content_sha256)
    ELSE image_search_image_fact.content_sha256 END,
  product_id = VALUES(product_id),
  doc_id = VALUES(doc_id),
  owner_user_id = VALUES(owner_user_id),
  source_type = VALUES(source_type),
  ext = VALUES(ext),
  is_video = VALUES(is_video),
  product_deleted = VALUES(product_deleted),
  doc_deleted = VALUES(doc_deleted),
  index_update_time = VALUES(index_update_time),
  product_update_time = VALUES(product_update_time),
  doc_update_time = VALUES(doc_update_time)
"""
        )
        with self._engine.begin() as conn:
            conn.execute(sql)
            conn.execute(
                text(
                    """
UPDATE image_search_image_fact fact
LEFT JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id
SET fact.product_deleted = 1,
    fact.doc_deleted = 1,
    fact.embedding_status = 3,
    fact.sync_status = 3,
    fact.last_attempt_time = NOW(),
    fact.update_time = NOW()
WHERE pdi.id IS NULL AND fact.sync_status <> 3
"""
                )
            )
            cursor = conn.execute(
                text(
                    """
SELECT GREATEST(pdi.update_time, p.update_time, d.update_time) AS effective_update_time,
       pdi.id AS index_id
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
ORDER BY effective_update_time DESC, pdi.id DESC
LIMIT 1
"""
                )
            ).mappings().first()
            if cursor:
                conn.execute(
                    text(
                        """
UPDATE image_search_fact_sync_state
SET last_update_time = :last_update_time, last_id = :last_id, update_time = NOW()
WHERE job_name = :job_name
"""
                    ),
                    {
                        "job_name": self._job_name,
                        "last_update_time": cursor["effective_update_time"],
                        "last_id": int(cursor["index_id"]),
                    },
                )

    def refresh_image_search_image_fact_incremental(self, limit: int = 1000) -> int:
        """Upsert only changed product-image relations using a source watermark.

        This is the normal synchronization path.  It avoids the historical
        full-table JOIN and leaves explicit ``refresh_image_search_image_fact``
        for administrator-triggered rebuilds only.
        """
        safe_limit = max(1, min(int(limit), 10000))
        with self._engine.begin() as conn:
            cursor = conn.execute(
                text(
                    """
SELECT last_update_time, last_id
FROM image_search_fact_sync_state
WHERE job_name = :job_name
FOR UPDATE
"""
                ),
                {"job_name": self._job_name},
            ).mappings().first()
            watermark_time = cursor["last_update_time"] if cursor and cursor["last_update_time"] else datetime(1970, 1, 1)
            watermark_id = int(cursor["last_id"] or 0) if cursor else 0
            video_condition = self._video_condition_sql()
            rows = conn.execute(
                text(
                    f"""
SELECT
  pdi.id AS index_id, pdi.product_id, pdi.doc_id,
  pdi.role, pdi.sort_num, pdi.product_status,
  p.create_user_id AS owner_user_id, COALESCE(p.source_type, 9) AS source_type,
  d.ext, d.sha256 AS content_sha256,
  CASE WHEN {video_condition} THEN 1 ELSE 0 END AS is_video,
  COALESCE(p.deleted, 0) AS product_deleted,
  COALESCE(d.deleted, 0) AS doc_deleted,
  pdi.update_time AS index_update_time,
  p.update_time AS product_update_time,
  d.update_time AS doc_update_time,
  GREATEST(pdi.update_time, p.update_time, d.update_time) AS effective_update_time
FROM sys_product_doc_index pdi
JOIN sys_product p ON p.id = pdi.product_id
JOIN sys_doc d ON d.id = pdi.doc_id
WHERE (
    pdi.update_time > :watermark_time
    OR p.update_time > :watermark_time
    OR d.update_time > :watermark_time
    OR (GREATEST(pdi.update_time, p.update_time, d.update_time) = :watermark_time AND pdi.id > :watermark_id)
  )
ORDER BY effective_update_time ASC, pdi.id ASC
LIMIT :limit
"""
                ),
                {
                    "watermark_time": watermark_time,
                    "watermark_id": watermark_id,
                    "limit": safe_limit,
                },
            ).mappings().all()
            if not rows:
                return 0

            upsert_template = """
INSERT INTO image_search_image_fact(
  index_id, product_id, doc_id, owner_user_id, source_type, ext, is_video,
  product_deleted, doc_deleted, index_update_time, product_update_time,
  doc_update_time, content_sha256, embedding_status, sync_status
) VALUES
{values_clause}
ON DUPLICATE KEY UPDATE
  embedding_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.embedding_id END,
  embedding_status = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0 ELSE image_search_image_fact.embedding_status END,
  qdrant_point_id = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN NULL ELSE image_search_image_fact.qdrant_point_id END,
  sync_status = CASE
    WHEN VALUES(product_deleted) = 1 OR VALUES(doc_deleted) = 1 OR VALUES(is_video) = 1 OR VALUES(source_type) = 9 THEN 3
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id)
      OR (VALUES(content_sha256) IS NOT NULL AND COALESCE(image_search_image_fact.content_sha256, '') <> VALUES(content_sha256))
    THEN 0
    WHEN image_search_image_fact.sync_status = 3 THEN 0
    ELSE image_search_image_fact.sync_status END,
  content_sha256 = CASE
    WHEN image_search_image_fact.doc_id <> VALUES(doc_id) THEN VALUES(content_sha256)
    WHEN VALUES(content_sha256) IS NOT NULL THEN VALUES(content_sha256)
    ELSE image_search_image_fact.content_sha256 END,
  product_id = VALUES(product_id),
  doc_id = VALUES(doc_id),
  owner_user_id = VALUES(owner_user_id),
  source_type = VALUES(source_type),
  ext = VALUES(ext),
  is_video = VALUES(is_video),
  product_deleted = VALUES(product_deleted),
  doc_deleted = VALUES(doc_deleted),
  index_update_time = VALUES(index_update_time),
  product_update_time = VALUES(product_update_time),
  doc_update_time = VALUES(doc_update_time)
"""
            last = rows[-1]
            # 多行合并（2026-09-23 修，性能）：原先是
            # ``for row in rows: conn.execute(upsert, dict(row))`` 逐行往返，
            # ``limit`` 默认 1000 → 一个事务里 1000 次 round-trip、1000 次
            # 唯一键探测 + 索引维护。实测这条**单行** upsert 的 digest 是
            # 141,152 次 / 平均 45.5ms / 合计 6,419s。
            # 现在每个语句拼 ``_FACT_UPSERT_CHUNK`` 行 VALUES，round-trip 次数
            # 降到 1/chunk。``VALUES(col)`` 在多行 INSERT 里按"当前正在插入的那一行"
            # 取值，所以逐行语义与逐行语句完全一致（唯一键冲突也逐行判定）。
            for offset in range(0, len(rows), _FACT_UPSERT_CHUNK):
                chunk = rows[offset : offset + _FACT_UPSERT_CHUNK]
                chunk_params: Dict[str, Any] = {}
                tuples = []
                for index, row in enumerate(chunk):
                    tuples.append(
                        "("
                        f":index_id_{index}, :product_id_{index}, :doc_id_{index},"
                        f" :owner_user_id_{index}, :source_type_{index}, :ext_{index},"
                        f" :is_video_{index}, :product_deleted_{index},"
                        f" :doc_deleted_{index}, :index_update_time_{index},"
                        f" :product_update_time_{index}, :doc_update_time_{index},"
                        f" :content_sha256_{index}, 0,"
                        f" CASE WHEN :product_deleted_{index} = 1"
                        f" OR :doc_deleted_{index} = 1 OR :is_video_{index} = 1"
                        f" OR :source_type_{index} = 9 THEN 3 ELSE 0 END)"
                    )
                    for key, value in dict(row).items():
                        chunk_params[f"{key}_{index}"] = value
                conn.execute(
                    text(upsert_template.format(values_clause=",\n".join(tuples))),
                    chunk_params,
                )
            conn.execute(
                text(
                    """
UPDATE image_search_fact_sync_state
SET last_update_time = :last_update_time, last_id = :last_id, update_time = NOW()
WHERE job_name = :job_name
"""
                ),
                {
                    "job_name": self._job_name,
                    "last_update_time": last["effective_update_time"],
                    "last_id": int(last["index_id"]),
                },
            )
            changed_index_ids = [int(row["index_id"]) for row in rows]
            self._mark_incremental_stats_dirty(conn, changed_index_ids)
        self.sync_incremental_stats(changed_index_ids)
        return len(changed_index_ids)

    def mark_image_synced(
        self,
        row: ProductImageIndexRow,
        metrics: Optional[ImageSizeMetrics] = None,
    ) -> None:
        """标记一行图片同步成功；同时落地本次实测的图片大小（管理端可见性用）。

        ``metrics`` 来自既有取图/解码流程（不额外拉图），见 ``app/image_size.measure_image``。
        采集列尚未迁移时自动跳过这几列，保持与改动前完全一致的写入。
        """
        size_set_clause = ""
        params: Dict[str, object] = {"index_id": row.index_id, "point_id": str(row.index_id)}
        if metrics is not None and self.image_size_columns_available():
            size_set_clause = (
                "    image_bytes = COALESCE(:image_bytes, image_bytes),\n"
                "    image_width = COALESCE(:image_width, image_width),\n"
                "    image_height = COALESCE(:image_height, image_height),\n"
                "    embed_width = :embed_width,\n"
                "    embed_height = :embed_height,\n"
                "    embed_max_pixels = COALESCE(:embed_max_pixels, embed_max_pixels),\n"
            )
            params.update(metrics.as_params())
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    f"""
UPDATE image_search_image_fact
SET sync_status = 1,
    qdrant_point_id = :point_id,
    sync_time = NOW(),
    last_attempt_time = NOW(),
    error_type = NULL,
    error_message = NULL,
{size_set_clause}WHERE index_id = :index_id
"""
                ),
                params,
            )
            self._mark_incremental_stats_dirty(conn, [row.index_id])
        self.sync_incremental_stats([row.index_id])

    def mark_image_deleted_or_invalid(self, row: ProductImageIndexRow) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    """
UPDATE image_search_image_fact
SET sync_status = 3,
    last_attempt_time = NOW(),
    error_type = NULL,
    error_message = NULL
WHERE index_id = :index_id
"""
                ),
                {"index_id": row.index_id},
            )
            self._mark_incremental_stats_dirty(conn, [row.index_id])
        self.sync_incremental_stats([row.index_id])

    def mark_image_failed(self, row: ProductImageIndexRow, error_type: str, error_message: str) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    """
UPDATE image_search_image_fact
SET sync_status = 2,
    last_attempt_time = NOW(),
    error_type = :error_type,
    error_message = :error_message
WHERE index_id = :index_id
"""
                ),
                {
                    "index_id": row.index_id,
                    "error_type": error_type,
                    "error_message": (error_message or "")[:500],
                },
            )
            self._mark_incremental_stats_dirty(conn, [row.index_id])
        self.sync_incremental_stats([row.index_id])

    def refresh_image_search_stats_hourly(self) -> None:
        with self._engine.begin() as conn:
            conn.execute(text("DELETE FROM image_search_stats_hourly WHERE job_name = :job_name"), {"job_name": self._job_name})
            conn.execute(
                text(
                    """
INSERT INTO image_search_stats_hourly(
  job_name, bucket_hour, total_images, success_images, pending_images, failed_images,
  image_search_products, total_users, normal_images, move_images, one_click_transfer_images,
  batch_transfer_images, auto_transfer_images, manual_publish_images
)
SELECT
  :job_name AS job_name,
  STR_TO_DATE(DATE_FORMAT(COALESCE(index_update_time, create_time), '%Y-%m-%d %H:00:00'), '%Y-%m-%d %H:%i:%s') AS bucket_hour,
  COUNT(*) AS total_images,
  COALESCE(SUM(CASE WHEN sync_status = 1 THEN 1 ELSE 0 END), 0) AS success_images,
  COALESCE(SUM(CASE WHEN sync_status = 0 THEN 1 ELSE 0 END), 0) AS pending_images,
  COALESCE(SUM(CASE WHEN sync_status = 2 THEN 1 ELSE 0 END), 0) AS failed_images,
  COUNT(DISTINCT product_id) AS image_search_products,
  COUNT(DISTINCT owner_user_id) AS total_users,
  COALESCE(SUM(CASE WHEN source_type = 0 THEN 1 ELSE 0 END), 0) AS normal_images,
  COALESCE(SUM(CASE WHEN source_type = 1 THEN 1 ELSE 0 END), 0) AS move_images,
  COALESCE(SUM(CASE WHEN source_type = 2 THEN 1 ELSE 0 END), 0) AS one_click_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 3 THEN 1 ELSE 0 END), 0) AS batch_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 4 THEN 1 ELSE 0 END), 0) AS auto_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 5 THEN 1 ELSE 0 END), 0) AS manual_publish_images
FROM image_search_image_fact
WHERE product_deleted = 0 AND doc_deleted = 0 AND is_video = 0 AND source_type <> 9
GROUP BY bucket_hour
"""
                ),
                {"job_name": self._job_name},
            )

    def refresh_image_search_user_stats(self) -> None:
        with self._engine.begin() as conn:
            conn.execute(text("DELETE FROM image_search_user_stats WHERE job_name = :job_name"), {"job_name": self._job_name})
            conn.execute(
                text(
                    """
INSERT INTO image_search_user_stats(
  job_name, owner_user_id, total_images, success_images, pending_images, failed_images,
  image_search_products, success_products, pending_products, failed_products,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images,
  auto_transfer_images, manual_publish_images, latest_sync_time
)
SELECT
  :job_name AS job_name,
  owner_user_id,
  COUNT(*) AS total_images,
  COALESCE(SUM(CASE WHEN sync_status = 1 THEN 1 ELSE 0 END), 0) AS success_images,
  COALESCE(SUM(CASE WHEN sync_status = 0 THEN 1 ELSE 0 END), 0) AS pending_images,
  COALESCE(SUM(CASE WHEN sync_status = 2 THEN 1 ELSE 0 END), 0) AS failed_images,
  COUNT(DISTINCT product_id) AS image_search_products,
  COUNT(DISTINCT CASE WHEN product_id NOT IN (
    SELECT product_id FROM image_search_image_fact
    WHERE product_deleted = 0 AND doc_deleted = 0 AND is_video = 0 AND source_type <> 9 AND sync_status IN (0, 2)
  ) THEN product_id END) AS success_products,
  COUNT(DISTINCT CASE WHEN sync_status = 0 THEN product_id END) AS pending_products,
  COUNT(DISTINCT CASE WHEN sync_status = 2 THEN product_id END) AS failed_products,
  COALESCE(SUM(CASE WHEN source_type = 0 THEN 1 ELSE 0 END), 0) AS normal_images,
  COALESCE(SUM(CASE WHEN source_type = 1 THEN 1 ELSE 0 END), 0) AS move_images,
  COALESCE(SUM(CASE WHEN source_type = 2 THEN 1 ELSE 0 END), 0) AS one_click_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 3 THEN 1 ELSE 0 END), 0) AS batch_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 4 THEN 1 ELSE 0 END), 0) AS auto_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 5 THEN 1 ELSE 0 END), 0) AS manual_publish_images,
  MAX(sync_time) AS latest_sync_time
FROM image_search_image_fact
WHERE product_deleted = 0 AND doc_deleted = 0 AND is_video = 0 AND source_type <> 9
GROUP BY owner_user_id
"""
                ),
                {"job_name": self._job_name},
            )

    def refresh_image_search_stats_snapshot(
        self,
        qdrant_vector_count: Optional[int] = None,
        qdrant_valid_vector_count: Optional[int] = None,
    ) -> None:
        with self._engine.begin() as conn:
            row = conn.execute(
                text(
                    """
SELECT
  COUNT(*) AS total_images,
  COALESCE(SUM(CASE WHEN sync_status = 1 THEN 1 ELSE 0 END), 0) AS success_images,
  COALESCE(SUM(CASE WHEN sync_status = 0 THEN 1 ELSE 0 END), 0) AS pending_images,
  COALESCE(SUM(CASE WHEN sync_status = 2 THEN 1 ELSE 0 END), 0) AS failed_images,
  COUNT(DISTINCT product_id) AS image_search_products,
  COUNT(DISTINCT CASE WHEN sync_status = 0 THEN product_id END) AS pending_products,
  COUNT(DISTINCT CASE WHEN sync_status = 2 THEN product_id END) AS failed_products,
  COUNT(DISTINCT owner_user_id) AS total_users,
  COUNT(DISTINCT CASE WHEN sync_status = 0 THEN owner_user_id END) AS remaining_users,
  COUNT(DISTINCT CASE WHEN sync_status = 2 THEN owner_user_id END) AS failed_users,
  COALESCE(SUM(CASE WHEN source_type = 0 THEN 1 ELSE 0 END), 0) AS normal_images,
  COALESCE(SUM(CASE WHEN source_type = 1 THEN 1 ELSE 0 END), 0) AS move_images,
  COALESCE(SUM(CASE WHEN source_type = 2 THEN 1 ELSE 0 END), 0) AS one_click_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 3 THEN 1 ELSE 0 END), 0) AS batch_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 4 THEN 1 ELSE 0 END), 0) AS auto_transfer_images,
  COALESCE(SUM(CASE WHEN source_type = 5 THEN 1 ELSE 0 END), 0) AS manual_publish_images,
  COUNT(DISTINCT CASE WHEN content_sha256 IS NOT NULL THEN content_sha256 END) AS unique_content_count,
  COUNT(DISTINCT CASE WHEN embedding_status = 1 THEN embedding_id END) AS embedding_success_count,
  COUNT(DISTINCT CASE
    WHEN content_sha256 IS NOT NULL AND embedding_status IN (0, 2) THEN content_sha256
  END) AS pending_embedding_count,
  COALESCE(MAX(index_id), 0) AS last_index_id,
  MAX(sync_time) AS last_sync_time
FROM image_search_image_fact
WHERE product_deleted = 0 AND doc_deleted = 0 AND is_video = 0 AND source_type <> 9
"""
                )
            ).mappings().one()
            total_images = int(row["total_images"] or 0)
            success_images = int(row["success_images"] or 0)
            pending_products = int(row["pending_products"] or 0)
            failed_products = int(row["failed_products"] or 0)
            image_search_products = int(row["image_search_products"] or 0)
            success_products = max(0, image_search_products - pending_products - failed_products)
            total_users = int(row["total_users"] or 0)
            remaining_users = int(row["remaining_users"] or 0)
            completed_users = max(0, total_users - remaining_users)
            progress_percent = 100.0 if total_images == 0 else round(success_images * 100.0 / total_images, 2)
            unique_content_count = int(row["unique_content_count"] or 0)
            embedding_success_count = int(row["embedding_success_count"] or 0)
            pending_embedding_count = int(row["pending_embedding_count"] or 0)
            dedupe_saved_count = max(0, total_images - unique_content_count)
            dedupe_rate = 0 if total_images == 0 else round(dedupe_saved_count * 100.0 / total_images, 4)
            gap_base = unique_content_count if unique_content_count > 0 else total_images
            sync_gap_images = None if qdrant_vector_count is None else gap_base - int(qdrant_vector_count)
            conn.execute(
                text(
                    """
INSERT INTO image_search_stats_snapshot(
  job_name, total_images, success_images, pending_images, failed_images,
  image_search_products, success_products, pending_products, failed_products,
  total_users, completed_users, remaining_users, failed_users,
  normal_images, move_images, one_click_transfer_images, batch_transfer_images, auto_transfer_images, manual_publish_images,
  qdrant_vector_count, qdrant_valid_vector_count, sync_gap_images,
  unique_content_count, embedding_success_count, pending_embedding_count,
  dedupe_saved_count, dedupe_rate,
  last_index_id, last_sync_time, progress_percent
) VALUES (
  :job_name, :total_images, :success_images, :pending_images, :failed_images,
  :image_search_products, :success_products, :pending_products, :failed_products,
  :total_users, :completed_users, :remaining_users, :failed_users,
  :normal_images, :move_images, :one_click_transfer_images, :batch_transfer_images, :auto_transfer_images, :manual_publish_images,
  :qdrant_vector_count, :qdrant_valid_vector_count, :sync_gap_images,
  :unique_content_count, :embedding_success_count, :pending_embedding_count,
  :dedupe_saved_count, :dedupe_rate,
  :last_index_id, :last_sync_time, :progress_percent
)
ON DUPLICATE KEY UPDATE
  total_images = VALUES(total_images),
  success_images = VALUES(success_images),
  pending_images = VALUES(pending_images),
  failed_images = VALUES(failed_images),
  image_search_products = VALUES(image_search_products),
  success_products = VALUES(success_products),
  pending_products = VALUES(pending_products),
  failed_products = VALUES(failed_products),
  total_users = VALUES(total_users),
  completed_users = VALUES(completed_users),
  remaining_users = VALUES(remaining_users),
  failed_users = VALUES(failed_users),
  normal_images = VALUES(normal_images),
  move_images = VALUES(move_images),
  one_click_transfer_images = VALUES(one_click_transfer_images),
  batch_transfer_images = VALUES(batch_transfer_images),
  auto_transfer_images = VALUES(auto_transfer_images),
  manual_publish_images = VALUES(manual_publish_images),
  qdrant_vector_count = COALESCE(VALUES(qdrant_vector_count), qdrant_vector_count),
  qdrant_valid_vector_count = COALESCE(VALUES(qdrant_valid_vector_count), qdrant_valid_vector_count),
  sync_gap_images = COALESCE(VALUES(sync_gap_images), sync_gap_images),
  unique_content_count = VALUES(unique_content_count),
  embedding_success_count = VALUES(embedding_success_count),
  pending_embedding_count = VALUES(pending_embedding_count),
  dedupe_saved_count = VALUES(dedupe_saved_count),
  dedupe_rate = VALUES(dedupe_rate),
  last_index_id = VALUES(last_index_id),
  last_sync_time = VALUES(last_sync_time),
  progress_percent = VALUES(progress_percent)
"""
                ),
                {
                    "job_name": self._job_name,
                    **dict(row),
                    "success_products": success_products,
                    "completed_users": completed_users,
                    "qdrant_vector_count": qdrant_vector_count,
                    "qdrant_valid_vector_count": qdrant_valid_vector_count,
                    "sync_gap_images": sync_gap_images,
                    "unique_content_count": unique_content_count,
                    "embedding_success_count": embedding_success_count,
                    "pending_embedding_count": pending_embedding_count,
                    "dedupe_saved_count": dedupe_saved_count,
                    "dedupe_rate": dedupe_rate,
                    "progress_percent": progress_percent,
                },
            )

    def get_watermark(self) -> Tuple[datetime, int]:
        with self._engine.begin() as conn:
            row = conn.execute(
                text(
                    f"""
SELECT last_update_time, last_id
FROM {self._state_table}
WHERE job_name = :job_name
"""
                ),
                {"job_name": self._job_name},
            ).fetchone()
        if not row or not row[0]:
            return datetime(1970, 1, 1), 0
        return row[0], int(row[1] or 0)

    def set_watermark(self, last_update_time: datetime, last_id: int) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    f"""
UPDATE {self._state_table}
SET last_update_time = :t, last_id = :id
WHERE job_name = :job_name
"""
                ),
                {"t": last_update_time, "id": last_id, "job_name": self._job_name},
            )

    def record_failure(
        self,
        row: ProductImageIndexRow,
        error_type: str,
        error_message: str,
        increment_retry: bool = False,
    ) -> int:
        message = (error_message or "")[:1000]
        retry_expr = "retry_count + 1" if increment_retry else "retry_count"
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    f"""
INSERT INTO {self._failure_table}(
  index_id, job_name, product_id, doc_id, owner_user_id, error_type, error_message, retry_count
)
VALUES (
  :index_id, :job_name, :product_id, :doc_id, :owner_user_id, :error_type, :error_message, :initial_retry_count
)
ON DUPLICATE KEY UPDATE
  product_id = VALUES(product_id),
  doc_id = VALUES(doc_id),
  owner_user_id = VALUES(owner_user_id),
  error_type = VALUES(error_type),
  error_message = VALUES(error_message),
  retry_count = {retry_expr}
"""
                ),
                {
                    "index_id": row.index_id,
                    "job_name": self._job_name,
                    "product_id": row.product_id,
                    "doc_id": row.doc_id,
                    "owner_user_id": row.owner_user_id,
                    "error_type": error_type,
                    "error_message": message,
                    "initial_retry_count": 1 if increment_retry else 0,
                },
            )
            retry_count = conn.execute(
                text(
                    f"""
SELECT retry_count
FROM {self._failure_table}
WHERE index_id = :index_id
"""
                ),
                {"index_id": row.index_id},
            ).scalar_one()
        return int(retry_count)

    def clear_failure(self, index_id: int) -> None:
        with self._engine.begin() as conn:
            conn.execute(
                text(
                    f"""
DELETE FROM {self._failure_table}
WHERE index_id = :index_id
"""
                ),
                {"index_id": index_id},
            )

    def fetch_failed_product_image_index_batch(self, limit: int, max_retry_count: int) -> Iterable[ProductImageIndexRow]:
        if False:
            yield
        return

    def ping(self) -> None:
        with self._engine.begin() as conn:
            conn.execute(text("SELECT 1"))

    def fetch_sys_doc_batch(self, watermark_time: datetime, watermark_id: int, limit: int) -> Iterable[SysDocRow]:
        sql = text(
            """
SELECT
  id,
  owner_user_id,
  source_type,
  storage_type,
  local_key,
  cos_key,
  oss_key,
  sha256,
  mime_type,
  ext,
  status,
  deleted,
  update_time
FROM sys_doc
WHERE deleted = 0
  AND status = 1
  AND mime_type LIKE 'image/%'
  AND (
    update_time > :watermark_time
    OR (update_time = :watermark_time AND id > :watermark_id)
  )
ORDER BY update_time ASC, id ASC
LIMIT :limit
"""
        )
        with self._engine.begin() as conn:
            rows = conn.execute(
                sql,
                {"watermark_time": watermark_time, "watermark_id": watermark_id, "limit": limit},
            ).fetchall()
        for r in rows:
            yield SysDocRow(
                id=int(r[0]),
                owner_user_id=int(r[1]),
                source_type=int(r[2]) if r[2] is not None else None,
                storage_type=int(r[3]),
                local_key=r[4],
                cos_key=r[5],
                oss_key=r[6],
                sha256=r[7],
                mime_type=r[8],
                ext=r[9],
                status=int(r[10]),
                deleted=int(r[11]),
                update_time=r[12],
            )

    def fetch_product_image_index_batch(
        self, watermark_time: datetime, watermark_id: int, limit: int
    ) -> Iterable[ProductImageIndexRow]:
        sql = text(
            """
SELECT
  pdi.id AS index_id,
  pdi.product_id,
  pdi.doc_id,
  pdi.role,
  pdi.sort_num,
  pdi.product_status,
  pdi.update_time AS index_update_time,

  p.create_user_id AS owner_user_id,
  COALESCE(p.source_type, 9) AS source_type,
  d.storage_type,
  d.local_key,
  d.cos_key,
  d.oss_key,
  d.sha256,
  d.mime_type,
  d.ext,
  d.status AS doc_status,
  d.deleted AS doc_deleted,
  d.update_time AS doc_update_time,
  GREATEST(pdi.update_time, d.update_time, p.update_time) AS effective_update_time,
  fact.content_sha256, fact.embedding_id, fact.embedding_status
FROM image_search_image_fact fact
JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id
JOIN sys_doc d ON d.id = pdi.doc_id
JOIN sys_product p ON p.id = pdi.product_id
WHERE fact.product_deleted = 0
  AND fact.doc_deleted = 0
  AND fact.is_video = 0
  AND fact.source_type <> 9
  AND fact.sync_status IN (0, 2)
ORDER BY
  CASE WHEN fact.sync_status = 0 THEN 0 ELSE 1 END ASC,
  COALESCE(fact.last_attempt_time, '1970-01-01 00:00:00') ASC,
  fact.index_id ASC
LIMIT :limit
"""
        )
        with self._engine.begin() as conn:
            rows = conn.execute(
                sql,
                {"watermark_time": watermark_time, "watermark_id": watermark_id, "limit": limit},
            ).fetchall()
        for r in rows:
            yield ProductImageIndexRow(
                index_id=int(r[0]),
                product_id=int(r[1]),
                doc_id=int(r[2]),
                role=int(r[3]),
                sort_num=int(r[4]),
                product_status=int(r[5]),
                index_update_time=r[6],
                owner_user_id=int(r[7]),
                source_type=int(r[8]) if r[8] is not None else None,
                storage_type=int(r[9]),
                local_key=r[10],
                cos_key=r[11],
                oss_key=r[12],
                sha256=r[13],
                mime_type=r[14],
                ext=r[15],
                doc_status=int(r[16]),
                doc_deleted=int(r[17]),
                doc_update_time=r[18],
                effective_update_time=r[19],
                content_sha256=r[20],
                embedding_id=int(r[21]) if r[21] is not None else None,
                embedding_status=int(r[22] or 0),
            )

    def _get_watermark(self, conn: Any) -> Dict[str, Any]:
        row = conn.execute(
            text(f"SELECT last_update_time, last_id, update_time FROM {self._state_table} WHERE job_name = :job_name"),
            {"job_name": self._job_name},
        ).mappings().first()
        if row:
            return dict(row)
        return {"last_update_time": datetime(1970, 1, 1), "last_id": 0, "update_time": None}

    def _get_product_stats(self, conn: Any) -> Dict[str, Any]:
        row = conn.execute(
            text(
                """
SELECT total_products AS totalProducts, active_products AS activeProducts, inactive_products AS inactiveProducts, deleted_products AS deletedProducts,
       normal_products AS normalProducts, move_products AS moveProducts, one_click_transfer_products AS oneClickTransferProducts,
       batch_transfer_products AS batchTransferProducts, auto_transfer_products AS autoTransferProducts
FROM product_stats_summary WHERE stat_key = 'total'
"""
            )
        ).mappings().first()
        return dict(row or {})

    def _get_snapshot_qdrant_stats(self, conn: Any) -> Dict[str, Any]:
        row = conn.execute(
            text(
                """
SELECT qdrant_vector_count AS qdrantVectorCount, qdrant_valid_vector_count AS qdrantValidVectorCount
FROM image_search_stats_snapshot WHERE job_name = :job_name
"""
            ),
            {"job_name": self._job_name},
        ).mappings().first()
        return dict(row or {})

    @staticmethod
    def _get_latest_completed_sync_task_time(conn: Any) -> Optional[datetime]:
        return conn.execute(
            text(
                "SELECT MAX(update_time) FROM image_search_sync_task "
                "WHERE task_type = 'index' AND status = 2"
            )
        ).scalar()

    @staticmethod
    def _map_rollup_overview(row: Dict[str, Any]) -> Dict[str, Any]:
        mapped = {
            "totalImages": row.get("total_images"),
            "successImages": row.get("success_images"),
            "pendingImages": row.get("pending_images"),
            "failedImages": row.get("failed_images"),
            "imageSearchProducts": row.get("image_search_products"),
            "successProducts": row.get("success_products"),
            "pendingProducts": row.get("pending_products"),
            "failedProducts": row.get("failed_products"),
            "totalUsers": row.get("total_users"),
            "completedUsers": row.get("completed_users"),
            "remainingUsers": row.get("remaining_users"),
            "failedUsers": row.get("failed_users"),
            "normalImages": row.get("normal_images"),
            "moveImages": row.get("move_images"),
            "oneClickTransferImages": row.get("one_click_transfer_images"),
            "batchTransferImages": row.get("batch_transfer_images"),
            "autoTransferImages": row.get("auto_transfer_images"),
            "manualPublishImages": row.get("manual_publish_images"),
            "uniqueContentCount": row.get("unique_content_count"),
            "embeddingSuccessCount": row.get("embedding_success_count"),
            "pendingEmbeddingCount": row.get("pending_embedding_count"),
            "realPendingVectorImages": row.get("pending_embedding_count"),
            "lastIndexId": row.get("last_index_id"),
            "lastSyncTime": row.get("last_sync_time"),
            "snapshotUpdateTime": row.get("update_time"),
        }
        total = int(mapped.get("totalImages") or 0)
        unique = int(mapped.get("uniqueContentCount") or 0)
        mapped["dedupeSavedCount"] = max(0, total - unique)
        mapped["dedupeRate"] = 0 if total == 0 else round((total - unique) * 100.0 / total, 2)
        return mapped

    def _bounded_count(
        self,
        conn: Any,
        from_where_sql: str,
        params: Dict[str, Any],
        cap: int = 10000,
    ) -> Tuple[int, bool]:
        safe_cap = max(100, min(int(cap), 50000))
        count_params = {**params, "count_limit": safe_cap + 1}
        total = int(
            self._scalar(
                conn,
                "SELECT COUNT(*) FROM (SELECT /*+ MAX_EXECUTION_TIME(1500) */ 1 "
                + from_where_sql
                + " LIMIT :count_limit) bounded_count",
                count_params,
            )
            or 0
        )
        return min(total, safe_cap), total <= safe_cap

    def _scalar(self, conn: Any, sql: str, params: Dict[str, Any]) -> Any:
        return conn.execute(text(sql), params).scalar()

    def _is_total_range(self, date_type: Optional[str]) -> bool:
        return not date_type or date_type.strip().lower() == "total"

    def _resolve_time_range(self, date_type: Optional[str], start_date: Optional[str], end_date: Optional[str]) -> Tuple[datetime, datetime]:
        now = datetime.now()
        today = datetime.combine(date.today(), time.min)
        # 2026-09-30：与 search_stat_repo._resolve_time_range 保持同一份别名口径。
        # 管理端「搜图同步统计」的日期单选发的是 recent7 / recent30，这里原先只认 7days/30days，
        # 于是这两个值会落到最后的"全量"兜底 —— 页面上"近7日/近30日"要么等于全量、要么被别处
        # 当成当天。分隔符用 alnum 折叠，"last_7_days" 之类写法也能命中。
        kind = "".join(
            ch for ch in str(date_type or "total").strip().lower() if ch.isalnum()
        ) or "total"
        if kind == "today":
            return today, today + timedelta(days=1)
        if kind == "yesterday":
            start = today - timedelta(days=1)
            return start, today
        if kind in ("7days", "last7days", "last7", "week", "recent7", "recent7days"):
            return today - timedelta(days=6), today + timedelta(days=1)
        if kind in ("30days", "last30days", "last30", "month", "recent30", "recent30days"):
            return today - timedelta(days=29), today + timedelta(days=1)
        if kind == "custom" and start_date and end_date:
            start = self._parse_datetime(start_date)
            end = self._parse_datetime(end_date)
            if end.time() == time(23, 59, 59):
                end = end + timedelta(seconds=1)
            return start, end
        return datetime(1970, 1, 1), now + timedelta(days=1)

    def _parse_datetime(self, value: str) -> datetime:
        value = value.strip()
        for fmt in ("%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S", "%Y-%m-%d"):
            try:
                parsed = datetime.strptime(value[:19] if fmt != "%Y-%m-%d" else value[:10], fmt)
                if fmt == "%Y-%m-%d":
                    return datetime.combine(parsed.date(), time.min)
                return parsed
            except ValueError:
                continue
        return datetime.fromisoformat(value)

    def _safe_page(self, page: int) -> int:
        return max(1, int(page or 1))

    def _safe_size(self, size: int) -> int:
        return max(1, min(200, int(size or 20)))

    def _long(self, value: Any) -> int:
        if value is None:
            return 0
        return int(value)

    def _page_result(
        self,
        records: List[Dict[str, Any]],
        total: int,
        page: int,
        size: int,
        total_exact: bool = True,
        rollup_ready: Optional[bool] = None,
    ) -> Dict[str, Any]:
        result = {
            "records": records,
            "items": records,
            "total": total,
            "page": page,
            "size": size,
            "pages": 0 if size <= 0 else (total + size - 1) // size,
            "totalExact": total_exact,
        }
        if rollup_ready is not None:
            result["rollupReady"] = rollup_ready
        return result

    def _build_health_status(self, total: int, pending: int, failed: int, sync_gap: Optional[int], qdrant_error: Optional[Any]) -> Dict[str, Any]:
        if qdrant_error:
            status, text_value = "qdrant_unavailable", "Qdrant不可用"
        elif failed > 0:
            status, text_value = "error", "有异常"
        elif pending > 0:
            status, text_value = "syncing", "同步中"
        elif sync_gap is not None and sync_gap != 0:
            status, text_value = "vector_mismatch", "向量缺失" if sync_gap > 0 else "向量超出"
        else:
            status, text_value = ("empty", "暂无图片") if total == 0 else ("healthy", "正常")
        return {"syncHealthStatus": status, "syncHealthText": text_value}

    def _parse_source_type_filter(self, source_type: Optional[str]) -> Optional[int]:
        if not source_type:
            return None
        mapping = {
            "normal": 0,
            "move": 1,
            "one_click_transfer": 2,
            "batch_transfer": 3,
            "auto_transfer": 4,
            "manual_publish": 5,
            "old": 9,
        }
        value = source_type.strip()
        if value in mapping:
            return mapping[value]
        try:
            return int(value)
        except ValueError:
            return None

    def _build_image_url(self, row: Dict[str, Any], image_base_url: str, image_path_prefix: str) -> str:
        oss_key = row.get("ossKey")
        if oss_key:
            text_value = str(oss_key)
            if text_value.startswith("http://") or text_value.startswith("https://"):
                return text_value
        key = row.get("localKey") or row.get("cosKey") or row.get("ossKey")
        if not key:
            return ""
        key_text = str(key).lstrip("/")
        base = (image_base_url or "").rstrip("/")
        prefix = "/" + (image_path_prefix or "/api/files/").strip("/")
        return f"{base}{prefix}/{key_text}"
