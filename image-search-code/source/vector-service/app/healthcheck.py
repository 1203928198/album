from __future__ import annotations

import argparse
from pathlib import Path
import sys
import time


def worker_healthy(path: str, timeout_seconds: int) -> bool:
    heartbeat = Path(path)
    if not heartbeat.is_file():
        return False
    age = time.time() - heartbeat.stat().st_mtime
    return age <= max(1, timeout_seconds)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--worker-heartbeat", required=True)
    parser.add_argument("--timeout-seconds", type=int, default=180)
    args = parser.parse_args()
    sys.exit(0 if worker_healthy(args.worker_heartbeat, args.timeout_seconds) else 1)


if __name__ == "__main__":
    main()
