from __future__ import annotations


def should_warmup_embedder(mode: str, worker_paused: bool, enabled: bool) -> bool:
    return bool(enabled) and not (mode == "worker" and worker_paused)
