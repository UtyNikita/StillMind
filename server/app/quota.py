from datetime import datetime, timedelta

from app.config import Settings
from app.db import Database

HEADER_REMAINING = "X-StillMind-Remaining"
HEADER_LIMIT = "X-StillMind-Limit"
HEADER_RESET = "X-StillMind-Reset"


def next_reset() -> datetime:
    now = datetime.now().astimezone()
    return (now + timedelta(days=1)).replace(hour=0, minute=0, second=0, microsecond=0)


def snapshot(settings: Settings, db: Database, device_id: int) -> dict[str, int | str]:
    requests, tokens = db.device_usage(device_id)
    limit = int(settings.device_daily_request_limit)
    remaining = max(0, limit - requests)
    if tokens >= settings.device_daily_token_limit:
        remaining = 0
    global_tokens, global_usd = db.global_usage()
    if global_tokens >= settings.global_daily_token_budget or global_usd >= settings.global_daily_usd_budget:
        remaining = 0
    return {
        "remaining": remaining,
        "limit": limit,
        "used": requests,
        "reset": next_reset().isoformat(),
    }


def headers_for(quota: dict[str, int | str]) -> dict[str, str]:
    return {
        HEADER_REMAINING: str(quota["remaining"]),
        HEADER_LIMIT: str(quota["limit"]),
        HEADER_RESET: str(quota["reset"]),
    }
