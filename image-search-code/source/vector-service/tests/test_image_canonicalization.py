from io import BytesIO

from PIL import Image, PngImagePlugin

from app.image_safety import canonicalize_image_pixels, pixel_sha256


def test_pixel_hash_ignores_lossless_png_metadata_changes():
    image = Image.new("RGB", (24, 16), (12, 34, 56))
    first = BytesIO()
    second = BytesIO()
    image.save(first, format="PNG")
    metadata = PngImagePlugin.PngInfo()
    metadata.add_text("source", "re-encoded-copy")
    image.save(second, format="PNG", pnginfo=metadata, optimize=True)

    first_image = Image.open(BytesIO(first.getvalue()))
    second_image = Image.open(BytesIO(second.getvalue()))

    assert first.getvalue() != second.getvalue()
    assert pixel_sha256(first_image) == pixel_sha256(second_image)


def test_canonicalization_preserves_visible_rgb_pixels():
    image = Image.new("RGBA", (3, 2), (10, 20, 30, 255))

    normalized = canonicalize_image_pixels(image)

    assert normalized.mode == "RGB"
    assert normalized.size == image.size
    assert list(normalized.getdata()) == [(10, 20, 30)] * 6


def test_pixel_hash_preserves_alpha_channel():
    opaque = Image.new("RGBA", (4, 4), (10, 20, 30, 255))
    transparent = Image.new("RGBA", (4, 4), (10, 20, 30, 0))

    assert pixel_sha256(opaque) != pixel_sha256(transparent)


def test_pixel_hash_preserves_palette_transparency():
    opaque = Image.new("P", (2, 2), 0)
    transparent = opaque.copy()
    transparent.info["transparency"] = 0

    assert pixel_sha256(opaque) != pixel_sha256(transparent)
