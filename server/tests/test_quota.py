from datetime import datetime

from fastapi.testclient import TestClient

from app.config import Settings
from app.db import Database
from app.main import create_app
from tests.conftest import FakeCompleter, chat, register


def _assert_quota_headers(response, remaining: str, limit: str) -> None:
    assert response.headers["X-StillMind-Remaining"] == remaining
    assert response.headers["X-StillMind-Limit"] == limit
    reset = response.headers["X-StillMind-Reset"]
    parsed = datetime.fromisoformat(reset)
    assert parsed.tzinfo is not None
    assert parsed > datetime.now().astimezone()


def test_quota_requires_device_token(client: TestClient) -> None:
    missing = client.get("/v1/quota")
    assert missing.status_code == 401
    assert missing.json()["error"]["code"] == "invalid_token"

    invalid = client.get("/v1/quota", headers={"Authorization": "Bearer nope"})
    assert invalid.status_code == 401
    assert invalid.json()["error"]["code"] == "invalid_token"


def test_quota_starts_full_and_does_not_consume_requests(client: TestClient) -> None:
    token = register(client)
    first = client.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert first.status_code == 200
    body = first.json()
    assert body["remaining"] == 3
    assert body["limit"] == 3
    assert body["used"] == 0
    _assert_quota_headers(first, "3", "3")

    second = client.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert second.status_code == 200
    assert second.json()["used"] == 0
    assert second.json()["remaining"] == 3


def test_chat_returns_quota_headers_and_quota_tracks_usage(client: TestClient) -> None:
    token = register(client)
    first = chat(client, token)
    assert first.status_code == 200
    _assert_quota_headers(first, "2", "3")

    quota = client.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert quota.status_code == 200
    assert quota.json()["remaining"] == 2
    assert quota.json()["used"] == 1
    assert quota.json()["limit"] == 3


def test_quota_is_zero_when_daily_limit_reached(client: TestClient) -> None:
    token = register(client)
    for _ in range(3):
        assert chat(client, token).status_code == 200
    blocked = chat(client, token)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "daily_limit_reached"
    _assert_quota_headers(blocked, "0", "3")

    quota = client.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert quota.status_code == 200
    assert quota.json()["remaining"] == 0
    assert quota.json()["used"] == 3


def test_quota_optional_client_id_header(settings, completer) -> None:
    settings.app_client_id = "stillmind-app"
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register_with_client_id(local)
    denied = local.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert denied.status_code == 401
    assert denied.json()["error"]["code"] == "unauthorized_client"

    allowed = local.get(
        "/v1/quota",
        headers={
            "Authorization": f"Bearer {token}",
            "X-StillMind-Client-Id": "stillmind-app",
        },
    )
    assert allowed.status_code == 200
    assert allowed.json()["limit"] == 3


def test_quota_zero_when_token_or_budget_exhausted(settings: Settings, completer: FakeCompleter) -> None:
    settings.device_daily_token_limit = 30
    settings.device_daily_request_limit = 40
    completer.prompt_tokens = 20
    completer.completion_tokens = 20
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register(local)
    assert chat(local, token).status_code == 200
    quota = local.get("/v1/quota", headers={"Authorization": f"Bearer {token}"})
    assert quota.status_code == 200
    assert quota.json()["remaining"] == 0
    blocked = chat(local, token)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "device_token_limit"
    assert blocked.headers["X-StillMind-Remaining"] == "0"


def register_with_client_id(client: TestClient) -> str:
    response = client.post(
        "/v1/register",
        json={"install_id": "install-1"},
        headers={"X-StillMind-Client-Id": "stillmind-app"},
    )
    assert response.status_code == 200
    return response.json()["device_token"]
