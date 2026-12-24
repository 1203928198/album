from pathlib import Path


BENCHMARK = Path(__file__).parents[1] / "app" / "benchmark.py"


def test_benchmark_has_hard_limits_and_does_not_enable_legacy_dual_write():
    source = BENCHMARK.read_text()

    assert 'min(int(args.count), 500)' in source
    assert '"canonical_enabled": True' in source
    assert '"canonical_dual_write": False' in source
    assert '"sync_images_per_second": 0' in source
    assert '"historical_backfill_queue_high_watermark": target' in source
    assert '"canonical_vectors_before": canonical_before' in source
    assert '"canonical_vectors_after": canonical_after' in source
    assert '"new_unique_vectors": max(0, canonical_after - canonical_before)' in source
