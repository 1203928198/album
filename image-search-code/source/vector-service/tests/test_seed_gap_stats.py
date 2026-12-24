"""「待同步 fact 行没有任务行」的可观测口径（2026-09-30）。

甲方反馈「管理端 worker 同步：下发任务未修复」时，页面上只能看到"待同步"总数，
看不出这些行**有没有被下发**。实测（MySQL 只读抽查，最新 5 万条待同步行）：

    status=4（死信）      361
    NULL（无任务行）      49,639   ← 99.3%，即"下发通道卡住"

本文件覆盖两件事：
1. ``MySqlRepo.seed_gap_sample``：有界抽样 SQL 的形状与取值范围（不扫全表）；
2. ``GET /stats/seed-gap``：管理端令牌校验 + 失败如实报错（不静默返回 0）。
"""

from __future__ import annotations

from types import SimpleNamespace
from unittest.mock import MagicMock

import pytest
from fastapi.testclient import TestClient

from app.api import ApiDeps, create_app
from app.mysql_repo import MySqlRepo

MANAGEMENT_TOKEN = "test-management-token"


def _repo_with_fake_engine(row):
    repo = MySqlRepo(
        mysql_dsn="mysql+pymysql://user:pass@localhost/db",
        state_table="vector_sync_state",
        job_name="job",
    )
    connection = MagicMock()
    connection.execute.return_value.mappings.return_value.first.return_value = row
    engine = MagicMock()
    engine.connect.return_value.__enter__.return_value = connection
    repo._engine = engine
    return repo, connection


def test_seed_gap_sample_is_bounded_and_counts_the_gap():
    repo, connection = _repo_with_fake_engine(
        {"sampled": 2000, "missing_task": 1986, "dead_letter": 7, "completed": 7}
    )

    result = repo.seed_gap_sample(999999)  # 超过上界 → 夹到 20000

    assert result["sampleLimit"] == 20000
    assert result["sampled"] == 2000
    assert result["missingTask"] == 1986
    assert result["missingTaskRatio"] == 0.993
    assert result["deadLetter"] == 7
    assert result["completed"] == 7
    # 抽样必须是有界的 ORDER BY ... LIMIT，且按默认播种顺序 newest（index_id DESC）
    sql = str(connection.execute.call_args[0][0])
    assert "sync_status = 0" in sql
    assert "ORDER BY index_id DESC" in sql
    assert "LIMIT :sample_limit" in sql
    assert "image_search_image_fact" in sql
    assert "image_search_sync_task" in sql
    assert "CONCAT('index:', f.index_id)" in sql
    assert connection.execute.call_args[0][1] == {"sample_limit": 20000}


def test_seed_gap_sample_clamps_small_values_and_handles_empty_sample():
    repo, _ = _repo_with_fake_engine(None)

    result = repo.seed_gap_sample(1)  # 低于下界 → 夹到 100

    assert result["sampleLimit"] == 100
    assert result["sampled"] == 0
    assert result["missingTask"] == 0
    assert result["missingTaskRatio"] == 0.0, "抽样为空时占比按 0，不能除零"


class _FakeRepo:
    def __init__(self, payload=None, error=None):
        self.payload = payload
        self.error = error
        self.calls = []

    def seed_gap_sample(self, sample):
        self.calls.append(sample)
        if self.error is not None:
            raise self.error
        return self.payload


def _build_app(repo):
    return create_app(
        ApiDeps(
            mysql_repo=repo,
            qdrant_repo=MagicMock(),
            embedder=MagicMock(),
            worker=MagicMock(),
            settings=SimpleNamespace(
                management_api_token=MANAGEMENT_TOKEN,
                api_max_concurrency=1,
                api_queue_size=1,
                api_node_ip="117.72.65.165",
                api_version="test",
            ),
        )
    )


def test_seed_gap_endpoint_requires_the_management_token():
    repo = _FakeRepo(payload={"sampled": 10})
    client = TestClient(_build_app(repo))

    assert client.get("/stats/seed-gap").status_code == 401
    assert client.get(
        "/stats/seed-gap", headers={"X-Image-Search-Admin-Token": "wrong"}
    ).status_code == 401
    assert repo.calls == [], "未通过鉴权时不得触碰数据库"

    response = client.get(
        "/stats/seed-gap",
        params={"sample": 500},
        headers={"X-Image-Search-Admin-Token": MANAGEMENT_TOKEN},
    )
    assert response.status_code == 200
    assert response.json() == {"sampled": 10}
    assert repo.calls == [500]


def test_seed_gap_endpoint_reports_failures_instead_of_zero():
    repo = _FakeRepo(error=RuntimeError("join exploded"))
    client = TestClient(_build_app(repo))

    response = client.get(
        "/stats/seed-gap", headers={"X-Image-Search-Admin-Token": MANAGEMENT_TOKEN}
    )

    assert response.status_code == 500, "统计失败必须如实报错，不能返回 0 冒充'没有缺口'"
    assert "seed gap sample failed" in response.json()["detail"]


def test_seed_gap_endpoint_rejects_out_of_range_sample():
    repo = _FakeRepo(payload={})
    client = TestClient(_build_app(repo))

    for sample in (0, 50, 20001):
        response = client.get(
            "/stats/seed-gap",
            params={"sample": sample},
            headers={"X-Image-Search-Admin-Token": MANAGEMENT_TOKEN},
        )
        assert response.status_code == 422, sample
    assert repo.calls == []
