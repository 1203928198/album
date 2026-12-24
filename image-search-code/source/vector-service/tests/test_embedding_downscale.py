from unittest.mock import MagicMock, Mock, patch

from PIL import Image

from app.embedding import ImageEmbedder


def _embedder_with_processor(max_embed_pixels: int = 4_000_000):
    embedder = ImageEmbedder.__new__(ImageEmbedder)
    embedder._max_embed_pixels = max_embed_pixels
    processor = Mock()
    # 处理器输出必须是可以 .to(device) 的张量样对象：原先返回字符串 "pt"，
    # 会在 embed_pils 的 inputs = {k: v.to(self._device) ...} 处抛
    # AttributeError: 'str' object has no attribute 'to'（mock 写法问题，与被测逻辑无关）。
    processor.return_value = {"pixel_values": Mock()}
    embedder._processor = processor
    model = Mock()
    # features 必须是 MagicMock：embed_pils 里要做 features / features.norm(...).clamp_min(...)
    # 的除法，普通 Mock 不支持 __truediv__（原测试用 Mock，因此一直抛 TypeError）。
    features = MagicMock()
    features.norm.return_value.clamp_min.return_value = 1.0
    model.get_image_features.return_value = features
    embedder._model = model
    embedder._device = Mock()
    return embedder


def test_embed_pils_downscales_over_limit_images():
    embedder = _embedder_with_processor(max_embed_pixels=1_000_000)
    # 3000x2000 = 6M pixels > 1M budget
    big = Image.new("RGB", (3000, 2000), color="red")
    with patch("torch.inference_mode", lambda: _noop_context()):
        embedder.embed_pils([big])
    images = embedder._processor.call_args.kwargs["images"]
    assert len(images) == 1
    width, height = images[0].size
    assert width * height <= 1_000_000
    assert width < 3000 and height < 2000


def test_embed_pils_keeps_small_images_untouched():
    embedder = _embedder_with_processor(max_embed_pixels=1_000_000)
    small = Image.new("RGB", (512, 512), color="blue")
    with patch("torch.inference_mode", lambda: _noop_context()):
        embedder.embed_pils([small])
    images = embedder._processor.call_args.kwargs["images"]
    assert images[0].size == (512, 512)


class _noop_context:
    def __enter__(self):
        return None

    def __exit__(self, *args):
        return False
