from typing import Any, Protocol

import httpx

from app.config import Settings


class ChatCompleter(Protocol):
    async def complete(self, messages: list[dict[str, str]]) -> dict[str, Any]:
        ...


class OpenAIClient:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings

    async def complete(self, messages: list[dict[str, str]]) -> dict[str, Any]:
        if not self.settings.openai_api_key:
            raise RuntimeError("server_misconfigured")
        payload = {
            "model": self.settings.model,
            "temperature": self.settings.temperature,
            "max_tokens": self.settings.max_tokens,
            "messages": messages,
        }
        headers = {
            "Authorization": f"Bearer {self.settings.openai_api_key}",
            "Content-Type": "application/json",
        }
        timeout = httpx.Timeout(self.settings.openai_timeout_seconds)
        async with httpx.AsyncClient(timeout=timeout) as client:
            response = await client.post(
                f"{self.settings.openai_base_url.rstrip('/')}/chat/completions",
                json=payload,
                headers=headers,
            )
        if response.status_code >= 400:
            raise RuntimeError("upstream_error")
        return response.json()
