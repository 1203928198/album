"""图片大小采集（甲方需求「搜图同步向量图片大小优化最低」的可见性底座）单测。"""

from app.image_size import (
    DEFAULT_IMAGE_MAX_EMBED_PIXELS,
    ImageSizeMetrics,
    measure_image,
    resolve_embed_target,
)


def test_default_budget_matches_documented_value():
    # 代码默认 4,000,000 像素 ≈ 2000×2000，与 settings.image_max_embed_pixels 一致
    assert DEFAULT_IMAGE_MAX_EMBED_PIXELS == 4_000_000


def test_small_image_needs_no_downscale():
    assert resolve_embed_target(512, 512, 4_000_000) is None
    assert resolve_embed_target(2000, 2000, 4_000_000) is None  # 恰好等于预算


def test_large_image_is_downscaled_to_budget():
    target = resolve_embed_target(3000, 2000, 1_000_000)
    assert target is not None
    width, height = target
    assert width * height <= 1_000_000
    assert width < 3000 and height < 2000
    # 等比：宽高比误差在取整范围内
    assert abs((width / height) - (3000 / 2000)) < 0.01


def test_extreme_image_never_returns_zero_side():
    target = resolve_embed_target(100_000, 10, 1_000)
    assert target is not None
    assert target[0] >= 1 and target[1] >= 1


def test_measure_image_reports_bytes_and_optimization():
    metrics = measure_image(236_000, (4000, 3000), 4_000_000)
    assert isinstance(metrics, ImageSizeMetrics)
    assert metrics.image_bytes == 236_000
    assert metrics.image_width == 4000 and metrics.image_height == 3000
    assert metrics.image_pixels == 12_000_000
    assert metrics.size_optimized is True
    assert metrics.embed_max_pixels == 4_000_000
    assert metrics.embed_width * metrics.embed_height <= 4_000_000


def test_measure_image_marks_original_when_under_budget():
    metrics = measure_image(90_000, (800, 600), 4_000_000)
    assert metrics.size_optimized is False
    assert metrics.embed_width is None and metrics.embed_height is None
    assert metrics.embed_max_pixels == 4_000_000


def test_measure_image_degrades_gracefully_without_decoded_size():
    metrics = measure_image(1234, None, 4_000_000)
    assert metrics.image_bytes == 1234
    assert metrics.image_width is None
    assert metrics.size_optimized is None
    assert metrics.embed_max_pixels is None


def test_measure_image_tolerates_garbage_input():
    metrics = measure_image(None, ("x", "y"), 0)
    assert metrics.image_bytes is None
    assert metrics.image_width is None
    assert metrics.size_optimized is None


def test_measure_image_as_params_keys_match_columns():
    from app.image_size import IMAGE_SIZE_COLUMNS

    params = measure_image(1, (10, 10), 4_000_000).as_params()
    assert set(params.keys()) == set(IMAGE_SIZE_COLUMNS)


def test_embedder_uses_the_same_rule(monkeypatch):
    """embedding.ImageEmbedder 真正缩略时用的目标尺寸必须与采集口径一致。"""
    from unittest.mock import MagicMock, Mock

    from app.embedding import ImageEmbedder

    embedder = ImageEmbedder.__new__(ImageEmbedder)
    embedder._max_embed_pixels = 1_000_000
    processor = Mock()
    processor.return_value = {"pixel_values": Mock()}
    embedder._processor = processor
    model = Mock()
    # 归一化那一步是 features / features.norm(...).clamp_min(...)，需要 MagicMock 才支持 __truediv__
    features = MagicMock()
    features.norm.return_value.clamp_min.return_value = 1.0
    model.get_image_features.return_value = features
    embedder._model = model
    embedder._device = Mock()

    assert embedder.max_embed_pixels == 1_000_000

    from PIL import Image

    with monkeypatch.context() as patch_ctx:
        class _Noop:
            def __enter__(self):
                return None

            def __exit__(self, *args):
                return False

        patch_ctx.setattr("torch.inference_mode", lambda: _Noop())
        embedder.embed_pils([Image.new("RGB", (3000, 2000), color="red")])

    actual = embedder._processor.call_args.kwargs["images"][0].size
    expected = resolve_embed_target(3000, 2000, 1_000_000)
    assert actual == expected
