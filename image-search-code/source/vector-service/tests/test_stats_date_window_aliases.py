"""日期窗口别名的回归测试（甲方 2026-09-30：「近7日/近30日看着没统计」）。

线上实测（管理端 GET /sync/overview）：

    dateType=total      → totalImages 715,628
    dateType=today      → 51,603
    dateType=yesterday  → 62,065
    dateType=recent7    → 51,603   ← 与 today 完全相同（错）
    dateType=recent30   → 51,603   ← 与 today 完全相同（错）

根因：管理端日期单选发的是 ``recent7`` / ``recent30``，而两个统计实现只认
``7days`` / ``last7days``，于是这两个值落进了各自的"未知值"兜底
（``search_stat_repo`` 按当天、``mysql_repo`` 按全量），窗口形同没生效。

本文件同时覆盖两条实现，避免以后只修一边。
"""

from __future__ import annotations

from datetime import datetime, timedelta, timezone

import httpx

from app.mysql_repo import MySqlRepo
from app.search_stat_repo import SearchStatRepo


def _search_stat_repo() -> SearchStatRepo:
    # 只测纯日期逻辑，不发任何请求：给一个必定失败的 MockTransport，避免真的建连接
    return SearchStatRepo(
        base_url="https://es.test",
        client=httpx.Client(transport=httpx.MockTransport(lambda request: httpx.Response(500))),
    )


def _mysql_repo() -> MySqlRepo:
    return MySqlRepo(
        mysql_dsn="mysql+pymysql://user:pass@localhost/db",
        state_table="vector_sync_state",
        job_name="job",
    )


def test_search_stat_recent7_and_recent30_are_real_windows():
    repo = _search_stat_repo()
    fixed = datetime(2026, 9, 30, 22, 0, tzinfo=timezone(timedelta(hours=8)))

    def window(date_type):
        start, end = repo._resolve_time_range(date_type, None, None, now=fixed)
        return start, end

    today_window = window("today")
    week_window = window("recent7")
    month_window = window("recent30")

    assert week_window == window("last7days") == window("7days")
    assert month_window == window("last30days") == window("30days")
    assert week_window != today_window, "近7日不得塌陷成当天"
    assert month_window != today_window, "近30日不得塌陷成当天"

    week_start, week_end = week_window
    month_start, month_end = month_window
    # 7 日窗口 = 含今天在内的 7 个自然日；30 日窗口 = 30 个自然日
    assert (week_end - week_start).days == 7
    assert (month_end - month_start).days == 30
    assert week_start.day == 24 and week_start.month == 9  # 9/30 往前 6 天
    assert month_start.day == 1 and month_start.month == 9  # 9/30 往前 29 天


def test_search_stat_separator_and_case_variants_still_hit_the_same_window():
    repo = _search_stat_repo()
    fixed = datetime(2026, 9, 30, 22, 0, tzinfo=timezone(timedelta(hours=8)))

    def window(date_type):
        start, end = repo._resolve_time_range(date_type, None, None, now=fixed)
        return start, end

    assert window("recent_7_days") == window("recent7")
    assert window("RECENT7") == window("recent7")
    assert window("recent-30-days") == window("recent30")
    # 今日/昨日/全部 不受影响
    assert window("today") != window("yesterday")
    assert repo._resolve_time_range("total", None, None) is None


def test_mysql_path_recent7_and_recent30_are_real_windows():
    repo = _mysql_repo()

    today_start, today_end = repo._resolve_time_range("today", None, None)
    week_start, week_end = repo._resolve_time_range("recent7", None, None)
    month_start, month_end = repo._resolve_time_range("recent30", None, None)

    assert (week_end - week_start).days == 7
    assert (month_end - month_start).days == 30
    assert (week_start, week_end) != (today_start, today_end)
    assert (month_start, month_end) != (today_start, today_end)
    # 别名与历史拼写等价（含带分隔符的写法）
    assert repo._resolve_time_range("last_7_days", None, None) == (week_start, week_end)
    assert repo._resolve_time_range("7days", None, None) == (week_start, week_end)
    assert repo._resolve_time_range("30days", None, None) == (month_start, month_end)
    # 未识别的取值仍是"全量"（保持既有行为，不静默缩到当天）
    total_start, total_end = repo._resolve_time_range("total", None, None)
    assert total_start.year == 1970
    assert total_end > week_end
