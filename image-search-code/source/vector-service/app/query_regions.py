"""截图 / 多主体图的候选区域提议（不依赖任何检测模型）。

背景
----
原实现（``api.py`` 的 ``_query_image_variant_boxes``）按图片宽高比给出
``h*0.06 / h*0.55 / h*0.58 / h*0.68`` 这类**写死的百分比矩形**，同一套比例套在
所有截图上，四个框没有一个对准截图里的商品实体；默认检索又是这几个框结果的并集，
所以表现为"截图多图识别一塌糊涂"。

本模块用纯 numpy + Pillow 做内容分析，替换上面的固定比例：

1. 估计背景色（量化后的众数）→ 得到"内容掩码"（与背景差异大的像素 + 高饱和像素）；
2. 行投影：内容像素占比足够高的连续行 → 一条"内容带"（商品卡片之间的空白会被切开）；
3. 带内列投影：把左右双列的网格布局切开；
4. 过滤过小/过扁的框、去掉几乎等于整图的框，按面积降序，限制数量。

单主体商品图的补充分支（2026-11-02）
------------------------------------
上面的内容块分析对"截图里排着多张商品卡片"很有效，但**单张商品实拍图**
通常只会得到一块内容（整件商品本身），或者因为商品占满画面而被"几乎等于整图"
规则过滤掉，最终只剩上游的 ``full`` 整图变体。前端因此看不到"整件商品 + 各个
细节局部"的切片，表现为"上传后只有一张原图"。

本模块在"内容分析最终只剩 0~1 块"时，把这块内容按纵向切成 2~3 个**细节条带**
（带少量重叠，避免细节正好卡在切缝上），作为细节候选返回：

* 整件商品仍由上游的 ``full`` 整图变体承担；
* 这些条带只是"局部视图"，不含任何语义标签（鞋面/鞋底等），
  语义细节需要接入视觉模型后才能提供；
* 多块内容的截图保持原行为，不会在被切好的卡片上再叠一层条带。

设计约束
--------
* **无模型、无网络、无新依赖**（只用 numpy + Pillow，两者都已是现有依赖）；
* **确定性**：同一张图两次调用结果逐字节一致 —— 前端的 ``query_variant`` /
  ``candidateId`` 依赖服务端"重算后能匹配上"，不确定的框会导致 400；
* **坐标**：返回原图坐标系下的 ``(left, top, right, bottom)``，左闭右开；
* 识别不出来时返回空列表，由调用方回退成"只有整图"的旧行为。
"""

from __future__ import annotations

from typing import List, Sequence, Tuple

import numpy as np
from PIL import Image

Box = Tuple[int, int, int, int]

# 分析用的下采样宽度上限：区域提议不需要原图分辨率，480 足够且快得多
_ANALYZE_WIDTH = 480
# 估计背景色时的量化步长（越大越抗噪，越小越精确）
_BG_QUANT = 16
# 与背景的 RGB 绝对差之和超过它就算内容像素
_CONTENT_DIFF = 60
# 饱和度（max-min）超过它也算内容像素（纯色背景上的彩色商品）
_CONTENT_SAT = 40

# 单主体图细节条带的切分参数（见模块注释「单主体商品图的补充分支」）：
#   * 最多切 3 条（上/中/下），高度不足时退化为 2 条；
#   * 相邻条带重叠 12%，避免商品细节刚好落在切缝上被一分为二。
_DETAIL_BAND_MAX = 3
_DETAIL_BAND_OVERLAP = 0.12

# 进程级调用计数：``propose_regions`` 单次是 70~115ms 量级的纯 CPU 工作
# （1440x1920，容器内基准见 F:\AI\DP\_b_py\micro_primitives.out.txt），
# 而 api 每请求会走到它 3 次（入口校验 / 检索内部 / 响应组装）。
# 计数用于证明 app/query_region_cache.py 的去重真的生效：稳定态下
# "每请求调用次数"应当等于 1（同一张图重复请求时为 0）。
# 只是一个整数自增（GIL 下原子），不参与任何判定逻辑。
_CALL_COUNT = 0


def propose_regions_call_count() -> int:
    """返回本进程内 :func:`propose_regions` 的累计调用次数（仅用于观测/测试）。"""
    return _CALL_COUNT


def region_id(box: Box) -> str:
    """由框坐标生成稳定 id（同一张图 → 同一串 id）。"""
    left, top, right, bottom = box
    return f"region_{left}_{top}_{right}_{bottom}"


def _content_mask(image: Image.Image) -> np.ndarray:
    """返回 bool 掩码：True 表示该像素是"内容"（非背景）。"""
    rgb = np.asarray(image.convert("RGB"), dtype=np.int16)
    # 量化成 16 级后取众数作为背景色：截图底色通常是纯白/纯黑/浅灰，
    # 量化能避免同一底色因压缩噪声被拆成上千种颜色。
    quantized = (rgb // _BG_QUANT).reshape(-1, 3).astype(np.int32)
    # 注意：必须先转 int32 再打包。量化值最大 15，15*4096=61440 已超出 int16 上限，
    # 用 int16 会溢出成负数，np.bincount 会直接报 "list argument must have no negative elements"。
    packed = quantized[:, 0] * 4096 + quantized[:, 1] * 64 + quantized[:, 2]
    counts = np.bincount(packed)
    dominant = int(np.argmax(counts))
    background = np.array(
        [
            (dominant // 4096) * _BG_QUANT + _BG_QUANT // 2,
            ((dominant // 64) % 64) * _BG_QUANT + _BG_QUANT // 2,
            (dominant % 64) * _BG_QUANT + _BG_QUANT // 2,
        ],
        dtype=np.int16,
    )
    difference = np.abs(rgb - background).sum(axis=2)
    saturation = rgb.max(axis=2) - rgb.min(axis=2)
    return (difference > _CONTENT_DIFF) | (saturation > _CONTENT_SAT)


def _mask_box(mask: np.ndarray) -> Box | None:
    """返回布尔掩码中内容像素的最小外接框；空掩码返回 None。"""
    rows = np.any(mask, axis=1)
    columns = np.any(mask, axis=0)
    if not rows.any() or not columns.any():
        return None
    top = int(np.argmax(rows))
    bottom = int(len(rows) - np.argmax(rows[::-1]))
    left = int(np.argmax(columns))
    right = int(len(columns) - np.argmax(columns[::-1]))
    return (left, top, right, bottom)


def _salient_subject_box(
    image: Image.Image,
    whole_area: float,
    min_side: int,
    min_coverage: float = 0.02,
    max_area_ratio: float = 0.6,
) -> Box | None:
    """用高饱和像素估计「单件彩色商品」的位置，作为细节条带的基准框。

    为什么单独算一张饱和掩码：
      内容掩码（``_content_mask``）会把商品阴影、背景纹理也算成内容，
      对"白底上的金色饰品"这类图，内容块会从画面左上一直连到右下，
      按它切出来的"细节"其实还是整张图。彩色商品的色块通常只覆盖商品本身，
      用它的外接框做基准能切出更贴近商品的局部。

    只在同时满足以下条件时才采用：
      * 高饱和像素占比 >= ``min_coverage``（太低说明不是彩色主体，
        例如黑白球鞋，交给内容块兜底）；
      * 外接框面积 < 整图的 ``max_area_ratio``（太大说明饱和区域铺满画面，
        例如人像/花纹背景，不能当商品框）；
      * 外接框最短边 >= ``min_side``（太小可能只是彩色噪点/文字）。
    """
    rgb = np.asarray(image.convert("RGB"), dtype=np.int16)
    saturation = rgb.max(axis=2) - rgb.min(axis=2)
    mask = saturation > _CONTENT_SAT
    coverage = float(mask.mean()) if mask.size else 0.0
    if coverage < min_coverage:
        return None
    box = _mask_box(mask)
    if box is None:
        return None
    left, top, right, bottom = box
    width = right - left
    height = bottom - top
    if width < min_side or height < min_side:
        return None
    if whole_area > 0 and (width * height) >= whole_area * max_area_ratio:
        return None
    return box


def _runs(profile: np.ndarray, threshold: int, min_length: int) -> List[Tuple[int, int]]:
    """在一维投影里找出连续超过阈值的区段（左闭右开）。"""
    runs: List[Tuple[int, int]] = []
    start: int | None = None
    total = int(profile.shape[0])
    for index in range(total):
        if int(profile[index]) >= threshold:
            if start is None:
                start = index
        elif start is not None:
            if index - start >= min_length:
                runs.append((start, index))
            start = None
    if start is not None and total - start >= min_length:
        runs.append((start, total))
    return runs


def _merge_overlapping(boxes: Sequence[Box], min_side: int) -> List[Box]:
    """去掉互相高度包含的框（保留面积大的），并滤掉过小的框。"""
    ordered = sorted(boxes, key=lambda b: (b[2] - b[0]) * (b[3] - b[1]), reverse=True)
    kept: List[Box] = []
    for box in ordered:
        left, top, right, bottom = box
        if right - left < min_side or bottom - top < min_side:
            continue
        area = (right - left) * (bottom - top)
        duplicate = False
        for other in kept:
            o_left, o_top, o_right, o_bottom = other
            inter_w = min(right, o_right) - max(left, o_left)
            inter_h = min(bottom, o_bottom) - max(top, o_top)
            if inter_w <= 0 or inter_h <= 0:
                continue
            overlap = inter_w * inter_h
            other_area = (o_right - o_left) * (o_bottom - o_top)
            # 包含度（交集/较小面积）达到 80% 即视为同一个内容块
            if overlap * 100 >= min(area, other_area) * 80:
                duplicate = True
                break
        if not duplicate:
            kept.append(box)
    return kept


def _union_box(boxes: Sequence[Box]) -> Box | None:
    """返回一组框的最小外接框；空列表返回 None。"""
    if not boxes:
        return None
    left = min(box[0] for box in boxes)
    top = min(box[1] for box in boxes)
    right = max(box[2] for box in boxes)
    bottom = max(box[3] for box in boxes)
    return (left, top, right, bottom)


def _detail_boxes(box: Box, min_side: int) -> List[Box]:
    """把一块内容按纵向切成 2~3 个细节条带（左闭右开）。

    为什么按纵向切：鞋、包、衣服等商品图的"上/中/下"通常分别对应
    鞋面、侧面、鞋底这类不同细节；横向切则容易把左右两只鞋切成半只。

    :param box: 内容区域（分析坐标，通常是下采样后的坐标）
    :param min_side: 条带最短边下限（与调用方同一坐标系）
    :return: 细节条带列表；内容太扁/太小、切不出合格条带时返回空列表
    """
    left, top, right, bottom = box
    width = right - left
    height = bottom - top
    if width < min_side or height < min_side:
        return []
    # 高度连两条都放不下就不切：硬切只会得到两条过窄的无效框
    if height < min_side * 2:
        return []

    count = _DETAIL_BAND_MAX if height >= min_side * _DETAIL_BAND_MAX else 2
    step = height / float(count)
    # 条带高度比均分高度略大，形成少量重叠；最后再夹到内容框内。
    band_height = int(round(step * (1.0 + _DETAIL_BAND_OVERLAP)))
    band_height = max(min_side, min(height, band_height))

    bands: List[Box] = []
    for index in range(count):
        center = top + step * (index + 0.5)
        band_top = int(round(center - band_height / 2.0))
        band_bottom = band_top + band_height
        # 首尾条带贴边，避免在商品上下留出背景空白
        if band_top < top:
            band_top = top
            band_bottom = top + band_height
        if band_bottom > bottom:
            band_bottom = bottom
            band_top = bottom - band_height
        if band_bottom - band_top < min_side:
            continue
        candidate = (left, band_top, right, band_bottom)
        if candidate not in bands:
            bands.append(candidate)
    return bands


def propose_regions(
    image: Image.Image,
    max_regions: int = 3,
    min_side: int = 120,
    min_image_side: int = 160,
) -> List[Box]:
    """给出一张图里的内容区域（不含整图），面积大的在前。

    :param max_regions: 最多返回几个区域；<=0 时返回空列表
    :param min_side: 区域最短边下限（像素），与调用方原有的 120 保持一致
    :param min_image_side: 小于该尺寸的图不做区域提议（与调用方原逻辑一致）
    """
    if max_regions <= 0:
        return []
    global _CALL_COUNT
    _CALL_COUNT += 1
    rgb = image.convert("RGB")
    width, height = rgb.size
    if width < min_image_side or height < min_image_side:
        return []

    scale = min(1.0, _ANALYZE_WIDTH / float(width))
    if scale < 1.0:
        small = rgb.resize(
            (max(1, int(width * scale)), max(1, int(height * scale))), Image.BILINEAR
        )
    else:
        small = rgb
    mask = _content_mask(small)
    small_h, small_w = mask.shape

    # 行方向：内容像素占该行 2% 即算"有内容"，连续长度至少占高 5%
    row_threshold = max(2, int(small_w * 0.02))
    row_min_length = max(8, int(small_h * 0.05))
    bands = _runs(mask.sum(axis=1), row_threshold, row_min_length)

    boxes: List[Box] = []
    for band_top, band_bottom in bands:
        band = mask[band_top:band_bottom, :]
        column_threshold = max(2, int((band_bottom - band_top) * 0.02))
        column_min_length = max(8, int(small_w * 0.05))
        for column_left, column_right in _runs(
            band.sum(axis=0), column_threshold, column_min_length
        ):
            boxes.append((column_left, band_top, column_right, band_bottom))

    # 在丢掉「几乎等于整图」的框之前，先记录内容区的并集：
    # 单主体商品图的内容块可能因为占比过大被过滤，但它仍是细节条带的拆分基准。
    content_union = _union_box(boxes)
    # 几乎等于整图的框没有信息量（调用方本来就会加 full），先丢掉
    whole_area = float(small_w * small_h)
    boxes = [b for b in boxes if (b[2] - b[0]) * (b[3] - b[1]) < whole_area * 0.9]

    merged = _merge_overlapping(boxes, min_side=max(1, int(min_side * scale)))
    # 单主体图：在下面几种情况下把内容按纵向切成细节条带，
    # 让上游得到 ``full + 细节条带`` 多个 variant，Java 才能向前端下发
    # 「整件商品 + 细节1/2/3」的候选缩略图。
    # 多块内容的截图（例如 3 张商品卡片）保持原行为，避免在卡片上再叠条带。
    detail_min_side = max(1, int(min_side * scale))
    subject_box: Box | None = None
    # ① 彩色商品：高饱和区域就是一个紧凑的商品框（白底商品图最常见）
    subject_box = _salient_subject_box(small, whole_area, detail_min_side)
    if subject_box is None:
        if not merged and content_union is not None:
            # ② 内容块因为"几乎等于整图"被过滤（商品占满画面）：
            #    仍用内容并集做细节基准，否则单主体图会一块都切不出来。
            subject_box = content_union
        elif len(merged) == 1:
            # ③ 内容分析只找到一块：这块就是单件商品
            subject_box = merged[0]
        elif len(merged) >= 2:
            # ④ 一块内容明显压过其它块（阴影/反光被拆成小碎块）：
            #    仍按单件商品处理，取最大的那块做细节基准。
            union_box = _union_box(merged)
            areas = [max(0, b[2] - b[0]) * max(0, b[3] - b[1]) for b in merged]
            largest_index = int(np.argmax(areas))
            largest_area = areas[largest_index]
            union_area = max(0, union_box[2] - union_box[0]) * max(0, union_box[3] - union_box[1]) if union_box else 0
            second_area = max((area for i, area in enumerate(areas) if i != largest_index), default=0)
            # 最大块占并集 >= 60%，且第二块不到最大块 35%：典型的"主体 + 阴影碎块"
            if union_area > 0 and largest_area >= union_area * 0.6 and second_area <= largest_area * 0.35:
                subject_box = merged[largest_index]
    if subject_box is not None:
        details = _detail_boxes(subject_box, min_side=detail_min_side)
        if details:
            merged = details

    inverse = 1.0 / scale if scale > 0 else 1.0
    result: List[Box] = []
    for left, top, right, bottom in merged:
        scaled = (
            max(0, int(round(left * inverse))),
            max(0, int(round(top * inverse))),
            min(width, int(round(right * inverse))),
            min(height, int(round(bottom * inverse))),
        )
        if scaled[2] - scaled[0] < min_side or scaled[3] - scaled[1] < min_side:
            continue
        if scaled in result:
            continue
        result.append(scaled)
        if len(result) >= max_regions:
            break
    return result
