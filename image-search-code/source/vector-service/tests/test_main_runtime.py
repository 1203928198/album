from unittest.mock import Mock

from app.main import canonical_qdrant_options, maybe_warmup_embedder, maybe_warmup_qdrant
from app.runtime_policy import should_warmup_embedder
from app.settings import Settings


def test_paused_worker_never_warms_model():
    assert should_warmup_embedder("worker", True, True) is False
    assert should_warmup_embedder("worker", False, True) is True
    assert should_warmup_embedder("api", False, True) is True


def test_model_warmup_primes_configured_query_variant_batch():
    embedder = Mock()
    embedder.warmup.return_value = [0.1, 0.2]

    vector = maybe_warmup_embedder(embedder, True, batch_size=4)

    assert vector == [0.1, 0.2]
    embedder.warmup.assert_called_once_with(batch_size=4)


def test_qdrant_warmup_is_read_only_search_and_forwards_model_scope():
    repo = Mock()

    maybe_warmup_qdrant(
        repo,
        [0.1, 0.2],
        True,
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
    )

    repo.warmup_search.assert_called_once_with(
        [0.1, 0.2],
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
        top_k=1,
        batch_size=1,
        with_payload=True,
    )


def test_qdrant_warmup_forwards_production_query_shape():
    repo = Mock()

    maybe_warmup_qdrant(
        repo,
        [0.1, 0.2],
        True,
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
        top_k=200,
        batch_size=4,
    )

    repo.warmup_search.assert_called_once_with(
        [0.1, 0.2],
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
        top_k=200,
        batch_size=4,
        with_payload=True,
    )


def test_qdrant_warmup_is_best_effort(caplog):
    repo = Mock()
    repo.warmup_search.side_effect = TimeoutError("cold backend")

    maybe_warmup_qdrant(repo, [0.1, 0.2], True)

    assert "Qdrant startup search warmup failed" in caplog.text


def test_canonical_float16_overrides_do_not_change_legacy_qdrant_settings():
    settings = Settings(
        mysql_dsn="mysql+pymysql://user:pass@localhost/test",
        qdrant_vector_datatype="float32",
        qdrant_scalar_quantization_enabled=True,
        qdrant_scalar_quantization_always_ram=True,
        canonical_vector_datatype="float16",
        canonical_scalar_quantization_enabled=True,
        canonical_scalar_quantization_always_ram=False,
        canonical_float16_scalar_quantization_allowed=True,
        canonical_search_hnsw_ef=256,
        canonical_search_quantization_oversampling=2.0,
    )

    options = canonical_qdrant_options(settings)

    assert settings.qdrant_vector_datatype == "float32"
    assert settings.qdrant_scalar_quantization_always_ram is True
    assert options["vector_datatype"] == "float16"
    assert options["scalar_quantization_always_ram"] is False
    assert options["float16_scalar_quantization_allowed"] is True
    assert options["search_hnsw_ef"] == 256
    assert options["search_quantization_oversampling"] == 2.0
