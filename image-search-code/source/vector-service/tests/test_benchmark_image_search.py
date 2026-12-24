from scripts import benchmark_image_search


def test_parse_server_timing_keeps_es_substages():
    parsed = benchmark_image_search.parse_server_timing(
        "decode;dur=11.1, clip;dur=260, qdrant;dur=12.2, "
        "es_assoc;dur=58.9, es_product;dur=5.4, total;dur=351.2"
    )

    assert parsed == {
        "decode": 11.1,
        "clip": 260.0,
        "qdrant": 12.2,
        "es_assoc": 58.9,
        "es_product": 5.4,
        "total": 351.2,
    }


def test_summary_reports_p50_p95_and_client_overhead():
    samples = [
        benchmark_image_search.SearchSample(
            status=200,
            wall_ms=500.0,
            stages_ms={"clip": 250.0, "total": 400.0},
        ),
        benchmark_image_search.SearchSample(
            status=200,
            wall_ms=700.0,
            stages_ms={"clip": 300.0, "total": 500.0},
        ),
        benchmark_image_search.SearchSample(
            status=503,
            wall_ms=50.0,
            stages_ms={},
            error="HTTP 503",
        ),
    ]

    summary = benchmark_image_search.summarize_samples(samples)

    assert summary["successes"] == 2
    assert summary["errors"] == 1
    assert summary["wall_ms"]["p50"] == 500.0
    assert summary["wall_ms"]["p95"] == 700.0
    assert summary["server_stages_ms"]["clip"]["p95"] == 300.0
    assert summary["upload_proxy_network_overhead_ms"]["p50"] == 100.0


def test_query_limits_are_bounded():
    url = benchmark_image_search.with_search_query(
        "https://example.test/search/products?ignored=1",
        5000,
        500,
    )

    assert url == "https://example.test/search/products?top_k_images=1000&top_k_products=200"
