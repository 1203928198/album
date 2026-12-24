"""管理端「同步参数配置」→ Python 侧参数覆盖（启动兜底 + 运行期热更）单测。"""

import time
from dataclasses import dataclass

import app.runtime_config_overrides as rco
from app.runtime_config_overrides import (
    HOT_IMAGE_CONFIG_KEYS,
    RUNTIME_CONFIG_KEYS,
    apply_hot_image_config,
    apply_runtime_config_overrides,
    coerce_runtime_value,
    fetch_hot_image_config,
    record_env_defaults,
    start_hot_config_refresher,
)


@dataclass
class _FakeSettings:
    """只带被测字段的最小 Settings 替身（不改动真实 Settings）。"""

    mysql_dsn: str = "mysql+pymysql://u:p@127.0.0.1:3306/ht_db?charset=utf8mb4"
    mysql_connect_timeout: float = 1.0
    image_max_embed_pixels: int = 4_000_000
    image_max_pixels: int = 40_000_000
    image_download_max_bytes: int = 20 * 1024 * 1024
    image_upload_max_bytes: int = 20 * 1024 * 1024
    sync_images_per_second: float = 4.0


def _rows(**values):
    return [{"config_key": key, "config_value": value} for key, value in values.items()]


def test_overrides_apply_and_report_keys():
    settings = _FakeSettings()
    applied = apply_runtime_config_overrides(
        settings, fetch=lambda s: _rows(sync_image_max_embed_pixels="1000000")
    )
    assert applied == ["sync_image_max_embed_pixels"]
    assert settings.image_max_embed_pixels == 1_000_000


def test_all_known_keys_are_wired_to_settings_fields():
    settings = _FakeSettings()
    # 用对每个键都合法的值（image_max_pixels 下界是 100 万，不能用 123456）
    payload = {key: "1234567" for key, _field, _env, _kind in RUNTIME_CONFIG_KEYS}
    settings.sync_images_per_second = 4.0
    applied = apply_runtime_config_overrides(settings, fetch=lambda s: _rows(**payload))
    assert sorted(applied) == sorted(payload.keys())
    assert settings.image_max_embed_pixels == 1234567
    assert settings.image_max_pixels == 1234567
    assert settings.image_download_max_bytes == 1234567
    assert settings.image_upload_max_bytes == 1234567
    assert settings.sync_images_per_second == 1234567


def test_invalid_value_falls_back_to_env_default():
    settings = _FakeSettings()
    applied = apply_runtime_config_overrides(
        settings,
        fetch=lambda s: _rows(
            sync_image_max_embed_pixels="not-a-number",
            sync_images_per_second="-3",
            sync_image_max_pixels="0",
        ),
    )
    assert applied == []
    assert settings.image_max_embed_pixels == 4_000_000
    assert settings.sync_images_per_second == 4.0
    assert settings.image_max_pixels == 40_000_000


def test_read_failure_never_breaks_startup():
    settings = _FakeSettings()

    def boom(_settings):
        raise RuntimeError("system_config unavailable")

    assert apply_runtime_config_overrides(settings, fetch=boom) == []
    assert settings.image_max_embed_pixels == 4_000_000


def test_coerce_runtime_value():
    assert coerce_runtime_value("int", "20971520") == 20971520
    assert coerce_runtime_value("int", " 7 ") == 7
    assert coerce_runtime_value("float", "12.5") == 12.5
    assert coerce_runtime_value("int", "12.5") == 12
    assert coerce_runtime_value("int", "") is None
    assert coerce_runtime_value("int", None) is None
    assert coerce_runtime_value("int", "abc") is None


# ==================== 运行期热更（2026-10-19） ====================


@dataclass
class _FakeEmbedder:
    """只带 max_embed_pixels 读写面的 ImageEmbedder 替身。"""

    _max_embed_pixels: int = 4_000_000

    @property
    def max_embed_pixels(self) -> int:
        return self._max_embed_pixels

    def set_max_embed_pixels(self, value: int) -> None:
        self._max_embed_pixels = max(1, int(value))


@dataclass
class _FakeWorker:
    """只带下载/解码两个实例变量的 SyncWorker 替身。"""

    _image_download_max_bytes: int = 20 * 1024 * 1024
    _image_max_pixels: int = 40_000_000


def test_hot_keys_are_subset_of_startup_keys():
    """热更键必须是启动兜底键的子集，否则启动时读不到、热更却认得的怪状态。"""
    startup = {item[0] for item in RUNTIME_CONFIG_KEYS}
    assert {item[0] for item in HOT_IMAGE_CONFIG_KEYS} <= startup
    # 速率不在图片热更清单里：它由 SyncWorker 的批次边界单独处理（要重建令牌桶）
    assert "sync_images_per_second" not in {item[0] for item in HOT_IMAGE_CONFIG_KEYS}


def test_hot_apply_updates_all_three_consumers():
    """settings / embedder / worker 三处必须同步改，否则会出现"显示已生效、某环节仍用旧值"。"""
    settings = _FakeSettings()
    embedder = _FakeEmbedder()
    worker = _FakeWorker()
    changed = apply_hot_image_config(
        settings,
        {
            "sync_image_max_embed_pixels": 1_000_000,
            "sync_image_max_pixels": 10_000_000,
            "sync_image_download_max_bytes": 5 * 1024 * 1024,
            "sync_image_upload_max_bytes": 8 * 1024 * 1024,
        },
        embedder=embedder,
        worker=worker,
    )
    assert sorted(changed) == sorted([
        "sync_image_max_embed_pixels",
        "sync_image_max_pixels",
        "sync_image_download_max_bytes",
        "sync_image_upload_max_bytes",
    ])
    assert settings.image_max_embed_pixels == 1_000_000
    assert embedder.max_embed_pixels == 1_000_000
    assert settings.image_max_pixels == 10_000_000
    assert worker._image_max_pixels == 10_000_000
    assert settings.image_download_max_bytes == 5 * 1024 * 1024
    assert worker._image_download_max_bytes == 5 * 1024 * 1024
    assert settings.image_upload_max_bytes == 8 * 1024 * 1024


def test_hot_apply_reports_only_changed_keys():
    settings = _FakeSettings()
    changed = apply_hot_image_config(
        settings, {"sync_image_max_embed_pixels": 4_000_000}  # 与当前值相同
    )
    assert changed == []


def test_hot_apply_skips_invalid_and_missing_consumers():
    """非法值跳过；没有 embedder/worker（纯 API 进程）也不能抛。"""
    settings = _FakeSettings()
    changed = apply_hot_image_config(
        settings,
        {"sync_image_max_embed_pixels": None, "sync_image_max_pixels": 10_000_000},
        embedder=None,
        worker=None,
    )
    assert changed == ["sync_image_max_pixels"]
    assert settings.image_max_embed_pixels == 4_000_000
    assert settings.image_max_pixels == 10_000_000


def test_hot_refresher_thread_applies_without_restart(monkeypatch):
    """后台线程跑一轮即把库值同步到消费方（模拟管理端保存后无需重建容器）。"""
    settings = _FakeSettings()
    embedder = _FakeEmbedder()
    worker = _FakeWorker()
    monkeypatch.setattr(
        rco,
        "fetch_hot_image_config",
        lambda s: {"sync_image_max_embed_pixels": 2_000_000},
    )
    thread = start_hot_config_refresher(settings, embedder=embedder, worker=worker, interval_seconds=1.0)
    assert thread is not None and thread.daemon is True
    deadline = time.monotonic() + 3.0
    while time.monotonic() < deadline and settings.image_max_embed_pixels != 2_000_000:
        time.sleep(0.05)
    assert settings.image_max_embed_pixels == 2_000_000
    assert embedder.max_embed_pixels == 2_000_000


# ==================== 回退语义 / 安全区间（2026-10-19 修复） ====================


def test_hot_apply_reverts_to_startup_default_when_row_removed():
    """库里删行/清空后必须回退启动默认，而不是继续跑上一次保存的旧值。"""
    settings = _FakeSettings()
    # 启动兜底：库里没有这些键 → 顺手记下 env/代码默认值快照
    apply_runtime_config_overrides(settings, fetch=lambda s: [])
    apply_hot_image_config(settings, {"sync_image_max_embed_pixels": 1_000_000})
    assert settings.image_max_embed_pixels == 1_000_000

    changed = apply_hot_image_config(settings, {})  # 行被删/清空 → fetch 返回空
    assert "sync_image_max_embed_pixels" in changed
    assert settings.image_max_embed_pixels == 4_000_000


def test_hot_apply_reverts_when_value_invalid():
    """非法值（None/空串解析失败）同样回退默认，避免"页面显示默认、进程用旧值"。"""
    settings = _FakeSettings()
    apply_runtime_config_overrides(settings, fetch=lambda s: [])
    apply_hot_image_config(settings, {"sync_image_max_pixels": 10_000_000})
    assert settings.image_max_pixels == 10_000_000

    apply_hot_image_config(settings, {"sync_image_max_pixels": None})
    assert settings.image_max_pixels == 40_000_000


def test_hot_apply_without_snapshot_keeps_current_value():
    """没有默认值快照时（单测/非常规调用）没有回退目标，必须保持现状而不是写 None。"""
    settings = _FakeSettings()
    changed = apply_hot_image_config(settings, {})
    assert changed == []
    assert settings.image_max_embed_pixels == 4_000_000


def test_record_env_defaults_is_idempotent():
    """快照只记第一次：第二次调用时 settings 可能已被库值覆盖，不能把库值当默认值。"""
    settings = _FakeSettings()
    record_env_defaults(settings)
    settings.image_max_embed_pixels = 1_000_000
    record_env_defaults(settings)  # 不应覆盖首轮快照
    apply_hot_image_config(settings, {})
    assert settings.image_max_embed_pixels == 4_000_000


def test_fetch_hot_image_config_rejects_out_of_range(monkeypatch):
    """低于下界（1 字节）与超上界（1e11）都必须被拒，合法的照常返回。"""
    settings = _FakeSettings()
    monkeypatch.setattr(
        rco,
        "_fetch_rows_for",
        lambda s, keys: [
            {"config_key": "sync_image_download_max_bytes", "config_value": "1"},
            {"config_key": "sync_image_max_embed_pixels", "config_value": "100000000000"},
            {"config_key": "sync_image_upload_max_bytes", "config_value": "1048576"},
        ],
    )
    assert fetch_hot_image_config(settings) == {"sync_image_upload_max_bytes": 1048576}


def test_coerce_handles_scientific_notation_and_non_finite():
    """运维把像素数写成 1e9 是常见写法，不能当非法值静默丢掉；nan/inf 必须拒绝。"""
    assert coerce_runtime_value("int", "1e9") == 1_000_000_000
    assert coerce_runtime_value("int", "1000000.7") == 1_000_000
    assert coerce_runtime_value("float", "nan") is None
    assert coerce_runtime_value("float", "inf") is None
    assert coerce_runtime_value("float", "-inf") is None


def test_hot_refresher_reverts_when_db_returns_empty(monkeypatch):
    """库里行被删/值非法被过滤后 fetch 返回空字典——线程必须照样跑 apply 回退默认。

    回归的是端到端验证时发现的缺陷：``if not values: continue`` 会让回退路径永远
    走不到，管理端清空配置后进程仍用旧值，直到重启才对齐。
    """
    settings = _FakeSettings()
    apply_runtime_config_overrides(settings, fetch=lambda s: [])  # 记下默认值快照
    apply_hot_image_config(settings, {"sync_image_max_embed_pixels": 1_000_000})
    assert settings.image_max_embed_pixels == 1_000_000

    monkeypatch.setattr(rco, "fetch_hot_image_config", lambda s: {})
    start_hot_config_refresher(settings, interval_seconds=1.0)
    deadline = time.monotonic() + 3.0
    while time.monotonic() < deadline and settings.image_max_embed_pixels != 4_000_000:
        time.sleep(0.05)
    assert settings.image_max_embed_pixels == 4_000_000


