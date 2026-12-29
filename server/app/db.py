import sqlite3
import threading
from contextlib import contextmanager
from datetime import date, datetime, timezone
from pathlib import Path


SCHEMA = """
CREATE TABLE IF NOT EXISTS devices (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    token_hash TEXT NOT NULL UNIQUE,
    install_id_hash TEXT,
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS device_usage (
    device_id INTEGER NOT NULL,
    day TEXT NOT NULL,
    requests INTEGER NOT NULL DEFAULT 0,
    tokens INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (device_id, day),
    FOREIGN KEY (device_id) REFERENCES devices(id)
);

CREATE TABLE IF NOT EXISTS global_usage (
    day TEXT PRIMARY KEY,
    tokens INTEGER NOT NULL DEFAULT 0,
    usd REAL NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS request_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at TEXT NOT NULL,
    device_hash_prefix TEXT,
    ip_hash_prefix TEXT,
    feature TEXT,
    status TEXT NOT NULL,
    http_status INTEGER NOT NULL,
    prompt_tokens INTEGER NOT NULL DEFAULT 0,
    completion_tokens INTEGER NOT NULL DEFAULT 0,
    latency_ms INTEGER NOT NULL DEFAULT 0
);
"""


class Database:
    def __init__(self, path: str) -> None:
        self.path = path
        self._lock = threading.Lock()
        Path(path).parent.mkdir(parents=True, exist_ok=True)
        with self.connect() as conn:
            conn.executescript(SCHEMA)

    @contextmanager
    def connect(self):
        conn = sqlite3.connect(self.path, check_same_thread=False)
        conn.row_factory = sqlite3.Row
        try:
            yield conn
            conn.commit()
        finally:
            conn.close()

    def today(self) -> str:
        return date.today().isoformat()

    def now_iso(self) -> str:
        return datetime.now(timezone.utc).isoformat()

    def insert_device(self, token_hash: str, install_id_hash: str | None) -> int:
        with self._lock, self.connect() as conn:
            cursor = conn.execute(
                "INSERT INTO devices (token_hash, install_id_hash, created_at) VALUES (?, ?, ?)",
                (token_hash, install_id_hash, self.now_iso()),
            )
            return int(cursor.lastrowid)

    def find_device_id(self, token_hash: str) -> int | None:
        with self.connect() as conn:
            row = conn.execute(
                "SELECT id FROM devices WHERE token_hash = ?",
                (token_hash,),
            ).fetchone()
            return int(row["id"]) if row else None

    def device_usage(self, device_id: int, day: str | None = None) -> tuple[int, int]:
        day = day or self.today()
        with self.connect() as conn:
            row = conn.execute(
                "SELECT requests, tokens FROM device_usage WHERE device_id = ? AND day = ?",
                (device_id, day),
            ).fetchone()
            if not row:
                return 0, 0
            return int(row["requests"]), int(row["tokens"])

    def global_usage(self, day: str | None = None) -> tuple[int, float]:
        day = day or self.today()
        with self.connect() as conn:
            row = conn.execute(
                "SELECT tokens, usd FROM global_usage WHERE day = ?",
                (day,),
            ).fetchone()
            if not row:
                return 0, 0.0
            return int(row["tokens"]), float(row["usd"])

    def reserve_request(self, device_id: int) -> None:
        day = self.today()
        with self._lock, self.connect() as conn:
            conn.execute(
                """
                INSERT INTO device_usage (device_id, day, requests, tokens)
                VALUES (?, ?, 1, 0)
                ON CONFLICT(device_id, day) DO UPDATE SET requests = requests + 1
                """,
                (device_id, day),
            )

    def add_usage(
        self,
        device_id: int,
        prompt_tokens: int,
        completion_tokens: int,
        usd: float,
    ) -> None:
        day = self.today()
        tokens = max(0, prompt_tokens) + max(0, completion_tokens)
        with self._lock, self.connect() as conn:
            conn.execute(
                """
                INSERT INTO device_usage (device_id, day, requests, tokens)
                VALUES (?, ?, 0, ?)
                ON CONFLICT(device_id, day) DO UPDATE SET tokens = tokens + excluded.tokens
                """,
                (device_id, day, tokens),
            )
            conn.execute(
                """
                INSERT INTO global_usage (day, tokens, usd)
                VALUES (?, ?, ?)
                ON CONFLICT(day) DO UPDATE SET
                    tokens = tokens + excluded.tokens,
                    usd = usd + excluded.usd
                """,
                (day, tokens, usd),
            )

    def log_request(
        self,
        *,
        device_hash_prefix: str | None,
        ip_hash_prefix: str | None,
        feature: str | None,
        status: str,
        http_status: int,
        prompt_tokens: int = 0,
        completion_tokens: int = 0,
        latency_ms: int = 0,
    ) -> None:
        with self._lock, self.connect() as conn:
            conn.execute(
                """
                INSERT INTO request_log (
                    created_at, device_hash_prefix, ip_hash_prefix, feature, status,
                    http_status, prompt_tokens, completion_tokens, latency_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    self.now_iso(),
                    device_hash_prefix,
                    ip_hash_prefix,
                    feature,
                    status,
                    http_status,
                    prompt_tokens,
                    completion_tokens,
                    latency_ms,
                ),
            )
