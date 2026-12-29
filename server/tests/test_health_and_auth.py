from fastapi.testclient import TestClient

from tests.conftest import chat, register


def test_health(client: TestClient) -> None:
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_register_returns_token_and_chat_requires_it(client: TestClient) -> None:
    token = register(client)
    missing = client.post(
        "/v1/chat",
        json={"messages": [{"role": "user", "content": "Hi"}], "feature": "coach"},
    )
    assert missing.status_code == 401
    assert missing.json()["error"]["code"] == "invalid_token"

    invalid = chat(client, "not-a-real-token")
    assert invalid.status_code == 401
    assert invalid.json()["error"]["code"] == "invalid_token"

    ok = chat(client, token)
    assert ok.status_code == 200
    assert ok.json()["choices"][0]["message"]["content"] == "A calm reply."


def test_optional_client_id_header(settings, completer) -> None:
    settings.app_client_id = "stillmind-app"
    from app.db import Database
    from app.main import create_app

    app = create_app(settings=settings, db=Database(settings.database_path), completer=completer)
    local = TestClient(app)
    denied = local.post("/v1/register", json={"install_id": "a"})
    assert denied.status_code == 401
    assert denied.json()["error"]["code"] == "unauthorized_client"

    allowed = local.post(
        "/v1/register",
        json={"install_id": "a"},
        headers={"X-StillMind-Client-Id": "stillmind-app"},
    )
    assert allowed.status_code == 200
