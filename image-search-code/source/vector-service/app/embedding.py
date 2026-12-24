from __future__ import annotations

import os
import threading
from typing import List, Sequence

import torch
from PIL import Image
from transformers import CLIPModel, CLIPProcessor

from app.image_size import DEFAULT_IMAGE_MAX_EMBED_PIXELS, resolve_embed_target


class ImageEmbedder:
    def __init__(
        self,
        model_name: str,
        device: str,
        expected_dim: int,
        torch_num_threads: int = 0,
        torch_num_interop_threads: int = 0,
        max_embed_pixels: int = 0,
    ):
        self._model_name = model_name
        self._device = torch.device(device)
        self._expected_dim = expected_dim
        self._max_embed_pixels = max(1, int(max_embed_pixels))
        self._lock = threading.Lock()
        self._processor: CLIPProcessor | None = None
        self._model: CLIPModel | None = None
        if self._device.type == "cpu":
            if torch_num_threads > 0:
                torch.set_num_threads(torch_num_threads)
            if torch_num_interop_threads > 0:
                try:
                    torch.set_num_interop_threads(torch_num_interop_threads)
                except RuntimeError:
                    pass

    @property
    def model_name(self) -> str:
        return self._model_name

    @property
    def expected_dim(self) -> int:
        return self._expected_dim

    @property
    def max_embed_pixels(self) -> int:
        """向量化输入像素预算（= 当时的 IMAGE_MAX_EMBED_PIXELS）。

        worker 采集"这张图有没有被大小优化缩略"时读这里，
        与下面 :meth:`embed_pils` 真实使用的预算**同源**，不会出现
        "管理端显示未缩略、实际却缩略了"的口径漂移。
        """
        return getattr(self, "_max_embed_pixels", DEFAULT_IMAGE_MAX_EMBED_PIXELS)

    def set_max_embed_pixels(self, value: int) -> None:
        """运行期热更向量化像素预算（管理端「同步参数配置」保存后由热更线程调用）。

        ``max_embed_pixels`` 是只读 property，故通过本方法写入私有字段。
        只影响此后处理的图片：``embed_pils`` 每次调用都读 ``self._max_embed_pixels``，
        已在处理的那张仍用它进入时读到的预算，因此无需暂停 worker。
        """
        self._max_embed_pixels = max(1, int(value))

    def _ensure_loaded(self) -> None:
        if self._model is not None and self._processor is not None:
            return
        with self._lock:
            if self._model is not None and self._processor is not None:
                return
            local_only = os.getenv("HF_HUB_OFFLINE") == "1" or os.getenv("TRANSFORMERS_OFFLINE") == "1" or os.getenv("LOCAL_FILES_ONLY") == "1"
            cache_dir = os.getenv("HF_HOME") or os.getenv("TRANSFORMERS_CACHE")
            processor = CLIPProcessor.from_pretrained(self._model_name, local_files_only=local_only, cache_dir=cache_dir)
            model = CLIPModel.from_pretrained(self._model_name, local_files_only=local_only, cache_dir=cache_dir)
            model.to(self._device)
            model.eval()
            self._processor = processor
            self._model = model

    def embed_pil(self, image: Image.Image) -> List[float]:
        return self.embed_pils([image])[0]

    def embed_pils(self, images: Sequence[Image.Image]) -> List[List[float]]:
        self._ensure_loaded()
        assert self._model is not None
        assert self._processor is not None

        rgb_images = [image if image.mode == "RGB" else image.convert("RGB") for image in images]
        if not rgb_images:
            return []

        # 向量图片大小优化：超限大图先等比缩略再推理，降低解码/推理内存与耗时。
        # 不改变内容哈希与去重语义（哈希在解码后、进入本方法前已按原尺寸计算）。
        # 缩略生成新图，原图不在此关闭（由调用方统一 close，避免误关共享对象）。
        # 缩略规则与 worker 采集用的 app.image_size.resolve_embed_target **同一函数**，
        # 因此落库的 embed_width/embed_height 就是这里真正喂给处理器的尺寸。
        if self._max_embed_pixels > 0:
            limit = self._max_embed_pixels
            resized: List[Image.Image] = []
            for image in rgb_images:
                width, height = image.size
                target = resolve_embed_target(width, height, limit)
                if target is None:
                    resized.append(image)
                else:
                    resized.append(image.resize(target, Image.LANCZOS))
            rgb_images = resized

        inputs = self._processor(images=rgb_images, return_tensors="pt")
        inputs = {k: v.to(self._device) for k, v in inputs.items()}

        with torch.inference_mode():
            features = self._model.get_image_features(**inputs)
            features = features / features.norm(p=2, dim=-1, keepdim=True).clamp_min(1e-12)

        vectors = features.detach().cpu().float().tolist()
        for vec in vectors:
            if len(vec) != self._expected_dim:
                raise ValueError(f"embedding dim mismatch: got {len(vec)} expected {self._expected_dim}")
        return vectors

    def warmup(self, batch_size: int = 1) -> List[float]:
        """Prime both model loading and the production batch inference path."""
        safe_batch_size = max(1, min(int(batch_size), 8))
        images = [
            Image.new("RGB", (224, 224), color="white")
            for _ in range(safe_batch_size)
        ]
        return self.embed_pils(images)[0]
