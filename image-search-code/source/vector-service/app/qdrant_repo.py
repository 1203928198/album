from __future__ import annotations

import logging
import time
from typing import Any, Dict, List, Optional, Sequence

import httpx
from qdrant_client import QdrantClient
from qdrant_client.http import models as qm
from qdrant_client.http.exceptions import UnexpectedResponse


logger = logging.getLogger(__name__)


class QdrantRepo:
    _COLLECTION_READ_RETRYABLE_STATUSES = {404, 409, 429, 500, 502, 503, 504}
    _COLLECTION_READ_MAX_ATTEMPTS = 20
    _COLLECTION_READ_RETRY_DELAY_SECONDS = 0.05
    _POINT_READ_RETRYABLE_STATUSES = {429, 500, 502, 503, 504}
    _BATCH_UNSUPPORTED_STATUSES = {405, 501}

    def __init__(
        self,
        url: str,
        collection: str,
        vector_size: int,
        timeout: float = 3.0,
        vectors_on_disk: bool = False,
        scalar_quantization_enabled: bool = False,
        scalar_quantization_quantile: float = 0.99,
        scalar_quantization_always_ram: bool = True,
        float16_scalar_quantization_allowed: bool = False,
        search_hnsw_ef: int = 0,
        search_quantization_rescore: bool = True,
        search_quantization_oversampling: float = 1.0,
        read_only: bool = False,
        point_read_retry_attempts: int = 3,
        point_read_retry_delay_seconds: float = 0.2,
        search_retry_attempts: int = 2,
        search_retry_delay_seconds: float = 0.05,
        vector_datatype: str = "float32",
    ):
        self._client = QdrantClient(url=url, timeout=timeout)
        self._collection = collection
        self._vector_size = vector_size
        self._vector_datatype = self._parse_vector_datatype(vector_datatype)
        self._vectors_on_disk = vectors_on_disk
        self._scalar_quantization_enabled = scalar_quantization_enabled
        self._scalar_quantization_quantile = scalar_quantization_quantile
        self._scalar_quantization_always_ram = scalar_quantization_always_ram
        self._float16_scalar_quantization_allowed = bool(
            float16_scalar_quantization_allowed
        )
        self._search_hnsw_ef = max(0, int(search_hnsw_ef))
        self._search_quantization_rescore = bool(search_quantization_rescore)
        self._search_quantization_oversampling = max(
            1.0, float(search_quantization_oversampling)
        )
        if (
            self._vector_datatype != qm.Datatype.FLOAT32
            and self._scalar_quantization_enabled
            and not self._float16_scalar_quantization_allowed
        ):
            raise ValueError(
                "float16 scalar quantization requires "
                "QDRANT_FLOAT16_SCALAR_QUANTIZATION_ALLOWED=true because Qdrant "
                "stores an extra INT8 search copy"
            )
        self._read_only = bool(read_only)
        self._point_read_retry_attempts = max(1, int(point_read_retry_attempts))
        self._point_read_retry_delay_seconds = max(0.0, float(point_read_retry_delay_seconds))
        self._search_retry_attempts = max(1, int(search_retry_attempts))
        self._search_retry_delay_seconds = max(0.0, float(search_retry_delay_seconds))
        self._collection_ready = False

    def ensure_collection(self) -> None:
        if self._collection_ready:
            return

        if self._read_only:
            # Diagnostic clients may point at a production collection.  In
            # that mode, verify that the collection is readable without
            # creating it, updating collection settings, or adding indexes.
            collection_info = self._get_collection_with_retry()
            self._validate_collection_vector_config(collection_info)
            self._collection_ready = True
            return

        collections = self._client.get_collections().collections
        quantization_config = self._build_quantization_config()
        if not any(c.name == self._collection for c in collections):
            try:
                self._client.create_collection(
                    collection_name=self._collection,
                    vectors_config=qm.VectorParams(
                        size=self._vector_size,
                        distance=qm.Distance.COSINE,
                        on_disk=self._vectors_on_disk,
                        datatype=self._vector_datatype,
                    ),
                    quantization_config=quantization_config,
                )
            except UnexpectedResponse as exc:
                if self._unexpected_response_status(exc) != 409:
                    raise
                collection_info = self._get_collection_with_retry()
                self._validate_collection_vector_config(collection_info)
        else:
            collection_info = self._get_collection_with_retry()
            self._validate_collection_vector_config(collection_info)
            update_kwargs: Dict[str, Any] = {}
            if self._vectors_on_disk:
                update_kwargs["vectors_config"] = {
                    "": qm.VectorParamsDiff(on_disk=True),
                }
            if quantization_config is not None:
                update_kwargs["quantization_config"] = quantization_config
            if update_kwargs:
                self._client.update_collection(collection_name=self._collection, **update_kwargs)
        self._ensure_payload_indexes()
        self._collection_ready = True

    @staticmethod
    def _parse_vector_datatype(value: str) -> qm.Datatype:
        normalized = str(value or "float32").strip().lower()
        supported = {
            "float32": qm.Datatype.FLOAT32,
            "float16": qm.Datatype.FLOAT16,
        }
        try:
            return supported[normalized]
        except KeyError as exc:
            raise ValueError(
                "Qdrant vector datatype must be one of: float32, float16"
            ) from exc

    def _validate_collection_vector_config(self, collection_info: Any) -> None:
        """Reject accidental in-place datatype/size changes on an existing collection.

        Qdrant fixes both properties when a collection is created.  A mismatch
        therefore means the process is pointing at the wrong collection and
        must fail closed instead of silently continuing with the old storage
        format.
        """
        config = getattr(collection_info, "config", None)
        params = getattr(config, "params", None)
        vectors = getattr(params, "vectors", None)
        if isinstance(vectors, dict):
            raise RuntimeError(
                f"Qdrant collection {self._collection!r} uses named vectors; "
                "this service requires one unnamed dense vector"
            )
        if not isinstance(vectors, qm.VectorParams):
            # Permit lightweight metadata mocks in unit tests. Real Qdrant
            # metadata is always VectorParams or a named-vector dictionary.
            return

        actual_size = int(vectors.size)
        if actual_size != int(self._vector_size):
            raise RuntimeError(
                f"Qdrant collection {self._collection!r} vector size is {actual_size}, "
                f"but QDRANT_VECTOR_SIZE is {self._vector_size}; create a new collection"
            )

        actual_datatype = vectors.datatype or qm.Datatype.FLOAT32
        if actual_datatype != self._vector_datatype:
            raise RuntimeError(
                f"Qdrant collection {self._collection!r} datatype is "
                f"{actual_datatype.value}, but QDRANT_VECTOR_DATATYPE is "
                f"{self._vector_datatype.value}; datatype cannot be changed in place, "
                "create and migrate to a new collection"
            )

    def _require_writable(self) -> None:
        if self._read_only:
            raise RuntimeError("Qdrant repository is read-only; mutating operation is disabled")

    @classmethod
    def _batch_api_is_unsupported(cls, exc: Exception) -> bool:
        if isinstance(exc, (AttributeError, TypeError, NotImplementedError)):
            return True
        return (
            isinstance(exc, UnexpectedResponse)
            and cls._unexpected_response_status(exc) in cls._BATCH_UNSUPPORTED_STATUSES
        )

    @staticmethod
    def _unexpected_response_status(exc: UnexpectedResponse) -> Optional[int]:
        status_code = getattr(exc, "status_code", None)
        if status_code is None:
            response = getattr(exc, "response", None)
            status_code = getattr(response, "status_code", None)
        try:
            return int(status_code) if status_code is not None else None
        except (TypeError, ValueError):
            return None

    def _build_quantization_config(self) -> Optional[qm.ScalarQuantization]:
        if not self._scalar_quantization_enabled:
            return None
        return qm.ScalarQuantization(
            scalar=qm.ScalarQuantizationConfig(
                type=qm.ScalarType.INT8,
                quantile=self._scalar_quantization_quantile,
                always_ram=self._scalar_quantization_always_ram,
            )
        )

    def _build_search_params(self) -> Optional[qm.SearchParams]:
        if not self._search_hnsw_ef and not self._scalar_quantization_enabled:
            return None
        quantization = None
        if self._scalar_quantization_enabled:
            quantization = qm.QuantizationSearchParams(
                ignore=False,
                rescore=self._search_quantization_rescore,
                oversampling=self._search_quantization_oversampling,
            )
        return qm.SearchParams(
            hnsw_ef=self._search_hnsw_ef or None,
            quantization=quantization,
        )

    def _get_collection_with_retry(self):
        """Wait for a concurrently created/updated collection to become readable.

        Qdrant may briefly return a 5xx while collection metadata and payload
        indexes are being committed by another worker. Retry only that bounded
        transient window and always re-raise the last error afterwards.
        """
        last_error: Optional[UnexpectedResponse] = None
        for attempt in range(self._COLLECTION_READ_MAX_ATTEMPTS):
            try:
                return self._client.get_collection(collection_name=self._collection)
            except UnexpectedResponse as exc:
                last_error = exc
                status = self._unexpected_response_status(exc)
                if status not in self._COLLECTION_READ_RETRYABLE_STATUSES:
                    raise
                if attempt + 1 < self._COLLECTION_READ_MAX_ATTEMPTS:
                    time.sleep(self._COLLECTION_READ_RETRY_DELAY_SECONDS)
        if last_error is not None:
            raise last_error
        raise RuntimeError("Qdrant collection metadata is unavailable")

    def _ensure_payload_indexes(self) -> None:
        fields = [
            ("owner_user_id", qm.PayloadSchemaType.INTEGER),
            ("product_status", qm.PayloadSchemaType.INTEGER),
            ("role", qm.PayloadSchemaType.INTEGER),
            ("source_type", qm.PayloadSchemaType.INTEGER),
            ("doc_valid", qm.PayloadSchemaType.BOOL),
            ("model_key", qm.PayloadSchemaType.KEYWORD),
            ("model_version", qm.PayloadSchemaType.KEYWORD),
            ("preprocess_version", qm.PayloadSchemaType.KEYWORD),
        ]
        collection_info = self._get_collection_with_retry()
        indexed_fields = set((collection_info.payload_schema or {}).keys())
        for field_name, schema in fields:
            if field_name in indexed_fields:
                continue
            try:
                self._client.create_payload_index(
                    collection_name=self._collection,
                    field_name=field_name,
                    field_schema=schema,
                )
            except UnexpectedResponse as exc:
                if self._unexpected_response_status(exc) != 409:
                    raise
                refreshed = self._get_collection_with_retry()
                if field_name not in (refreshed.payload_schema or {}):
                    raise

    def ping(self) -> None:
        self._client.get_collections()

    def count_points(self, exact: bool = True) -> int:
        result = self._client.count(collection_name=self._collection, exact=exact)
        return int(result.count or 0)

    def count_valid_points(self, exact: bool = True) -> int:
        result = self._client.count(
            collection_name=self._collection,
            count_filter=qm.Filter(
                must=[
                    qm.FieldCondition(key="doc_valid", match=qm.MatchValue(value=True)),
                ]
            ),
            exact=exact,
        )
        return int(result.count or 0)

    def get_payload(self, point_id: int) -> Optional[Dict[str, Any]]:
        points = self._retrieve_with_retry(point_id=point_id, with_vectors=False)
        if not points:
            return None
        return points[0].payload or {}

    def get_payloads(
        self, point_ids: Sequence[int]
    ) -> Dict[int, Optional[Dict[str, Any]]]:
        """一次 retrieve 批量读取多个点的 payload（替代逐点 get_payload 的 N+1）。

        返回字典对每个入参 id 都有键：存在该点 → payload 字典，不存在 → None，
        与逐个调用 :meth:`get_payload` 的返回语义一致（因此调用方无需区分两种情况）。

        读取失败（重试耗尽）会抛出异常而不是返回部分结果，调用方据此决定回退策略。
        入参规模由调用方限定（在线批量为 SYNC_BATCH_SIZE，缺省 500）。
        """
        ordered_ids = list(dict.fromkeys(int(point_id) for point_id in point_ids))
        if not ordered_ids:
            return {}
        points = self._retrieve_ids_with_retry(ordered_ids, with_vectors=False)
        found: Dict[int, Optional[Dict[str, Any]]] = {}
        for point in points:
            found[int(point.id)] = point.payload or {}
        return {point_id: found.get(point_id) for point_id in ordered_ids}

    def get_point_data(self, point_id: int) -> Optional[Dict[str, Any]]:
        points = self._retrieve_with_retry(point_id=point_id, with_vectors=True)
        if not points:
            return None
        vector = points[0].vector
        if isinstance(vector, dict):
            vector = vector.get("")
        return {"payload": points[0].payload or {}, "vector": vector}

    def _retrieve_with_retry(self, point_id: int, with_vectors: bool):
        """Retry bounded transient transport failures while reading one point."""
        return self._retrieve_ids_with_retry([point_id], with_vectors)

    def _retrieve_ids_with_retry(self, point_ids: Sequence[int], with_vectors: bool):
        """Retry bounded transient transport failures while reading one or more points.

        单点与批量共用同一套重试语义（相同的可重试判定与退避次数），批量读取重试耗尽后
        整体抛出，不会把"部分命中"当作成功返回。
        """
        ids = list(point_ids)
        for attempt in range(self._point_read_retry_attempts):
            try:
                return self._client.retrieve(
                    collection_name=self._collection,
                    ids=ids,
                    with_payload=True,
                    with_vectors=with_vectors,
                )
            except Exception as exc:
                retryable = isinstance(exc, httpx.TransportError)
                if isinstance(exc, UnexpectedResponse):
                    retryable = self._unexpected_response_status(exc) in self._POINT_READ_RETRYABLE_STATUSES
                if not retryable or attempt + 1 >= self._point_read_retry_attempts:
                    raise
                time.sleep(self._point_read_retry_delay_seconds)
        raise RuntimeError("Qdrant point read retry loop exited unexpectedly")

    @classmethod
    def _is_retryable_search_error(cls, exc: Exception) -> bool:
        """Return true only for transient Qdrant/search transport failures.

        qdrant-client wraps httpx timeouts in ResponseHandlingException and
        exposes the original error via ``source``. Walk that short exception
        chain without coupling this repository to one client implementation.
        """
        current: Optional[BaseException] = exc
        seen: set[int] = set()
        while current is not None and id(current) not in seen:
            seen.add(id(current))
            if isinstance(current, (httpx.TransportError, TimeoutError)):
                return True
            if isinstance(current, UnexpectedResponse):
                return cls._unexpected_response_status(current) in cls._POINT_READ_RETRYABLE_STATUSES
            current = getattr(current, "source", None) or getattr(current, "__cause__", None)
        return False

    def _run_search_with_retry(self, operation: Any):
        last_error: Optional[Exception] = None
        for attempt in range(self._search_retry_attempts):
            try:
                return operation()
            except Exception as exc:
                last_error = exc
                if (
                    not self._is_retryable_search_error(exc)
                    or attempt + 1 >= self._search_retry_attempts
                ):
                    raise
                logger.warning(
                    "Qdrant search transient failure; retrying attempt=%s/%s error=%s",
                    attempt + 2,
                    self._search_retry_attempts,
                    type(exc).__name__,
                )
                if self._search_retry_delay_seconds:
                    time.sleep(self._search_retry_delay_seconds)
        if last_error is not None:
            raise last_error
        raise RuntimeError("Qdrant search retry loop exited unexpectedly")

    def upsert_point(self, point_id: int, vector: List[float], payload: Dict[str, Any]) -> None:
        self.upsert_points([(point_id, vector, payload)])

    def upsert_points(self, points: Sequence[tuple[int, List[float], Dict[str, Any]]]) -> None:
        if not points:
            return
        self._require_writable()
        self._client.upsert(
            collection_name=self._collection,
            points=[
                qm.PointStruct(
                    id=point_id,
                    vector=vector,
                    payload=payload,
                )
                for point_id, vector, payload in points
            ],
            wait=True,
        )

    def set_payload(self, point_id: int, payload: Dict[str, Any]) -> None:
        self._require_writable()
        self._client.set_payload(
            collection_name=self._collection,
            payload=payload,
            points=[point_id],
            wait=True,
        )

    def delete_points(self, point_ids: Sequence[int]) -> None:
        if not point_ids:
            return
        self._require_writable()
        self._client.delete(
            collection_name=self._collection,
            points_selector=qm.PointIdsList(points=list(point_ids)),
            wait=True,
        )

    def _build_filter(
        self,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[Sequence[int]] = None,
        roles: Optional[Sequence[int]] = None,
        source_type: Optional[int] = None,
        source_types: Optional[Sequence[int]] = None,
        product_status: Optional[int] = 1,
    ) -> qm.Filter:
        must: List[qm.FieldCondition] = []
        must_not: List[qm.FieldCondition] = []
        must.append(qm.FieldCondition(key="doc_valid", match=qm.MatchValue(value=True)))
        must_not.append(qm.FieldCondition(key="source_type", match=qm.MatchValue(value=9)))
        if owner_user_id is not None:
            must.append(qm.FieldCondition(key="owner_user_id", match=qm.MatchValue(value=owner_user_id)))
        if owner_user_ids:
            normalized_owner_user_ids = list(owner_user_ids)
            if len(normalized_owner_user_ids) == 1:
                must.append(
                    qm.FieldCondition(
                        key="owner_user_id",
                        match=qm.MatchValue(value=normalized_owner_user_ids[0]),
                    )
                )
            else:
                must.append(
                    qm.FieldCondition(
                        key="owner_user_id",
                        match=qm.MatchAny(any=normalized_owner_user_ids),
                    )
                )
        if product_status is not None:
            must.append(qm.FieldCondition(key="product_status", match=qm.MatchValue(value=product_status)))
        if roles:
            must.append(qm.FieldCondition(key="role", match=qm.MatchAny(any=list(roles))))
        if source_types:
            must.append(qm.FieldCondition(key="source_type", match=qm.MatchAny(any=list(source_types))))
        elif source_type is not None:
            must.append(qm.FieldCondition(key="source_type", match=qm.MatchValue(value=source_type)))
        return qm.Filter(must=must, must_not=must_not)

    def _format_hits(self, hits: Sequence[Any]) -> List[Dict[str, Any]]:
        out: List[Dict[str, Any]] = []
        for h in hits:
            out.append(
                {
                    "id": h.id,
                    "score": h.score,
                    "payload": h.payload or {},
                }
            )
        return out

    def search(
        self,
        vector: List[float],
        top_k: int,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[Sequence[int]] = None,
        roles: Optional[Sequence[int]] = None,
        source_type: Optional[int] = None,
        source_types: Optional[Sequence[int]] = None,
        product_status: Optional[int] = 1,
    ) -> List[Dict[str, Any]]:
        query_filter = self._build_filter(
            owner_user_id=owner_user_id,
            owner_user_ids=owner_user_ids,
            roles=roles,
            source_type=source_type,
            source_types=source_types,
            product_status=product_status,
        )
        hits = self._run_search_with_retry(
            lambda: self._client.search(
                collection_name=self._collection,
                query_vector=vector,
                limit=top_k,
                with_payload=True,
                query_filter=query_filter,
                search_params=self._build_search_params(),
            )
        )
        return self._format_hits(hits)

    def search_batch(
        self,
        vectors: Sequence[List[float]],
        top_k: int,
        owner_user_id: Optional[int] = None,
        owner_user_ids: Optional[Sequence[int]] = None,
        roles: Optional[Sequence[int]] = None,
        source_type: Optional[int] = None,
        source_types: Optional[Sequence[int]] = None,
        product_status: Optional[int] = 1,
    ) -> List[List[Dict[str, Any]]]:
        if not vectors:
            return []
        query_filter = self._build_filter(
            owner_user_id=owner_user_id,
            owner_user_ids=owner_user_ids,
            roles=roles,
            source_type=source_type,
            source_types=source_types,
            product_status=product_status,
        )
        if not hasattr(self._client, "search_batch"):
            return [
                self.search(
                    vector=vector,
                    top_k=top_k,
                    owner_user_id=owner_user_id,
                    owner_user_ids=owner_user_ids,
                    roles=roles,
                    source_type=source_type,
                    source_types=source_types,
                    product_status=product_status,
                )
                for vector in vectors
            ]

        try:
            requests = [
                qm.SearchRequest(
                    vector=vector,
                    filter=query_filter,
                    limit=top_k,
                    with_payload=True,
                    params=self._build_search_params(),
                )
                for vector in vectors
            ]
            batches = self._run_search_with_retry(
                lambda: self._client.search_batch(
                    collection_name=self._collection,
                    requests=requests,
                )
            )
            return [self._format_hits(hits) for hits in batches]
        except Exception as exc:
            if not self._batch_api_is_unsupported(exc):
                raise
            return [
                self.search(
                    vector=vector,
                    top_k=top_k,
                    owner_user_id=owner_user_id,
                    owner_user_ids=owner_user_ids,
                    roles=roles,
                    source_type=source_type,
                    source_types=source_types,
                    product_status=product_status,
                )
                for vector in vectors
            ]

    def search_unfiltered(
        self,
        vector: List[float],
        top_k: int,
        model_key: Optional[str] = None,
        model_version: Optional[str] = None,
        preprocess_version: Optional[str] = None,
    ) -> List[Dict[str, Any]]:
        """Search a canonical collection without business payload filters.

        Canonical points intentionally contain no owner/product visibility
        fields. Authorization and product expansion happen in Java after the
        embedding candidates are returned.
        """
        conditions = []
        for field_name, value in (
            ("model_key", model_key),
            ("model_version", model_version),
            ("preprocess_version", preprocess_version),
        ):
            if value:
                conditions.append(qm.FieldCondition(key=field_name, match=qm.MatchValue(value=value)))
        hits = self._run_search_with_retry(
            lambda: self._client.search(
                collection_name=self._collection,
                query_vector=vector,
                limit=top_k,
                with_payload=True,
                query_filter=qm.Filter(must=conditions) if conditions else None,
                search_params=self._build_search_params(),
            )
        )
        return self._format_hits(hits)

    def search_unfiltered_batch(
        self,
        vectors: Sequence[List[float]],
        top_k: int,
        model_key: Optional[str] = None,
        model_version: Optional[str] = None,
        preprocess_version: Optional[str] = None,
    ) -> List[List[Dict[str, Any]]]:
        if not vectors:
            return []
        if not hasattr(self._client, "search_batch"):
            return [
                self.search_unfiltered(vector, top_k, model_key, model_version, preprocess_version)
                for vector in vectors
            ]
        conditions = []
        for field_name, value in (
            ("model_key", model_key),
            ("model_version", model_version),
            ("preprocess_version", preprocess_version),
        ):
            if value:
                conditions.append(qm.FieldCondition(key=field_name, match=qm.MatchValue(value=value)))
        query_filter = qm.Filter(must=conditions) if conditions else None
        try:
            requests = [
                qm.SearchRequest(
                    vector=vector,
                    limit=top_k,
                    with_payload=True,
                    filter=query_filter,
                    params=self._build_search_params(),
                )
                for vector in vectors
            ]
            batches = self._run_search_with_retry(
                lambda: self._client.search_batch(
                    collection_name=self._collection,
                    requests=requests,
                )
            )
            return [self._format_hits(hits) for hits in batches]
        except Exception as exc:
            if not self._batch_api_is_unsupported(exc):
                raise
            return [
                self.search_unfiltered(vector, top_k, model_key, model_version, preprocess_version)
                for vector in vectors
            ]

    def warmup_search(
        self,
        vector: List[float],
        model_key: Optional[str] = None,
        model_version: Optional[str] = None,
        preprocess_version: Optional[str] = None,
        top_k: int = 1,
        batch_size: int = 1,
        with_payload: bool = False,
    ) -> None:
        """Prime the HTTP pool and the production-shaped HNSW read path.

        The request is read-only. Startup callers may opt into the same batch
        size, candidate limit and payload response used by normal searches so
        disk-backed vector pages are loaded before the API accepts traffic.
        """
        conditions = []
        for field_name, value in (
            ("model_key", model_key),
            ("model_version", model_version),
            ("preprocess_version", preprocess_version),
        ):
            if value:
                conditions.append(
                    qm.FieldCondition(
                        key=field_name,
                        match=qm.MatchValue(value=value),
                    )
                )
        query_filter = qm.Filter(must=conditions) if conditions else None
        normalized_top_k = max(1, int(top_k))
        normalized_batch_size = max(1, min(int(batch_size), 8))
        if normalized_batch_size == 1:
            self._run_search_with_retry(
                lambda: self._client.search(
                    collection_name=self._collection,
                    query_vector=vector,
                    limit=normalized_top_k,
                    with_payload=with_payload,
                    query_filter=query_filter,
                    search_params=self._build_search_params(),
                )
            )
            return

        requests = [
            qm.SearchRequest(
                vector=vector,
                limit=normalized_top_k,
                with_payload=with_payload,
                filter=query_filter,
                params=self._build_search_params(),
            )
            for _ in range(normalized_batch_size)
        ]
        try:
            self._run_search_with_retry(
                lambda: self._client.search_batch(
                    collection_name=self._collection,
                    requests=requests,
                )
            )
        except Exception as exc:
            if not self._batch_api_is_unsupported(exc):
                raise
            for _ in range(normalized_batch_size):
                self._run_search_with_retry(
                    lambda: self._client.search(
                        collection_name=self._collection,
                        query_vector=vector,
                        limit=normalized_top_k,
                        with_payload=with_payload,
                        query_filter=query_filter,
                        search_params=self._build_search_params(),
                    )
                )
