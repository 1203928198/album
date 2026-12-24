from __future__ import annotations

import asyncio
from contextlib import asynccontextmanager
import threading
import time
from typing import AsyncIterator


class AdmissionRejected(RuntimeError):
    pass


class AsyncAdmissionController:
    def __init__(self, concurrency: int, queue_size: int):
        self._concurrency = max(1, int(concurrency))
        self._queue_size = max(0, int(queue_size))
        self._semaphore = asyncio.Semaphore(self._concurrency)
        self._lock = asyncio.Lock()
        self._pending = 0
        self._active = 0

    @asynccontextmanager
    async def slot(self) -> AsyncIterator[None]:
        async with self._lock:
            if self._pending >= self._concurrency + self._queue_size:
                raise AdmissionRejected("image search queue is full")
            self._pending += 1

        acquired = False
        try:
            await self._semaphore.acquire()
            acquired = True
            async with self._lock:
                self._active += 1
            yield
        finally:
            async with self._lock:
                self._pending = max(0, self._pending - 1)
                if acquired:
                    self._active = max(0, self._active - 1)
            if acquired:
                self._semaphore.release()

    async def snapshot(self) -> dict[str, int]:
        async with self._lock:
            return {
                "concurrency": self._concurrency,
                "queue_size": self._queue_size,
                "active": self._active,
                "waiting": max(0, self._pending - self._active),
            }


class TokenBucketRateLimiter:
    def __init__(self, rate_per_second: float, burst: int):
        self._rate = max(0.0, float(rate_per_second))
        self._capacity = max(1.0, float(burst))
        self._tokens = self._capacity
        self._updated_at = time.monotonic()
        self._lock = threading.Lock()

    def acquire(self, tokens: int = 1) -> None:
        if self._rate <= 0:
            return
        requested = max(1.0, float(tokens))
        while requested > 0:
            with self._lock:
                now = time.monotonic()
                elapsed = max(0.0, now - self._updated_at)
                self._tokens = min(self._capacity, self._tokens + elapsed * self._rate)
                self._updated_at = now
                consumed = min(requested, self._tokens)
                self._tokens -= consumed
                requested -= consumed
                wait_seconds = requested / self._rate if requested > 0 else 0.0
            if wait_seconds > 0:
                time.sleep(wait_seconds)

    def reconfigure(self, rate_per_second: float, burst: int) -> None:
        """Atomically update rate/burst without interrupting an in-flight worker."""
        with self._lock:
            now = time.monotonic()
            elapsed = max(0.0, now - self._updated_at)
            if self._rate > 0:
                self._tokens = min(self._capacity, self._tokens + elapsed * self._rate)
            self._rate = max(0.0, float(rate_per_second))
            self._capacity = max(1.0, float(burst))
            self._tokens = min(self._tokens, self._capacity)
            self._updated_at = now
