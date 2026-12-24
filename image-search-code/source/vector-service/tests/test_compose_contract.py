from pathlib import Path

import yaml


COMPOSE_FILE = Path(__file__).parents[2] / "docker-compose.yml"


def _load_compose():
    return yaml.safe_load(COMPOSE_FILE.read_text(encoding="utf-8"))


def test_primary_and_worker_only_roles_are_explicit_and_separate():
    services = _load_compose()["services"]

    assert services["qdrant"]["profiles"] == ["primary"]
    assert services["vector-api"]["profiles"] == ["primary"]
    assert services["vector-worker-primary"]["profiles"] == ["primary"]
    assert services["vector-worker"]["profiles"] == ["worker-only"]
    assert not any("qdrant/storage" in volume for volume in services["vector-worker"].get("volumes", []))
    assert "depends_on" not in services["vector-worker"]


def test_all_services_have_hard_resource_and_log_limits():
    services = _load_compose()["services"]

    for service in services.values():
        assert service.get("cpus")
        assert service.get("mem_limit")
        assert service.get("memswap_limit") == service.get("mem_limit")
        assert service["logging"]["options"]["max-size"]
        assert service["logging"]["options"]["max-file"]


def test_vector_api_warms_model_and_has_two_cpu_threads_by_default():
    vector_api = _load_compose()["services"]["vector-api"]
    environment = vector_api["environment"]

    assert vector_api["cpus"] == "${API_CPU_LIMIT:-2.0}"
    assert environment["QDRANT_READ_ONLY"] == "${API_QDRANT_READ_ONLY:-true}"
    assert environment["EMBEDDING_WARMUP_ENABLED"] == "${API_EMBEDDING_WARMUP_ENABLED:-true}"
    assert environment["QDRANT_SEARCH_WARMUP_ENABLED"] == "${API_QDRANT_SEARCH_WARMUP_ENABLED:-true}"
    assert environment["QDRANT_SEARCH_WARMUP_TOP_K"] == "${API_QDRANT_SEARCH_WARMUP_TOP_K:-200}"
    assert environment["QDRANT_SEARCH_WARMUP_BATCH_SIZE"] == "${API_QDRANT_SEARCH_WARMUP_BATCH_SIZE:-4}"
    assert environment["EMBEDDING_TORCH_NUM_THREADS"] == "${API_EMBEDDING_TORCH_NUM_THREADS:-2}"
    assert environment["EMBEDDING_TORCH_NUM_INTEROP_THREADS"] == "${API_EMBEDDING_TORCH_NUM_INTEROP_THREADS:-1}"


def test_worker_consumes_by_default_and_images_are_not_latest_or_dev():
    compose = COMPOSE_FILE.read_text(encoding="utf-8")
    env_example = (COMPOSE_FILE.parent / ".env.example").read_text(encoding="utf-8")

    # 甲方 2026-09-20 要求：Worker 默认打开（默认就消费任务）。
    # 暂停仍必须可配置：显式设 SYNC_WORKER_PAUSED=true 后重建 Worker 容器即可停。
    assert 'SYNC_WORKER_PAUSED: "${SYNC_WORKER_PAUSED:-false}"' in compose
    assert "SYNC_WORKER_PAUSED=false" in env_example
    assert "SYNC_WORKER_PAUSED=true" not in env_example
    assert "HF_HUB_OFFLINE=1" in env_example
    assert "TRANSFORMERS_OFFLINE=1" in env_example
    assert ":latest" not in compose
    assert ":dev" not in compose


def test_qdrant_healthcheck_does_not_assume_extra_shell_tools():
    healthcheck = _load_compose()["services"]["qdrant"]["healthcheck"]["test"]

    assert healthcheck == ["CMD-SHELL", "test -r /qdrant/storage"]


def test_worker_pipeline_and_claim_switches_default_to_current_behaviour():
    services = _load_compose()["services"]
    env_example = (COMPOSE_FILE.parent / ".env.example").read_text(encoding="utf-8")

    for name in ("vector-worker-primary", "vector-worker"):
        environment = services[name]["environment"]
        # 默认必须是"不改变现有行为"：认领顺序 fifo（先到先得）、流水线重叠关闭。
        assert environment["SYNC_CLAIM_ORDER"] == "${SYNC_CLAIM_ORDER:-fifo}"
        assert environment["SYNC_PIPELINE_OVERLAP_ENABLED"] == (
            "${SYNC_PIPELINE_OVERLAP_ENABLED:-false}"
        )
        assert environment["SYNC_PIPELINE_PREFETCH_DEPTH"] == (
            "${SYNC_PIPELINE_PREFETCH_DEPTH:-2}"
        )
        assert environment["SYNC_PIPELINE_DOWNLOAD_WORKERS"] == (
            "${SYNC_PIPELINE_DOWNLOAD_WORKERS:-0}"
        )
        # 默认即消费任务的既有保证不能被本次改动带偏。
        assert environment["SYNC_WORKER_PAUSED"] == "${SYNC_WORKER_PAUSED:-false}"

    assert "\nSYNC_CLAIM_ORDER=fifo\n" in env_example
    assert "\nSYNC_PIPELINE_OVERLAP_ENABLED=false\n" in env_example
    # 注释里可以出现 true（讲怎么开启），但**生效的赋值行**必须是 false。
    assert not any(
        line.strip() == "SYNC_PIPELINE_OVERLAP_ENABLED=true"
        for line in env_example.splitlines()
    )


def test_all_env_templates_document_both_new_switches():
    root = COMPOSE_FILE.parent
    templates = [
        root / ".env.example",
        root / "deploy" / "111.228.53.158" / "test" / ".env.example",
        root / "deploy" / "111.228.53.158" / "prod" / ".env.example",
    ]

    for template in templates:
        text = template.read_text(encoding="utf-8")
        assert "SYNC_CLAIM_ORDER=" in text, template
        assert "SYNC_PIPELINE_OVERLAP_ENABLED=" in text, template
        assert "SYNC_PIPELINE_PREFETCH_DEPTH=" in text, template
        assert "SYNC_PIPELINE_DOWNLOAD_WORKERS=" in text, template

    # 测试环境模板按本卡要求演练"新任务优先"，其余环境保持默认 fifo。
    test_template = templates[1].read_text(encoding="utf-8")
    assert "\nSYNC_CLAIM_ORDER=newest\n" in test_template
    for default_template in (templates[0], templates[2]):
        assert "\nSYNC_CLAIM_ORDER=fifo\n" in default_template.read_text(encoding="utf-8")

    # 流水线重叠的取值策略（2026-09-30 更新）：
    #   * 参照模板与生产模板**保持关闭**（默认安全、可回滚）；
    #   * 测试环境模板因甲方"一小时只有一千多、要几万"的提速要求**显式打开**；
    #     但打开时必须同时写明容器内存前置条件，否则视为"悄悄打开"。
    for default_template in (templates[0], templates[2]):
        assert "\nSYNC_PIPELINE_OVERLAP_ENABLED=false\n" in default_template.read_text(
            encoding="utf-8"
        ), default_template

    enabled_template = templates[1].read_text(encoding="utf-8")
    assert "\nSYNC_PIPELINE_OVERLAP_ENABLED=true\n" in enabled_template
    assert "WORKER_MEMORY_LIMIT" in enabled_template, "打开重叠必须写明容器内存前置条件"


def test_qdrant_is_not_published_on_the_host():
    qdrant = _load_compose()["services"]["qdrant"]

    assert "ports" not in qdrant
    assert qdrant["expose"] == ["6333"]


# ---------------------------------------------------------------------------
# 2026-09-20（甲方 L27/L28）：限速/认领批量必须大到"看得到收益"，并写清前置条件
# ---------------------------------------------------------------------------
ROOT = COMPOSE_FILE.parent
ENV_TEMPLATES = {
    "reference": ROOT / ".env.example",
    "test": ROOT / "deploy" / "111.228.53.158" / "test" / ".env.example",
    "prod": ROOT / "deploy" / "111.228.53.158" / "prod" / ".env.example",
}


def _template_values(name: str) -> dict:
    """按 dotenv 规则解析模板（注释行不算，带引号的值会去引号）。

    用真解析而不是 `"SYNC_IMAGES_PER_SECOND=8" in text`，才能同时验证
    "键没有被注释掉"与"值真的能读出来"。
    """
    from dotenv import dotenv_values

    return dotenv_values(ENV_TEMPLATES[name], encoding="utf-8")


def test_sync_rate_limit_is_high_enough_to_show_gain():
    for name in ("test", "prod"):
        values = _template_values(name)
        # 实测 8/s 的令牌桶只被跑到 50~57%（不是瓶颈），但原值 2/5 会把流水线死死压住，
        # 使"取图/推理重叠"的收益完全看不到。
        assert float(values["SYNC_IMAGES_PER_SECOND"]) >= 8, name
    # 各环境必须显式给出本值（不能只靠代码默认），否则"改了模板却没生效"无从判断。
    for name in ENV_TEMPLATES:
        assert "SYNC_IMAGES_PER_SECOND" in _template_values(name), name


def test_test_template_claim_batch_is_no_longer_one():
    values = _template_values("test")
    claim_batch = int(values["SYNC_TASK_CLAIM_BATCH_SIZE"])

    # 批量 1 → 每轮只处理 1 个任务，认领/续约固定开销被放大，限速吃不满。
    assert claim_batch > 1
    # 与代码里的上界约束一致：本环境未设 SYNC_TASK_CLAIM_SECONDS（=0，关闭"按限速推导
    # 批次"），所以生效值就是这里的显式批次；它必须远低于 SYNC_TASK_CLAIM_BATCH_MAX
    # （默认 5000）。
    assert claim_batch <= int(values.get("SYNC_TASK_CLAIM_BATCH_MAX") or 5000)


def test_templates_document_how_the_overlap_switch_is_enabled_and_verified():
    for name in ("reference", "test", "prod"):
        text = ENV_TEMPLATES[name].read_text(encoding="utf-8")
        # 开关本身必须显式出现（具体取值策略见 test_all_env_templates_document_both_new_switches），
        # 且必须写清"哪些键要一起调"。
        assert "SYNC_PIPELINE_OVERLAP_ENABLED=" in text, name
        assert "前置条件" in text, name
        assert "EMBEDDING_TORCH_NUM_THREADS" in text, name
        # 以及"改完必须重建容器"+ 怎么核对生效（search_stat 运行时字段 / /stats/workers）。
        assert "重建 Worker 容器" in text, name
        assert "worker_pipeline_overlap_enabled" in text, name


def test_templates_document_browser_identity_for_image_download():
    for name in ENV_TEMPLATES:
        values = _template_values(name)
        # 取图请求必须带浏览器 UA：非浏览器 UA 会拿到 200 + text/html 的反爬页，
        # 只校验状态码会把它当"下载成功"。
        assert values["IMAGE_DOWNLOAD_USER_AGENT"].startswith("Mozilla/5.0"), name
        assert "python-httpx" not in values["IMAGE_DOWNLOAD_USER_AGENT"], name
        # Referer 留空 = 由 IMAGE_BASE_URL 站点源推导；键必须显式出现，便于运维覆盖。
        assert values["IMAGE_DOWNLOAD_REFERER"] == "", name
        text = ENV_TEMPLATES[name].read_text(encoding="utf-8")
        assert "not_image" in text, name
