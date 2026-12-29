from fastapi.responses import JSONResponse


ERROR_MESSAGES = {
    "invalid_token": "Device token is missing or invalid.",
    "unauthorized_client": "Client identifier is missing or invalid.",
    "invalid_request": "The request is not valid.",
    "input_too_large": "The request is too large.",
    "daily_limit_reached": "Daily request limit reached for this device.",
    "device_token_limit": "Daily token limit reached for this device.",
    "ip_rate_limited": "Too many requests from this network. Try again shortly.",
    "register_rate_limited": "Too many registrations from this network. Try again later.",
    "global_budget_exceeded": "The StillMind AI budget for today is used up.",
    "upstream_error": "The AI provider could not complete the request.",
    "server_misconfigured": "The StillMind server is not configured.",
}


def error_response(
    status_code: int,
    code: str,
    extra: dict | None = None,
    headers: dict[str, str] | None = None,
) -> JSONResponse:
    payload = {
        "error": {
            "code": code,
            "message": ERROR_MESSAGES.get(code, "Request failed."),
        }
    }
    if extra:
        payload["error"].update(extra)
    return JSONResponse(status_code=status_code, content=payload, headers=headers)
