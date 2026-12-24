import ast
import io
from pathlib import Path

import pytest
from PIL import Image

from app.image_safety import ImageTooLargeError, decode_image_limited, validate_download_url
from app.settings import Settings


def test_download_url_rejects_database_supplied_private_address():
    with pytest.raises(ValueError, match="allowlist"):
        validate_download_url("http://169.254.169.254/latest/meta-data", set())


def test_download_url_rejects_unconfigured_public_host():
    with pytest.raises(ValueError, match="allowlist"):
        validate_download_url("https://attacker.example/image.jpg", {"files.example.internal"})


def test_download_url_allows_explicitly_configured_private_host():
    validate_download_url("http://internal-cdn.example/image.jpg", {"internal-cdn.example"})


def test_download_url_allows_explicit_subdomain_pattern():
    validate_download_url("https://a.cdn.example/image.jpg", {"*.cdn.example"})


def test_worker_rejects_image_decompression_bomb_by_pixel_budget():
    output = io.BytesIO()
    Image.new("RGB", (20, 20)).save(output, format="PNG")
    with pytest.raises(ImageTooLargeError, match="pixel limit"):
        decode_image_limited(output.getvalue(), 100)


def test_source_hash_reuse_is_disabled_by_default():
    settings = Settings(mysql_dsn="mysql+pymysql://user:pass@localhost/test")

    assert settings.source_sha256_trusted is False
    # 甲方 2026-09-20 要求 Worker 默认打开：代码默认值即"消费任务"。
    assert settings.sync_worker_paused is False
    assert settings.stats_store == "es"


def test_source_hash_reuse_requires_explicit_opt_in():
    settings = Settings(
        mysql_dsn="mysql+pymysql://user:pass@localhost/test",
        source_sha256_trusted=True,
    )

    assert settings.source_sha256_trusted is True


def test_legacy_mysql_or_shadow_statistics_configuration_is_rejected():
    for legacy_store in ("mysql", "shadow"):
        with pytest.raises(ValueError, match="STATS_STORE must be es"):
            Settings(
                mysql_dsn="mysql+pymysql://user:pass@localhost/test",
                stats_store=legacy_store,
            )


def test_legacy_worker_stats_refresh_is_disabled_by_default():
    source = (Path(__file__).parents[1] / "app" / "sync_worker.py").read_text(encoding="utf-8")
    module = ast.parse(source)
    worker_class = next(
        node for node in module.body if isinstance(node, ast.ClassDef) and node.name == "SyncWorker"
    )
    init = next(
        node for node in worker_class.body if isinstance(node, ast.FunctionDef) and node.name == "__init__"
    )
    default_by_name = {
        argument.arg: default
        for argument, default in zip(init.args.args[-len(init.args.defaults):], init.args.defaults)
    }
    default = default_by_name["stats_refresh_enabled"]

    assert isinstance(default, ast.Constant)
    assert default.value is False


def test_management_and_product_search_routes_have_no_mysql_fallback_calls():
    source = (Path(__file__).parents[1] / "app" / "api.py").read_text(encoding="utf-8")

    assert "deps.mysql_repo.image_search_" not in source
    assert "deps.mysql_repo.canonical_runtime_stats" not in source
    assert "resolver = deps.mysql_repo" not in source


def test_runtime_explicitly_disables_legacy_mysql_statistics_maintenance():
    source = (Path(__file__).parents[1] / "app" / "main.py").read_text(encoding="utf-8")

    assert "incremental_stats_enabled=False" in source
    assert "stats_refresh_enabled=False" in source
