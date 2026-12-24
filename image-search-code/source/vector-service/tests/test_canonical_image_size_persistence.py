"""canonical 分支必须把图片大小写进事实表 —— 这是「每张图多少 KB」一直为 0 的根因回归。

背景（2026-09-24 实测定位）：
    本环境的 worker 走的是 **canonical 内容寻址去重** 链路
    （``CANONICAL_ENABLED=true`` → ``_run_canonical_once`` → ``_prepare_canonical_row``
    → ``_flush_canonical_batch``）。这条链路标记「同步完成」用的是
    ``complete_embeddings_and_attach_indexes_batch`` / ``attach_embedding_to_indexes`` /
    ``attach_embedding_to_matching_content`` 三条 SQL，而它们**完全不经过**
    ``mark_image_synced`` —— 后者才是唯一带六列图片大小的写入点。
    于是：Qdrant 一直在写、``sync_time`` 一直在刷新、日志零告警，
    但 ``image_bytes/image_width/image_height/embed_width/embed_height/embed_max_pixels``
    永远是 NULL，管理端「每张图多少 KB」永远是 0。

这些用例锁死修复后的行为：
    1. 带 metrics 时，六列出现在同一条 UPDATE 的 SET 段里（原子性不变）；
    2. 不带 metrics 时生成的 SQL 与改动前**逐字一致**（旧调用方零行为差异）；
    3. 未采集到的行绑定 NULL，靠 COALESCE 保留库里旧值，绝不抹掉已有数字；
    4. 表名仍由 ``IMAGE_SEARCH_TABLE_SUFFIX`` 统一改写（含 ``_test``）；
    5. worker 源码里 canonical 收尾确实把 ``item.metrics`` 传下去了。
"""

from pathlib import Path
from unittest.mock import MagicMock

from app.image_size import IMAGE_SIZE_COLUMNS, measure_image
from app.mysql_repo import MySqlRepo

SYNC_WORKER = (
    Path(__file__).resolve().parents[1] / "app" / "sync_worker.py"
)

#: (image_bytes, (width, height)) 以及像素预算 —— 3000x2000 会被缩到预算内
BYTES = 236_000
SIZE = (3000, 2000)
BUDGET = 1_000_000


def _metrics():
    return measure_image(BYTES, SIZE, BUDGET)


def _repo_with_result(rowcounts, *, columns_available=True):
    """最小 MySqlRepo 替身：真 SQL 文本、假连接。"""
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    repo._image_size_columns_available = columns_available
    connection = MagicMock()
    connection.execute.side_effect = [MagicMock(rowcount=value) for value in rowcounts]
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction
    return repo, connection


def _fact_sql(connection):
    """取本次事务里那条 UPDATE image_search_image_fact 的语句文本。"""
    for call in connection.execute.call_args_list:
        sql = str(call.args[0])
        if "UPDATE image_search_image_fact" in sql:
            return sql, call.args[1]
    raise AssertionError("no fact UPDATE captured")


def test_canonical_batch_writes_all_six_image_size_columns():
    repo, connection = _repo_with_result([1, 1])
    metrics = _metrics()

    completed = repo.complete_embeddings_and_attach_indexes_batch(
        [(11, "lease-11", 101, "a" * 64, metrics)]
    )

    assert completed == 1
    sql, params = _fact_sql(connection)
    for column in IMAGE_SIZE_COLUMNS:
        assert f"fact.{column} = COALESCE(:{column}, fact.{column})" in sql
    # 与「标记同步完成」仍在同一条 UPDATE 里（原子性没有被拆开）
    assert "fact.sync_status = 1" in sql and "fact.sync_time = NOW()" in sql
    assert params[0]["image_bytes"] == BYTES
    assert params[0]["image_width"] == SIZE[0]
    assert params[0]["image_height"] == SIZE[1]
    assert params[0]["embed_max_pixels"] == BUDGET
    assert params[0]["embed_width"] * params[0]["embed_height"] <= BUDGET


def test_canonical_batch_sql_is_unchanged_when_nothing_was_measured():
    repo, connection = _repo_with_result([1, 1])

    repo.complete_embeddings_and_attach_indexes_batch(
        [(11, "lease-11", 101, "a" * 64)]
    )

    sql, params = _fact_sql(connection)
    # SQL 与改动前逐字一致：六列一个都不出现
    assert "image_bytes" not in sql
    assert "embed_max_pixels" not in sql
    # 绑定参数虽然多了六个键（占位以保持每行参数集一致），但值全是 NULL，
    # 而 SQL 里没有引用它们，因此对旧调用方是零行为差异。
    assert all(params[0][column] is None for column in IMAGE_SIZE_COLUMNS)


def test_unmeasured_rows_bind_null_and_preserve_existing_values():
    repo, connection = _repo_with_result([2, 2])

    # 第 1 行本次下载过（有 metrics），第 2 行复用了既有 embedding（没有 metrics）
    repo.complete_embeddings_and_attach_indexes_batch(
        [
            (11, "lease-11", 101, "a" * 64, _metrics()),
            (12, "lease-12", 102, "b" * 64, None),
        ]
    )

    sql, params = _fact_sql(connection)
    assert "fact.image_bytes = COALESCE(:image_bytes, fact.image_bytes)" in sql
    assert params[0]["image_bytes"] == BYTES
    # 没采集到的行六个绑定值全是 NULL ⇒ COALESCE 之后库里旧值原样保留
    assert all(params[1][column] is None for column in IMAGE_SIZE_COLUMNS)


def test_columns_available_probe_gates_the_write():
    """迁移 002 未执行时必须退回改动前的 SQL（否则整条采集语句会报错）。"""
    repo, connection = _repo_with_result([1, 1], columns_available=False)

    repo.complete_embeddings_and_attach_indexes_batch(
        [(11, "lease-11", 101, "a" * 64, _metrics())]
    )

    sql, _params = _fact_sql(connection)
    assert "image_bytes" not in sql


def test_attach_to_indexes_writes_metrics_only_when_downloaded():
    repo, connection = _repo_with_result([1])
    repo.attach_embedding_to_indexes([101], "a" * 64, 11, _metrics())
    sql, params = _fact_sql(connection)
    assert "fact.image_bytes = COALESCE(:image_bytes, fact.image_bytes)" in sql
    assert params["image_bytes"] == BYTES

    repo2, connection2 = _repo_with_result([1])
    repo2.attach_embedding_to_indexes([101], "a" * 64, 11)
    sql2, params2 = _fact_sql(connection2)
    assert "image_bytes" not in sql2
    assert all(params2.get(column) is None for column in IMAGE_SIZE_COLUMNS)


def _fanout_repo():
    """attach_embedding_to_matching_content 的替身：SELECT 第一批返回 id，第二批为空。"""
    repo = object.__new__(MySqlRepo)
    repo._job_name = "job"
    repo._image_size_columns_available = True
    connection = MagicMock()
    first = MagicMock()
    first.scalars.return_value.all.return_value = [101, 102]
    empty = MagicMock()
    empty.scalars.return_value.all.return_value = []
    # 循环体每轮两条语句：SELECT，然后 UPDATE；第二轮 SELECT 返回空 ⇒ 正常退出
    connection.execute.side_effect = [first, MagicMock(rowcount=2), empty]
    transaction = MagicMock()
    transaction.__enter__.return_value = connection
    transaction.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.begin.return_value = transaction
    return repo, connection


def test_matching_content_fanout_shares_the_same_image_size():
    """同一 content_sha256 的其它引用行是同一张图 ⇒ 同一份字节数与宽高。"""
    repo, connection = _fanout_repo()

    updated = repo.attach_embedding_to_matching_content(
        "a" * 64, 11, metrics=_metrics()
    )

    assert updated == 2
    sql, params = _fact_sql(connection)
    assert "fact.image_bytes = COALESCE(:image_bytes, fact.image_bytes)" in sql
    assert params["image_bytes"] == BYTES
    assert params["image_width"] == SIZE[0]


def test_matching_content_fanout_without_metrics_leaves_rows_untouched():
    repo, connection = _fanout_repo()

    repo.attach_embedding_to_matching_content("a" * 64, 11)

    sql, params = _fact_sql(connection)
    assert "image_bytes" not in sql
    assert all(params.get(column) is None for column in IMAGE_SIZE_COLUMNS)


def test_table_suffix_rewrite_applies_to_the_image_size_update(monkeypatch):
    """写哪张表由 IMAGE_SEARCH_TABLE_SUFFIX 决定（本环境是 _test），六列跟着走。"""
    monkeypatch.setenv("IMAGE_SEARCH_TABLE_SUFFIX", "_test")
    repo, connection = _repo_with_result([1, 1])

    repo.complete_embeddings_and_attach_indexes_batch(
        [(11, "lease-11", 101, "a" * 64, _metrics())]
    )

    sql, _params = _fact_sql(connection)
    assert "UPDATE image_search_image_fact_test fact" in sql
    assert "fact.image_bytes = COALESCE(:image_bytes, fact.image_bytes)" in sql


def test_suffix_probe_targets_the_suffixed_table(monkeypatch):
    """列探测也必须查同一张（带后缀的）表，否则会把"后缀表没加列"误判成可用。"""
    monkeypatch.setenv("IMAGE_SEARCH_TABLE_SUFFIX", "_test")
    repo = object.__new__(MySqlRepo)
    repo._image_size_columns_available = None
    connection = MagicMock()
    connection.execute.return_value.scalars.return_value.all.return_value = list(
        IMAGE_SIZE_COLUMNS
    )
    context = MagicMock()
    context.__enter__.return_value = connection
    context.__exit__.return_value = False
    repo._engine = MagicMock()
    repo._engine.connect.return_value = context

    assert repo.image_size_columns_available() is True
    probe_sql = str(connection.execute.call_args.args[0])
    probe_params = connection.execute.call_args.args[1]
    assert probe_params["table"] == "image_search_image_fact_test"
    assert "information_schema.COLUMNS" in probe_sql


def test_canonical_finalize_forwards_metrics_to_mysql():
    """源码契约：canonical 收尾必须把 item.metrics 传下去（防止再次漏接）。"""
    source = SYNC_WORKER.read_text(encoding="utf-8")
    flush = source.split("def _flush_canonical_batch", 1)[1].split(
        "def _sync_completed_search_stat_associations", 1
    )[0]

    assert "item.metrics," in flush
    assert "metrics=item.metrics" in flush
    # 复用分支（没有下载）也不能把 metrics 丢掉
    reuse = source.split("def _reuse_canonical_point", 1)[1].split(
        "def _flush_canonical_batch", 1
    )[0]
    assert "metrics: Optional[ImageSizeMetrics] = None" in reuse
    assert "metrics=metrics" in reuse

    prepare = source.split("def _prepare_canonical_row", 1)[1].split(
        "def _reuse_canonical_point", 1
    )[0]
    # 采集点就在既有「下载 + 解码」结果上，没有第二次下载
    assert prepare.count("metrics=self._measure_image_size(img_bytes, image)") >= 5
    assert prepare.count("_download_with_retries") == 2


def test_measure_image_needs_no_download_when_nothing_was_fetched():
    """复用既有 embedding 的分支：没有字节也没有位图 ⇒ 不采集、不覆盖。"""
    repo = object.__new__(MySqlRepo)
    assert repo._image_size_bind_params(None) == {
        column: None for column in IMAGE_SIZE_COLUMNS
    }
    assert repo._image_size_set_suffix([None]) == ""
