from types import SimpleNamespace

import pytest
from qdrant_client.http import models as qm

from app.qdrant_float16_migration import migrate_float16, verify_float16


def _collection_info(
    datatype,
    payload_schema=None,
    quantization_config=None,
    hnsw_m=16,
    hnsw_ef_construct=100,
):
    return SimpleNamespace(
        config=SimpleNamespace(
            params=SimpleNamespace(
                vectors=qm.VectorParams(
                    size=2,
                    distance=qm.Distance.COSINE,
                    datatype=datatype,
                ),
                shard_number=1,
                replication_factor=1,
                write_consistency_factor=1,
                on_disk_payload=True,
            ),
            quantization_config=quantization_config,
            hnsw_config=SimpleNamespace(m=hnsw_m, ef_construct=hnsw_ef_construct),
        ),
        payload_schema=payload_schema or {},
    )


class FakeQdrantClient:
    def __init__(self):
        self.infos = {"source": _collection_info(None)}
        self.source_records = [
            SimpleNamespace(id=1, vector=[0.1, 0.2], payload={"owner_user_id": 7}),
            SimpleNamespace(id=2, vector=[0.2, 0.3], payload={"owner_user_id": 8}),
            SimpleNamespace(id=3, vector=[0.3, 0.4], payload={"owner_user_id": 9}),
        ]
        self.destination_points = {}
        self.create_calls = []

    def collection_exists(self, name):
        return name in self.infos

    def get_collection(self, name):
        return self.infos[name]

    def create_collection(self, **kwargs):
        self.create_calls.append(kwargs)
        vectors = kwargs["vectors_config"]
        hnsw = kwargs.get("hnsw_config")
        self.infos[kwargs["collection_name"]] = _collection_info(
            vectors.datatype,
            quantization_config=kwargs.get("quantization_config"),
            hnsw_m=getattr(hnsw, "m", None) or 16,
            hnsw_ef_construct=getattr(hnsw, "ef_construct", None) or 100,
        )

    def count(self, collection_name, exact=True):
        if collection_name == "source":
            return SimpleNamespace(count=len(self.source_records))
        return SimpleNamespace(count=len(self.destination_points))

    def scroll(self, collection_name, limit, offset, with_payload, with_vectors):
        assert collection_name == "source"
        start = int(offset or 0)
        records = self.source_records[start : start + limit]
        next_offset = start + len(records)
        if next_offset >= len(self.source_records):
            next_offset = None
        return records, next_offset

    def upsert(self, collection_name, points, wait=True):
        assert collection_name == "target"
        for point in points:
            self.destination_points[point.id] = point

    def create_payload_index(self, **kwargs):
        raise AssertionError("source fixture has no payload indexes")


def test_migration_creates_float16_target_and_resumes_from_checkpoint(tmp_path) -> None:
    client = FakeQdrantClient()
    checkpoint = tmp_path / "float16-checkpoint.json"

    partial = migrate_float16(
        client,
        source="source",
        destination="target",
        checkpoint_file=checkpoint,
        batch_size=2,
        max_points=2,
    )

    assert partial["complete"] is False
    assert partial["copied_total"] == 2
    assert partial["stopped_at_limit"] is True
    assert client.create_calls[0]["vectors_config"].datatype == qm.Datatype.FLOAT16
    assert client.create_calls[0]["quantization_config"] is None

    complete = migrate_float16(
        client,
        source="source",
        destination="target",
        checkpoint_file=checkpoint,
        batch_size=2,
    )

    assert complete["complete"] is True
    assert complete["copied_total"] == 3
    assert complete["destination_count"] == 3
    assert set(client.destination_points) == {1, 2, 3}


def test_migration_refuses_existing_float32_destination(tmp_path) -> None:
    client = FakeQdrantClient()
    client.infos["target"] = _collection_info(None)

    with pytest.raises(RuntimeError, match="not float16"):
        migrate_float16(
            client,
            source="source",
            destination="target",
            checkpoint_file=tmp_path / "checkpoint.json",
        )


def test_migration_creates_explicit_quantized_high_recall_target(tmp_path) -> None:
    client = FakeQdrantClient()

    result = migrate_float16(
        client,
        source="source",
        destination="target",
        checkpoint_file=tmp_path / "checkpoint.json",
        scalar_quantization_enabled=True,
        hnsw_m=24,
        hnsw_ef_construct=200,
    )

    assert result["complete"] is True
    call = client.create_calls[0]
    assert call["quantization_config"] is not None
    assert call["hnsw_config"].m == 24
    assert call["hnsw_config"].ef_construct == 200


def test_migration_replays_batch_after_upsert_before_checkpoint_crash(tmp_path) -> None:
    client = FakeQdrantClient()
    checkpoint = tmp_path / "checkpoint.json"
    original_upsert = client.upsert
    should_fail = True

    def fail_after_first_upsert(*args, **kwargs):
        nonlocal should_fail
        original_upsert(*args, **kwargs)
        if should_fail:
            should_fail = False
            raise RuntimeError("simulated process interruption")

    client.upsert = fail_after_first_upsert
    with pytest.raises(RuntimeError, match="simulated"):
        migrate_float16(
            client,
            source="source",
            destination="target",
            checkpoint_file=checkpoint,
            batch_size=2,
        )

    assert checkpoint.exists()
    assert len(client.destination_points) == 2

    complete = migrate_float16(
        client,
        source="source",
        destination="target",
        checkpoint_file=checkpoint,
        batch_size=2,
    )

    assert complete["complete"] is True
    assert complete["copied_total"] == 3
    assert set(client.destination_points) == {1, 2, 3}


def test_verification_refuses_to_create_a_missing_destination() -> None:
    client = FakeQdrantClient()

    with pytest.raises(RuntimeError, match="verification never creates"):
        verify_float16(client, source="source", destination="target")

    assert client.create_calls == []


def test_verification_rejects_point_count_mismatch_before_sampling() -> None:
    client = FakeQdrantClient()
    client.infos["target"] = _collection_info(qm.Datatype.FLOAT16)
    client.destination_points = {1: object(), 2: object()}

    with pytest.raises(RuntimeError, match="point_count_mismatch"):
        verify_float16(client, source="source", destination="target")
