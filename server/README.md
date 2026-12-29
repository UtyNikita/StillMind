# StillMind AI proxy

Small FastAPI service that lets the Android app call `gpt-4o-mini` without shipping the owner's OpenAI key in the APK.

The app talks to this proxy. The proxy holds `OPENAI_API_KEY` in `/opt/stillmind-proxy/.env` and forwards chat requests to OpenAI. Message text is not stored.

## Endpoints

- `GET /health` — liveness
- `POST /v1/register` — anonymous per-install registration; returns a device token (stored hashed)
- `GET /v1/quota` — remaining daily AI requests for the authenticated device; does not consume quota
- `POST /v1/chat` — `{ "messages": [...], "feature": "coach" }` with `Authorization: Bearer <device_token>`

Successful `/v1/chat` responses, daily-limit errors, and `/v1/quota` include:

- `X-StillMind-Remaining` — requests left today
- `X-StillMind-Limit` — daily request cap
- `X-StillMind-Reset` — ISO-8601 time when the daily counters reset

`GET /v1/quota` also returns JSON `{ "remaining", "limit", "used", "reset" }`. Older clients can ignore the new headers and endpoint.

The server always uses `gpt-4o-mini`, a fixed temperature, and a `max_tokens` cap. Client-supplied model, temperature, or max tokens are ignored.

Error bodies use stable codes the app can localize:

- `invalid_token`
- `unauthorized_client`
- `invalid_request`
- `input_too_large`
- `daily_limit_reached`
- `device_token_limit`
- `ip_rate_limited`
- `register_rate_limited`
- `global_budget_exceeded`
- `upstream_error`
- `server_misconfigured`

## Limits (environment variables)

| Name | Default | Meaning |
| --- | --- | --- |
| `OPENAI_API_KEY` | empty | Owner key, required in production |
| `APP_CLIENT_ID` | empty | Optional shared header `X-StillMind-Client-Id`. Weak obfuscation, not security |
| `DEVICE_DAILY_REQUEST_LIMIT` | 40 | Requests per device per day |
| `DEVICE_DAILY_TOKEN_LIMIT` | 80000 | Tokens per device per day |
| `IP_RATE_LIMIT_PER_MINUTE` | 20 | Chat requests per IP per minute |
| `REGISTER_RATE_LIMIT_PER_HOUR` | 8 | Registrations per IP per hour |
| `GLOBAL_DAILY_USD_BUDGET` | 1.0 | Approximate daily spend cap |
| `GLOBAL_DAILY_TOKEN_BUDGET` | 2000000 | Daily token cap |
| `MAX_TOKENS` | 700 | Completion cap sent to OpenAI |
| `MAX_INPUT_CHARS` | 12000 | Total input size |
| `TRUST_PROXY` | true | Read client IP from `X-Forwarded-For` behind Caddy |

Also set a hard usage limit in the OpenAI dashboard.

## Local tests

```bash
cd server
python3 -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
pytest
```

## Docker

The compose service is named `stillmind-proxy`, restarts always, reads `.env`, stores SQLite in `./data`, and publishes only `127.0.0.1:8787`. It also joins the `stillmind-internal` Docker network so an existing Caddy container can reverse-proxy to `stillmind-proxy:8787`.

```bash
cp .env.example .env   # then edit OPENAI_API_KEY
docker compose up -d --build
```

## HTTPS behind the existing Caddy

Ports 80/443 on the Hetzner VPS are likely already used by `deutsch-caddy` in `/opt/deutsch`. Do not edit that project from this repo. Add the snippet yourself:

1. Choose a hostname, for example `stillmind.example.com`, and create a DNS A record to the VPS.
2. Copy `caddy/stillmind.snippet.caddy` into the existing Caddyfile, replacing the example hostname.
3. Attach the existing Caddy container to the proxy network:

```bash
docker network connect stillmind-internal deutsch-caddy
```

4. Reload that Caddy container.

If Caddy cannot join the network, proxy to the host loopback mapping instead (`host.docker.internal:8787` or `172.17.0.1:8787`).

## Standalone Caddy

If ports 80/443 are free:

```bash
# edit caddy/Caddyfile.standalone with the real hostname
docker compose -f docker-compose.yml -f caddy/docker-compose.caddy.yml up -d --build
```
