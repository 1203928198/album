from scripts import benchmark_stats_api


class FakeResponse:
    status = 200

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False

    def read(self):
        return b"{}"


def test_request_uses_management_header(monkeypatch):
    captured = {}

    def fake_urlopen(request, timeout):
        captured["token"] = request.get_header("X-image-search-admin-token")
        captured["timeout"] = timeout
        return FakeResponse()

    monkeypatch.setattr(benchmark_stats_api.urllib.request, "urlopen", fake_urlopen)

    sample = benchmark_stats_api.request_once("http://127.0.0.1/stats", "GET", "secret", 3.5)

    assert sample.status == 200
    assert captured == {"token": "secret", "timeout": 3.5}


def test_run_phase_reports_latency_and_success(monkeypatch):
    monkeypatch.setattr(
        benchmark_stats_api,
        "request_once",
        lambda *_args, **_kwargs: benchmark_stats_api.Sample(status=200, elapsed_ms=12.5),
    )

    result = benchmark_stats_api.run_phase("http://127.0.0.1/stats", "GET", "", 5, 2, 1)

    assert result["successes"] == 5
    assert result["errors"] == 0
    assert result["latency_ms"]["p95"] == 12.5
