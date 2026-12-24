from pathlib import Path


MIGRATION_DIR = Path(__file__).parents[2] / "migrations" / "image-search-dedupe"


def _read(name: str) -> str:
    return (MIGRATION_DIR / name).read_text()


def test_default_migrations_are_additive_and_staged():
    default_files = [
        "01_create_small_tables.sql",
        "01b_add_sync_task_generation.sql",
        "01c_prepare_existing_sync_tasks.sql",
        "01d_add_sync_task_cleanup_index.sql",
        "02_add_fact_columns.sql",
        "03a_add_fact_embedding_scope_index.sql",
        "03b_add_fact_content_hash_index.sql",
        "05_add_stats_columns.sql",
        "06_create_incremental_stats_rollups.sql",
    ]
    combined = "\n".join(_read(name).upper() for name in default_files)

    assert "DROP TABLE" not in combined
    assert "DROP COLUMN" not in combined
    assert "TRUNCATE" not in combined
    assert "DELETE FROM IMAGE_SEARCH_IMAGE_FACT" not in combined
    assert "ALGORITHM=INSTANT" in _read("02_add_fact_columns.sql").upper()
    assert "LOCK=NONE" in _read("03a_add_fact_embedding_scope_index.sql").upper()
    assert "LOCK=NONE" in _read("03b_add_fact_content_hash_index.sql").upper()
    assert "ALGORITHM=INSTANT" in _read("01b_add_sync_task_generation.sql").upper()
    assert "LOCK=NONE" in _read("01d_add_sync_task_cleanup_index.sql").upper()


def test_sync_task_generation_columns_prevent_lost_mutations_during_a_lease():
    create_sql = _read("01_create_small_tables.sql").upper()
    upgrade_sql = _read("01b_add_sync_task_generation.sql").upper()

    for column in ("EVENT_VERSION", "CLAIMED_VERSION"):
        assert column in create_sql
        assert column in upgrade_sql


def test_existing_sync_task_cutover_only_releases_expired_or_invalid_leases():
    cutover_sql = _read("01c_prepare_existing_sync_tasks.sql").upper()

    assert "WHERE STATUS = 1" in cutover_sql
    assert "LEASE_UNTIL < NOW()" in cutover_sql
    assert "WHERE STATUS <> 1" in cutover_sql
    assert "UPDATE IMAGE_SEARCH_SYNC_TASK\nSET EVENT_VERSION" not in cutover_sql
    assert "DELETE FROM IMAGE_SEARCH_SYNC_TASK" not in cutover_sql
    assert "TRUNCATE" not in cutover_sql


def test_preflight_and_postcheck_cover_generation_columns_and_task_indexes():
    preflight = _read("00_preflight_readonly.sql").upper()
    postcheck = _read("99_postcheck_readonly.sql").upper()

    for column in ("EVENT_VERSION", "CLAIMED_VERSION"):
        assert column in preflight
        assert column in postcheck
    for index in (
        "UK_IMAGE_SEARCH_SYNC_TASK_KEY",
        "IDX_IMAGE_SEARCH_SYNC_TASK_CLAIM",
        "IDX_IMAGE_SEARCH_SYNC_TASK_LEASE_FETCH",
        "IDX_IMAGE_SEARCH_SYNC_TASK_INDEX_EVENT",
        "IDX_IMAGE_SEARCH_SYNC_TASK_CLEANUP",
    ):
        assert index in preflight
        assert index in postcheck
    assert "GENERATION_DATA_STATUS" in postcheck
    assert "INDEX_CONTRACT_STATUS" in postcheck


def test_large_source_indexes_remain_optional():
    optional_sql = _read("04_add_optional_source_indexes.sql").upper()
    default_sql = "\n".join(
        path.read_text().upper()
        for path in MIGRATION_DIR.glob("*.sql")
        if path.name
        not in {
            "00_preflight_readonly.sql",
            "04_add_optional_source_indexes.sql",
            "99_postcheck_readonly.sql",
        }
    )

    assert "SYS_PRODUCT_DOC_INDEX" in optional_sql
    assert "IDX_IMAGE_SEARCH_UPDATE_CURSOR" in optional_sql
    assert "IDX_IMAGE_SEARCH_UPDATE_CURSOR" not in default_sql


def test_preflight_uses_version_compatible_variable_lookup():
    preflight = _read("00_preflight_readonly.sql").upper()

    assert "SHOW VARIABLES" in preflight
    assert "TRANSACTION_ISOLATION" in preflight
    assert "TX_ISOLATION" in preflight
    assert "@@TRANSACTION_ISOLATION" not in preflight
    assert "UK_IMAGE_SEARCH_SYNC_TASK_KEY" in preflight
    assert "IDX_IMAGE_SEARCH_SYNC_TASK_CLAIM" in preflight


def test_incremental_statistics_migration_contains_rollups_and_projection():
    migration = _read("06_create_incremental_stats_rollups.sql").upper()

    for table in (
        "IMAGE_SEARCH_STATS_DIRTY_INDEX",
        "IMAGE_SEARCH_STATS_INDEX_PROJECTION",
        "IMAGE_SEARCH_STATS_HOURLY_ROLLUP",
        "IMAGE_SEARCH_STATS_PRODUCT_HOURLY_ROLLUP",
        "IMAGE_SEARCH_STATS_USER_HOURLY_ROLLUP",
        "IMAGE_SEARCH_STATS_SNAPSHOT_ROLLUP",
    ):
        assert table in migration
    for fact_only_column in ("DOC_ID", "EFFECTIVE_UPDATE_TIME", "ERROR_MESSAGE", "LAST_ATTEMPT_TIME"):
        projection = migration.split("CREATE TABLE IF NOT EXISTS IMAGE_SEARCH_STATS_INDEX_PROJECTION", 1)[1].split(
            ") ENGINE=INNODB", 1
        )[0]
        assert fact_only_column not in projection
    assert "IDX_STATS_PROJECTION_FILTER" in migration
    assert migration.count("KEY IDX_STATS_PROJECTION_") == 3
    assert "CONTENT_SHA256 BINARY(32)" in migration
    assert "GENERATION" in migration


def test_incremental_statistics_migration_is_in_manifest():
    manifest = (MIGRATION_DIR.parent / "001_image_search_dedupe.sql").read_text()

    assert "06_create_incremental_stats_rollups.sql" in manifest
    assert "01d_add_sync_task_cleanup_index.sql" in manifest


def test_stats_projection_capacity_gate_is_documented_before_migration_06():
    runbook = (MIGRATION_DIR.parents[1] / "runbooks" / "image-search-canonical-rollout.md").read_text()
    gate = (MIGRATION_DIR.parents[1] / "scripts" / "check_stats_rollup_capacity.py").read_text()

    assert "check_stats_rollup_capacity.py" in runbook
    assert "禁止执行" in runbook
    assert "approved" in gate
    assert "minimum-reserve-bytes" in gate
