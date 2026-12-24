from unittest.mock import Mock

from app.embedding import ImageEmbedder


def test_warmup_primes_batch_inference_and_returns_query_vector():
    embedder = ImageEmbedder.__new__(ImageEmbedder)
    embedder.embed_pils = Mock(
        return_value=[
            [0.1, 0.2],
            [0.3, 0.4],
            [0.5, 0.6],
            [0.7, 0.8],
        ]
    )

    vector = embedder.warmup(batch_size=4)

    assert vector == [0.1, 0.2]
    images = embedder.embed_pils.call_args.args[0]
    assert len(images) == 4
    assert all(image.size == (224, 224) for image in images)


def test_warmup_caps_batch_to_safe_variant_limit():
    embedder = ImageEmbedder.__new__(ImageEmbedder)
    embedder.embed_pils = Mock(return_value=[[0.1]] * 8)

    embedder.warmup(batch_size=100)

    assert len(embedder.embed_pils.call_args.args[0]) == 8
