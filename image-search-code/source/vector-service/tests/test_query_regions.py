"""query_regions 的回归测试（可用 pytest 跑，也可直接 python 运行）。

不依赖真实图片：用 numpy 合成"手机截图里若干商品卡片"的场景，
断言区域提议能切出卡片、不把状态栏当内容、且结果确定。
"""

from __future__ import annotations

import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "app"))

from query_regions import propose_regions, region_id  # noqa: E402


def _card(width: int, height: int, seed: int) -> np.ndarray:
    """造一块"看着像商品图"的内容：彩色底 + 噪声纹理。"""
    rng = np.random.default_rng(seed)
    base = rng.integers(40, 215, size=3)
    block = np.tile(base, (height, width, 1)).astype(np.int16)
    noise = rng.integers(-45, 46, size=(height, width, 3))
    return np.clip(block + noise, 0, 255).astype(np.uint8)


def _screenshot_vertical() -> Image.Image:
    """1080x2400 竖屏截图：浅灰状态栏 + 3 张横向商品卡片，卡片间留白。"""
    canvas = np.full((2400, 1080, 3), 255, dtype=np.uint8)
    canvas[0:50, :, :] = 240  # 状态栏：浅灰，不该被当成内容
    rows = [(140, 740), (800, 1400), (1460, 2060)]
    for index, (top, bottom) in enumerate(rows):
        canvas[top:bottom, 30:1050, :] = _card(1020, bottom - top, seed=index + 1)
    return Image.fromarray(canvas)


def _screenshot_grid() -> Image.Image:
    """1080x1900 双列网格：2 行 x 2 列卡片。"""
    canvas = np.full((1900, 1080, 3), 255, dtype=np.uint8)
    for row, (top, bottom) in enumerate([(120, 940), (1020, 1840)]):
        for column, (left, right) in enumerate([(30, 520), (560, 1050)]):
            canvas[top:bottom, left:right, :] = _card(right - left, bottom - top, seed=row * 2 + column + 10)
    return Image.fromarray(canvas)


def _single_colored_product() -> Image.Image:
    """白底单件彩色商品：内容分析通常只得到一整块，需要切成细节条带。"""
    canvas = np.full((1080, 1080, 3), 255, dtype=np.uint8)
    canvas[150:950, 300:800, :] = _card(500, 800, seed=99)
    return Image.fromarray(canvas)


def _single_gray_product() -> Image.Image:
    """白底单件灰色商品：无高饱和色块，验证走内容块兜底也能切出细节。"""
    canvas = np.full((1080, 1080, 3), 255, dtype=np.uint8)
    canvas[180:900, 260:820, :] = 128
    return Image.fromarray(canvas)


def _coverage(box, region) -> float:
    """region 覆盖 box 面积的比例。"""
    left, top, right, bottom = box
    r_left, r_top, r_right, r_bottom = region
    inter_w = min(right, r_right) - max(left, r_left)
    inter_h = min(bottom, r_bottom) - max(top, r_top)
    if inter_w <= 0 or inter_h <= 0:
        return 0.0
    return (inter_w * inter_h) / float((right - left) * (bottom - top))


def test_vertical_screenshot_splits_cards():
    regions = propose_regions(_screenshot_vertical(), max_regions=3)
    assert len(regions) >= 2, f"竖屏截图的 3 张卡片至少应切出 2 块，实际 {regions}"
    cards = [(30, 140, 1050, 740), (30, 800, 1050, 1400), (30, 1460, 1050, 2060)]
    hit = sum(1 for card in cards if any(_coverage(card, region) >= 0.7 for region in regions))
    assert hit >= 2, f"至少 2 个区域应对准真实卡片，实际命中 {hit}，regions={regions}"
    # 状态栏（0-50 行）不能被当成内容
    assert all(region[1] >= 50 for region in regions), f"状态栏被当成了内容：{regions}"


def test_grid_screenshot_splits_columns():
    regions = propose_regions(_screenshot_grid(), max_regions=3)
    assert len(regions) >= 2, f"双列网格至少应切出 2 块，实际 {regions}"
    left_hits = [r for r in regions if r[0] < 500]
    right_hits = [r for r in regions if r[0] >= 500]
    assert left_hits and right_hits, f"左右两列都应被覆盖到，实际 {regions}"


def test_single_colored_product_splits_into_detail_bands():
    image = _single_colored_product()
    regions = propose_regions(image, max_regions=3)
    assert len(regions) >= 2, f"单件商品至少应切出 2 个细节条带，实际 {regions}"
    # 每条都应落在商品框内（允许边界 1px 取整误差），不能切到背景
    for left, top, right, bottom in regions:
        assert 298 <= left and right <= 802, f"细节条带横向超出商品：{(left, top, right, bottom)}"
        assert 148 <= top and bottom <= 952, f"细节条带纵向超出商品：{(left, top, right, bottom)}"
    # 条带要覆盖商品的上中下三段，而不是重复同一块
    tops = [region[1] for region in regions]
    bottoms = [region[3] for region in regions]
    assert min(tops) <= 260, f"没有覆盖商品上部：{regions}"
    assert max(bottoms) >= 840, f"没有覆盖商品下部：{regions}"
    # 细节条带也必须确定性：前端候选 candidateId 依赖服务端重算结果一致
    assert propose_regions(image, max_regions=3) == regions, "单件商品细节条带两次结果不一致"


def test_single_gray_product_falls_back_to_content_block():
    regions = propose_regions(_single_gray_product(), max_regions=3)
    assert len(regions) >= 2, f"灰色单件商品也应切出细节条带，实际 {regions}"
    for left, top, right, bottom in regions:
        assert 258 <= left and right <= 822, f"细节条带横向超出商品：{(left, top, right, bottom)}"
        assert 178 <= top and bottom <= 902, f"细节条带纵向超出商品：{(left, top, right, bottom)}"


def test_small_image_returns_nothing():
    assert propose_regions(Image.new("RGB", (100, 100), "white")) == []


def test_blank_image_returns_nothing():
    assert propose_regions(Image.new("RGB", (1080, 2400), "white")) == []


def test_deterministic():
    image = _screenshot_vertical()
    first = propose_regions(image, max_regions=3)
    second = propose_regions(image, max_regions=3)
    assert first == second, "同一张图两次结果必须完全一致（前端 query_variant 依赖确定性）"


def test_respects_max_regions():
    image = _screenshot_vertical()
    assert len(propose_regions(image, max_regions=1)) <= 1
    assert propose_regions(image, max_regions=0) == []


def test_region_id_is_stable_and_parsable():
    identifier = region_id((10, 20, 110, 220))
    assert identifier == "region_10_20_110_220"
    assert region_id((10, 20, 110, 220)) == identifier


if __name__ == "__main__":
    failures = 0
    for name, func in sorted(globals().items()):
        if name.startswith("test_") and callable(func):
            try:
                func()
                print(f"ok   - {name}")
            except AssertionError as error:
                failures += 1
                print(f"FAIL - {name}: {error}")
    print("query_regions tests passed" if not failures else f"query_regions: {failures} failed")
    sys.exit(1 if failures else 0)
