import pytest

from app.settings import Settings


def test_qdrant_vector_datatype_normalizes_float16() -> None:
    settings = Settings(
        mysql_dsn="mysql+pymysql://user:pass@db/test",
        qdrant_vector_datatype=" FLOAT16 ",
    )

    assert settings.qdrant_vector_datatype == "float16"


def test_qdrant_vector_datatype_rejects_unknown_value() -> None:
    with pytest.raises(ValueError, match="QDRANT_VECTOR_DATATYPE"):
        Settings(
            mysql_dsn="mysql+pymysql://user:pass@db/test",
            qdrant_vector_datatype="fp8",
        )


def test_qdrant_vector_datatype_rejects_uint8_without_embedding_transform() -> None:
    with pytest.raises(ValueError, match="QDRANT_VECTOR_DATATYPE"):
        Settings(
            mysql_dsn="mysql+pymysql://user:pass@db/test",
            qdrant_vector_datatype="uint8",
        )


def test_canonical_vector_datatype_can_override_legacy_type() -> None:
    settings = Settings(
        mysql_dsn="mysql+pymysql://user:pass@db/test",
        qdrant_vector_datatype="float32",
        canonical_vector_datatype=" FLOAT16 ",
    )

    assert settings.qdrant_vector_datatype == "float32"
    assert settings.canonical_vector_datatype == "float16"
