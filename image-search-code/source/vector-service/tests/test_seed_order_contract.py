"""播种顺序/可解析过滤的源码与配置契约（不连任何后端）。

背景（卡点）：``MySqlRepo.enqueue_pending_index_tasks`` 是
``INSERT ... SELECT ... ORDER BY fact.index_id <方向> LIMIT n`` 的有界取数。
``index_id`` 越大越新，因此改动前写死的 ``ORDER BY fact.index_id``（=ASC）意味着
**新商品永远排在队尾**——fact 表已在千万级（实测 950 万行）、新数据 index_id
达 1.06 亿+，而 ASC 从最小 index_id 起播，要先把更老的、且多数已无法解析的
行跑完才轮到新商品，按 8.66 条/秒 ≈ 数天。

本文件同时锁住三件事：
1. 播种 SQL 只播"能解析"的行（存在性 JOIN + ``p.deleted = 0``）；
2. 排序方向可配置且**默认新数据优先**，方向只能来自白名单字面量；
3. 配置项在所有环境模板/Compose 里都有默认值，且不误改其它已定稿开关。

沿用 tests/test_sync_throughput_contracts.py 的做法：显式
``encoding="utf-8"``，避免 Windows 上按 locale（GBK）解码失败。
"""

import re
from pathlib import Path

from app.seed_order_tuning import (
    DEFAULT_SYNC_SEED_BATCH,
    DEFAULT_SYNC_SEED_ORDER,
    SEED_ORDER_NEWEST,
    SEED_ORDER_OLDEST,
    coerce_sync_seed_order,
    normalize_sync_seed_batch,
    resolve_sync_seed_batch,
    seed_order_sql_direction,
)


REPO_ROOT = Path(__file__).parents[2]
APP = Path(__file__).parents[1] / "app"
MYSQL_REPO = APP / "mysql_repo.py"
SYNC_WORKER = APP / "sync_worker.py"
SETTINGS = APP / "settings.py"
ENV_EXAMPLE = REPO_ROOT / ".env.example"
COMPOSE = REPO_ROOT / "docker-compose.yml"
DEPLOY_ROOT = REPO_ROOT / "deploy"
PROD_ENV_EXAMPLE = DEPLOY_ROOT / "111.228.53.158" / "prod" / ".env.example"
TEST_ENV_EXAMPLE = DEPLOY_ROOT / "111.228.53.158" / "test" / ".env.example"
SEED_ORDER_MIGRATION = (
    REPO_ROOT / "migrations" / "image-search-dedupe"
    / "07_add_fact_index_id_seed_order_index.sql"
)
MIGRATION_MANIFEST = REPO_ROOT / "migrations" / "001_image_search_dedupe.sql"


def _read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def _method(source: str, name: str) -> str:
    """截取类方法源码：从 ``def name`` 到下一个同级方法定义为止（按缩进切割）。"""
    body = source.split(f"def {name}", 1)[1]
    return re.split(r"\n    def ", body, maxsplit=1)[0]


def _seed_sql(source: str, name: str = "enqueue_pending_index_tasks") -> str:
    """只取方法体里的**播种 SQL 正文**（``INSERT INTO`` 起）。

    方法 docstring 会逐条解释"为什么不过滤 ``d.deleted``"，因此对整段方法源码做
    ``"d.deleted" not in method`` 这类断言会把说明文字当成 SQL 误判（本文件早期
    版本就是这么写坏的）。SQL 断言必须只落在 SQL 正文上。
    """
    return _method(source, name).split("INSERT INTO", 1)[1]


# --------------------------------------------------------------------------
# 1. 纯函数契约（不需要任何第三方依赖，本机可直接跑）
# --------------------------------------------------------------------------


def test_default_order_is_newest():
    assert DEFAULT_SYNC_SEED_ORDER == SEED_ORDER_NEWEST
    assert SEED_ORDER_NEWEST == "newest"
    assert SEED_ORDER_OLDEST == "oldest"


def test_order_maps_to_desc_for_newest_and_asc_for_oldest():
    # 新数据 index_id 更大 -> DESC 才是"新数据优先"。
    assert seed_order_sql_direction(SEED_ORDER_NEWEST) == "DESC"
    assert seed_order_sql_direction(SEED_ORDER_OLDEST) == "ASC"


def test_order_direction_never_echoes_the_input():
    # 方向是拼进 SQL 的字面量，必须是白名单闭集映射：任何输入都只返回 ASC/DESC。
    assert seed_order_sql_direction("DESC") == "DESC"  # 非法取值 -> 默认 newest
    assert seed_order_sql_direction("ASC") == "DESC"
    assert seed_order_sql_direction("' OR 1=1 --") == "DESC"
    assert seed_order_sql_direction("index_id) DESC, (SELECT 1") == "DESC"
    assert seed_order_sql_direction(None) == "DESC"
    assert seed_order_sql_direction("") == "DESC"


def test_invalid_order_falls_back_to_newest_not_oldest():
    # 配错时回落到 newest 是**安全方向**：不会退化成"新商品排在孤儿历史行后面"。
    assert coerce_sync_seed_order("bogus") == SEED_ORDER_NEWEST
    assert coerce_sync_seed_order(None) == SEED_ORDER_NEWEST
    assert coerce_sync_seed_order("  ") == SEED_ORDER_NEWEST
    assert coerce_sync_seed_order("NEWEST") == SEED_ORDER_NEWEST
    assert coerce_sync_seed_order(" Oldest ") == SEED_ORDER_OLDEST


def test_coerce_order_does_not_raise_and_warns_on_bad_value():
    # 启动不能因为一个拼错的开关就崩（与 stats_publish_tuning 的 coerce_* 同构）。
    records = []

    class _Recorder:
        def warning(self, *args, **kwargs):
            records.append(args)

    assert coerce_sync_seed_order("desc", log=_Recorder()) == SEED_ORDER_NEWEST
    assert records, "非法取值必须留下 warning，便于从启动日志发现配错"


def test_seed_batch_is_a_bounded_ceiling():
    # 默认上限与 SYNC_TASK_CLAIM_BATCH_MAX / POST /sync/seed-pending 的 le=5000 一致，
    # 所以不改变任何现存调用路径的批量。
    assert DEFAULT_SYNC_SEED_BATCH == 5000
    assert resolve_sync_seed_batch(200, 5000) == 200
    assert resolve_sync_seed_batch(5000, 5000) == 5000
    assert resolve_sync_seed_batch(999999, 5000) == 5000
    assert resolve_sync_seed_batch(0, 5000) == 1
    assert resolve_sync_seed_batch(-5, 5000) == 1
    assert resolve_sync_seed_batch(None, 5000) == 1
    assert resolve_sync_seed_batch("abc", 5000) == 1
    # 上限本身配错时回落到默认上限（而不是 1——那会让新商品又排不上队）。
    assert normalize_sync_seed_batch("abc") == DEFAULT_SYNC_SEED_BATCH
    # 0 = "未配置，退回改动前的口径"（见 .env 注释与 sync_worker 的 seed_budget<=0 分支），
    # 必须回落默认上限；旧的 max(1, int(0)) 会把它压成 1，导致 180 条/小时。
    assert normalize_sync_seed_batch(0) == DEFAULT_SYNC_SEED_BATCH
    assert normalize_sync_seed_batch(-5) == DEFAULT_SYNC_SEED_BATCH
    assert normalize_sync_seed_batch(700) == 700
    # 线上真实形态：Worker 传 limit=认领批量(100)，SYNC_SEED_BATCH 配成 0。
    # 修复前 = 1 行/轮（127 天才跑完 54.8 万条），修复后 = 100 行/轮。
    assert resolve_sync_seed_batch(100, 0) == 100
    assert resolve_sync_seed_batch(5000, 0) == DEFAULT_SYNC_SEED_BATCH
    assert resolve_sync_seed_batch(1, 0) == 1


# --------------------------------------------------------------------------
# 2. 播种 SQL 契约
# --------------------------------------------------------------------------


def test_seeder_only_seeds_rows_that_can_be_resolved():
    method = _method(_read(MYSQL_REPO), "enqueue_pending_index_tasks")

    # 存在性过滤三件套：与 worker 侧 fetch_product_image_index_rows
    # (mysql_repo.py:1266-1308) 的 JOIN 对齐，使播种集合 == 真正能产出向量的集合。
    assert "JOIN sys_product_doc_index pdi ON pdi.id = fact.index_id" in method
    assert "JOIN sys_product p ON p.id = pdi.product_id" in method
    assert "JOIN sys_doc d ON d.id = pdi.doc_id" in method
    assert "COALESCE(p.deleted, 0) = 0" in method


def test_seeder_keeps_pre_existing_predicates():
    method = _method(_read(MYSQL_REPO), "enqueue_pending_index_tasks")

    assert "fact.product_deleted = 0" in method
    assert "fact.doc_deleted = 0" in method
    assert "fact.is_video = 0" in method
    assert "fact.source_type <> 9" in method
    assert "(fact.sync_status IN (0, 2) OR fact.embedding_status IN (0, 2))" in method


def test_seeder_does_not_filter_doc_deleted():
    # 刻意保留：fetch_product_image_index_rows 只对 sys_doc 做存在性 JOIN、不过滤
    # d.deleted。若这里过滤掉，fact.doc_deleted 会永远停在 0（陈旧），
    # 反而把"关闭墓碑"的义务从 worker 手里拿走了。
    sql = _seed_sql(_read(MYSQL_REPO))

    # 存在性 JOIN 必须在（否则又回到"播种注定失败的行"）。
    assert "JOIN sys_doc d ON d.id = pdi.doc_id" in sql
    # 但**不能**在 WHERE 里加 d.deleted 条件。
    where = sql.split("WHERE", 1)[1]
    assert "d.deleted" not in where
    assert "d.deleted" not in sql


def test_seeder_order_is_configurable_and_not_hardcoded():
    method = _method(_read(MYSQL_REPO), "enqueue_pending_index_tasks")

    # 方向由一个白名单映射产生，不是写死的 ASC（改动前）也不是写死的 DESC。
    assert "seed_order_sql_direction(" in method
    assert "ORDER BY fact.index_id {direction}" in method
    # 旧的写死 ASC 形态必须消失（否则 newest 配置不生效）。
    assert "ORDER BY fact.index_id\n" not in method
    assert "ORDER BY fact.index_id ASC" not in method


def test_seeder_limit_is_bounded_by_configured_ceiling():
    method = _method(_read(MYSQL_REPO), "enqueue_pending_index_tasks")

    assert "resolve_sync_seed_batch(" in method
    assert "LIMIT :limit" in method
    # LIMIT 仍必须是绑定参数，不能被拼成字面量。
    assert "LIMIT {limit}" not in method
    assert "LIMIT :limit" in method


def test_repo_constructor_takes_seed_order_and_batch():
    source = _read(MYSQL_REPO)

    assert "seed_order: str = DEFAULT_SYNC_SEED_ORDER" in source
    assert "seed_batch: int = DEFAULT_SYNC_SEED_BATCH" in source
    # 与 settings.py 共用同一个 coerce，保证两条构造路径行为一致。
    assert "coerce_sync_seed_order(seed_order, log=logger)" in source


def test_worker_logs_the_effective_seed_order():
    # 运维按这行日志核对 SYNC_SEED_ORDER 是否真的生效（环境模板里也写了这条）。
    method = _method(_read(SYNC_WORKER), "prepare_task")

    assert "sync seed order resolved" not in method  # 不在 prepare_task 里
    source = _read(SYNC_WORKER)
    assert '"sync seed order resolved: order=%s batch=%s"' in source
    assert 'getattr(self._mysql, "seed_order", "unknown")' in source


# --------------------------------------------------------------------------
# 3. 配置项在所有模板里都有默认值
# --------------------------------------------------------------------------


def _env_value(text: str, key: str) -> str:
    match = re.search(rf"^{key}=(.*)$", text, flags=re.MULTILINE)
    return match.group(1).strip() if match else ""


def test_settings_defaults_are_newest_and_bounded():
    source = _read(SETTINGS)

    assert "sync_seed_order: str = DEFAULT_SYNC_SEED_ORDER" in source
    assert "sync_seed_batch: int = DEFAULT_SYNC_SEED_BATCH" in source
    assert "coerce_sync_seed_order(value, log=logger)" in source


def test_every_env_template_defaults_the_seed_order_to_newest():
    for path in (ENV_EXAMPLE, PROD_ENV_EXAMPLE, TEST_ENV_EXAMPLE):
        text = _read(path)
        assert _env_value(text, "SYNC_SEED_ORDER") == "newest", path
        assert _env_value(text, "SYNC_SEED_BATCH") == "5000", path
        # 必须写明 oldest 的风险，否则运维不知道切过去会重演卡点。
        assert "oldest" in text, path


def test_compose_defaults_the_seed_order_to_newest_for_both_worker_roles():
    compose = _read(COMPOSE)

    assert 'SYNC_SEED_ORDER: "${SYNC_SEED_ORDER:-newest}"' in compose
    assert 'SYNC_SEED_BATCH: "${SYNC_SEED_BATCH:-5000}"' in compose
    # 两个 worker 角色（primary / worker-only）都要有，否则 worker-only 节点退回代码默认值。
    assert compose.count('SYNC_SEED_ORDER: "${SYNC_SEED_ORDER:-newest}"') == 2
    assert compose.count('SYNC_SEED_BATCH: "${SYNC_SEED_BATCH:-5000}"') == 2


def test_untouched_safety_switches_stay_off():
    """本次改动**不得**顺手打开已定稿的其它开关。"""
    settings = _read(SETTINGS)
    compose = _read(COMPOSE)

    assert "historical_backfill_enabled: bool = False" in settings
    assert "maintenance_operations_enabled: bool = False" in settings
    assert 'HISTORICAL_BACKFILL_ENABLED: "${HISTORICAL_BACKFILL_ENABLED:-false}"' in compose
    for path in (ENV_EXAMPLE, PROD_ENV_EXAMPLE, TEST_ENV_EXAMPLE):
        text = _read(path)
        assert _env_value(text, "HISTORICAL_BACKFILL_ENABLED") == "false", path
    assert _env_value(_read(ENV_EXAMPLE), "MAINTENANCE_OPERATIONS_ENABLED") == "false"


# --------------------------------------------------------------------------
# 4. 可选索引迁移：只在 index_id 不是任何索引首列时才人工执行
# --------------------------------------------------------------------------


def test_seed_order_index_migration_is_idempotent_and_guarded():
    upper = _read(SEED_ORDER_MIGRATION).upper()

    # 幂等：MySQL 8.0 没有 CREATE INDEX IF NOT EXISTS，必须先查
    # information_schema 再用 PREPARE 条件执行；无条件 ALTER 重复执行会
    # 报 Duplicate key name 并中断脚本。
    assert "INFORMATION_SCHEMA.STATISTICS" in upper
    assert "SEQ_IN_INDEX = 1" in upper
    assert "PREPARE STMT FROM @DDL" in upper
    # 守卫条件：表存在 且 index_id 不是任何索引的首列。
    assert "@FACT_TABLE_EXISTS > 0" in upper
    assert "@INDEX_ID_LEADS_ANY_INDEX = 0" in upper
    # 大表加索引必须显式声明在线 DDL 意图。
    assert "ALGORITHM=INPLACE" in upper
    assert "LOCK=NONE" in upper
    # 只加索引，不删任何东西。
    assert "DROP TABLE" not in upper
    assert "DROP COLUMN" not in upper


def test_seed_order_index_migration_is_marked_human_only_and_optional():
    text = _read(SEED_ORDER_MIGRATION)

    # 必须在文件头就写清"不要默认执行"，避免被顺序执行。
    assert "可选迁移" in text
    assert "默认不要执行" in text
    # 必须给出前置只读核对与 EXPLAIN 模板，否则无法判断是否需要执行。
    assert "information_schema.STATISTICS" in text
    assert "EXPLAIN SELECT" in text
    assert "Using filesort" in text


def test_seed_order_index_migration_is_listed_as_optional_in_the_manifest():
    manifest_lines = [
        line for line in _read(MIGRATION_MANIFEST).splitlines()
        if "07_add_fact_index_id_seed_order_index.sql" in line
    ]

    assert manifest_lines, "迁移清单必须列出该可选迁移"
    assert "optional" in manifest_lines[0]
