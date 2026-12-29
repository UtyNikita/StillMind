from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.db import Database
from app.main import create_app


class FakeCompleter:
    def __init__(self) -> None:
        self.calls: list[list[dict[str, str]]] = []
        self.content = "A calm reply."
        self.prompt_tokens = 12
        self.completion_tokens = 8
        self.fail = False

    async def complete(self, messages: list[dict[str, str]]) -> dict:
        self.calls.append(messages)
        if self.fail:
            raise RuntimeError("upstream_error")
        return {
            "id": "chatcmpl-test",
            "choices": [{"message": {"role": "assistant", "content": self.content}}],
            "usage": {
                "prompt_tokens": self.prompt_tokens,
                "completion_tokens": self.completion_tokens,
                "total_tokens": self.prompt_tokens + self.completion_tokens,
            },
        }


@pytest.fixture
def settings(tmp_path: Path) -> Settings:
    return Settings(
        OPENAI_API_KEY="sk-test",
        DATABASE_PATH=str(tmp_path / "usage.db"),
        DEVICE_DAILY_REQUEST_LIMIT=3,
        DEVICE_DAILY_TOKEN_LIMIT=10_000,
        IP_RATE_LIMIT_PER_MINUTE=50,
        REGISTER_RATE_LIMIT_PER_HOUR=20,
        GLOBAL_DAILY_TOKEN_BUDGET=1_000_000,
        GLOBAL_DAILY_USD_BUDGET=1.0,
        MAX_TOKENS=100,
        MAX_INPUT_CHARS=200,
        MAX_MESSAGES=4,
        MAX_MESSAGE_CHARS=120,
        APP_CLIENT_ID="",
        TRUST_PROXY=True,
    )


@pytest.fixture
def completer() -> FakeCompleter:
    return FakeCompleter()


@pytest.fixture
def client(settings: Settings, completer: FakeCompleter) -> TestClient:
    db = Database(settings.database_path)
    app = create_app(settings=settings, db=db, completer=completer)
    return TestClient(app)


def register(client: TestClient, install_id: str = "install-1") -> str:
    response = client.post("/v1/register", json={"install_id": install_id})
    assert response.status_code == 200
    token = response.json()["device_token"]
    assert token
    return token


def chat(client: TestClient, token: str, content: str = "Hello", feature: str = "coach", **extra):
    payload = {
        "messages": [
            {"role": "system", "content": "You are calm."},
            {"role": "user", "content": content},
        ],
        "feature": feature,
        **extra,
    }
    return client.post(
        "/v1/chat",
        json=payload,
        headers={"Authorization": f"Bearer {token}"},
    )
