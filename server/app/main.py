import hashlib
import secrets
import time
from typing import Any

from fastapi import FastAPI, Header, Request, Response
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field, field_validator

from app.config import Settings, get_settings
from app.db import Database
from app.errors import error_response
from app.limits import LimitGuard, estimate_tokens, sha256_hex, usd_for
from app.openai_client import ChatCompleter, OpenAIClient
from app.quota import headers_for, snapshot as quota_snapshot_for


ALLOWED_ROLES = {"system", "user", "assistant"}


class ChatMessage(BaseModel):
    role: str
    content: str

    @field_validator("role")
    @classmethod
    def role_must_be_known(cls, value: str) -> str:
        role = value.strip().lower()
        if role not in ALLOWED_ROLES:
            raise ValueError("unsupported role")
        return role

    @field_validator("content")
    @classmethod
    def content_must_be_text(cls, value: str) -> str:
        if not isinstance(value, str):
            raise ValueError("content must be text")
        return value


class ChatRequest(BaseModel):
    messages: list[ChatMessage] = Field(min_length=1)
    feature: str = "general"
    model: str | None = None
    temperature: float | None = None
    max_tokens: int | None = None


class RegisterRequest(BaseModel):
    install_id: str | None = None


def client_ip(request: Request, trust_proxy: bool) -> str:
    if trust_proxy:
        forwarded = request.headers.get("x-forwarded-for", "")
        if forwarded:
            return forwarded.split(",")[0].strip()
        real_ip = request.headers.get("x-real-ip", "").strip()
        if real_ip:
            return real_ip
    if request.client and request.client.host:
        return request.client.host
    return "unknown"


def hash_prefix(value: str | None) -> str | None:
    if not value:
        return None
    return sha256_hex(value)[:12]


def extract_bearer(authorization: str | None) -> str | None:
    if not authorization:
        return None
    scheme, _, token = authorization.partition(" ")
    if scheme.lower() != "bearer" or not token.strip():
        return None
    return token.strip()


def create_app(
    settings: Settings | None = None,
    db: Database | None = None,
    completer: ChatCompleter | None = None,
) -> FastAPI:
    settings = settings or get_settings()
    db = db or Database(settings.database_path)
    completer = completer or OpenAIClient(settings)
    limits = LimitGuard(settings, db)

    app = FastAPI(title="StillMind proxy", docs_url=None, redoc_url=None)
    app.state.settings = settings
    app.state.db = db
    app.state.completer = completer
    app.state.limits = limits

    def check_client_id(client_id: str | None) -> JSONResponse | None:
        expected = settings.app_client_id.strip()
        if not expected:
            return None
        if (client_id or "").strip() != expected:
            return error_response(401, "unauthorized_client")
        return None

    @app.get("/health")
    async def health() -> dict[str, str]:
        return {"status": "ok"}

    @app.post("/v1/register")
    async def register(
        request: Request,
        body: RegisterRequest | None = None,
        x_stillmind_client_id: str | None = Header(default=None),
    ):
        denied = check_client_id(x_stillmind_client_id)
        if denied:
            return denied
        ip = client_ip(request, settings.trust_proxy)
        limited = limits.check_register_ip(ip)
        if limited:
            db.log_request(
                device_hash_prefix=None,
                ip_hash_prefix=hash_prefix(ip),
                feature="register",
                status=limited,
                http_status=429,
            )
            return error_response(429, limited)
        token = secrets.token_urlsafe(32)
        install_hash = None
        if body and body.install_id:
            install_id = body.install_id.strip()
            if len(install_id) > 128:
                return error_response(400, "invalid_request")
            if install_id:
                install_hash = sha256_hex(install_id)
        db.insert_device(sha256_hex(token), install_hash)
        db.log_request(
            device_hash_prefix=sha256_hex(token)[:12],
            ip_hash_prefix=hash_prefix(ip),
            feature="register",
            status="ok",
            http_status=200,
        )
        return {"device_token": token}

    def authenticate_device(
        authorization: str | None,
        x_stillmind_client_id: str | None,
    ) -> tuple[str, int] | JSONResponse:
        denied = check_client_id(x_stillmind_client_id)
        if denied:
            return denied
        token = extract_bearer(authorization)
        if not token:
            return error_response(401, "invalid_token")
        token_hash = sha256_hex(token)
        device_id = db.find_device_id(token_hash)
        if device_id is None:
            return error_response(401, "invalid_token")
        return token_hash, device_id

    @app.get("/v1/quota")
    async def quota(
        response: Response,
        authorization: str | None = Header(default=None),
        x_stillmind_client_id: str | None = Header(default=None),
    ):
        auth = authenticate_device(authorization, x_stillmind_client_id)
        if isinstance(auth, JSONResponse):
            return auth
        _, device_id = auth
        payload = quota_snapshot_for(settings, db, device_id)
        for key, value in headers_for(payload).items():
            response.headers[key] = value
        return payload

    @app.post("/v1/chat")
    async def chat(
        request: Request,
        response: Response,
        body: ChatRequest,
        authorization: str | None = Header(default=None),
        x_stillmind_client_id: str | None = Header(default=None),
    ):
        started = time.monotonic()
        ip = client_ip(request, settings.trust_proxy)
        feature = (body.feature or "general").strip().lower() or "general"

        def finish(status: str, http_status: int, prompt_tokens: int = 0, completion_tokens: int = 0, device_hash: str | None = None):
            db.log_request(
                device_hash_prefix=device_hash[:12] if device_hash else None,
                ip_hash_prefix=hash_prefix(ip),
                feature=feature,
                status=status,
                http_status=http_status,
                prompt_tokens=prompt_tokens,
                completion_tokens=completion_tokens,
                latency_ms=int((time.monotonic() - started) * 1000),
            )

        denied = check_client_id(x_stillmind_client_id)
        if denied:
            finish("unauthorized_client", 401)
            return denied

        limited_ip = limits.check_ip(ip)
        if limited_ip:
            finish(limited_ip, 429)
            return error_response(429, limited_ip)

        token = extract_bearer(authorization)
        if not token:
            finish("invalid_token", 401)
            return error_response(401, "invalid_token")
        token_hash = sha256_hex(token)
        device_id = db.find_device_id(token_hash)
        if device_id is None:
            finish("invalid_token", 401, device_hash=token_hash)
            return error_response(401, "invalid_token")

        if feature not in settings.allowed_features:
            finish("invalid_request", 400, device_hash=token_hash)
            return error_response(400, "invalid_request")
        if len(body.messages) > settings.max_messages:
            finish("input_too_large", 413, device_hash=token_hash)
            return error_response(413, "input_too_large")

        total_chars = 0
        messages: list[dict[str, str]] = []
        for message in body.messages:
            content = message.content.strip()
            if not content:
                finish("invalid_request", 400, device_hash=token_hash)
                return error_response(400, "invalid_request")
            if len(content) > settings.max_message_chars:
                finish("input_too_large", 413, device_hash=token_hash)
                return error_response(413, "input_too_large")
            total_chars += len(content)
            messages.append({"role": message.role, "content": content})
        if total_chars > settings.max_input_chars:
            finish("input_too_large", 413, device_hash=token_hash)
            return error_response(413, "input_too_large")

        estimated = sum(estimate_tokens(item["content"]) for item in messages) + settings.max_tokens
        blocked = limits.check_device_and_budget(device_id, estimated)
        if blocked:
            finish(blocked, 429, device_hash=token_hash)
            quota_headers = headers_for(quota_snapshot_for(settings, db, device_id))
            return error_response(429, blocked, headers=quota_headers)

        db.reserve_request(device_id)
        try:
            upstream = await completer.complete(messages)
        except RuntimeError as exc:
            code = str(exc) if str(exc) in {"server_misconfigured", "upstream_error"} else "upstream_error"
            status = 503 if code == "server_misconfigured" else 502
            finish(code, status, device_hash=token_hash)
            return error_response(status, code)
        except Exception:
            finish("upstream_error", 502, device_hash=token_hash)
            return error_response(502, "upstream_error")

        content = _extract_content(upstream)
        if not content:
            finish("upstream_error", 502, device_hash=token_hash)
            return error_response(502, "upstream_error")

        usage = upstream.get("usage") or {}
        prompt_tokens = int(usage.get("prompt_tokens") or sum(estimate_tokens(item["content"]) for item in messages))
        completion_tokens = int(usage.get("completion_tokens") or estimate_tokens(content))
        cost = usd_for(settings, prompt_tokens, completion_tokens)
        db.add_usage(device_id, prompt_tokens, completion_tokens, cost)
        finish("ok", 200, prompt_tokens, completion_tokens, token_hash)
        quota_payload = quota_snapshot_for(settings, db, device_id)
        for key, value in headers_for(quota_payload).items():
            response.headers[key] = value
        return {
            "id": upstream.get("id") or f"stillmind-{hashlib.sha256(content.encode()).hexdigest()[:12]}",
            "choices": [
                {
                    "index": 0,
                    "message": {"role": "assistant", "content": content},
                    "finish_reason": "stop",
                }
            ],
            "usage": {
                "prompt_tokens": prompt_tokens,
                "completion_tokens": completion_tokens,
                "total_tokens": prompt_tokens + completion_tokens,
            },
        }

    return app


def _extract_content(payload: dict[str, Any]) -> str:
    choices = payload.get("choices") or []
    if not choices:
        return ""
    message = choices[0].get("message") or {}
    return str(message.get("content") or "").strip()


app = create_app()
