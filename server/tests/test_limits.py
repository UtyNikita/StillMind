from fastapi.testclient import TestClient

from app.config import Settings
from app.db import Database
from app.main import create_app
from tests.conftest import FakeCompleter, chat, register


def test_device_daily_request_limit(client: TestClient) -> None:
    token = register(client)
    for _ in range(3):
        response = chat(client, token)
        assert response.status_code == 200
    blocked = chat(client, token)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "daily_limit_reached"


def test_device_daily_token_limit(settings: Settings, completer: FakeCompleter) -> None:
    settings.device_daily_token_limit = 30
    settings.device_daily_request_limit = 40
    completer.prompt_tokens = 20
    completer.completion_tokens = 20
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register(local)
    first = chat(local, token)
    assert first.status_code == 200
    second = chat(local, token)
    assert second.status_code == 429
    assert second.json()["error"]["code"] == "device_token_limit"


def test_ip_rate_limit(settings: Settings, completer: FakeCompleter) -> None:
    settings.ip_rate_limit_per_minute = 2
    settings.device_daily_request_limit = 40
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register(local)
    headers = {"Authorization": f"Bearer {token}", "X-Forwarded-For": "203.0.113.10"}
    payload = {"messages": [{"role": "user", "content": "Hi"}], "feature": "review"}
    assert local.post("/v1/chat", json=payload, headers=headers).status_code == 200
    assert local.post("/v1/chat", json=payload, headers=headers).status_code == 200
    blocked = local.post("/v1/chat", json=payload, headers=headers)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "ip_rate_limited"


def test_global_usd_budget_cap(settings: Settings, completer: FakeCompleter) -> None:
    settings.global_daily_usd_budget = 0.000001
    settings.device_daily_request_limit = 40
    completer.prompt_tokens = 1000
    completer.completion_tokens = 1000
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register(local)
    first = chat(local, token)
    assert first.status_code == 200
    blocked = chat(local, token)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "global_budget_exceeded"


def test_global_token_budget_cap(settings: Settings, completer: FakeCompleter) -> None:
    settings.global_daily_token_budget = 25
    settings.device_daily_request_limit = 40
    completer.prompt_tokens = 20
    completer.completion_tokens = 10
    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    token = register(local)
    first = chat(local, token)
    assert first.status_code == 200
    blocked = chat(local, token)
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "global_budget_exceeded"
