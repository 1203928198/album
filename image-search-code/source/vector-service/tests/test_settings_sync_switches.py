"""设置层的两个新开关：默认值、env 映射、非法值不崩（回落默认并 warning）。

只断言 ``Settings``（pydantic-settings）本身，不构造 repo / 不连任何后端。
"""

import pytest

from app.settings import Settings
from app.sync_tuning import (
    DEFAULT_SYNC_CLAIM_ORDER,
    DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS,
    DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED,
    DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH,
)


def _settings(**overrides) -> Settings:
    # 显式 kwargs 优先于环境变量与 .env，保证断言不受本机 env 影响。
    return Settings(
        mysql_dsn="mysql+pymysql://user:pass@localhost/test",
        **overrides,
    )


def test_new_switches_default_to_current_behaviour():
    settings = _settings()

    # 默认安全：认领顺序还是改动前的先到先得；流水线重叠关闭 = 改动前的串行两段。
    assert settings.sync_claim_order == DEFAULT_SYNC_CLAIM_ORDER == "fifo"
    assert settings.sync_pipeline_overlap_enabled is DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED
    assert settings.sync_pipeline_overlap_enabled is False
    assert settings.sync_pipeline_prefetch_depth == DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH == 2
    assert (
        settings.sync_pipeline_download_workers
        == DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS
        == 0
    )


def test_new_switches_read_their_documented_environment_variables(monkeypatch):
    monkeypatch.setenv("SYNC_CLAIM_ORDER", "newest")
    monkeypatch.setenv("SYNC_PIPELINE_OVERLAP_ENABLED", "true")
    monkeypatch.setenv("SYNC_PIPELINE_PREFETCH_DEPTH", "4")
    monkeypatch.setenv("SYNC_PIPELINE_DOWNLOAD_WORKERS", "3")

    settings = _settings()

    assert settings.sync_claim_order == "newest"
    assert settings.sync_pipeline_overlap_enabled is True
    assert settings.sync_pipeline_prefetch_depth == 4
    assert settings.sync_pipeline_download_workers == 3


def test_invalid_claim_order_falls_back_to_fifo_with_a_warning(caplog):
    settings = _settings(sync_claim_order="oldest")

    assert settings.sync_claim_order == "fifo"
    assert "falling back to 'fifo'" in caplog.text


def test_invalid_pipeline_switch_values_never_crash_startup(caplog):
    settings = _settings(
        sync_pipeline_overlap_enabled="maybe",
        sync_pipeline_prefetch_depth="abc",
        sync_pipeline_download_workers="2.5",
    )

    # 开关回落 false（保持改动前行为）；两个整数回落 0 = 由 resolve_* 取安全默认。
    assert settings.sync_pipeline_overlap_enabled is False
    assert settings.sync_pipeline_prefetch_depth == 0
    assert settings.sync_pipeline_download_workers == 0
    assert "is not an integer" in caplog.text


@pytest.mark.parametrize(
    "raw, expected",
    [("fifo", "fifo"), ("FIFO", "fifo"), (" newest ", "newest")],
)
def test_claim_order_is_case_insensitive(raw, expected):
    assert _settings(sync_claim_order=raw).sync_claim_order == expected


def test_worker_node_ip_placeholder_is_treated_as_unset():
    """模板占位符不能当 IP 上报：否则多节点在管理端看起来是同一个 IP。"""
    assert _settings(worker_node_ip="REPLACE_WITH_PRIVATE_IP").worker_node_ip == ""
    assert _settings(worker_node_ip="replace_with_node_ip").worker_node_ip == ""
    assert _settings(worker_node_ip="  ").worker_node_ip == ""
    assert _settings(worker_node_ip="10.1.2.3").worker_node_ip == "10.1.2.3"
