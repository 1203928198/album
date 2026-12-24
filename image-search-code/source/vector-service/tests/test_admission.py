import asyncio

import pytest

from app.admission import AdmissionRejected, AsyncAdmissionController, TokenBucketRateLimiter


def test_admission_rejects_when_active_and_queue_are_full():
    async def scenario():
        controller = AsyncAdmissionController(concurrency=1, queue_size=0)
        entered = asyncio.Event()
        release = asyncio.Event()

        async def holder():
            async with controller.slot():
                entered.set()
                await release.wait()

        task = asyncio.create_task(holder())
        await entered.wait()
        with pytest.raises(AdmissionRejected):
            async with controller.slot():
                pass
        release.set()
        await task

    asyncio.run(scenario())


def test_zero_rate_disables_worker_throttling():
    limiter = TokenBucketRateLimiter(rate_per_second=0, burst=1)
    limiter.acquire(100)


def test_admission_snapshot_is_consistent():
    async def scenario():
        controller = AsyncAdmissionController(concurrency=2, queue_size=3)
        assert await controller.snapshot() == {
            "concurrency": 2,
            "queue_size": 3,
            "active": 0,
            "waiting": 0,
        }

    asyncio.run(scenario())
