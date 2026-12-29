import hashlib
import time
from collections import defaultdict, deque
from threading import Lock

from app.config import Settings
from app.db import Database


def sha256_hex(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def estimate_tokens(text: str) -> int:
    return max(1, (len(text) + 3) // 4)


def usd_for(settings: Settings, prompt_tokens: int, completion_tokens: int) -> float:
    return (
        prompt_tokens * settings.input_usd_per_million / 1_000_000
        + completion_tokens * settings.output_usd_per_million / 1_000_000
    )


class SlidingWindowLimiter:
    def __init__(self) -> None:
        self._events: dict[str, deque[float]] = defaultdict(deque)
        self._lock = Lock()

    def allow(self, key: str, limit: int, window_seconds: float) -> bool:
        now = time.monotonic()
        with self._lock:
            bucket = self._events[key]
            cutoff = now - window_seconds
            while bucket and bucket[0] < cutoff:
                bucket.popleft()
            if len(bucket) >= limit:
                return False
            bucket.append(now)
            return True


class LimitGuard:
    def __init__(self, settings: Settings, db: Database) -> None:
        self.settings = settings
        self.db = db
        self.ip_limiter = SlidingWindowLimiter()
        self.register_limiter = SlidingWindowLimiter()

    def check_ip(self, ip: str) -> str | None:
        if not self.ip_limiter.allow(ip, self.settings.ip_rate_limit_per_minute, 60):
            return "ip_rate_limited"
        return None

    def check_register_ip(self, ip: str) -> str | None:
        if not self.register_limiter.allow(ip, self.settings.register_rate_limit_per_hour, 3600):
            return "register_rate_limited"
        return None

    def check_device_and_budget(self, device_id: int, estimated_tokens: int) -> str | None:
        requests, tokens = self.db.device_usage(device_id)
        if requests >= self.settings.device_daily_request_limit:
            return "daily_limit_reached"
        if tokens >= self.settings.device_daily_token_limit:
            return "device_token_limit"
        global_tokens, global_usd = self.db.global_usage()
        if global_tokens >= self.settings.global_daily_token_budget:
            return "global_budget_exceeded"
        if global_usd >= self.settings.global_daily_usd_budget:
            return "global_budget_exceeded"
        # Keep the estimate available for future tighter reservation without
        # blocking the first request of the day.
        _ = estimated_tokens
        return None
