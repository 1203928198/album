from app.search_stat_schema import (
    SEARCH_STAT_MAPPING,
    association_id,
    global_summary_id,
    user_summary_id,
)


def test_search_stat_mapping_rejects_full_product_documents():
    mappings = SEARCH_STAT_MAPPING["mappings"]
    properties = mappings["properties"]
    assert mappings["dynamic"] == "strict"
    assert properties["content_sha256"]["type"] == "keyword"
    assert "product_name" not in properties
    assert "price" not in properties
    assert "category" not in properties
    assert properties["local_key"]["index"] is False
    assert properties["runtime_scope"]["type"] == "keyword"
    assert properties["historical_current_index_id"]["type"] == "long"
    assert properties["worker_last_success_time"]["type"] == "date"
    assert properties["worker_deferred_lease_total"]["type"] == "long"


def test_document_ids_keep_associations_and_summaries_independent():
    assert association_id(12) == "association:12"
    assert global_summary_id() == "summary:global"
    assert user_summary_id(34) == "summary:user:34"
