from pathlib import Path


MYSQL_REPO = Path(__file__).parents[1] / "app" / "mysql_repo.py"
SYNC_WORKER = Path(__file__).parents[1] / "app" / "sync_worker.py"


def test_historical_backfill_is_bounded_keyset_and_atomic():
    source = MYSQL_REPO.read_text(encoding="utf-8")
    method = source.split("def enqueue_historical_backfill_tasks", 1)[1].split(
        "def claim_sync_tasks", 1
    )[0]

    assert "FOR UPDATE" in method
    assert "WHERE pdi.id <= :cursor" in method
    assert "ORDER BY pdi.id DESC" in method
    assert "LIMIT :limit" in method
    assert "queue_high_watermark" in method
    assert "UPDATE image_search_fact_sync_state" in method


def test_historical_backfill_feeder_only_enqueues_resolvable_rows():
    """feeder 必须自带可解析性过滤，否则灌进来的任务在 worker 侧必然 ``row is None``。

    历史 bug：本 feeder 直接按游标取 ``sys_product_doc_index`` 而不做存在性 JOIN，
    于是源行/产品/文档已被物理删除的行也被灌进队列，worker 认领后落到
    sync_worker.py:879-884 的 ``row is None`` 分支——只标记完成、不产向量、不写 ES。
    实测（111 测试环境）游标停在可解析率 0 的区间，每秒白跑约 7 条。
    这里断言过滤与 ``enqueue_pending_index_tasks`` / ``fetch_product_image_index_rows``
    两侧逐字对齐。
    """
    source = MYSQL_REPO.read_text(encoding="utf-8")
    method = source.split("def enqueue_historical_backfill_tasks", 1)[1].split(
        "def claim_sync_tasks", 1
    )[0]

    assert "JOIN sys_product p ON p.id = pdi.product_id" in method
    assert "JOIN sys_doc d ON d.id = pdi.doc_id" in method
    assert "COALESCE(p.deleted, 0) = 0" in method
    # 取材语句（worker 侧）用的就是这三条过滤，任一条缺失都会重新出现白跑。
    fetch = source.split("def fetch_product_image_index_rows", 1)[1].split(
        "def _product_image_index_from_mapping", 1
    )[0]
    assert "JOIN sys_doc d ON d.id = pdi.doc_id" in fetch
    assert "JOIN sys_product p ON p.id = pdi.product_id" in fetch
    assert "COALESCE(p.deleted, 0) = 0" in fetch
    # 不过滤 d.deleted：worker 侧同样只做存在性 JOIN，过滤会让 fact.doc_deleted 陈旧。
    assert "d.deleted = 0" not in method


def test_historical_backfill_feeder_without_filter_would_scan_raw_source_table():
    """回归护栏：取行 SQL 不得退回「裸 SELECT ... FROM sys_product_doc_index」。

    注意只约束**取行**那条 SQL：方法里另有一条 ``INSERT IGNORE ... SELECT MAX(id)
    FROM sys_product_doc_index`` 的游标初始化语句，它只读主键最大值、不灌任务，
    没有别名、也不需要 JOIN 过滤，故不在本护栏范围内。
    """
    source = MYSQL_REPO.read_text(encoding="utf-8")
    method = source.split("def enqueue_historical_backfill_tasks", 1)[1].split(
        "def claim_sync_tasks", 1
    )[0]

    window_sql = method.split("SELECT pdi.id, pdi.product_id, pdi.doc_id", 1)
    assert len(window_sql) == 2, "取行 SQL 必须显式列出 pdi 三列（带别名）"
    block = window_sql[1].split("ORDER BY pdi.id DESC", 1)[0]
    assert "FROM sys_product_doc_index pdi" in block
    assert "JOIN sys_product p ON p.id = pdi.product_id" in block
    assert "JOIN sys_doc d ON d.id = pdi.doc_id" in block
    assert "COALESCE(p.deleted, 0) = 0" in block


def test_historical_backfill_feeder_uses_a_non_blocking_database_lock():
    source = MYSQL_REPO.read_text(encoding="utf-8")
    method = source.split("def enqueue_historical_backfill_tasks", 1)[1].split(
        "def historical_backfill_overview", 1
    )[0]

    assert "SELECT GET_LOCK(:lock_name, 0)" in method
    assert "SELECT RELEASE_LOCK(:lock_name)" in method
    assert "INSERT IGNORE INTO image_search_fact_sync_state" in method
    assert "ON DUPLICATE KEY UPDATE job_name = VALUES(job_name)" not in method


def test_historical_backfill_does_not_reopen_existing_tasks():
    source = MYSQL_REPO.read_text(encoding="utf-8")
    method = source.split("def enqueue_historical_backfill_tasks", 1)[1].split(
        "def claim_sync_tasks", 1
    )[0]
    duplicate_clause = method.split("ON DUPLICATE KEY UPDATE", 1)[1]

    assert "status = 0" not in duplicate_clause
    assert "retry_count = 0" not in duplicate_clause
    assert "product_id = VALUES(product_id)" in duplicate_clause


def test_historical_backfill_is_disabled_by_default():
    source = SYNC_WORKER.read_text(encoding="utf-8")

    assert "historical_backfill_enabled: bool = False" in source
    assert "if self._historical_backfill_enabled:" in source
    assert 'requested_historical_backfill and self._worker_role == "primary"' in source
