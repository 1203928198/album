from unittest.mock import Mock
from types import SimpleNamespace

import httpx
import pytest
from qdrant_client.http import models as qm
from qdrant_client.http.exceptions import UnexpectedResponse

from app.qdrant_repo import QdrantRepo


def collection_info(size: int = 512, datatype=None):
    return SimpleNamespace(
        config=SimpleNamespace(
            params=SimpleNamespace(
                vectors=qm.VectorParams(
                    size=size,
                    distance=qm.Distance.COSINE,
                    datatype=datatype,
                )
            )
        ),
        payload_schema={},
    )


def conflict_response() -> UnexpectedResponse:
    return UnexpectedResponse(
        status_code=409,
        reason_phrase="Conflict",
        content=b"already exists",
        headers={},
    )


def server_error_response() -> UnexpectedResponse:
    return UnexpectedResponse(
        status_code=500,
        reason_phrase="Internal Server Error",
        content=b"0 read operations failed",
        headers={},
    )


def not_found_response() -> UnexpectedResponse:
    return UnexpectedResponse(
        status_code=404,
        reason_phrase="Not Found",
        content=b"collection not found",
        headers={},
    )


def test_ensure_collection_accepts_verified_concurrent_create() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.get_collections.side_effect = [
        SimpleNamespace(collections=[]),
        SimpleNamespace(collections=[SimpleNamespace(name="shared")]),
    ]
    repo._client.create_collection.side_effect = conflict_response()
    repo._ensure_payload_indexes = Mock()

    repo.ensure_collection()

    assert repo._collection_ready is True
    repo._ensure_payload_indexes.assert_called_once_with()


def test_ensure_collection_rejects_unverified_conflict(monkeypatch) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.get_collections.return_value = SimpleNamespace(collections=[])
    repo._client.get_collection.side_effect = not_found_response()
    repo._client.create_collection.side_effect = conflict_response()
    monkeypatch.setattr("app.qdrant_repo.time.sleep", lambda _: None)

    with pytest.raises(UnexpectedResponse):
        repo.ensure_collection()


def test_new_collection_uses_configured_float16_datatype() -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "float16-target",
        512,
        vector_datatype="float16",
    )
    repo._client = Mock()
    repo._client.get_collections.return_value = SimpleNamespace(collections=[])
    repo._ensure_payload_indexes = Mock()

    repo.ensure_collection()

    vectors = repo._client.create_collection.call_args.kwargs["vectors_config"]
    assert vectors.size == 512
    assert vectors.datatype == qm.Datatype.FLOAT16


def test_existing_collection_rejects_in_place_datatype_change() -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "legacy-float32",
        512,
        vector_datatype="float16",
    )
    repo._client = Mock()
    repo._client.get_collections.return_value = SimpleNamespace(
        collections=[SimpleNamespace(name="legacy-float32")]
    )
    repo._client.get_collection.return_value = collection_info(datatype=None)

    with pytest.raises(RuntimeError, match="cannot be changed in place"):
        repo.ensure_collection()

    repo._client.update_collection.assert_not_called()
    repo._client.create_payload_index.assert_not_called()


def test_existing_float16_collection_is_accepted() -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "float16-target",
        512,
        vector_datatype="float16",
    )
    repo._client = Mock()
    repo._client.get_collections.return_value = SimpleNamespace(
        collections=[SimpleNamespace(name="float16-target")]
    )
    repo._client.get_collection.return_value = collection_info(datatype=qm.Datatype.FLOAT16)
    repo._ensure_payload_indexes = Mock()

    repo.ensure_collection()

    repo._ensure_payload_indexes.assert_called_once_with()


@pytest.mark.parametrize("datatype", ["binary", "uint8"])
def test_invalid_vector_datatype_is_rejected_before_connecting(datatype: str) -> None:
    with pytest.raises(ValueError, match="float32, float16"):
        QdrantRepo(
            "http://qdrant:6333",
            "invalid",
            512,
            vector_datatype=datatype,
        )


def test_float16_rejects_unapproved_extra_scalar_quantization_copy() -> None:
    with pytest.raises(ValueError, match="extra INT8 search copy"):
        QdrantRepo(
            "http://qdrant:6333",
            "float16-target",
            512,
            vector_datatype="float16",
            scalar_quantization_enabled=True,
        )


def test_float16_allows_explicit_scalar_quantization_with_rescore() -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "float16-target",
        512,
        vector_datatype="float16",
        scalar_quantization_enabled=True,
        float16_scalar_quantization_allowed=True,
        search_hnsw_ef=256,
        search_quantization_rescore=True,
        search_quantization_oversampling=2.0,
    )

    params = repo._build_search_params()

    assert params is not None
    assert params.hnsw_ef == 256
    assert params.quantization is not None
    assert params.quantization.ignore is False
    assert params.quantization.rescore is True
    assert params.quantization.oversampling == 2.0


def test_payload_index_accepts_verified_concurrent_create() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.get_collection.side_effect = [
        SimpleNamespace(payload_schema={}),
        SimpleNamespace(payload_schema={"owner_user_id": {}}),
    ]
    repo._client.create_payload_index.side_effect = [conflict_response()] + [None] * 7

    repo._ensure_payload_indexes()

    assert repo._client.create_payload_index.call_count == 8


def test_payload_index_rejects_unverified_conflict() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.get_collection.side_effect = [
        SimpleNamespace(payload_schema={}),
        SimpleNamespace(payload_schema={}),
    ]
    repo._client.create_payload_index.side_effect = conflict_response()

    with pytest.raises(UnexpectedResponse):
        repo._ensure_payload_indexes()


def test_collection_read_retries_transient_qdrant_error(monkeypatch) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    expected = SimpleNamespace(payload_schema={})
    repo._client.get_collection.side_effect = [server_error_response(), expected]
    monkeypatch.setattr("app.qdrant_repo.time.sleep", lambda _: None)

    assert repo._get_collection_with_retry() is expected
    assert repo._client.get_collection.call_count == 2


def test_collection_read_does_not_retry_non_transient_error(monkeypatch) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.get_collection.side_effect = UnexpectedResponse(
        status_code=401,
        reason_phrase="Unauthorized",
        content=b"unauthorized",
        headers={},
    )
    monkeypatch.setattr("app.qdrant_repo.time.sleep", lambda _: None)

    with pytest.raises(UnexpectedResponse):
        repo._get_collection_with_retry()
    assert repo._client.get_collection.call_count == 1


def test_dashboard_count_can_use_approximate_qdrant_count() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512)
    repo._client = Mock()
    repo._client.count.return_value = SimpleNamespace(count=123)

    assert repo.count_points(exact=False) == 123
    assert repo._client.count.call_args.kwargs["exact"] is False


@pytest.mark.parametrize("method_name", ["get_payload", "get_point_data"])
def test_point_read_retries_transient_proxy_disconnect(monkeypatch, method_name: str) -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "shared",
        512,
        point_read_retry_attempts=3,
        point_read_retry_delay_seconds=0.01,
    )
    repo._client = Mock()
    expected = SimpleNamespace(payload={"embedding_id": 7}, vector=[0.1, 0.2])
    repo._client.retrieve.side_effect = [
        httpx.RemoteProtocolError("proxy disconnected"),
        [expected],
    ]
    sleeps = []
    monkeypatch.setattr("app.qdrant_repo.time.sleep", sleeps.append)

    result = getattr(repo, method_name)(7)

    assert result is not None
    assert repo._client.retrieve.call_count == 2
    assert sleeps == [0.01]


def test_point_read_does_not_retry_permanent_qdrant_error(monkeypatch) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512, point_read_retry_attempts=3)
    repo._client = Mock()
    repo._client.retrieve.side_effect = UnexpectedResponse(
        status_code=401,
        reason_phrase="Unauthorized",
        content=b"unauthorized",
        headers={},
    )
    monkeypatch.setattr("app.qdrant_repo.time.sleep", lambda _: None)

    with pytest.raises(UnexpectedResponse):
        repo.get_payload(7)
    assert repo._client.retrieve.call_count == 1


def test_read_only_ensure_collection_performs_no_mutations() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512, read_only=True)
    repo._client = Mock()
    repo._client.get_collection.return_value = SimpleNamespace(payload_schema={})

    repo.ensure_collection()

    assert repo._collection_ready is True
    repo._client.get_collection.assert_called_once_with(collection_name="shared")
    repo._client.get_collections.assert_not_called()
    repo._client.create_collection.assert_not_called()
    repo._client.update_collection.assert_not_called()
    repo._client.create_payload_index.assert_not_called()


@pytest.mark.parametrize("operation", ["upsert", "payload", "delete"])
def test_read_only_repo_rejects_point_mutations(operation: str) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 512, read_only=True)
    repo._client = Mock()

    with pytest.raises(RuntimeError, match="read-only"):
        if operation == "upsert":
            repo.upsert_point(1, [0.1, 0.2], {"embedding_id": 1})
        elif operation == "payload":
            repo.set_payload(1, {"embedding_id": 1})
        else:
            repo.delete_points([1])

    repo._client.upsert.assert_not_called()
    repo._client.set_payload.assert_not_called()
    repo._client.delete.assert_not_called()


@pytest.mark.parametrize("method_name", ["search_batch", "search_unfiltered_batch"])
def test_batch_search_does_not_expand_transport_failure_into_serial_requests(method_name: str) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 2)
    repo._client = Mock()
    repo._client.search_batch.side_effect = TimeoutError("backend timeout")

    with pytest.raises(TimeoutError, match="backend timeout"):
        getattr(repo, method_name)([[0.1, 0.2], [0.2, 0.1]], 10)

    repo._client.search.assert_not_called()


def test_batch_search_retries_one_transient_timeout(monkeypatch) -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "shared",
        2,
        search_retry_attempts=2,
        search_retry_delay_seconds=0.01,
    )
    repo._client = Mock()
    repo._client.search_batch.side_effect = [TimeoutError("cold read"), [[]]]
    sleeps = []
    monkeypatch.setattr("app.qdrant_repo.time.sleep", sleeps.append)

    assert repo.search_unfiltered_batch([[0.1, 0.2]], 10) == [[]]
    assert repo._client.search_batch.call_count == 2
    assert sleeps == [0.01]


def test_search_retries_wrapped_httpx_timeout(monkeypatch) -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "shared",
        2,
        search_retry_attempts=2,
        search_retry_delay_seconds=0.01,
    )
    repo._client = Mock()
    wrapped = RuntimeError("qdrant response handling failed")
    wrapped.source = httpx.ReadTimeout("cold read")
    repo._client.search.side_effect = [wrapped, []]
    sleeps = []
    monkeypatch.setattr("app.qdrant_repo.time.sleep", sleeps.append)

    assert repo.search_unfiltered([0.1, 0.2], 10) == []
    assert repo._client.search.call_count == 2
    assert sleeps == [0.01]


def test_float16_search_retry_preserves_rescore_params(monkeypatch) -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "float16-target",
        2,
        vector_datatype="float16",
        scalar_quantization_enabled=True,
        float16_scalar_quantization_allowed=True,
        search_hnsw_ef=256,
        search_quantization_rescore=True,
        search_quantization_oversampling=2.0,
        search_retry_attempts=2,
        search_retry_delay_seconds=0.01,
    )
    repo._client = Mock()
    repo._client.search.side_effect = [TimeoutError("cold read"), []]
    monkeypatch.setattr("app.qdrant_repo.time.sleep", lambda _: None)

    assert repo.search_unfiltered([0.1, 0.2], 10) == []

    assert repo._client.search.call_count == 2
    for call in repo._client.search.call_args_list:
        params = call.kwargs["search_params"]
        assert params.hnsw_ef == 256
        assert params.quantization.rescore is True
        assert params.quantization.oversampling == 2.0


@pytest.mark.parametrize("method_name", ["search_batch", "search_unfiltered_batch"])
def test_batch_search_uses_serial_compatibility_for_unsupported_client(method_name: str) -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 2)
    repo._client = Mock()
    repo._client.search_batch.side_effect = TypeError("batch method is unsupported")
    repo._client.search.return_value = []

    result = getattr(repo, method_name)([[0.1, 0.2], [0.2, 0.1]], 10)

    assert result == [[], []]
    assert repo._client.search.call_count == 2


def test_search_warmup_primes_one_read_without_mutating_collection() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 2)
    repo._client = Mock()
    repo.ensure_collection = Mock()

    repo.warmup_search(
        [0.1, 0.2],
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
    )

    repo.ensure_collection.assert_not_called()
    repo._client.search.assert_called_once()
    kwargs = repo._client.search.call_args.kwargs
    assert kwargs["collection_name"] == "shared"
    assert kwargs["limit"] == 1
    assert kwargs["with_payload"] is False
    assert [condition.key for condition in kwargs["query_filter"].must] == [
        "model_key",
        "model_version",
        "preprocess_version",
    ]
    repo._client.create_collection.assert_not_called()
    repo._client.update_collection.assert_not_called()
    repo._client.upsert.assert_not_called()


def test_search_warmup_matches_production_batch_shape() -> None:
    repo = QdrantRepo("http://qdrant:6333", "shared", 2)
    repo._client = Mock()

    repo.warmup_search(
        [0.1, 0.2],
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
        top_k=200,
        batch_size=4,
        with_payload=True,
    )

    repo._client.search.assert_not_called()
    repo._client.search_batch.assert_called_once()
    requests = repo._client.search_batch.call_args.kwargs["requests"]
    assert len(requests) == 4
    assert all(request.limit == 200 for request in requests)
    assert all(request.with_payload is True for request in requests)
    assert all(
        [condition.key for condition in request.filter.must]
        == ["model_key", "model_version", "preprocess_version"]
        for request in requests
    )


def test_float16_batch_warmup_preserves_rescore_params() -> None:
    repo = QdrantRepo(
        "http://qdrant:6333",
        "float16-target",
        2,
        vector_datatype="float16",
        scalar_quantization_enabled=True,
        float16_scalar_quantization_allowed=True,
        search_hnsw_ef=256,
        search_quantization_rescore=True,
        search_quantization_oversampling=2.0,
    )
    repo._client = Mock()

    repo.warmup_search(
        [0.1, 0.2],
        model_key="clip",
        model_version="v1",
        preprocess_version="p1",
        top_k=200,
        batch_size=2,
        with_payload=True,
    )

    requests = repo._client.search_batch.call_args.kwargs["requests"]
    assert len(requests) == 2
    assert all(request.params.hnsw_ef == 256 for request in requests)
    assert all(request.params.quantization.rescore is True for request in requests)
    assert all(request.params.quantization.oversampling == 2.0 for request in requests)
