from scripts.apply_stats_columns_safe import COLUMN_STEPS, build_missing_steps


def test_build_missing_steps_preserves_dependency_order() -> None:
    existing = {"sync_gap_images", "unique_content_count"}

    missing = build_missing_steps(existing)

    assert [step[0] for step in missing] == [
        "embedding_success_count",
        "pending_embedding_count",
        "dedupe_saved_count",
        "dedupe_rate",
    ]
    assert missing[0][2] == "unique_content_count"


def test_build_missing_steps_is_empty_after_complete_migration() -> None:
    existing = {"sync_gap_images", *(step[0] for step in COLUMN_STEPS)}

    assert build_missing_steps(existing) == []
