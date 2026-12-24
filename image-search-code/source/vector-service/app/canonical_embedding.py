from __future__ import annotations

from typing import Optional


def normalize_sha256(value: Optional[str]) -> Optional[str]:
    normalized = (value or "").strip().lower()
    if len(normalized) != 64:
        return None
    if any(char not in "0123456789abcdef" for char in normalized):
        return None
    return normalized
