from functools import lru_cache

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore", populate_by_name=True)

    openai_api_key: str = Field(default="", alias="OPENAI_API_KEY")
    openai_base_url: str = Field(default="https://api.openai.com/v1", alias="OPENAI_BASE_URL")
    openai_timeout_seconds: float = Field(default=40.0, alias="OPENAI_TIMEOUT_SECONDS")

    model: str = "gpt-4o-mini"
    max_tokens: int = Field(default=700, alias="MAX_TOKENS")
    temperature: float = Field(default=0.4, alias="TEMPERATURE")

    max_input_chars: int = Field(default=12_000, alias="MAX_INPUT_CHARS")
    max_messages: int = Field(default=24, alias="MAX_MESSAGES")
    max_message_chars: int = Field(default=8_000, alias="MAX_MESSAGE_CHARS")

    device_daily_request_limit: int = Field(default=40, alias="DEVICE_DAILY_REQUEST_LIMIT")
    device_daily_token_limit: int = Field(default=80_000, alias="DEVICE_DAILY_TOKEN_LIMIT")
    ip_rate_limit_per_minute: int = Field(default=20, alias="IP_RATE_LIMIT_PER_MINUTE")
    register_rate_limit_per_hour: int = Field(default=8, alias="REGISTER_RATE_LIMIT_PER_HOUR")

    global_daily_token_budget: int = Field(default=2_000_000, alias="GLOBAL_DAILY_TOKEN_BUDGET")
    global_daily_usd_budget: float = Field(default=1.0, alias="GLOBAL_DAILY_USD_BUDGET")
    input_usd_per_million: float = Field(default=0.15, alias="INPUT_USD_PER_MILLION")
    output_usd_per_million: float = Field(default=0.60, alias="OUTPUT_USD_PER_MILLION")

    app_client_id: str = Field(default="", alias="APP_CLIENT_ID")
    trust_proxy: bool = Field(default=True, alias="TRUST_PROXY")
    database_path: str = Field(default="data/usage.db", alias="DATABASE_PATH")
    host: str = Field(default="0.0.0.0", alias="HOST")
    port: int = Field(default=8787, alias="PORT")

    allowed_features: tuple[str, ...] = (
        "coach",
        "pause",
        "digest",
        "review",
        "weekly",
        "season",
        "week_draft",
        "reintro",
        "general",
    )


@lru_cache
def get_settings() -> Settings:
    return Settings()
