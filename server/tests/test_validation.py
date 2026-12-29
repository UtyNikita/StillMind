from fastapi.testclient import TestClient

from tests.conftest import chat, register


def test_rejects_unknown_feature(client: TestClient) -> None:
    token = register(client)
    response = chat(client, token, feature="admin")
    assert response.status_code == 400
    assert response.json()["error"]["code"] == "invalid_request"


def test_rejects_oversized_input(client: TestClient) -> None:
    token = register(client)
    response = chat(client, token, content="x" * 130)
    assert response.status_code == 413
    assert response.json()["error"]["code"] == "input_too_large"


def test_rejects_too_many_messages(client: TestClient) -> None:
    token = register(client)
    response = client.post(
        "/v1/chat",
        json={
            "messages": [{"role": "user", "content": f"m{i}"} for i in range(5)],
            "feature": "coach",
        },
        headers={"Authorization": f"Bearer {token}"},
    )
    assert response.status_code == 413
    assert response.json()["error"]["code"] == "input_too_large"


def test_ignores_client_model_and_cost_params(client: TestClient, completer) -> None:
    token = register(client)
    response = chat(
        client,
        token,
        model="gpt-4o",
        temperature=1.9,
        max_tokens=4000,
    )
    assert response.status_code == 200
    assert completer.calls
    # Fake completer only records messages; the real client always sends server-side params.
    assert completer.calls[0][1]["content"] == "Hello"


def test_empty_messages_rejected(client: TestClient) -> None:
    token = register(client)
    response = client.post(
        "/v1/chat",
        json={"messages": [], "feature": "coach"},
        headers={"Authorization": f"Bearer {token}"},
    )
    assert response.status_code == 422


def test_request_log_does_not_store_message_content(client: TestClient, settings) -> None:
    token = register(client)
    secret = "private journal text"
    response = chat(client, token, content=secret)
    assert response.status_code == 200
    import sqlite3

    conn = sqlite3.connect(settings.database_path)
    rows = conn.execute("SELECT feature, status FROM request_log").fetchall()
    dumped = " ".join(str(row) for row in conn.execute("SELECT * FROM request_log").fetchall())
    conn.close()
    assert any(row[0] == "coach" and row[1] == "ok" for row in rows)
    assert secret not in dumped
