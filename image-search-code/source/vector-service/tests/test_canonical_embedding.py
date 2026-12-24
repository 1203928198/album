from app.canonical_embedding import normalize_sha256


def test_normalize_sha256_accepts_and_normalizes_valid_hash():
    value = "A" * 64
    assert normalize_sha256(value) == "a" * 64


def test_normalize_sha256_rejects_non_content_identifiers():
    assert normalize_sha256(None) is None
    assert normalize_sha256("") is None
    assert normalize_sha256("https://example.com/a.jpg") is None
    assert normalize_sha256("g" * 64) is None
