from __future__ import annotations

from datetime import datetime, timedelta, timezone
from time import monotonic
from typing import Any, Callable, Dict, Iterable, List, Optional, Tuple

import httpx


class SearchStatRepo:
    """Read-only ES view for search-owned image/vector statistics.

    search_stat deliberately contains no product name, price or product status.
    Those fields are resolved from the configured product index when a detail page needs them.
    """

    SOURCE_TYPE = {
        "move": 1,
        "one_click_transfer": 2,
        "batch_transfer": 3,
        "auto_transfer": 4,
        "manual_publish": 5,
        "old": 9,
        "normal": 0,
    }
    SOURCE_TEXT = {
        1: ("move", "搬家商品"),
        2: ("one_click_transfer", "一键转存"),
        3: ("batch_transfer", "批量转存"),
        4: ("auto_transfer", "自动转存"),
        5: ("manual_publish", "手动发布"),
        9: ("old", "旧商品"),
    }
    MAX_PRODUCT_NAME_FILTER_IDS = 10000
    # Rolling-window aliases. The management page and the legacy MySQL
    # statistics path do not agree on spelling (``last7days`` vs ``7days``), and
    # an unrecognized value used to fall through to a single-day window, which
    # made a range filter look like "always zero". Keep the preset windows of
    # the canonical names and accept the aliases instead of narrowing silently.
    #
    # 2026-09-30：管理端「搜图同步统计」页的日期单选实际发的是 ``recent7`` /
    # ``recent30``（见 admin-panel 的 el-radio-button value），这两个值起初不在别名里，
    # 于是"近7日/近30日"落进了下面的"未知值按当天"兜底 —— 甲方看到的就是
    # "近7日和近30日的数字跟今日一模一样"（实测三者都是 51603，而昨日是 62065）。
    # 现在把管理端的实际取值纳入别名；``recentNdays`` 由 ``_normalized_date_type``
    # 去掉分隔符后同样命中。
    TODAY_KEYS = frozenset({"today"})
    YESTERDAY_KEYS = frozenset({"yesterday"})
    LAST_7_DAYS_KEYS = frozenset(
        {"last7days", "last7", "7days", "week", "recent7", "recent7days"}
    )
    LAST_30_DAYS_KEYS = frozenset(
        {"last30days", "last30", "30days", "month", "recent30", "recent30days"}
    )

    # 「按来源的待同步数」进程内缓存时长。
    #
    # 汇总快照（summary:global）只保存各来源的图片**总数**，没有各来源的
    # sync_status 分布，所以走快照路径时仍需一次 terms 聚合。管理端「同步状态」
    # 页会轮询 overview，15 秒 TTL 足以避免把 ES 打满，又不会让甲方看到明显滞后的数字。
    SOURCE_PENDING_CACHE_SECONDS = 15.0

    def __init__(
        self,
        base_url: str,
        search_stat_alias: str = "search_stat",
        shop_product_alias: str = "products",
        username: str = "",
        password: str = "",
        verify: bool | str = True,
        timeout: float = 3.0,
        client: Optional[httpx.Client] = None,
    ) -> None:
        self._base_url = base_url.rstrip("/")
        self._search_stat_alias = self._safe_alias(search_stat_alias)
        self._shop_product_alias = self._safe_alias(shop_product_alias)
        auth = (username, password) if username else None
        self._client = client or httpx.Client(
            auth=auth,
            verify=verify,
            timeout=httpx.Timeout(timeout),
        )
        # (采样时刻, {source_type: 待同步数})，见 _source_pending_counts
        self._source_pending_cache: Optional[Tuple[float, Dict[int, int]]] = None

    def close(self) -> None:
        self._client.close()

    def ping(self) -> bool:
        response = self._client.get(f"{self._base_url}/{self._search_stat_alias}")
        response.raise_for_status()
        return True

    def worker_stats(self, stale_after_seconds: int = 180) -> Dict[str, Any]:
        response = self._search(
            self._search_stat_alias,
            {
                "size": 100,
                "track_total_hits": True,
                "query": {"term": {"runtime_scope": "worker"}},
                "sort": [
                    {
                        "worker_node_id": {
                            "order": "asc",
                            # The first API rollout may precede the first
                            # Worker heartbeat and therefore the mapping.
                            "unmapped_type": "keyword",
                        }
                    }
                ],
            },
        )
        now = datetime.now(timezone.utc)
        workers = []
        for hit in response.get("hits", {}).get("hits", []):
            source = hit.get("_source") or {}
            heartbeat = self._parse_datetime(source.get("worker_last_heartbeat_time"))
            age_seconds = None
            if heartbeat is not None:
                age_seconds = max(0, int((now - heartbeat).total_seconds()))
            # 主动暂停（SYNC_WORKER_PAUSED=true）的节点是**被我们按批准停掉消费**，
            # 不是失联：只要它的心跳是新鲜的就必须判成 paused，绝不能落进 stale，
            # 否则管理端会打出"心跳超时，请检查容器或网络"的假告警（见
            # app/sync_worker.py 暂停分支里对 _publish_runtime_progress_if_due 的调用）。
            paused = bool(source.get("worker_paused"))
            active = (
                not paused
                and age_seconds is not None
                and age_seconds <= max(1, stale_after_seconds)
            )
            workers.append({
                "workerNodeId": source.get("worker_node_id"),
                "workerNodeIp": source.get("worker_node_ip"),
                "workerRole": source.get("worker_role"),
                "workerInstanceId": source.get("worker_instance_id"),
                "status": "paused" if paused else ("active" if active else "stale"),
                "paused": paused,
                "heartbeatAgeSeconds": age_seconds,
                "startedTime": source.get("worker_started_time"),
                "lastHeartbeatTime": source.get("worker_last_heartbeat_time"),
                "lastSuccessTime": source.get("worker_last_success_time"),
                "uptimeSeconds": int(source.get("worker_uptime_seconds") or 0),
                "processedTotal": int(source.get("worker_processed_total") or 0),
                "advancedTotal": int(source.get("worker_advanced_total") or 0),
                "vectorCompletedTotal": int(source.get("worker_vector_completed_total") or 0),
                "failureTotal": int(source.get("worker_failure_total") or 0),
                "loopErrorTotal": int(source.get("worker_loop_error_total") or 0),
                "deferredLeaseTotal": int(
                    source.get("worker_deferred_lease_total") or 0
                ),
                "failureDownloadTotal": int(source.get("worker_failure_download_total") or 0),
                "failureDecodeTotal": int(source.get("worker_failure_decode_total") or 0),
                # HTTP 200 但响应体不是图片（CDN 反爬页伪装 200）：与管理端其他失败类别分开，
                # 直接对应 vector_sync_failed_item.error_type=not_image。
                "failureNotImageTotal": int(
                    source.get("worker_failure_not_image_total") or 0
                ),
                "failureEmbeddingTotal": int(source.get("worker_failure_embedding_total") or 0),
                "failureQdrantTotal": int(source.get("worker_failure_qdrant_total") or 0),
                "failureMysqlFinalizeTotal": int(source.get("worker_failure_mysql_finalize_total") or 0),
                "failureLeaseTotal": int(source.get("worker_failure_lease_total") or 0),
                "failureOtherTotal": int(source.get("worker_failure_other_total") or 0),
                "downloadP95Ms": float(source.get("worker_download_p95_ms") or 0),
                "decodeP95Ms": float(source.get("worker_decode_p95_ms") or 0),
                "embeddingP95Ms": float(source.get("worker_embedding_p95_ms") or 0),
                "qdrantP95Ms": float(source.get("worker_qdrant_p95_ms") or 0),
                "mysqlFinalizeP95Ms": float(source.get("worker_mysql_finalize_p95_ms") or 0),
                "processedPerHour": float(source.get("worker_processed_per_hour") or 0),
                "vectorsPerHour": float(source.get("worker_vectors_per_hour") or 0),
                # 速率口径来源（2026-09-24）：这两个 per-hour 字段现在是**滚动 60 分钟窗口**
                # （不再是生命周期均值）。把口径与窗口长度一并透出，页面才能写清
                # "数据从实例启动开始累计"（windowSeconds < 3600 时）。
                "rateWindowMode": str(source.get("worker_rate_window_mode") or ""),
                "rateWindowSeconds": int(source.get("worker_rate_window_seconds") or 0),
                "processedWindowTotal": int(
                    source.get("worker_processed_window_total") or 0
                ),
                "vectorCompletedWindowTotal": int(
                    source.get("worker_vector_completed_window_total") or 0
                ),
                "syncBatchSize": int(source.get("worker_sync_batch_size") or 0),
                "syncIntervalSeconds": int(source.get("worker_sync_interval_seconds") or 0),
                "imageDownloadConcurrency": int(source.get("worker_image_download_concurrency") or 0),
                "embeddingBatchSize": int(source.get("worker_embedding_batch_size") or 0),
                "imagesPerSecond": float(source.get("worker_images_per_second") or 0),
            })
        # ES 中的 Worker 文档是按容器实例永久保留的运行快照。旧容器不能删除，
        # 但也不能继续进入“当前节点”及吞吐汇总，否则每次重建容器都会让节点总数
        # 和每小时速度不断累加。最近一小时内仍有心跳的实例保留在当前列表，超过
        # 一小时的实例只计入 archived，历史趋势仍由 worker_hour 文档保存。
        current_window_seconds = max(3600, max(1, stale_after_seconds))
        current_workers = [
            worker
            for worker in workers
            if worker["heartbeatAgeSeconds"] is not None
            and worker["heartbeatAgeSeconds"] <= current_window_seconds
        ]
        active_workers = [
            worker for worker in current_workers if worker["status"] == "active"
        ]
        return {
            "items": current_workers,
            "total": len(current_workers),
            "archived": len(workers) - len(current_workers),
            "active": len(active_workers),
            # paused 单独计数且**不计入 stale**：管理端的黄色告警只看 stale
            # （前端 8871.*.js: P.stale>0 → "N 个节点心跳超时"）。
            "paused": sum(1 for worker in current_workers if worker["status"] == "paused"),
            "stale": sum(1 for worker in current_workers if worker["status"] == "stale"),
            # 当前吞吐只汇总正在运行的节点。暂停或心跳超时节点保存的是旧速率快照，
            # 把它们相加会让页面速度虚高。
            "processedPerHour": round(sum(worker["processedPerHour"] for worker in active_workers), 2),
            "vectorsPerHour": round(sum(worker["vectorsPerHour"] for worker in active_workers), 2),
            # 汇总口径一并透出：只要有任一节点还在用"生命周期均值"回退，
            # 汇总值就不是纯滚动窗口，页面文案不能笼统写成"最近一小时"。
            "rateWindowMode": (
                "rolling_60m"
                if active_workers
                and all(worker["rateWindowMode"] == "rolling_60m" for worker in active_workers)
                else ("mixed_or_fallback" if active_workers else "no_worker")
            ),
            "rateWindowSeconds": min(
                [worker["rateWindowSeconds"] for worker in active_workers if worker["rateWindowSeconds"] > 0]
                or [0]
            ),
            "processedWindowTotal": sum(
                worker["processedWindowTotal"] for worker in active_workers
            ),
            "vectorCompletedWindowTotal": sum(
                worker["vectorCompletedWindowTotal"] for worker in active_workers
            ),
            "rateNodeScope": "active_workers_only",
            "processedDefinition": (
                "successfully completed image sync tasks/associations; "
                "failures are counted separately"
            ),
            "vectorDefinition": (
                "deduplicated vector jobs completed and written to Qdrant; "
                "content reuse does not create another unique vector"
            ),
            "statsSource": "search_stat",
        }

    def worker_history(self, hours: int = 24) -> Dict[str, Any]:
        requested_hours = max(1, int(hours))
        current_hour = datetime.now(timezone.utc).replace(
            minute=0,
            second=0,
            microsecond=0,
        )
        start_hour = current_hour - timedelta(hours=requested_hours - 1)
        end_hour = current_hour + timedelta(hours=1)
        response = self._search(
            self._search_stat_alias,
            {
                "size": 0,
                "query": {
                    "bool": {
                        "filter": [
                            {"term": {"runtime_scope": "worker_hour"}},
                            {
                                "range": {
                                    "worker_hour_bucket": {
                                        "gte": start_hour.isoformat(),
                                        "lt": end_hour.isoformat(),
                                    }
                                }
                            },
                        ]
                    }
                },
                "aggs": {
                    "hours": {
                        "date_histogram": {
                            "field": "worker_hour_bucket",
                            "fixed_interval": "1h",
                            "min_doc_count": 0,
                            "extended_bounds": {
                                "min": start_hour.isoformat(),
                                "max": current_hour.isoformat(),
                            },
                        },
                        "aggs": {
                            "processed": {"sum": {"field": "worker_hour_processed_count"}},
                            "vectors": {"sum": {"field": "worker_hour_vector_completed_count"}},
                            "failures": {"sum": {"field": "worker_hour_failure_count"}},
                            "loop_errors": {"sum": {"field": "worker_hour_loop_error_count"}},
                            "nodes": {
                                "terms": {
                                    "field": "worker_node_id",
                                    "size": 100,
                                    "order": {"_key": "asc"},
                                },
                                "aggs": {
                                    "ips": {"terms": {"field": "worker_node_ip", "size": 5}},
                                    "roles": {"terms": {"field": "worker_role", "size": 5}},
                                    "processed": {"sum": {"field": "worker_hour_processed_count"}},
                                    "vectors": {"sum": {"field": "worker_hour_vector_completed_count"}},
                                    "failures": {"sum": {"field": "worker_hour_failure_count"}},
                                    "loop_errors": {"sum": {"field": "worker_hour_loop_error_count"}},
                                },
                            },
                        },
                    }
                },
            },
        )
        items = []
        for bucket in (
            response.get("aggregations", {})
            .get("hours", {})
            .get("buckets", [])
        ):
            nodes = []
            for node in bucket.get("nodes", {}).get("buckets", []):
                ip_buckets = node.get("ips", {}).get("buckets", [])
                role_buckets = node.get("roles", {}).get("buckets", [])
                nodes.append({
                    "workerNodeId": node.get("key"),
                    "workerNodeIp": ip_buckets[0].get("key") if ip_buckets else None,
                    "workerRole": role_buckets[0].get("key") if role_buckets else None,
                    "processedCount": int(node.get("processed", {}).get("value") or 0),
                    "vectorCompletedCount": int(node.get("vectors", {}).get("value") or 0),
                    "failureCount": int(node.get("failures", {}).get("value") or 0),
                    "loopErrorCount": int(node.get("loop_errors", {}).get("value") or 0),
                })
            items.append({
                "bucketHour": bucket.get("key_as_string"),
                "processedCount": int(bucket.get("processed", {}).get("value") or 0),
                "vectorCompletedCount": int(bucket.get("vectors", {}).get("value") or 0),
                "failureCount": int(bucket.get("failures", {}).get("value") or 0),
                "loopErrorCount": int(bucket.get("loop_errors", {}).get("value") or 0),
                "nodes": nodes,
            })
        return {
            "hours": requested_hours,
            "rangeStart": start_hour.isoformat(),
            "rangeEnd": end_hour.isoformat(),
            "generatedAt": datetime.now(timezone.utc).isoformat(),
            "items": items,
            "statsSource": "search_stat",
        }

    def owner_sync_history(self, owner_user_id: int, hours: int = 24) -> Dict[str, Any]:
        """Return hourly image-sync counts for exactly one seller.

        Worker-hour documents are platform-wide and deliberately contain no
        ``owner_user_id``.  They must therefore never be exposed by the miniapp.
        This history is derived from association documents instead: successful
        rows are bucketed by ``sync_time`` and currently failed rows by
        ``last_attempt_time``.  The owner filter is mandatory and is applied in
        Elasticsearch, so callers cannot obtain another shop's data by merely
        hiding a selector in the UI.
        """
        owner_id = int(owner_user_id)
        if owner_id <= 0:
            raise ValueError("owner_user_id must be positive")
        requested_hours = max(1, int(hours))
        current_hour = datetime.now(timezone.utc).replace(
            minute=0,
            second=0,
            microsecond=0,
        )
        start_hour = current_hour - timedelta(hours=requested_hours - 1)
        end_hour = current_hour + timedelta(hours=1)
        bounds = {"gte": start_hour.isoformat(), "lt": end_hour.isoformat()}
        histogram = {
            "fixed_interval": "1h",
            "min_doc_count": 0,
            "extended_bounds": {
                "min": start_hour.isoformat(),
                "max": current_hour.isoformat(),
            },
        }
        response = self._search(
            self._search_stat_alias,
            {
                "size": 0,
                "query": self._bool_filter([
                    {"term": {"doc_kind": "association"}},
                    {"term": {"owner_user_id": owner_id}},
                    {"term": {"product_deleted": 0}},
                    {"term": {"doc_deleted": 0}},
                    {"term": {"is_video": 0}},
                    {"bool": {"must_not": [{"term": {"source_type": 9}}]}},
                ]),
                "aggs": {
                    "completed": {
                        "filter": {
                            "bool": {
                                "filter": [
                                    {"term": {"sync_status": 1}},
                                    {"range": {"sync_time": bounds}},
                                ]
                            }
                        },
                        "aggs": {
                            "hours": {
                                "date_histogram": {
                                    "field": "sync_time",
                                    **histogram,
                                }
                            }
                        },
                    },
                    "failed": {
                        "filter": {
                            "bool": {
                                "filter": [
                                    {"term": {"sync_status": 2}},
                                    {"range": {"last_attempt_time": bounds}},
                                ]
                            }
                        },
                        "aggs": {
                            "hours": {
                                "date_histogram": {
                                    "field": "last_attempt_time",
                                    **histogram,
                                }
                            }
                        },
                    },
                },
            },
        )
        aggregations = response.get("aggregations", {})
        completed = {
            bucket.get("key_as_string"): int(bucket.get("doc_count") or 0)
            for bucket in aggregations.get("completed", {}).get("hours", {}).get("buckets", [])
        }
        failed = {
            bucket.get("key_as_string"): int(bucket.get("doc_count") or 0)
            for bucket in aggregations.get("failed", {}).get("hours", {}).get("buckets", [])
        }
        items = []
        for offset in range(requested_hours):
            bucket_hour = start_hour + timedelta(hours=offset)
            # Elasticsearch emits millisecond precision while ``isoformat``
            # does not; compare parsed instants rather than string formats.
            completed_count = self._history_bucket_count(completed, bucket_hour)
            failure_count = self._history_bucket_count(failed, bucket_hour)
            items.append({
                "bucketHour": bucket_hour.isoformat(),
                "processedCount": completed_count + failure_count,
                "vectorCompletedCount": completed_count,
                "failureCount": failure_count,
                "loopErrorCount": 0,
            })
        return {
            "ownerUserId": owner_id,
            "scope": "current_owner",
            "hours": requested_hours,
            "rangeStart": start_hour.isoformat(),
            "rangeEnd": end_hour.isoformat(),
            "generatedAt": datetime.now(timezone.utc).isoformat(),
            "items": items,
            "statsSource": "search_stat_owner_history",
        }

    @classmethod
    def _history_bucket_count(cls, buckets: Dict[str, int], hour: datetime) -> int:
        for raw, count in buckets.items():
            parsed = cls._parse_datetime(raw)
            if parsed is not None and parsed.replace(minute=0, second=0, microsecond=0) == hour:
                return count
        return 0

    # 商品索引（products）的 createTime 是业务库 create_time 的「东八区墙上时间」，
    # 不带时区后缀；而 search_stat 的时间字段（sync_time / last_attempt_time）由 worker
    # 以 UTC 写入、value_as_string 自带 Z。实测佐证：id=735409 的 createTime=23:19:21
    # 与 MySQL NOW()=23:47:52（@@time_zone=SYSTEM，UTC_TIMESTAMP()=15:47:52）同一刻度，
    # 即比 UTC 快 8 小时。两者混在同一个排序键里比较，必须先按各自时区对齐到 UTC，
    # 否则「刚创建但还没同步」的商品会凭空多出 8 小时，永远排在「刚同步成功」的商品
    # 前面——列表头部就成了一整片「未同步」，把真实的已同步/失败商品挡在后面。
    CATALOG_TZ = timezone(timedelta(hours=8))

    @staticmethod
    def _parse_datetime(
        value: Any, assume_tz: Optional[timezone] = None
    ) -> Optional[datetime]:
        """解析 ISO 时间，统一返回 UTC ``datetime``。

        ``assume_tz`` 决定「不带时区信息」的字符串按哪个时区理解：
        默认 UTC（search_stat 的字段口径），商品索引的 createTime 要显式传
        :attr:`CATALOG_TZ`。
        """
        if not value:
            return None
        try:
            parsed = datetime.fromisoformat(str(value).replace("Z", "+00:00"))
        except ValueError:
            return None
        if parsed.tzinfo is None:
            return parsed.replace(tzinfo=assume_tz or timezone.utc)
        return parsed.astimezone(timezone.utc)

    def image_search_overview(
        self,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
    ) -> Dict[str, Any]:
        source_summary = (
            self._global_reconcile_summary()
            if self._is_total_range(date_type)
            else None
        )
        if self._overview_summary_is_complete(source_summary):
            return self._overview_from_summary(source_summary, date_type)

        filters = self._base_filters(date_type, start_date, end_date)
        aggs: Dict[str, Any] = {
            "success": self._filter("sync_status", 1),
            "pending": self._filter("sync_status", 0),
            "failed": self._filter("sync_status", 2),
            "products": self._cardinality("product_id"),
            "success_products": self._filtered_cardinality("sync_status", 1, "product_id"),
            "pending_products": self._filtered_cardinality("sync_status", 0, "product_id"),
            "failed_products": self._filtered_cardinality("sync_status", 2, "product_id"),
            "unfinished_products": {
                "filter": {"terms": {"sync_status": [0, 2]}},
                "aggs": {"value": self._cardinality("product_id")},
            },
            "users": self._cardinality("owner_user_id"),
            "pending_users": self._filtered_cardinality("sync_status", 0, "owner_user_id"),
            "failed_users": self._filtered_cardinality("sync_status", 2, "owner_user_id"),
            "unfinished_users": {
                "filter": {"terms": {"sync_status": [0, 2]}},
                "aggs": {"value": self._cardinality("owner_user_id")},
            },
            "unique_content": self._cardinality("content_sha256"),
            "embedding_success": {
                "filter": {
                    "bool": {
                        "filter": [
                            {"term": {"embedding_status": 1}},
                            {"exists": {"field": "embedding_id"}},
                        ]
                    }
                },
                "aggs": {"value": self._cardinality("embedding_id")},
            },
            "pending_embeddings": {
                "filter": {
                    "bool": {
                        "filter": [
                            {"terms": {"embedding_status": [0, 2]}},
                            {"exists": {"field": "content_sha256"}},
                        ]
                    }
                },
                "aggs": {"value": self._cardinality("content_sha256")},
            },
            "source_types": {"terms": {"field": "source_type", "size": 16}},
            # 按来源的待同步数（甲方需求：一键转存待同步 / 批量转存待同步 /
            # 自动转存 / 搬家待同步）。原来只返回各来源的图片总数，页面把这四个
            # 数字当「待同步」展示，必然偏大；这里在同一次查询里加一个 terms 子聚合，
            # 只多算一次 doc_count，不额外发请求。
            "source_pending": {
                "terms": {"field": "source_type", "size": 16},
                "aggs": {"pending": self._filter("sync_status", 0)},
            },
            "failure_types": {
                "filter": {"term": {"sync_status": 2}},
                "aggs": {"types": {"terms": {"field": "error_type", "size": 30, "missing": "unknown"}}},
            },
            "last_index_id": {"max": {"field": "index_id"}},
            "last_sync_time": {"max": {"field": "sync_time"}},
            "snapshot_update_time": {"max": {"field": "update_time"}},
        }
        response = self._search(
            self._search_stat_alias,
            {"size": 0, "track_total_hits": True, "query": self._bool_filter(filters), "aggs": aggs},
        )
        aggregations = response.get("aggregations", {})
        indexed_total = self._total_hits(response)
        # 在线发现离线快照之后新增的关联时，写入端会把 overview_complete
        # 显式置为 false。此时旧快照只能留作审计，不能继续覆盖实时 ES 聚合。
        reconciliation_complete = bool(
            source_summary
            and source_summary.get("reconcile_complete")
            and source_summary.get("overview_complete") is not False
        )
        projection_complete = bool(
            reconciliation_complete and source_summary.get("projection_complete")
        )
        total = (
            int(source_summary.get("total_images") or 0)
            if reconciliation_complete
            else indexed_total
        )
        success = self._doc_count(aggregations, "success")
        indexed_pending = self._doc_count(aggregations, "pending")
        failed = self._doc_count(aggregations, "failed")
        if projection_complete:
            success = int(source_summary.get("success_images") or 0)
            failed = int(source_summary.get("failed_images") or 0)
        pending = (
            int(source_summary.get("pending_images") or 0)
            if projection_complete
            else max(0, total - success - failed)
            if reconciliation_complete
            else indexed_pending
        )
        product_total = (
            int(source_summary.get("image_search_products") or 0)
            if reconciliation_complete
            else self._agg_value(aggregations, "products")
        )
        pending_products = self._nested_value(aggregations, "pending_products", "value")
        failed_products = self._nested_value(aggregations, "failed_products", "value")
        unfinished_products = self._nested_value(aggregations, "unfinished_products", "value")
        success_products = max(0, product_total - unfinished_products)
        if projection_complete:
            success_products = int(source_summary.get("success_products") or 0)
            pending_products = int(source_summary.get("pending_products") or 0)
            failed_products = int(source_summary.get("failed_products") or 0)
        user_total = (
            int(source_summary.get("total_users") or 0)
            if reconciliation_complete
            else self._agg_value(aggregations, "users")
        )
        pending_users = self._nested_value(aggregations, "pending_users", "value")
        failed_users = self._nested_value(aggregations, "failed_users", "value")
        unfinished_users = self._nested_value(aggregations, "unfinished_users", "value")
        unique_content = self._agg_value(aggregations, "unique_content")
        source_counts = {
            int(bucket.get("key")): int(bucket.get("doc_count") or 0)
            for bucket in aggregations.get("source_types", {}).get("buckets", [])
        }
        summary_values = source_summary or {}
        reconciled_source_counts = {
                0: int(summary_values.get("normal_images") or 0),
                1: int(summary_values.get("move_images") or 0),
                2: int(summary_values.get("one_click_transfer_images") or 0),
                3: int(summary_values.get("batch_transfer_images") or 0),
                4: int(summary_values.get("auto_transfer_images") or 0),
                5: int(summary_values.get("manual_publish_images") or 0),
        }
        if reconciliation_complete and self._summary_source_counts_complete(
            source_summary, total
        ):
            source_counts = reconciled_source_counts
        source_pending_buckets = aggregations.get("source_pending")
        source_pending_counts = (
            None
            if source_pending_buckets is None
            else {
                int(bucket.get("key")): int(
                    (bucket.get("pending") or {}).get("doc_count") or 0
                )
                for bucket in source_pending_buckets.get("buckets", [])
            }
        )
        failure_stats = [
            {"errorType": str(bucket.get("key")), "count": int(bucket.get("doc_count") or 0)}
            for bucket in aggregations.get("failure_types", {}).get("types", {}).get("buckets", [])
        ]
        scanned = success + failed
        completed_users = max(0, user_total - unfinished_users)
        dedupe_saved = max(0, indexed_total - unique_content)
        return {
            "jobName": "sys_product_image_vector",
            "statsSource": "search_stat_reconciled" if reconciliation_complete else "search_stat",
            "dateType": date_type or "total",
            "snapshotUpdateTime": (
                source_summary.get("reconciled_at")
                if reconciliation_complete
                else self._agg_value_raw(aggregations, "snapshot_update_time", "value_as_string")
            ),
            "lastSyncTime": self._agg_value_raw(aggregations, "last_sync_time", "value_as_string"),
            "lastId": self._agg_value(aggregations, "last_index_id"),
            "totalImages": total,
            "shouldSyncImages": total,
            "scannedImages": scanned,
            "watermarkScannedImages": scanned,
            "successImages": success,
            "pendingImages": pending,
            "watermarkPendingImages": pending,
            "afterWatermarkImages": pending,
            "failedImages": failed,
            # The global all-product count is intentionally not calculated here.
            "totalProducts": None,
            "activeProducts": None,
            "imageSearchProducts": product_total,
            "successProducts": success_products,
            "pendingProducts": pending_products,
            "failedProducts": failed_products,
            "totalUsers": user_total,
            "completedUsers": completed_users,
            "remainingUsers": unfinished_users,
            "failedUsers": failed_users,
            "progressPercent": 100 if total == 0 else round(scanned * 100.0 / total, 2),
            "qdrantVectorCount": None,
            "qdrantValidVectorCount": None,
            "syncGapImages": None,
            "imageReferenceCount": total,
            "indexedImageReferenceCount": indexed_total,
            "uniqueContentCount": unique_content,
            "embeddingSuccessCount": self._nested_value(aggregations, "embedding_success", "value"),
            "pendingEmbeddingCount": self._nested_value(aggregations, "pending_embeddings", "value"),
            "realPendingVectorImages": self._nested_value(aggregations, "pending_embeddings", "value"),
            "dedupeSavedCount": dedupe_saved,
            "dedupeRate": 0 if indexed_total == 0 else round(dedupe_saved * 100.0 / indexed_total, 2),
            "reconcileComplete": reconciliation_complete,
            "projectionComplete": projection_complete,
            "failureStats": failure_stats,
            "failureStatsSource": "search_stat",
            "transferImageStats": {
                "totalImages": total,
                "normalImages": source_counts.get(0, 0),
                "moveImages": source_counts.get(1, 0),
                "oneClickTransferImages": source_counts.get(2, 0),
                "batchTransferImages": source_counts.get(3, 0),
                "autoTransferImages": source_counts.get(4, 0),
                "manualPublishImages": source_counts.get(5, 0),
            },
            "transferPendingStats": self._transfer_pending_stats(source_pending_counts),
            "syncHealthStatus": "error" if failed else ("syncing" if pending else ("empty" if total == 0 else "healthy")),
            "syncHealthText": "有异常" if failed else ("同步中" if pending else ("暂无图片" if total == 0 else "正常")),
        }

    def image_search_user_stats(
        self,
        page: int = 1,
        size: int = 20,
        keyword: Optional[str] = None,
        owner_user_ids: Optional[Iterable[int]] = None,
        status: Optional[str] = None,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
    ) -> Dict[str, Any]:
        safe_page, safe_size = self._safe_page_size(page, size)
        filters = self._base_filters(date_type, start_date, end_date)
        normalized_owner_user_ids = sorted({
            int(value) for value in (owner_user_ids or [])
        })
        numeric_keyword: Optional[int] = None
        if keyword:
            try:
                numeric_keyword = int(keyword.strip())
                filters.append({"term": {"owner_user_id": numeric_keyword}})
            except ValueError:
                # search_stat intentionally stores only owner ids. Nickname and
                # account text are resolved to ids by the Java management layer.
                if not normalized_owner_user_ids:
                    return self._page([], 0, safe_page, safe_size, True)
        if normalized_owner_user_ids:
            if (
                numeric_keyword is not None
                and numeric_keyword not in normalized_owner_user_ids
            ):
                return self._page([], 0, safe_page, safe_size, True)
            filters.append({"terms": {"owner_user_id": normalized_owner_user_ids}})

        global_summary = (
            self._global_reconcile_summary()
            if self._is_total_range(date_type)
            else None
        )
        # Older "complete" snapshots predate source_type=5 (manual publish).
        # They can have exact status totals but incomplete source breakdowns.
        # Do not serve those snapshots directly: aggregate the live index and
        # merge it below so every user's six source columns add up correctly.
        if (
            self._projection_summary_is_complete(global_summary)
            and self._summary_source_counts_complete(
                global_summary, int(global_summary.get("total_images") or 0)
            )
        ):
            return self._user_summary_page(
                owner_user_id=numeric_keyword,
                owner_user_ids=normalized_owner_user_ids,
                status=status,
                page=safe_page,
                size=safe_size,
            )

        after: Optional[Dict[str, Any]] = None
        buckets: List[Dict[str, Any]] = []
        seen_after_keys: set[Tuple[Tuple[str, Any], ...]] = set()

        # 【2026-10-31 性能｜管理端统计页很慢】"只取当前页所需用户"的窗口上限。
        #
        # 改动前：不管请求第几页、要多少条，都用一个 while 循环把**所有** owner 的
        # composite 桶全部扫完（每页 500 个桶），只为在 Python 里切片出前 20 条；
        # 一个上万卖家的库意味着十几次 ES 往返 + 每桶多个 product_id 基数聚合，
        # 实测整条链路 3.5~3.8 秒。
        #
        # 改动后：composite 的顺序是稳定的（按 owner_user_id 升序），且本函数在取完桶之后
        # **不做任何重排序**，因此第 N 页只需要前 page*size 个桶即可。此时把扫描窗口收敛到
        # 这个大小，一次请求就能返回；总数改用同一次请求里的 total_users 基数聚合（精确值）。
        #
        # 什么时候仍然全量扫（保持原行为，避免口径漂移）：
        #   1) 带 status 过滤（failed/pending/completed）——过滤是在 Python 侧做的，
        #      total 与分页都依赖完整集合，提前截断会让总数和翻页错位；
        #   2) 对账摘要完整（reconciliation_complete）——下面要把摘要里的卖家与索引桶合并，
        #      缺桶会导致合并出来的数字缺失；
        #   3) 请求的 page*size 超过 USER_STATS_WINDOW_MAX_BUCKETS（深翻页）——
        #      宁可慢也不能返回错页。
        reconciliation_complete = bool(
            global_summary and global_summary.get("reconcile_complete")
        )
        status_filtered = bool((status or "").strip())
        window_buckets: Optional[int] = None
        needed_buckets = safe_page * safe_size
        if (
            not status_filtered
            and not reconciliation_complete
            and needed_buckets <= self.USER_STATS_WINDOW_MAX_BUCKETS
        ):
            window_buckets = max(needed_buckets, self.USER_STATS_WINDOW_MIN_BUCKETS)

        total_users_value: Optional[int] = None
        while True:
            # 窗口模式下按"还差多少个桶"收紧 composite.size，避免一次拉回 500 个桶却只用 20 个
            page_size = self.USER_STATS_COMPOSITE_PAGE_SIZE
            if window_buckets is not None:
                page_size = max(1, min(page_size, window_buckets - len(buckets)))
            composite: Dict[str, Any] = {
                "size": page_size,
                "sources": [{"owner": {"terms": {"field": "owner_user_id"}}}],
            }
            if after:
                composite["after"] = after
            request = {
                "size": 0,
                "query": self._bool_filter(filters),
                "aggs": {
                    "total_users": self._cardinality("owner_user_id"),
                    "users": {
                        "composite": composite,
                        "aggs": {
                            "success": self._filter("sync_status", 1),
                            "pending": self._filter("sync_status", 0),
                            "failed": self._filter("sync_status", 2),
                            "products": self._cardinality("product_id"),
                            "pending_products": self._filtered_cardinality("sync_status", 0, "product_id"),
                            "failed_products": self._filtered_cardinality("sync_status", 2, "product_id"),
                            "unfinished_products": {
                                "filter": {"terms": {"sync_status": [0, 2]}},
                                "aggs": {"value": self._cardinality("product_id")},
                            },
                            "latest": {"max": {"field": "update_time"}},
                            "sources": {"terms": {"field": "source_type", "size": 16}},
                        },
                    },
                },
            }
            response = self._search(self._search_stat_alias, request)
            aggregations = response.get("aggregations", {})
            # 每次响应里 total_users 都是同一次查询的同一个值，取最后一次即可；
            # 窗口模式下它就是分页要用的精确总数（原来是 len(全部桶)）。
            total_users_value = int(self._agg_value(aggregations, "total_users") or 0)
            page_agg = aggregations.get("users", {})
            buckets.extend(page_agg.get("buckets", []))
            if window_buckets is not None and len(buckets) >= window_buckets:
                # 窗口已满：后面的 owner 不属于本次要返回的页码，无需继续扫描
                break
            after = page_agg.get("after_key")
            if not after:
                break
            marker = tuple(sorted(after.items()))
            if marker in seen_after_keys:
                raise RuntimeError("Elasticsearch composite aggregation did not advance")
            seen_after_keys.add(marker)

        association_records: Dict[int, Dict[str, Any]] = {}
        for bucket in buckets:
            success = int(bucket.get("success", {}).get("doc_count") or 0)
            pending = int(bucket.get("pending", {}).get("doc_count") or 0)
            failed = int(bucket.get("failed", {}).get("doc_count") or 0)
            source_counts = {
                int(item.get("key")): int(item.get("doc_count") or 0)
                for item in bucket.get("sources", {}).get("buckets", [])
            }
            product_total = int(bucket.get("products", {}).get("value") or 0)
            pending_products = self._nested_value(bucket, "pending_products", "value")
            failed_products = self._nested_value(bucket, "failed_products", "value")
            unfinished_products = self._nested_value(bucket, "unfinished_products", "value")
            owner_user_id = int(bucket.get("key", {}).get("owner"))
            association_records[owner_user_id] = {
                "ownerUserId": owner_user_id,
                "nickname": None,
                "username": None,
                "totalImages": int(bucket.get("doc_count") or 0),
                "successImages": success,
                "pendingImages": pending,
                "failedImages": failed,
                "normalImages": source_counts.get(0, 0),
                "moveImages": source_counts.get(1, 0),
                "oneClickTransferImages": source_counts.get(2, 0),
                "batchTransferImages": source_counts.get(3, 0),
                "autoTransferImages": source_counts.get(4, 0),
                "manualPublishImages": source_counts.get(5, 0),
                "latestImageUpdateTime": bucket.get("latest", {}).get("value_as_string"),
                "imageSearchProducts": product_total,
                "successProducts": max(0, product_total - unfinished_products),
                "pendingProducts": pending_products,
                "failedProducts": failed_products,
                "completed": pending == 0 and failed == 0,
            }

        # reconciliation_complete 已在扫描循环前算好（决定是否启用"只取当前页窗口"），此处不再重复计算
        if reconciliation_complete:
            merged_records: List[Dict[str, Any]] = []
            for summary in self._user_reconcile_summaries(
                numeric_keyword, normalized_owner_user_ids
            ):
                owner_user_id = int(summary["owner_user_id"])
                record = association_records.get(owner_user_id, {
                    "ownerUserId": owner_user_id,
                    "nickname": None,
                    "username": None,
                    "successImages": 0,
                    "failedImages": 0,
                    "latestImageUpdateTime": None,
                    "successProducts": 0,
                    "failedProducts": 0,
                })
                total_images = int(summary.get("total_images") or 0)
                user_projection_complete = bool(summary.get("projection_complete"))
                success_images = (
                    int(summary.get("success_images") or 0)
                    if user_projection_complete
                    else int(record.get("successImages") or 0)
                )
                failed_images = (
                    int(summary.get("failed_images") or 0)
                    if user_projection_complete
                    else int(record.get("failedImages") or 0)
                )
                total_products = int(summary.get("image_search_products") or 0)
                indexed_products = int(record.get("imageSearchProducts") or 0)
                success_products = (
                    int(summary.get("success_products") or 0)
                    if user_projection_complete
                    else int(record.get("successProducts") or 0)
                )
                indexed_pending_products = int(record.get("pendingProducts") or 0)
                failed_products = (
                    int(summary.get("failed_products") or 0)
                    if user_projection_complete
                    else int(record.get("failedProducts") or 0)
                )
                record.update({
                    "totalImages": total_images,
                    "successImages": success_images,
                    "pendingImages": (
                        int(summary.get("pending_images") or 0)
                        if user_projection_complete
                        else max(0, total_images - success_images - failed_images)
                    ),
                    "failedImages": failed_images,
                    "imageSearchProducts": total_products,
                    # Pending and failed product sets can overlap when different
                    # images of one product have different states. Preserve the
                    # exact indexed pending cardinality and add source products
                    # that have not been projected into search_stat yet.
                    "successProducts": success_products,
                    "pendingProducts": (
                        int(summary.get("pending_products") or 0)
                        if user_projection_complete
                        else indexed_pending_products + max(
                            0, total_products - indexed_products
                        )
                    ),
                    "failedProducts": failed_products,
                    "normalImages": self._summary_source_value(summary, record, "normal_images", "normalImages", total_images),
                    "moveImages": self._summary_source_value(summary, record, "move_images", "moveImages", total_images),
                    "oneClickTransferImages": self._summary_source_value(summary, record, "one_click_transfer_images", "oneClickTransferImages", total_images),
                    "batchTransferImages": self._summary_source_value(summary, record, "batch_transfer_images", "batchTransferImages", total_images),
                    "autoTransferImages": self._summary_source_value(summary, record, "auto_transfer_images", "autoTransferImages", total_images),
                    "manualPublishImages": self._summary_source_value(summary, record, "manual_publish_images", "manualPublishImages", total_images),
                    "reconcileComplete": True,
                    "projectionComplete": user_projection_complete,
                })
                record["completed"] = (
                    int(record["pendingImages"]) == 0 and failed_images == 0
                )
                merged_records.append(record)
        else:
            merged_records = list(association_records.values())

        # 窗口模式下 total 取 ES 的 total_users 基数聚合（精确总数）；
        # 全量扫描模式下沿用"len(匹配记录)"的旧口径，两者在无 status 过滤时等价。
        window_total = (
            int(total_users_value or 0) if window_buckets is not None else None
        )
        return self._filter_and_page_user_records(
            merged_records, status, safe_page, safe_size, total_override=window_total
        )

    def _filter_and_page_user_records(
        self,
        records: List[Dict[str, Any]],
        status: Optional[str],
        page: int,
        size: int,
        total_override: Optional[int] = None,
    ) -> Dict[str, Any]:
        normalized_status = (status or "").strip().lower()
        matching_records: List[Dict[str, Any]] = []
        for record in records:
            pending = int(record.get("pendingImages") or 0)
            failed = int(record.get("failedImages") or 0)
            if normalized_status == "failed" and failed == 0:
                continue
            if normalized_status in ("pending", "unfinished") and pending == 0:
                continue
            if normalized_status == "completed" and (pending > 0 or failed > 0):
                continue
            matching_records.append(record)
        # total_override：窗口模式下用 ES 精确基数（total_users），否则按匹配记录数
        total = int(total_override) if total_override is not None else len(matching_records)
        offset = (page - 1) * size
        page_records = matching_records[offset:offset + size]
        return self._page(page_records, total, page, size, True)

    # ------------------------------------------------------------------
    # /stats/users —— 用户维度同步统计的"扫描窗口"参数（2026-10-31 新增）
    # ------------------------------------------------------------------

    # composite 单次请求桶数（ES 侧上限 10000）。窗口模式下会进一步收紧到"还差多少桶"。
    USER_STATS_COMPOSITE_PAGE_SIZE = 500
    # 窗口下限：即使请求第 1 页只取 20 条，也至少物化 20 个桶（避免 size 被请求方传成 0/1 时退化）。
    USER_STATS_WINDOW_MIN_BUCKETS = 20
    # 窗口上限：请求的 page*size 超过本值时**不再**走窗口模式（回退全量扫描），
    # 以保证深翻页的分页与总数仍然正确。2000 意味着"前 100 页（20/页）"都能享受窗口提速。
    USER_STATS_WINDOW_MAX_BUCKETS = 2000

    # ------------------------------------------------------------------
    # /stats/products —— 小程序「我的商品 · 向量同步状态」列表(需求：查询走 ES)
    # ------------------------------------------------------------------

    # 单次请求「物化」多少个商品做精确聚合。为什么是窗口而不是全量扫描：
    # 在 2058 万行的 search_stat_test_v1 上实测（单分片、composite size=1000、
    # 带下面这套子聚合），每桶成本约 1.3~2.2ms；对一个 58.5 万商品的账号做
    # 「全量 composite 扫描再在 Python 里过滤」需要 10 分钟以上（实测单页
    # 1000 桶 1257~2170ms，全量需 585 次请求），这正是原来 42 秒 → 524 的
    # 同一个坑，只是从 MySQL 搬到了 ES。因此这里把聚合范围收敛到「当前页窗口」，
    # 成本 O(窗口) 而不是 O(账号商品数)：实测 10 个商品 id 的完整子聚合约 78ms。
    PRODUCT_WINDOW_MIN = 20
    # 无状态过滤时最多物化的商品数（够 page*size 用即可）。
    PRODUCT_WINDOW_MAX = 200
    # 有状态过滤时必须先物化再去 Python 里按商品级口径过滤，
    # 所以窗口要放大，命中太少会看起来「空页错位」。
    PRODUCT_WINDOW_STATUS_MAX = 500
    # composite 单页桶数上限（ES 侧上限 10000）。窗口 ≤ 500 时一次请求足够。
    PRODUCT_COMPOSITE_MAX_SIZE = 1000

    def image_search_product_stats(
        self,
        user_id: int,
        page: int = 1,
        size: int = 10,
        status: Optional[str] = None,
        keyword: Optional[str] = None,
    ) -> Dict[str, Any]:
        """某个卖家的商品维度向量同步统计（**聚合全部来自 ES/search_stat**）。

        <h3>为什么要「商品索引取窗口 + search_stat 聚合窗口」两段式</h3>
        <p>search_stat 只存图片级关联行（实测 mapping 里没有 product_name），
        商品维度的计数必须靠 {@code product_id} 复合聚合算出来。全量聚合的
        每桶成本随账号商品数线性增长（见 PRODUCT_WINDOW_MAX 上方实测注释），
        百万级商品账号不可用，所以：</p>
        <ol>
          <li><b>骨架</b>：两段并集，都是为了复刻旧 SQL 的
              {@code ORDER BY COALESCE(a.last_sync_time, p.create_time) DESC}：
              <ul>
                <li>(B) search_stat 里「最近有同步活动」的商品：按 {@code sync_time}
                    倒序（缺失排最后）的文档流取前 N 条命中，抽 distinct
                    {@code product_id}（有界 top-K，实测 105~364ms）；</li>
                <li>(A) 商品索引（{@code settings.shop_product_alias}，线上为
                    {@code products}）里按 {@code createUserId + deleted} 取当前卖家
                    按 {@code createTime} 倒序的前 N 个 id，用
                    {@code track_total_hits} 拿精确 total。这段负责 total、
                    名称关键字、以及还没进 search_stat 的新商品（无图/未同步）。</li>
              </ul></li>
          <li><b>计数</b>：search_stat 上以 {@code owner_user_id} 过滤 +
              {@code terms.product_id} 收敛到窗口内的 id，再做 {@code product_id}
              复合聚合（{@code sync_status} 子聚合 + {@code max(sync_time)} 等）。</li>
        </ol>
        <p>只取 (A) 会出问题：实测 525 号账号最新创建的商品全部 imageTotal=0，
        列表头部会是一片「未同步（无图片）」，与旧实现的行为不符，所以必须有 (B)。</p>

        <h3>字段口径（实测 mapping 修正，务必按此理解）</h3>
        <ul>
          <li>{@code last_fail_time} <b>在本索引里不存在</b>（实测 mapping 无该字段，
              {@code max} 只会返回 null，排序还会 400）。因此 {@code lastFailTime}
              取「{@code sync_status=2} 的行的 {@code max(last_attempt_time)}」，
              即最近一次失败尝试时间。</li>
          <li>{@code error_message} 是 {@code keyword, index:false, doc_values:false}，
              <b>不能做 terms 聚合</b>；失败原因用 {@code top_hits} 读 _source 取最近一条。</li>
          <li>{@code syncingCount} 是<b>估算值</b>：ES 没有「任务已认领/处理中」这个状态，
              这里用「{@code last_attempt_time} 存在且 {@code sync_time} 不存在」的图片数
              近似（纯 doc-values exists 查询，不用 painless，避免大账号脚本查询）。
              响应里的 {@code syncingCountDefinition} 会原样回给调用方。</li>
          <li>{@code status} 过滤是<b>商品级</b>口径（与 Java 侧 productStateOf 一致）：
              无图→未同步；有失败图→失败；全部成功→成功；有成功图或处理中图→同步中；
              其余→待同步。</li>
        </ul>

        <h3>分页语义</h3>
        <p>{@code total}/{@code page}/{@code size} 都是「过滤后」的集合：先按商品级
        口径过滤，再切片，不会出现空页错位。带 {@code status} 且账号商品数超过窗口时
        窗口截断，此时 {@code totalExact=false}、{@code windowCapped=true}，
        {@code total} 是「窗口内命中数」而不是全账号命中数——如实标注，不假装精确。</p>
        """
        if user_id is None:
            raise ValueError("userId is required")
        owner_user_id = int(user_id)
        if owner_user_id <= 0:
            raise ValueError("userId must be a positive integer")
        safe_page, safe_size = self._safe_page_size(page, size)
        normalized_status = self._normalize_product_status(status)

        window = self._product_window_size(safe_page, safe_size, normalized_status)
        catalog = self._catalog_product_window(owner_user_id, window, keyword)
        catalog_total = int(catalog.get("total") or 0)
        window_ids = list(catalog.get("ids") or [])
        window_capped = catalog_total > len(window_ids)

        diagnostics: Dict[str, Any] = {
            "statsSource": "search_stat",
            "statsMode": "es_catalog_window+search_stat_composite",
            "ownerUserId": owner_user_id,
            "status": normalized_status or "all",
            "keyword": keyword if keyword else None,
            "catalogAlias": self._shop_product_alias,
            "catalogTotal": catalog_total,
            "catalogTotalExact": bool(catalog.get("totalExact")),
            "windowCapped": window_capped,
            # 商品名 keyword 靠商品索引的 name 字段解析（search_stat 没有商品名）；
            # 纯数字关键字同时按商品 ID 与文本字段匹配（见 _catalog_product_window）。
            "keywordResolvedBy": (
                "product_id+shop_product_catalog"
                if (keyword or "").strip() and str(keyword).strip().isdigit()
                else ("shop_product_catalog" if (keyword or "").strip() else None)
            ),
            "syncingCountDefinition": (
                "images with last_attempt_time present and sync_time missing; "
                "Elasticsearch has no claim/processing state, so this is an estimate"
            ),
            "lastFailTimeDefinition": (
                "max(last_attempt_time) over sync_status=2 rows; "
                "the index has no last_fail_time field"
            ),
            "orderDefinition": (
                "window = recent-sync docs (search_stat, sync_time desc) UNION "
                "newest seller products (product catalog, createTime desc), "
                "both capped; records inside the window are sorted by "
                "COALESCE(lastSyncTime, createTime) desc, productId desc"
            ),
        }

        if not window_ids:
            # 商品索引里没有该卖家的商品（或名称关键字无命中）。
            # 这**不是**「统计降级」，调用方（Java）会拿自己的商品总数交叉校验，
            # 真实存在商品却走到这里说明商品索引不可用，由调用方如实报错。
            result = self._page([], 0, safe_page, safe_size, True)
            result.update(diagnostics)
            result["orderExact"] = True
            return result

        # 窗口 = 两段并集（都是为了复刻旧 MySQL 的
        # ORDER BY COALESCE(a.last_sync_time, p.create_time) DESC, p.id DESC）：
        #   B) search_stat 里「最近有同步活动」的商品（按 sync_time 倒序的文档流取
        #      distinct product_id）——这是列表头部；
        #   A) 商品索引里「最新创建」的商品（createTime 倒序）——给 total、
        #      名称关键字过滤、以及还没进 search_stat 的新商品（无图/未同步）兜底。
        # 只取 A 会出问题：实测 525 号账号最新创建的商品全部 imageTotal=0，
        # 列表头部会是一片「未同步（无图片）」。只取 B 会漏掉没图商品。
        # 带 keyword 时不能用 B：那样会把关键字之外的「最近同步商品」也带进结果
        # （实测 keyword=7976897 时混进了同账号另外两个商品），关键字语义必须收在
        # 商品索引这一段里。
        keyword_present = bool((keyword or "").strip())
        doc_ids: List[int] = []
        if not keyword_present:
            doc_ids = self._recent_doc_product_ids(
                owner_user_id,
                normalized_status,
                window,
                self._product_doc_scan_size(window, normalized_status),
            )
        ordered_ids: List[int] = []
        for product_id in doc_ids + window_ids:
            if product_id not in ordered_ids:
                ordered_ids.append(product_id)
        ordered_ids = ordered_ids[:window]

        created_times = dict(catalog.get("createdTimes") or {})
        missing_created = [pid for pid in ordered_ids if pid not in created_times]
        if missing_created:
            created_times.update(self._catalog_created_times(missing_created))
        if not created_times:
            # 商品索引给了 id、再按 id 批量查却一行都取不到：说明商品索引/mapping 有问题。
            # 这时**必须报错**（API 层转 503），不能返回空列表让前端显示"没有商品"。
            raise RuntimeError(
                "shop_product index returned product ids but no documents for them; "
                "refusing to answer with an empty list"
            )

        records = self._product_records_for_ids(owner_user_id, ordered_ids)
        # 记录有多少商品在「商品索引」里查不到（索引落后/未同步）。
        # 这个数字只用于诊断字段，不再参与任何过滤决定（见下方 2026-11-02 说明）。
        catalog_missing = 0
        for record in records:
            product_id = int(record["productId"])
            if product_id in created_times:
                # 索引里有：直接用索引的 createTime 作为「没有同步时间」时的排序兜底键。
                record["createTime"] = created_times[product_id]
            else:
                # 索引里没有：createTime 留空。排序函数 _product_sort_key 对
                # createTime/lastSyncTime 都为空的记录有兜底（按 productId 兜底），
                # 不会抛异常；商品名/封面等展示字段由 Java 侧从 MySQL 回填。
                record["createTime"] = None
                catalog_missing += 1
        # 【2026-11-02 修复：小程序「同步状态」页 6 个标签全部显示「暂无同步记录」】
        # 这里原来还有一段（本次删除）：
        #   records = [r for r in records if int(r["productId"]) in created_times]
        # 即把「商品索引 products 里查不到该 id」直接等同于「商品已删除」并丢弃。
        # 该假设在小程序端造成了整页假空：实测本机 1054 号卖家 MySQL 有 136 件
        # 未删除商品、search_stat 有 334 条同步记录，但 products 索引只有 5 条测试
        # 文档，于是窗口内物化出来的 20 个商品全部被这条过滤丢光，
        # /stats/products 返回 records=[]，前端 6 个状态标签统一显示「暂无同步记录」，
        # 而同一页的汇总（走 /stats/users）却显示 136 件商品。
        #
        # 现在的口径（谁负责判定「商品是否存在/是否属于该卖家」）：
        #   * 商品索引只是「名称 / 创建时间 / 关键字 / 排序兜底」的补充来源，
        #     **不是**商品是否存在的事实来源；
        #   * 真正的归属与删除判定在 Java 侧：UserVectorSyncStatusServiceImpl
        #     用 sys_product（create_user_id = 当前登录用户 AND deleted = 0）
        #     做有界回填，索引里查不到但已被删除的商品会在那一层被自然过滤掉；
        #   * 因此这里不做任何基于「索引是否存在该 id」的丢弃，
        #     避免「商品索引落后」被误判成「没有商品」。search_stat 里命中过的
        #     product_id 一定有同步记录，属于要展示的候选。

        matching = [
            record for record in records
            if self._product_matches_status(record, normalized_status)
        ]
        matching.sort(key=self._product_sort_key, reverse=True)

        if normalized_status:
            total = len(matching)
            total_exact = not window_capped
        else:
            # 【2026-11-02 修复】无 status 过滤时 total 原来直接取商品索引的
            # catalogTotal。索引落后时它会明显小于真实可展示的商品数
            #（实测 catalogTotal=5，而窗口内实际命中 20 个），前端按
            # hasMore = items.length < total 判断，会误显示「没有更多了」。
            # 取两者较大值：索引完整时（catalog_missing=0）max() 的结果就是
            # catalogTotal，口径与旧行为完全一致；索引不全时至少覆盖本次
            # 真正物化出来的商品，分页不会被 total 提前截断。
            total = max(catalog_total, len(matching))
            # 索引没覆盖全时 total 一定不是精确值，如实标注（调用方/前端据此
            # 不承诺「精确总数」）。
            total_exact = bool(catalog.get("totalExact")) and catalog_missing == 0
        offset = (safe_page - 1) * safe_size
        page_records = matching[offset:offset + safe_size]

        result = self._page(page_records, total, safe_page, safe_size, total_exact)
        result.update(diagnostics)
        result["windowProducts"] = len(ordered_ids)
        result["docScanDocs"] = (
            0 if keyword_present else self._product_doc_scan_size(window, normalized_status)
        )
        result["windowCapped"] = window_capped
        # 诊断字段：有多少商品是「search_stat 有同步记录、商品索引里没有」。
        # >0 说明商品索引落后于 search_stat（本页仍按真实同步记录展示，
        # 不再像修复前那样把这些商品当成已删除丢掉），便于运维排查索引同步。
        result["catalogMissingProducts"] = catalog_missing
        result["catalogIncomplete"] = catalog_missing > 0
        # orderExact 只在「窗口覆盖了全部商品」时为真：窗口内严格按
        # COALESCE(lastSyncTime, createTime) 排序，但窗口本身是两段截断的结果，
        # 跨窗口不保证全局序。
        result["orderExact"] = not window_capped
        return result

    def _product_window_size(self, page: int, size: int, status: Optional[str]) -> int:
        need = max(1, page) * max(1, size)
        if status:
            return max(self.PRODUCT_WINDOW_MIN, min(need * 5, self.PRODUCT_WINDOW_STATUS_MAX))
        return max(self.PRODUCT_WINDOW_MIN, min(need, self.PRODUCT_WINDOW_MAX))

    @staticmethod
    def _product_doc_scan_size(window: int, status: Optional[str]) -> int:
        """文档流探测要取多少条命中。

        实测（2058 万行索引、58.5 万商品账号）取 2000 条约 600~900ms，
        distinct 商品数约 200~280；取 250 条约 110~250ms、distinct 约 23~32。
        带状态过滤时要先物化才能按商品级口径筛，所以放宽到 2000 条；
        不带过滤时列表头部只需要一页的商品。
        """
        if status:
            return min(2000, max(250, window * 8))
        return min(400, max(50, window * 5))

    def _recent_doc_product_ids(
        self,
        owner_user_id: int,
        status: Optional[str],
        limit_ids: int,
        scan_docs: int,
    ) -> List[int]:
        """按「最近同步活动」顺序取商品 id（search_stat 文档流，有界）。

        用文档流而不是复合聚合的原因：文档流是 top-K 堆 + doc values，
        实测取 50 条只要 105~364ms（58.5 万商品的账号也一样），而复合聚合
        必须把全部商品桶算完才敢排序，成本 O(账号商品数)。
        """
        if status == "NOT_SYNCED":
            # 「没有图片」的商品在 search_stat 里一行都没有，只能靠商品索引发现。
            return []
        filters: List[Dict[str, Any]] = [{"term": {"owner_user_id": int(owner_user_id)}}]
        sort: List[Dict[str, Any]] = [
            {"sync_time": {"order": "desc", "missing": "_last"}},
            {"index_id": {"order": "desc"}},
        ]
        if status == "FAILED":
            filters.append({"term": {"sync_status": 2}})
            sort = [
                {"last_attempt_time": {"order": "desc", "missing": "_last"}},
                {"index_id": {"order": "desc"}},
            ]
        elif status == "PENDING":
            # pending 行没有 sync_time，按 index_id 倒序（自增唯一键 + 有 doc values，
            # 插入即最新），与 image_search_image_items 的排序口径一致。
            filters.append({"term": {"sync_status": 0}})
            sort = [{"index_id": {"order": "desc"}}]
        elif status in ("SUCCESS", "SYNCING"):
            filters.append({"term": {"sync_status": 1}})
        response = self._search(self._search_stat_alias, {
            "size": max(1, int(scan_docs)),
            "track_total_hits": False,
            # 只要 product_id，避免把大 _source 拉回来（关联行 _source 不小）。
            "_source": ["product_id"],
            "sort": sort,
            "query": self._bool_filter(filters),
        })
        result: List[int] = []
        for hit in response.get("hits", {}).get("hits", []):
            product_id = self._as_int((hit.get("_source") or {}).get("product_id"))
            if product_id is None or product_id <= 0:
                continue
            if product_id not in result:
                result.append(product_id)
            if len(result) >= limit_ids:
                break
        return result

    def _catalog_created_times(self, product_ids: Iterable[Any]) -> Dict[int, Optional[str]]:
        """商品索引里按 id 批量取 createTime（排序键需要，且是有界 id 集合）。"""
        ids = sorted({int(value) for value in product_ids if value is not None})
        if not ids:
            return {}
        response = self._search(self._shop_product_alias, {
            "size": len(ids),
            "track_total_hits": False,
            "_source": ["id", "product_id", "productId", "createTime"],
            # 同一个商品索引在不同部署里被 id/product_id/productId 三种拼法引用过，
            # 这里跟 _load_product_details 一样三种都试。
            "query": {
                "bool": {
                    "should": [{"terms": {field: ids}} for field in ("id", "product_id", "productId")],
                    "minimum_should_match": 1,
                }
            },
        })
        result: Dict[int, Optional[str]] = {}
        for hit in response.get("hits", {}).get("hits", []):
            source = hit.get("_source", {}) or {}
            product_id = self._as_int(
                source.get("id", source.get("product_id", source.get("productId")))
            )
            if product_id is not None:
                result[product_id] = source.get("createTime")
        return result

    def _catalog_product_window(
        self,
        owner_user_id: int,
        window: int,
        keyword: Optional[str],
    ) -> Dict[str, Any]:
        """商品索引里取当前卖家的前 ``window`` 个商品 id（createTime 倒序）+ 精确 total。"""
        filters: List[Dict[str, Any]] = [
            {"term": {"createUserId": owner_user_id}},
            {"term": {"deleted": 0}},
        ]
        normalized_keyword = (keyword or "").strip()
        numeric_keyword = self._as_int(normalized_keyword) if normalized_keyword else None
        if normalized_keyword:
            # 关键字语义（2026-09-23 修正，甲方：搜图统计里搜不出内容）：
            # 旧实现遇到「纯数字」关键字只加 `term: id`，即把关键字**只**当商品 ID。
            # 但鞋服货号/条码常常就是一串数字，商品名本身也叫 "123456"，
            # 实测 keyword=123456（owner 1054 名下确实有两个商品名就是 123456）
            # 在旧查询里 hits.total=0 —— 甲方看到的就是「搜不出内容」。
            # 现在改成 should 并集：数字关键字既试商品 ID，也试名称/条码匹配。
            # 非数字关键字走同一套文本字段，口径与小程序端「ES同步统计」
            # 原来的 MySQL LIKE 一致（name/description/barcode/product_code）。
            should: List[Dict[str, Any]] = []
            if numeric_keyword is not None:
                # 与 /stats/images 的精确匹配口径保持一致：数字优先当商品 ID。
                should.append({"term": {"id": numeric_keyword}})
            for field in ("name", "description", "barcode", "productCode"):
                should.append(
                    {"match": {field: {"query": normalized_keyword, "operator": "or"}}}
                )
            filters.append({"bool": {"should": should, "minimum_should_match": 1}})

        response = self._search(self._shop_product_alias, {
            "size": max(1, int(window)),
            "from": 0,
            "track_total_hits": True,
            "_source": ["id", "product_id", "productId", "name", "status", "deleted", "createTime"],
            "query": {"bool": {"filter": filters}},
            # unmapped_type 让缺字段的部署不会直接 400（缺失时退化为按 id 倒序）。
            "sort": [
                {"createTime": {"order": "desc", "unmapped_type": "date"}},
                {"id": {"order": "desc", "unmapped_type": "long"}},
            ],
        })
        total_payload = response.get("hits", {}).get("total", 0)
        relation = total_payload.get("relation") if isinstance(total_payload, dict) else "eq"
        ids: List[int] = []
        created_times: Dict[int, Optional[str]] = {}
        for hit in response.get("hits", {}).get("hits", []):
            source = hit.get("_source", {}) or {}
            product_id = self._as_int(
                source.get("id", source.get("product_id", source.get("productId")))
            )
            if product_id is not None and product_id > 0:
                ids.append(product_id)
                created_times[product_id] = source.get("createTime")
        return {
            "ids": ids,
            "createdTimes": created_times,
            "total": self._total_hits(response),
            "totalExact": relation == "eq",
        }

    def _product_records_for_ids(
        self,
        owner_user_id: int,
        product_ids: Iterable[Any],
    ) -> List[Dict[str, Any]]:
        """对给定商品 id 集合做 search_stat 复合聚合，返回每个商品的精确计数。"""
        ids = sorted({int(value) for value in product_ids if value is not None})
        if not ids:
            return []
        buckets: List[Dict[str, Any]] = []
        after: Optional[Dict[str, Any]] = None
        seen_after_keys: set[Tuple[Tuple[str, Any], ...]] = set()
        while True:
            composite: Dict[str, Any] = {
                "size": min(self.PRODUCT_COMPOSITE_MAX_SIZE, max(1, len(ids))),
                "sources": [{"pid": {"terms": {"field": "product_id"}}}],
            }
            if after:
                composite["after"] = after
            request = {
                "size": 0,
                # 只需要聚合结果，不需要命中总数，省掉一次全量计数。
                "track_total_hits": False,
                "query": self._bool_filter([
                    {"term": {"owner_user_id": int(owner_user_id)}},
                    {"terms": {"product_id": ids}},
                ]),
                "aggs": {
                    "products": {
                        "composite": composite,
                        "aggs": self._product_bucket_aggs(),
                    }
                },
            }
            response = self._search(self._search_stat_alias, request)
            page_agg = response.get("aggregations", {}).get("products", {})
            buckets.extend(page_agg.get("buckets", []))
            after = page_agg.get("after_key")
            if not after:
                break
            marker = tuple(sorted(after.items()))
            if marker in seen_after_keys:
                raise RuntimeError("Elasticsearch composite aggregation did not advance")
            seen_after_keys.add(marker)

        records = [self._product_record_from_bucket(bucket) for bucket in buckets]
        # 商品索引里有、search_stat 里一行都没有的商品（没有图片）补成空记录，
        # 这样前端仍能看到「未同步（无图片）」，而不是从列表里凭空消失。
        seen_ids = {int(record["productId"]) for record in records}
        for product_id in ids:
            if product_id not in seen_ids:
                records.append({
                    "productId": product_id,
                    "imageTotal": 0,
                    "syncedCount": 0,
                    "pendingCount": 0,
                    "failedCount": 0,
                    "syncingCount": 0,
                    "lastSyncTime": None,
                    "lastAttemptTime": None,
                    "lastFailTime": None,
                    "lastErrorMessage": None,
                    "lastErrorType": None,
                    "syncStatus": "NOT_SYNCED",
                })
        return records

    @staticmethod
    def _product_bucket_aggs() -> Dict[str, Any]:
        """单个商品桶的子聚合（字段名全部按实测 mapping 选取）。"""
        return {
            "success": {"filter": {"term": {"sync_status": 1}}},
            "pending": {"filter": {"term": {"sync_status": 0}}},
            "failed": {"filter": {"term": {"sync_status": 2}}},
            # syncingCount 估算：尝试过（last_attempt_time 有值）但还没成功时间。
            "syncing": {
                "filter": {
                    "bool": {
                        "filter": [{"exists": {"field": "last_attempt_time"}}],
                        "must_not": [{"exists": {"field": "sync_time"}}],
                    }
                }
            },
            "last_sync": {"max": {"field": "sync_time"}},
            "last_attempt": {"max": {"field": "last_attempt_time"}},
            "recent_failure": {
                "filter": {"term": {"sync_status": 2}},
                "aggs": {
                    "last_fail": {"max": {"field": "last_attempt_time"}},
                    "hit": {
                        "top_hits": {
                            "size": 1,
                            "_source": ["error_message", "error_type", "last_attempt_time"],
                            "sort": [
                                {
                                    "last_attempt_time": {
                                        "order": "desc",
                                        "missing": "_last",
                                    }
                                }
                            ],
                        }
                    },
                },
            },
        }

    @classmethod
    def _product_record_from_bucket(cls, bucket: Dict[str, Any]) -> Dict[str, Any]:
        hits = (
            bucket.get("recent_failure", {})
            .get("hit", {})
            .get("hits", {})
            .get("hits", [])
        )
        failure_source = (hits[0].get("_source") or {}) if hits else {}
        image_total = int(bucket.get("doc_count") or 0)
        success = int(bucket.get("success", {}).get("doc_count") or 0)
        failed = int(bucket.get("failed", {}).get("doc_count") or 0)
        pending = int(bucket.get("pending", {}).get("doc_count") or 0)
        syncing = int(bucket.get("syncing", {}).get("doc_count") or 0)
        return {
            "productId": int(bucket.get("key", {}).get("pid")),
            "imageTotal": image_total,
            "syncedCount": success,
            "pendingCount": pending,
            "failedCount": failed,
            "syncingCount": syncing,
            "lastSyncTime": bucket.get("last_sync", {}).get("value_as_string"),
            "lastAttemptTime": bucket.get("last_attempt", {}).get("value_as_string"),
            "lastFailTime": bucket.get("recent_failure", {})
            .get("last_fail", {})
            .get("value_as_string"),
            "lastErrorMessage": failure_source.get("error_message"),
            "lastErrorType": failure_source.get("error_type"),
            # 商品级状态：口径与 Java 侧 productStateOf 完全一致。
            "syncStatus": cls._product_state(image_total, success, failed, syncing),
        }

    @staticmethod
    def _product_state(image_total: int, success: int, failed: int, syncing: int) -> str:
        if image_total <= 0:
            return "NOT_SYNCED"
        if failed > 0:
            return "FAILED"
        if success == image_total:
            return "SUCCESS"
        if syncing > 0 or success > 0:
            return "SYNCING"
        return "PENDING"

    # 传入的 status 既接受小程序/Java 的编码（NOT_SYNCED/PENDING/SYNCING/SUCCESS/FAILED），
    # 也接受 Python 侧习惯的小写词。刻意不接受 "unfinished"/"completed" 这类
    # 含义不唯一的词：与其猜，不如抛错，避免静默换了口径。
    PRODUCT_STATUS_ALIASES = {
        "": None,
        "all": None,
        "not_synced": "NOT_SYNCED",
        "notsynced": "NOT_SYNCED",
        "未同步": "NOT_SYNCED",
        "pending": "PENDING",
        "待同步": "PENDING",
        "syncing": "SYNCING",
        "同步中": "SYNCING",
        "success": "SUCCESS",
        "synced": "SUCCESS",
        "成功": "SUCCESS",
        "failed": "FAILED",
        "失败": "FAILED",
    }

    @classmethod
    def _normalize_product_status(cls, status: Optional[str]) -> Optional[str]:
        if status is None:
            return None
        key = str(status).strip().lower()
        if key in cls.PRODUCT_STATUS_ALIASES:
            return cls.PRODUCT_STATUS_ALIASES[key]
        raise ValueError(f"unsupported product sync status: {status}")

    @classmethod
    def _product_matches_status(
        cls, record: Dict[str, Any], normalized_status: Optional[str]
    ) -> bool:
        if not normalized_status:
            return True
        return record.get("syncStatus") == normalized_status

    @classmethod
    def _product_sort_key(cls, record: Dict[str, Any]) -> Tuple[int, float, int]:
        """默认排序：复刻旧 MySQL 的 ``COALESCE(last_sync_time, create_time) DESC``。

        原来那条慢 SQL 的 ORDER BY 就是
        ``COALESCE(a.last_sync_time, p.create_time) DESC, p.id DESC``，
        这里保持同一口径：有同步时间的按同步时间，没有的按商品创建时间。
        用解析后的 epoch 秒而不是 ISO 字符串比较：不同索引的
        ``value_as_string`` 精度可能不同（有的带毫秒、有的不带），字符串比较
        在跨精度时会把时间排错。

        <b>2026-09-23 修正（甲方：搜图统计列表「图片全是未同步」）</b>：
        ``lastSyncTime`` 来自 search_stat（UTC），``createTime`` 来自商品索引
        （东八区墙上时间）。旧实现把两者都当 UTC，导致未同步商品被抬高 8 小时，
        于是每一页头部都是刚创建、还没同步的商品。现在 ``createTime`` 按
        :attr:`CATALOG_TZ` 对齐后再比较，排序才真正等于上面那句 COALESCE：
        刚同步完成的商品排在前面，久未同步的商品沉到后面。
        """
        moment = cls._parse_datetime(record.get("lastSyncTime"))
        if moment is None:
            moment = cls._parse_datetime(
                record.get("createTime"), assume_tz=cls.CATALOG_TZ
            )
        product_id = int(record.get("productId") or 0)
        if moment is None:
            return (0, 0.0, product_id)
        return (1, moment.timestamp(), product_id)

    def image_search_image_items(
        self,
        page: int = 1,
        size: int = 20,
        user_id: Optional[int] = None,
        owner_user_ids: Optional[Iterable[int]] = None,
        status: Optional[str] = None,
        keyword: Optional[str] = None,
        transfer_source_type: Optional[str] = None,
        nickname: Optional[str] = None,
        date_type: str = "total",
        start_date: Optional[str] = None,
        end_date: Optional[str] = None,
        image_base_url: str = "",
        image_path_prefix: str = "/api/files/",
    ) -> Dict[str, Any]:
        safe_page, safe_size = self._safe_page_size(page, size)
        normalized_owner_user_ids = sorted({
            int(value) for value in (owner_user_ids or [])
        })
        if nickname and not normalized_owner_user_ids:
            # User display data is not duplicated into search_stat.
            return self._page([], 0, safe_page, safe_size, True)
        filters = self._base_filters(date_type, start_date, end_date)
        if user_id is not None:
            filters.append({"term": {"owner_user_id": int(user_id)}})
        if normalized_owner_user_ids:
            if user_id is not None and int(user_id) not in normalized_owner_user_ids:
                return self._page([], 0, safe_page, safe_size, True)
            filters.append({"terms": {"owner_user_id": normalized_owner_user_ids}})
        normalized_status = (status or "").strip().lower()
        if normalized_status == "pending":
            filters.append({"term": {"sync_status": 0}})
        elif normalized_status == "failed":
            filters.append({"term": {"sync_status": 2}})
        elif normalized_status in ("success", "synced"):
            filters.append({"term": {"sync_status": 1}})
        source_type = self.SOURCE_TYPE.get((transfer_source_type or "").strip().lower())
        if source_type is not None:
            filters.append({"term": {"source_type": source_type}})
        name_filter: Optional[Dict[str, Any]] = None
        if keyword:
            try:
                numeric = int(keyword.strip())
            except ValueError:
                numeric = None
            if numeric is None:
                name_filter = self._resolve_product_name_filter(keyword.strip())
                product_ids = name_filter["ids"]
                keyword_should: List[Dict[str, Any]] = [
                    {"match": {"original_name": keyword.strip()}}
                ]
                if product_ids:
                    keyword_should.append({"terms": {"product_id": product_ids}})
                filters.append({
                    "bool": {
                        "should": keyword_should,
                        "minimum_should_match": 1,
                    }
                })
            else:
                filters.append({
                    "bool": {
                        "should": [
                            {"term": {"index_id": numeric}},
                            {"term": {"product_id": numeric}},
                            {"term": {"doc_id": numeric}},
                        ],
                        "minimum_should_match": 1,
                    }
                })

        exact_total = self._image_items_summary_total(
            date_type=date_type,
            owner_user_id=user_id,
            normalized_status=normalized_status,
            source_type=source_type,
            has_keyword=bool(keyword),
            has_nickname=bool(nickname),
            has_owner_user_ids=bool(normalized_owner_user_ids),
        )

        search_after: Optional[List[Any]] = None
        response: Dict[str, Any] = {}
        hits: List[Dict[str, Any]] = []
        # 排序口径（2026-11-01 甲方确认修改）：商品图片明细默认按「更新时间」倒序。
        #
        # 为什么按 sync_time 倒序：
        # 「更新时间」列（前端 effectiveUpdateTime）的取值优先级是
        # sync_time -> index_update_time -> create_time；统计库里的文档都是同步成功的行，
        # 必然有 sync_time，因此按它倒序等于这一列严格递减，
        # 首行就是「全库最近一次成功入库」的时间。
        #
        # 为什么还要第二个排序键：
        # sync_time 会重复（同一批任务同一秒完成），单键排序用 search_after
        # 翻页会漏行/重行；index_id 唯一、数值型、有 doc values，
        # 作为第二键能保证翻页稳定。绝对不能按 Elasticsearch 的 _id 排
        # （_id 没有 doc values，会直接报错）。
        #
        # missing:_last 的作用：
        # 万一将来有文档没有 sync_time（例如失败/待同步文档被写进统计库），
        # 让它们排到最后，而不是让整条 sort 报错或被排到最前面。
        #
        # 为什么删掉原来的 source_type=1 置顶（should + _score desc）：
        # 置顶会把「搬家图片」永久钉在首屏；而搬家图源站
        # xcimg.szwego.com 自 2026-10-26 16:41:29 之后对本服务出口 IP 一律返回 HTTP 567，
        # 这批图再也同步不进来，于是页面首行「更新时间」被永久钉在那一天，
        # 看起来像「整条流水线停了」。改为纯时间倒序后，首行回到真实的最新成功时间。
        # 置顶与时间倒序互斥：如果以后还要「搬家图置顶」这个视图，
        # 请新增显式排序参数（例如 sort=move_first）来切换，不要改回默认排序。
        image_query: Dict[str, Any] = self._bool_filter(filters)
        image_sort: List[Dict[str, Any]] = [
            {"sync_time": {"order": "desc", "missing": "_last"}},
            {"index_id": {"order": "desc"}},
        ]
        for _ in range(safe_page):
            request: Dict[str, Any] = {
                "size": safe_size,
                # A completed summary already owns exact totals for the common
                # total-range filters. Avoid recounting tens of millions of
                # associations on every page request.
                "track_total_hits": exact_total is None,
                "query": image_query,
                # 排序键见上面的 image_sort：sync_time 倒序 + index_id 倒序。
                # 不能用 Elasticsearch 的 _id 排序（_id 没有 doc values，会报错）；
                # 也不再靠 _score 区分优先级（"搬家图置顶"规则已按甲方要求移除）。
                "sort": image_sort,
            }
            if search_after:
                request["search_after"] = search_after
            response = self._search(self._search_stat_alias, request)
            hits = response.get("hits", {}).get("hits", [])
            if not hits:
                break
            search_after = hits[-1].get("sort")
            if not search_after:
                break

        product_details = self._load_product_details(
            [hit.get("_source", {}).get("product_id") for hit in hits]
        )
        records: List[Dict[str, Any]] = []
        for hit in hits:
            source = hit.get("_source", {})
            source_type_value = int(source.get("source_type") or 0)
            transfer_key, transfer_text = self.SOURCE_TEXT.get(source_type_value, ("normal", "普通商品"))
            sync_value = int(source.get("sync_status") or 0)
            product_id = source.get("product_id")
            product_detail = product_details.get(int(product_id), {}) if product_id is not None else {}
            # search_stat never stores a product name, so it is resolved from the
            # shop product index above. When that index has no row for the
            # product (deleted, not yet projected, or id mapping mismatch) the
            # admin list used to render an empty 商品名 even though the
            # association carries the source document name. Fall back to
            # original_name; originalName keeps exposing the raw value.
            record = {
                "indexId": source.get("index_id"),
                "productId": product_id,
                "productName": product_detail.get("name") or source.get("original_name"),
                "productStatus": product_detail.get("status"),
                "productDeleted": product_detail.get("deleted"),
                "docId": source.get("doc_id"),
                "ownerUserId": source.get("owner_user_id"),
                "nickname": None,
                "username": None,
                "originalName": source.get("original_name"),
                "mimeType": source.get("mime_type"),
                "ext": source.get("ext"),
                "localKey": source.get("local_key"),
                "cosKey": source.get("cos_key"),
                "ossKey": source.get("oss_key"),
                "sourceType": source_type_value,
                "transferSourceType": transfer_key,
                "transferSourceText": transfer_text,
                "sourceUpdateTime": source.get("index_update_time") or source.get("create_time"),
                "syncTime": source.get("sync_time"),
                "effectiveUpdateTime": (
                    source.get("sync_time")
                    or source.get("index_update_time")
                    or source.get("create_time")
                ),
                "syncStatus": {1: "success", 2: "failed"}.get(sync_value, "pending"),
                "errorType": source.get("error_type"),
                "errorMessage": source.get("error_message"),
                "lastFailTime": source.get("last_attempt_time"),
            }
            record["imageUrl"] = self._build_image_url(record, image_base_url, image_path_prefix)
            records.append(record)
        total = exact_total if exact_total is not None else self._total_hits(response)
        page = self._page(records, total, safe_page, safe_size, True)
        # A product-name keyword can match more products than the association
        # filter accepts. The rows below are then a relevance-ordered prefix of
        # the name matches (Elasticsearch returns name hits by _score), which
        # management can render as "show the first N matches" instead of losing
        # the whole detail request. ``total`` stays the exact count of image rows
        # for the truncated product set; ``matchedTotal`` counts matched
        # products.
        page["truncated"] = bool(name_filter and name_filter["truncated"])
        page["matchedTotal"] = (
            int(name_filter["matchedTotal"]) if name_filter is not None else None
        )
        page["matchedTotalExact"] = (
            bool(name_filter["matchedTotalExact"]) if name_filter is not None else None
        )
        return page

    def resolve_products_by_embeddings(
        self,
        embedding_ids: Iterable[int],
        owner_user_ids: Optional[Iterable[int]] = None,
        product_status: Optional[int] = 1,
        roles: Optional[Iterable[int]] = None,
        source_types: Optional[Iterable[int]] = None,
        limit: int = 1000,
        image_base_url: str = "",
        image_path_prefix: str = "/api/files/",
        timing_recorder: Optional[Callable[[str, float], None]] = None,
    ) -> List[Dict[str, Any]]:
        """Resolve vector hits from search-owned ES projections.

        ``search_stat`` supplies only image/vector associations. Product
        availability is resolved from ``shop_product``/``products`` so search
        never copies or trusts a second full product record. ES failures are
        allowed to propagate; callers in ES mode must not fall back to MySQL.
        """
        safe_embedding_ids = sorted({int(value) for value in embedding_ids})
        if not safe_embedding_ids:
            return []

        safe_limit = max(1, min(int(limit), 10000))
        # The canonical Qdrant result already proves that the embedding is
        # complete. Documents outside the association family do not carry an
        # embedding_id, while product availability is revalidated against
        # shop_product below. Low-cardinality numeric filters such as
        # sync_status/doc_deleted are expensive on the large projection, so the
        # common path first resolves the small exact embedding set and validates
        # association-local state in memory. If that set exceeds safe_limit we
        # fall back to the original server-side filters, preserving completeness
        # for unusually popular/shared embeddings.
        filters: List[Dict[str, Any]] = [
            {"terms": {"embedding_id": safe_embedding_ids}},
            {"term": {"sync_status": 1}},
            {"term": {"doc_deleted": 0}},
        ]
        association_constraints: Dict[str, set[int]] = {}
        for field, values in (
            ("owner_user_id", owner_user_ids),
            ("role", roles),
            ("source_type", source_types),
        ):
            if values is not None:
                normalized = sorted({int(value) for value in values})
                if normalized:
                    filters.append({"terms": {field: normalized}})
                    association_constraints[field] = set(normalized)

        source_fields = [
            "embedding_id",
            "product_id",
            "doc_id",
            "owner_user_id",
            "role",
            "source_type",
            "sync_status",
            "doc_deleted",
            "local_key",
            "cos_key",
            "oss_key",
        ]
        association_started_at = monotonic()
        try:
            response = self._search(
                self._search_stat_alias,
                {
                    "size": safe_limit,
                    "track_total_hits": safe_limit + 1,
                    "_source": source_fields,
                    "query": {"terms": {"embedding_id": safe_embedding_ids}},
                },
            )
            fast_hits = response.get("hits", {}).get("hits", [])
            total_payload = response.get("hits", {}).get("total")
            if self._hit_set_is_complete(total_payload, len(fast_hits), safe_limit):
                sources = [
                    hit.get("_source", {})
                    for hit in fast_hits
                    if self._association_matches(
                        hit.get("_source", {}),
                        owner_user_ids=association_constraints.get("owner_user_id"),
                        roles=association_constraints.get("role"),
                        source_types=association_constraints.get("source_type"),
                    )
                ]
            else:
                response = self._search(
                    self._search_stat_alias,
                    {
                        "size": safe_limit,
                        "track_total_hits": False,
                        "_source": source_fields,
                        "query": {"bool": {"filter": filters}},
                    },
                )
                sources = [
                    hit.get("_source", {})
                    for hit in response.get("hits", {}).get("hits", [])
                ]
        finally:
            if timing_recorder is not None:
                timing_recorder(
                    "es_assoc",
                    (monotonic() - association_started_at) * 1000.0,
                )
        product_started_at = monotonic()
        try:
            product_details = self._load_product_details(
                source.get("product_id") for source in sources
            )
        finally:
            if timing_recorder is not None:
                timing_recorder(
                    "es_product",
                    (monotonic() - product_started_at) * 1000.0,
                )

        records: List[Dict[str, Any]] = []
        for source in sources:
            product_id = source.get("product_id")
            if product_id is None:
                continue
            detail = product_details.get(int(product_id))
            if not detail or self._is_deleted(detail.get("deleted")):
                continue
            if product_status is not None and self._as_int(detail.get("status")) != int(product_status):
                continue
            image_record = {
                "localKey": source.get("local_key"),
                "cosKey": source.get("cos_key"),
                "ossKey": source.get("oss_key"),
            }
            records.append(
                {
                    "embedding_id": source.get("embedding_id"),
                    "product_id": int(product_id),
                    "role": int(source.get("role") or 0),
                    "source_type": source.get("source_type"),
                    "doc_id": source.get("doc_id"),
                    "matched_doc_id": source.get("doc_id"),
                    "matched_image_url": self._build_image_url(
                        image_record,
                        image_base_url,
                        image_path_prefix,
                    ),
                }
            )
        return records

    @classmethod
    def _association_matches(
        cls,
        source: Dict[str, Any],
        owner_user_ids: Optional[Iterable[int]],
        roles: Optional[Iterable[int]],
        source_types: Optional[Iterable[int]],
    ) -> bool:
        if cls._as_int(source.get("sync_status")) != 1:
            return False
        if cls._as_int(source.get("doc_deleted")) != 0:
            return False
        for field, values in (
            ("owner_user_id", owner_user_ids),
            ("role", roles),
            ("source_type", source_types),
        ):
            if values is None:
                continue
            allowed = (
                values
                if isinstance(values, (set, frozenset))
                else {int(value) for value in values}
            )
            if allowed and cls._as_int(source.get(field)) not in allowed:
                return False
        return True

    @staticmethod
    def _hit_set_is_complete(total_payload: Any, hit_count: int, limit: int) -> bool:
        if isinstance(total_payload, dict):
            relation = str(total_payload.get("relation") or "eq")
            try:
                total = int(total_payload.get("value") or 0)
            except (TypeError, ValueError):
                return False
            return relation == "eq" and total <= limit and hit_count == total
        if isinstance(total_payload, int) and not isinstance(total_payload, bool):
            return total_payload <= limit and hit_count == total_payload
        return False

    def _load_product_details(self, product_ids: Iterable[Any]) -> Dict[int, Dict[str, Any]]:
        ids = sorted({int(value) for value in product_ids if value is not None})
        if not ids:
            return {}
        should = [
            {"terms": {field: ids}}
            for field in ("id", "product_id", "productId")
        ]
        response = self._search(self._shop_product_alias, {
            "size": len(ids),
            "track_total_hits": False,
            # The same index is already addressed through several spellings of the
            # id (id/product_id/productId), so the name is read the same way: the
            # management "商品名" column must not depend on one exact field name.
            "_source": [
                "id", "product_id", "productId",
                "name", "product_name", "productName",
                "status", "deleted",
            ],
            "query": {"bool": {"should": should, "minimum_should_match": 1}},
        })
        result: Dict[int, Dict[str, Any]] = {}
        for hit in response.get("hits", {}).get("hits", []):
            source = hit.get("_source", {})
            product_id = source.get("id", source.get("product_id", source.get("productId")))
            if product_id is not None:
                result[int(product_id)] = {
                    "name": self._first_text(source, "name", "product_name", "productName"),
                    "status": source.get("status"),
                    "deleted": source.get("deleted"),
                }
        return result

    @staticmethod
    def _first_text(source: Dict[str, Any], *fields: str) -> Optional[str]:
        """First non-empty string value among ``fields`` (product name aliases)."""
        for field in fields:
            value = source.get(field)
            if value is not None and str(value).strip() != "":
                return str(value)
        return None

    def _resolve_product_name_filter(self, keyword: str) -> Dict[str, Any]:
        """Resolve management detail keyword matches without touching MySQL.

        ``search_stat`` deliberately does not duplicate product names, so the
        name lookup belongs to ``shop_product`` and only its IDs are carried
        into the association query.

        The name match is deliberately lenient (``operator: or``): the index
        analyzer splits a Chinese product name into per-character tokens, so the
        previous ``and`` required *every* character of the keyword to occur in
        one product name. One extra or missing character - "白色上衣女" against a
        product called "白色上衣", or a keyword taken from a fuller catalog title
        - then matched zero products and the management list stayed empty. With
        ``or`` recall wins, and because Elasticsearch returns the hits ordered by
        ``_score`` the kept ID prefix is still the most relevant part of the
        match set.

        Overflow is reported (``truncated``/``matchedTotal``) instead of raising:
        a broad keyword used to turn the whole detail request into a 503, so
        management could not see anything at all.
        """
        limit = self.MAX_PRODUCT_NAME_FILTER_IDS
        response = self._search(self._shop_product_alias, {
            "size": limit,
            "track_total_hits": limit + 1,
            "_source": ["id", "product_id", "productId"],
            "query": {"match": {"name": {"query": keyword, "operator": "or"}}},
        })
        total_payload = response.get("hits", {}).get("total", 0)
        total = self._total_hits(response)
        relation = total_payload.get("relation") if isinstance(total_payload, dict) else "eq"
        # ``track_total_hits: limit + 1`` reports relation "gte" as soon as the
        # real match count exceeds the page, so gte means "at least limit + 1".
        truncated = relation != "eq" or total > limit

        product_ids = set()
        for hit in response.get("hits", {}).get("hits", []):
            source = hit.get("_source", {})
            product_id = source.get("id", source.get("product_id", source.get("productId")))
            if product_id is not None:
                product_ids.add(int(product_id))
        return {
            "ids": sorted(product_ids),
            "matchedTotal": total,
            "matchedTotalExact": not truncated,
            "truncated": truncated,
        }

    def _resolve_product_ids_by_name(self, keyword: str) -> List[int]:
        """Kept for callers that only need the resolved product ids."""
        return self._resolve_product_name_filter(keyword)["ids"]

    @staticmethod
    def _as_int(value: Any) -> Optional[int]:
        try:
            return int(value)
        except (TypeError, ValueError):
            return None

    @classmethod
    def _is_deleted(cls, value: Any) -> bool:
        if isinstance(value, bool):
            return value
        normalized = str(value or "0").strip().lower()
        return normalized not in {"", "0", "false", "no", "none"}

    def _search(self, alias: str, body: Dict[str, Any]) -> Dict[str, Any]:
        response = self._client.post(f"{self._base_url}/{self._safe_alias(alias)}/_search", json=body)
        response.raise_for_status()
        return response.json()

    def _global_reconcile_summary(self) -> Optional[Dict[str, Any]]:
        response = self._client.get(
            f"{self._base_url}/{self._search_stat_alias}/_doc/summary:global"
        )
        if response.status_code == 404:
            return None
        response.raise_for_status()
        payload = response.json()
        source = payload.get("_source") or {}
        if source.get("doc_kind") != "summary" or source.get("summary_scope") != "global":
            raise RuntimeError("search_stat global summary document has an invalid type")
        return source

    @staticmethod
    def _projection_summary_is_complete(summary: Optional[Dict[str, Any]]) -> bool:
        return bool(
            summary
            and summary.get("reconcile_complete")
            and summary.get("projection_complete")
        )

    @staticmethod
    def _summary_source_counts_complete(
        summary: Optional[Dict[str, Any]], total_images: int
    ) -> bool:
        if not summary or "manual_publish_images" not in summary:
            return False
        keys = (
            "normal_images",
            "move_images",
            "one_click_transfer_images",
            "batch_transfer_images",
            "auto_transfer_images",
            "manual_publish_images",
        )
        return sum(int(summary.get(key) or 0) for key in keys) == int(total_images)

    @classmethod
    def _summary_source_value(
        cls,
        summary: Dict[str, Any],
        fallback: Dict[str, Any],
        summary_key: str,
        fallback_key: str,
        total_images: int,
    ) -> int:
        if cls._summary_source_counts_complete(summary, total_images):
            return int(summary.get(summary_key) or 0)
        return int(fallback.get(fallback_key) or 0)

    @classmethod
    def _overview_summary_is_complete(
        cls, summary: Optional[Dict[str, Any]]
    ) -> bool:
        return bool(
            cls._projection_summary_is_complete(summary)
            and summary.get("overview_complete")
            and "unique_content_count" in summary
            and "content_reference_count" in summary
            and "embedding_success_count" in summary
            and "pending_embedding_count" in summary
            and "last_index_id" in summary
            and cls._summary_source_counts_complete(
                summary, int(summary.get("total_images") or 0)
            )
        )

    def _overview_from_summary(
        self, summary: Dict[str, Any], date_type: str
    ) -> Dict[str, Any]:
        total = int(summary.get("total_images") or 0)
        indexed_total = int(summary.get("indexed_associations") or total)
        success = int(summary.get("success_images") or 0)
        pending = int(summary.get("pending_images") or 0)
        failed = int(summary.get("failed_images") or 0)
        product_total = int(summary.get("image_search_products") or 0)
        success_products = int(summary.get("success_products") or 0)
        pending_products = int(summary.get("pending_products") or 0)
        failed_products = int(summary.get("failed_products") or 0)
        # Do not fetch every user summary into Python.  Large installations can
        # have more than 10,000 users, so the old size=10000 query both slowed
        # the overview down and silently under-counted users past that limit.
        # User summaries are one document per owner; filter doc_count values are
        # therefore exact and remain cheap regardless of the association count.
        user_counts = self._user_summary_counts()
        user_total = int(summary.get("total_users") or user_counts["total"])
        unfinished_users = min(user_total, user_counts["unfinished"])
        failed_users = min(user_total, user_counts["failed"])
        completed_users = max(0, user_total - unfinished_users)
        unique_content = int(summary.get("unique_content_count") or 0)
        content_references = int(summary.get("content_reference_count") or 0)
        embedding_success = int(summary.get("embedding_success_count") or 0)
        pending_embeddings = int(summary.get("pending_embedding_count") or 0)
        dedupe_saved = max(0, content_references - unique_content)
        scanned = success + failed
        watermark_pending = max(0, total - indexed_total)
        runtime = self._runtime_progress()
        current_watermark = int(summary.get("last_index_id") or 0)
        runtime_source_watermark = self._optional_int(
            runtime.get("historical_source_max_index_id")
        )
        total_watermark = max(
            current_watermark,
            runtime_source_watermark or 0,
        )
        watermark_index_gap = max(0, total_watermark - current_watermark)
        qdrant_count = self._optional_int(runtime.get("qdrant_vector_count"))
        qdrant_valid_count = self._optional_int(runtime.get("qdrant_valid_vector_count"))
        gap_base = unique_content
        sync_gap = (
            None
            if qdrant_valid_count is None
            else max(0, gap_base - qdrant_valid_count)
        )
        orphan_vectors = (
            None
            if qdrant_valid_count is None
            else max(0, qdrant_valid_count - gap_base)
        )
        source_counts = {
            0: int(summary.get("normal_images") or 0),
            1: int(summary.get("move_images") or 0),
            2: int(summary.get("one_click_transfer_images") or 0),
            3: int(summary.get("batch_transfer_images") or 0),
            4: int(summary.get("auto_transfer_images") or 0),
            5: int(summary.get("manual_publish_images") or 0),
        }
        # 汇总快照只有各来源的图片总数，没有 sync_status 分布。甲方要求
        # 「一键转存待同步 / 批量转存待同步 / 自动转存 / 搬家待同步」是待同步数，
        # 这里补一次仅含 sync_status=0 的轻量 terms 聚合（15 秒进程内缓存）。
        # 失败时返回 None，页面显示「-」，绝不编造 0。
        source_pending_counts = self._source_pending_counts()
        return {
            "jobName": "sys_product_image_vector",
            "statsSource": "search_stat_summary",
            "dateType": date_type or "total",
            "snapshotUpdateTime": summary.get("reconciled_at"),
            "lastSyncTime": self._latest_sync_time(
                summary.get("last_sync_time"),
                runtime.get("worker_last_success_time"),
            ),
            "lastId": int(summary.get("last_index_id") or 0),
            "lastUpdateTime": summary.get("reconciled_at"),
            "stateUpdateTime": summary.get("reconciled_at"),
            "watermarkStateUpdateTime": summary.get("reconciled_at"),
            "totalImages": total,
            "shouldSyncImages": total,
            "scannedImages": scanned,
            "watermarkScannedImages": indexed_total,
            "successImages": success,
            "pendingImages": pending,
            # index_id 可能存在删除和跳号，max(id) 相减不是“剩余条数”。页面展示
            # 必须使用按 sync_status 统计出的真实待处理关联数；ID 差值仅保留为诊断项。
            "watermarkPendingImages": pending,
            "afterWatermarkImages": pending,
            "failedImages": failed,
            "totalProducts": None,
            "activeProducts": None,
            "imageSearchProducts": product_total,
            "successProducts": success_products,
            "pendingProducts": pending_products,
            "failedProducts": failed_products,
            "totalWatermark": total_watermark,
            "currentWatermark": current_watermark,
            "watermarkIndexGap": watermark_index_gap,
            "watermarkMode": "pending_association_count",
            "totalUsers": user_total,
            "completedUsers": completed_users,
            "remainingUsers": unfinished_users,
            "failedUsers": failed_users,
            "progressPercent": 100 if total == 0 else round(scanned * 100.0 / total, 2),
            "qdrantVectorCount": qdrant_count,
            "qdrantValidVectorCount": qdrant_valid_count,
            "syncGapImages": sync_gap,
            "orphanVectorCount": orphan_vectors,
            "imageReferenceCount": total,
            "indexedImageReferenceCount": indexed_total,
            "contentReferenceCount": content_references,
            "uniqueContentCount": unique_content,
            "embeddingSuccessCount": embedding_success,
            "pendingEmbeddingCount": pending_embeddings,
            "realPendingVectorImages": pending_embeddings,
            "dedupeSavedCount": dedupe_saved,
            "dedupeRate": 0 if content_references == 0 else round(dedupe_saved * 100.0 / content_references, 2),
            "reconcileComplete": True,
            "projectionComplete": True,
            "failureStats": [],
            "failureStatsSource": "search_stat_summary",
            "transferImageStats": {
                "totalImages": total,
                "normalImages": source_counts[0],
                "moveImages": source_counts[1],
                "oneClickTransferImages": source_counts[2],
                "batchTransferImages": source_counts[3],
                "autoTransferImages": source_counts[4],
                "manualPublishImages": source_counts[5],
            },
            "transferPendingStats": self._transfer_pending_stats(source_pending_counts),
            "historicalBackfill": self._historical_backfill_from_runtime(runtime),
            "runtimeStatsUpdateTime": runtime.get("runtime_update_time"),
            "syncHealthStatus": "error" if failed else ("syncing" if pending else ("empty" if total == 0 else "healthy")),
            "syncHealthText": "有异常" if failed else ("同步中" if pending else ("暂无图片" if total == 0 else "正常")),
        }

    @classmethod
    def _latest_sync_time(cls, *candidates: Any) -> Any:
        """Return the newest sync timestamp that is actually available.

        ``summary.last_sync_time`` is advanced by the Worker on every completed
        association batch, while ``runtime:progress.worker_last_success_time``
        is only republished every ``STATS_RUNTIME_PUBLISH_INTERVAL_SECONDS``
        (60s) and the shared runtime document can also be overwritten by any
        Worker node that processed nothing recently. The old expression returned
        the runtime value whenever it existed, which let the slower source hide
        a fresher snapshot; taking the newest parsed value makes the management
        "最后同步时间" as fresh as the freshest source without any extra
        Elasticsearch round trip. The original raw string is preserved so the
        serialized format matches what this endpoint returned before.
        """
        newest: Any = None
        newest_parsed: Optional[datetime] = None
        for candidate in candidates:
            if candidate is None or str(candidate).strip() == "":
                continue
            parsed = cls._parse_datetime(candidate)
            if parsed is None:
                if newest is None:
                    newest = candidate
                continue
            if newest_parsed is None or parsed > newest_parsed:
                newest, newest_parsed = candidate, parsed
        return newest

    @staticmethod
    def _transfer_pending_stats(
        counts: Optional[Dict[int, int]]
    ) -> Dict[str, Any]:
        """把 ``{source_type: 待同步数}`` 摊平成管理端直接可用的字段。

        ``available`` 明确区分「真的为 0」和「取不到」：取不到时前端显示 ``-``，
        不会把一次 ES 失败渲染成「待同步 0 张」。
        """
        if counts is None:
            return {
                "available": False,
                "source": "unavailable",
                "normalPendingImages": None,
                "movePendingImages": None,
                "oneClickPendingImages": None,
                "batchPendingImages": None,
                "autoPendingImages": None,
                "manualPublishPendingImages": None,
            }
        return {
            "available": True,
            "source": "search_stat_source_status",
            "normalPendingImages": int(counts.get(0) or 0),
            "movePendingImages": int(counts.get(1) or 0),
            "oneClickPendingImages": int(counts.get(2) or 0),
            "batchPendingImages": int(counts.get(3) or 0),
            "autoPendingImages": int(counts.get(4) or 0),
            "manualPublishPendingImages": int(counts.get(5) or 0),
        }

    def _source_pending_counts(self) -> Optional[Dict[int, int]]:
        """按来源统计 ``sync_status=0`` 的图片数（仅用于快照路径）。

        汇总快照（``summary:global``）只保存各来源的图片总数，没有状态分布，
        所以这里补一次只带 ``sync_status=0`` 过滤的 terms 聚合。结果按
        :attr:`SOURCE_PENDING_CACHE_SECONDS` 缓存在进程内；任何异常都返回
        ``None``（调用方据此标记 ``available=false``），不让一次 ES 抖动
        把整页统计带崩。
        """
        now = monotonic()
        cached = self._source_pending_cache
        if cached is not None and now - cached[0] < self.SOURCE_PENDING_CACHE_SECONDS:
            return dict(cached[1])
        filters = self._base_filters("total", None, None)
        filters.append({"term": {"sync_status": 0}})
        try:
            response = self._search(
                self._search_stat_alias,
                {
                    "size": 0,
                    "track_total_hits": False,
                    "query": self._bool_filter(filters),
                    "aggs": {
                        "source_types": {"terms": {"field": "source_type", "size": 16}}
                    },
                },
            )
        except Exception:
            return None
        counts = {
            int(bucket.get("key")): int(bucket.get("doc_count") or 0)
            for bucket in response.get("aggregations", {})
            .get("source_types", {})
            .get("buckets", [])
        }
        self._source_pending_cache = (now, counts)
        return dict(counts)

    def _runtime_progress(self) -> Dict[str, Any]:
        response = self._client.get(
            f"{self._base_url}/{self._search_stat_alias}/_doc/runtime:progress"
        )
        if response.status_code == 404:
            return {}
        response.raise_for_status()
        source = response.json().get("_source") or {}
        if source.get("doc_kind") != "runtime" or source.get("runtime_scope") != "progress":
            raise RuntimeError("search_stat runtime progress document has an invalid type")
        return dict(source)

    @classmethod
    def _historical_backfill_from_runtime(cls, runtime: Dict[str, Any]) -> Optional[Dict[str, Any]]:
        if not runtime:
            return None
        return {
            "enabled": bool(runtime.get("historical_enabled")),
            "sourceMaxIndexId": int(runtime.get("historical_source_max_index_id") or 0),
            "minIndexId": int(runtime.get("historical_min_index_id") or 0),
            "sourceIndexCount": int(runtime.get("historical_source_index_count") or 0),
            "currentIndexId": int(runtime.get("historical_current_index_id") or 0),
            "scannedIndexCount": int(runtime.get("historical_scanned_index_count") or 0),
            "progressPercent": float(runtime.get("historical_progress_percent") or 0),
            "completed": bool(runtime.get("historical_completed")),
            "stateUpdateTime": runtime.get("historical_state_update_time"),
            "activeTaskCount": int(runtime.get("historical_active_task_count") or 0),
            "countingMode": "source_primary_key_range",
        }

    @staticmethod
    def _optional_int(value: Any) -> Optional[int]:
        return None if value is None else int(value)

    @staticmethod
    def _user_record_from_summary(summary: Dict[str, Any]) -> Dict[str, Any]:
        owner_user_id = int(summary["owner_user_id"])
        pending = int(summary.get("pending_images") or 0)
        failed = int(summary.get("failed_images") or 0)
        return {
            "ownerUserId": owner_user_id,
            "nickname": None,
            "username": None,
            "totalImages": int(summary.get("total_images") or 0),
            "successImages": int(summary.get("success_images") or 0),
            "pendingImages": pending,
            "failedImages": failed,
            "normalImages": int(summary.get("normal_images") or 0),
            "moveImages": int(summary.get("move_images") or 0),
            "oneClickTransferImages": int(summary.get("one_click_transfer_images") or 0),
            "batchTransferImages": int(summary.get("batch_transfer_images") or 0),
            "autoTransferImages": int(summary.get("auto_transfer_images") or 0),
            "manualPublishImages": int(summary.get("manual_publish_images") or 0),
            # Reconciliation time describes the last full snapshot.  Once the
            # Worker starts applying incremental status changes, the per-user
            # summary's last_sync_time is the actual newest completed image.
            "latestImageUpdateTime": (
                summary.get("last_sync_time") or summary.get("reconciled_at")
            ),
            "imageSearchProducts": int(summary.get("image_search_products") or 0),
            "successProducts": int(summary.get("success_products") or 0),
            "pendingProducts": int(summary.get("pending_products") or 0),
            "failedProducts": int(summary.get("failed_products") or 0),
            "completed": pending == 0 and failed == 0,
            "reconcileComplete": True,
            "projectionComplete": True,
        }

    def _user_reconcile_summaries(
        self,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[Iterable[int]] = None,
    ) -> List[Dict[str, Any]]:
        filters: List[Dict[str, Any]] = [
            {"term": {"doc_kind": "summary"}},
            {"term": {"summary_scope": "user"}},
            {"term": {"reconcile_complete": True}},
        ]
        if owner_user_id is not None:
            filters.append({"term": {"owner_user_id": int(owner_user_id)}})
        normalized_owner_user_ids = sorted({
            int(value) for value in (owner_user_ids or [])
        })
        if normalized_owner_user_ids:
            filters.append({"terms": {"owner_user_id": normalized_owner_user_ids}})
        response = self._search(
            self._search_stat_alias,
            {
                "size": 10000,
                "track_total_hits": True,
                "query": self._bool_filter(filters),
                "sort": [{"owner_user_id": "asc"}],
            },
        )
        return [
            dict(hit.get("_source") or {})
            for hit in response.get("hits", {}).get("hits", [])
        ]

    def _user_summary_counts(self) -> Dict[str, int]:
        """Exact user status counts from one aggregation over summary docs."""
        base_filters: List[Dict[str, Any]] = [
            {"term": {"doc_kind": "summary"}},
            {"term": {"summary_scope": "user"}},
            {"term": {"reconcile_complete": True}},
            {"term": {"projection_complete": True}},
        ]
        unfinished = {
            "bool": {
                "should": [
                    {"range": {"pending_images": {"gt": 0}}},
                    {"range": {"failed_images": {"gt": 0}}},
                ],
                "minimum_should_match": 1,
            }
        }
        response = self._search(
            self._search_stat_alias,
            {
                "size": 0,
                "track_total_hits": True,
                "query": self._bool_filter(base_filters),
                "aggs": {
                    "unfinished": {"filter": unfinished},
                    "failed": {
                        "filter": {"range": {"failed_images": {"gt": 0}}}
                    },
                },
            },
        )
        aggregations = response.get("aggregations", {})
        return {
            "total": self._total_hits(response),
            "unfinished": self._doc_count(aggregations, "unfinished"),
            "failed": self._doc_count(aggregations, "failed"),
        }

    def _user_summary_page(
        self,
        *,
        owner_user_id: Optional[int],
        owner_user_ids: Optional[Iterable[int]],
        status: Optional[str],
        page: int,
        size: int,
    ) -> Dict[str, Any]:
        """Page exact reconciled user summaries in Elasticsearch.

        Pagination and status filtering happen in ES instead of loading a
        hard-coded 10,000-row prefix and slicing it in Python.  This keeps the
        page fast and makes ``total`` exact for installations with any number
        of users.
        """
        filters: List[Dict[str, Any]] = [
            {"term": {"doc_kind": "summary"}},
            {"term": {"summary_scope": "user"}},
            {"term": {"reconcile_complete": True}},
            {"term": {"projection_complete": True}},
        ]
        if owner_user_id is not None:
            filters.append({"term": {"owner_user_id": int(owner_user_id)}})
        normalized_ids = sorted({int(value) for value in (owner_user_ids or [])})
        if normalized_ids:
            filters.append({"terms": {"owner_user_id": normalized_ids}})

        normalized_status = (status or "").strip().lower()
        if normalized_status == "failed":
            filters.append({"range": {"failed_images": {"gt": 0}}})
        elif normalized_status in ("pending", "unfinished"):
            filters.append({
                "bool": {
                    "should": [
                        {"range": {"pending_images": {"gt": 0}}},
                        {"range": {"failed_images": {"gt": 0}}},
                    ],
                    "minimum_should_match": 1,
                }
            })
        elif normalized_status == "completed":
            filters.append({
                "bool": {
                    "must_not": [
                        {"range": {"pending_images": {"gt": 0}}},
                        {"range": {"failed_images": {"gt": 0}}},
                    ]
                }
            })

        response = self._search(
            self._search_stat_alias,
            {
                "from": (page - 1) * size,
                "size": size,
                "track_total_hits": True,
                "query": self._bool_filter(filters),
                "sort": [{"owner_user_id": "asc"}],
            },
        )
        records = [
            self._user_record_from_summary(dict(hit.get("_source") or {}))
            for hit in response.get("hits", {}).get("hits", [])
        ]
        return self._page(records, self._total_hits(response), page, size, True)

    def _image_items_summary_total(
        self,
        *,
        date_type: str,
        owner_user_id: Optional[int],
        normalized_status: str,
        source_type: Optional[int],
        has_keyword: bool,
        has_nickname: bool,
        has_owner_user_ids: bool,
    ) -> Optional[int]:
        if (
            not self._is_total_range(date_type)
            or has_keyword
            or has_nickname
            or has_owner_user_ids
            or (normalized_status and source_type is not None)
        ):
            return None
        if owner_user_id is None:
            summary = self._global_reconcile_summary()
        else:
            summaries = self._user_reconcile_summaries(owner_user_id)
            summary = summaries[0] if summaries else None
        if not summary or not bool(summary.get("reconcile_complete")):
            return None
        if normalized_status:
            if not bool(summary.get("projection_complete")):
                return None
            status_field = {
                "pending": "pending_images",
                "failed": "failed_images",
                "success": "success_images",
                "synced": "success_images",
            }.get(normalized_status)
            return int(summary.get(status_field) or 0) if status_field else None
        if source_type is not None:
            source_field = {
                0: "normal_images",
                1: "move_images",
                2: "one_click_transfer_images",
                3: "batch_transfer_images",
                4: "auto_transfer_images",
                5: "manual_publish_images",
            }.get(source_type)
            return int(summary.get(source_field) or 0) if source_field else None
        return int(summary.get("total_images") or 0)

    def _base_filters(
        self,
        date_type: str,
        start_date: Optional[str],
        end_date: Optional[str],
    ) -> List[Dict[str, Any]]:
        filters: List[Dict[str, Any]] = [
            {"term": {"doc_kind": "association"}},
            {"term": {"product_deleted": 0}},
            {"term": {"doc_deleted": 0}},
            {"term": {"is_video": 0}},
            {"terms": {"sync_status": [0, 1, 2]}},
            {"bool": {"must_not": [{"term": {"source_type": 9}}]}},
        ]
        time_range = self._resolve_time_range(date_type, start_date, end_date)
        if time_range:
            bounds: Dict[str, Any] = {}
            if time_range[0] is not None:
                bounds["gte"] = time_range[0].isoformat()
            if time_range[1] is not None:
                bounds["lt"] = time_range[1].isoformat()
            if bounds:
                # 时间窗口按「同步时间」过滤，而不是「关联行的索引时间」：
                # index_update_time 镜像的是商品关联行的索引时间，上游不产生新关联行时它会一直冻结
                # （实测最新仍是 2026-08-16），导致管理端「今日/昨日/近7日/近30日」任何窗口都命中 0 条。
                # 而这是"同步统计"页面，用户要看的是"今天同步了多少"，sync_time 才是正确口径
                # （它随同步持续推进，实测一直在更新）。
                filters.append({"range": {"sync_time": bounds}})
        return filters

    def _resolve_time_range(
        self,
        date_type: str,
        start_date: Optional[str],
        end_date: Optional[str],
        now: Optional[datetime] = None,
    ) -> Optional[Tuple[Optional[datetime], Optional[datetime]]]:
        """Resolve the management date filter into timezone-aware bounds.

        ``index_update_time`` is an absolute instant for Elasticsearch, while
        the containers run with ``TZ=Asia/Shanghai``. Naive local midnight was
        serialized without an offset, so Elasticsearch read it as UTC and every
        preset window was shifted by the local UTC offset (for +08:00 "today"
        really covered 08:00 today until 08:00 tomorrow). Bounds are now
        timezone aware; an explicit offset (``...Z``, ``...+08:00``) is honoured
        as sent. ``now`` exists so the pure date logic can be asserted
        deterministically.

        A ``custom`` range whose bounds are both missing means "do not filter by
        time" rather than "only today": the page emits ``dateType=custom``
        before both ends are chosen, and silently narrowing that to a single day
        made every click look like zero results. Partial custom ranges keep the
        bound that was supplied.
        """
        normalized = self._normalized_date_type(date_type)
        if normalized == "total":
            return None
        today = self._local_midnight(now)
        if normalized in self.TODAY_KEYS:
            return today, today + timedelta(days=1)
        if normalized in self.YESTERDAY_KEYS:
            return today - timedelta(days=1), today
        if normalized in self.LAST_7_DAYS_KEYS:
            return today - timedelta(days=6), today + timedelta(days=1)
        if normalized in self.LAST_30_DAYS_KEYS:
            return today - timedelta(days=29), today + timedelta(days=1)
        if normalized == "custom":
            start = self._parse_date_bound(start_date)
            end = self._parse_date_bound(end_date, exclusive_next_day=True)
            if start is None and end is None:
                return None
            if start is not None and end is not None and start > end:
                start, end = end, start
            return start, end
        # Unchanged legacy behaviour: any dateType this service does not know
        # still means the current day.
        return today, today + timedelta(days=1)

    @staticmethod
    def _normalized_date_type(date_type: str) -> str:
        """Fold separators and case so ``last_7_days`` == ``last7days``."""
        stripped = "".join(
            char
            for char in str(date_type or "total").strip().lower()
            if char.isalnum()
        )
        return stripped or "total"

    @staticmethod
    def _local_midnight(now: Optional[datetime] = None) -> datetime:
        """Midnight of the current day, carrying an explicit UTC offset.

        ``datetime.now()`` is naive here because the containers run with
        ``TZ=Asia/Shanghai``; ``astimezone()`` turns that into local time with
        the matching offset so the value compares as an instant in Elasticsearch
        instead of being read as UTC. An already timezone-aware ``now`` keeps its
        own zone, which keeps the date logic assertable without depending on the
        machine's local zone.
        """
        if now is None:
            moment = datetime.now().astimezone()
        elif now.tzinfo is None:
            moment = now.astimezone()
        else:
            moment = now
        return moment.replace(hour=0, minute=0, second=0, microsecond=0)

    @staticmethod
    def _parse_date_bound(
        value: Optional[str],
        *,
        exclusive_next_day: bool = False,
    ) -> Optional[datetime]:
        """Parse one custom bound, treating a missing value as "no bound".

        The management page sends the browser wall clock without an offset
        (``2026-08-17`` or ``2026-08-17 00:00:00``); such values are interpreted
        in the same local zone as the preset windows so both ends of the query
        agree. A date-only upper bound includes that whole day, exactly as
        before.
        """
        raw = str(value or "").strip()
        if not raw:
            return None
        parsed = datetime.fromisoformat(raw.replace("Z", "+00:00"))
        if parsed.tzinfo is None:
            parsed = parsed.replace(tzinfo=datetime.now().astimezone().tzinfo)
        if exclusive_next_day and len(raw) <= 10:
            parsed += timedelta(days=1)
        return parsed

    @classmethod
    def _is_total_range(cls, date_type: str) -> bool:
        # Uses the same normalization as ``_resolve_time_range`` so a range can
        # never be treated as "total" by one helper and as a window by the other.
        return cls._normalized_date_type(date_type) == "total"

    @staticmethod
    def _bool_filter(filters: List[Dict[str, Any]]) -> Dict[str, Any]:
        return {"bool": {"filter": filters}}

    @staticmethod
    def _filter(field: str, value: Any) -> Dict[str, Any]:
        return {"filter": {"term": {field: value}}}

    @staticmethod
    def _cardinality(field: str) -> Dict[str, Any]:
        return {"cardinality": {"field": field, "precision_threshold": 40000}}

    @classmethod
    def _filtered_cardinality(cls, filter_field: str, value: Any, cardinality_field: str) -> Dict[str, Any]:
        return {
            "filter": {"term": {filter_field: value}},
            "aggs": {"value": cls._cardinality(cardinality_field)},
        }

    @staticmethod
    def _doc_count(aggs: Dict[str, Any], name: str) -> int:
        return int(aggs.get(name, {}).get("doc_count") or 0)

    @staticmethod
    def _agg_value(aggs: Dict[str, Any], name: str) -> int:
        return int(aggs.get(name, {}).get("value") or 0)

    @staticmethod
    def _nested_value(aggs: Dict[str, Any], name: str, child: str) -> int:
        return int(aggs.get(name, {}).get(child, {}).get("value") or 0)

    @staticmethod
    def _agg_value_raw(aggs: Dict[str, Any], name: str, field: str) -> Any:
        return aggs.get(name, {}).get(field)

    @staticmethod
    def _total_hits(response: Dict[str, Any]) -> int:
        total = response.get("hits", {}).get("total", 0)
        return int(total.get("value") or 0) if isinstance(total, dict) else int(total or 0)

    @staticmethod
    def _safe_page_size(page: int, size: int) -> Tuple[int, int]:
        return max(1, int(page or 1)), max(1, min(100, int(size or 20)))

    @staticmethod
    def _page(records: List[Dict[str, Any]], total: int, page: int, size: int, exact: bool) -> Dict[str, Any]:
        return {
            "records": records,
            "total": int(total),
            "page": page,
            "size": size,
            "totalExact": bool(exact),
            "statsSource": "search_stat",
        }

    def canonical_runtime_stats(self) -> Dict[str, Any]:
        """Return operational progress from search_stat, never MySQL counters."""
        runtime = self._runtime_progress()
        return {
            "statsSource": "search_stat_runtime",
            "runtimeUpdateTime": runtime.get("runtime_update_time"),
            "workerLastSuccessTime": runtime.get("worker_last_success_time"),
            "qdrantVectorCount": runtime.get("qdrant_vector_count"),
            "qdrantValidVectorCount": runtime.get("qdrant_valid_vector_count"),
            "historicalBackfill": self._historical_backfill_from_runtime(runtime),
        }

    @staticmethod
    def _safe_alias(value: str) -> str:
        candidate = str(value or "").strip()
        if not candidate or any(char not in "abcdefghijklmnopqrstuvwxyz0123456789._-" for char in candidate):
            raise ValueError("invalid Elasticsearch alias")
        return candidate

    @staticmethod
    def _build_image_url(row: Dict[str, Any], image_base_url: str, image_path_prefix: str) -> str:
        key = row.get("ossKey") or row.get("cosKey") or row.get("localKey")
        if not key:
            return ""
        value = str(key).replace("\\", "/")
        if value.lower().startswith(("http://", "https://")):
            return value
        prefix = image_path_prefix if image_path_prefix.startswith("/") else f"/{image_path_prefix}"
        return f"{image_base_url.rstrip('/')}{prefix.rstrip('/')}/{value.lstrip('/')}"
