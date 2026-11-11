#!/usr/bin/env python3
"""Create missing Docker development configuration without replacing existing files."""
from pathlib import Path
import os
import re
import secrets


ROOT = Path(__file__).resolve().parents[2]


def read_properties(path):
    if not path.exists():
        return {}
    return dict(
        line.split("=", 1)
        for raw in path.read_text().splitlines()
        if (line := raw.strip()) and not line.startswith("#") and "=" in line
    )


def write_missing(path, text, secret=False):
    path.parent.mkdir(parents=True, exist_ok=True)
    try:
        fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600 if secret else 0o644)
    except FileExistsError:
        return False
    with os.fdopen(fd, "w") as stream:
        stream.write(text)
    return True


def render(template, values):
    return re.sub(
        r"(?m)^([A-Z][A-Z0-9_]*)=(.*)$",
        lambda match: f"{match[1]}={values.get(match[1], match[2])}",
        template,
    )


def initialize(root=ROOT):
    backend = root / "backend/planogram-backend"
    worker = root / "backend/ai-worker"
    password = secrets.token_urlsafe(24)
    minio_password = secrets.token_urlsafe(24)
    values = {
        "MARIADB_HOST": "mariadb-canonical", "MARIADB_PORT": "3306",
        "MARIADB_DATABASE": "retailvision_dev", "MARIADB_USERNAME": "rv_dev",
        "MARIADB_PASSWORD": password, "CANONICAL_MARIADB_PASSWORD": password,
        "CANONICAL_MARIADB_ROOT_PASSWORD": secrets.token_urlsafe(24),
        "MONGODB_URI": "mongodb://mongodb-dev:27017/retailvision_dev",
        "MINIO_ENDPOINT": "http://minio:9000", "MINIO_ACCESS_KEY": "rv_local",
        "MINIO_SECRET_KEY": minio_password, "MINIO_ROOT_USER": "rv_local",
        "MINIO_ROOT_PASSWORD": minio_password, "MINIO_BUCKET": "retailvision-local",
        "MINIO_PORT": "9000", "MINIO_CONSOLE_PORT": "9001",
        "JWT_SECRET": secrets.token_urlsafe(48),
        "AI_CALLBACK_SECRET": secrets.token_urlsafe(48),
        "KAFKA_BOOTSTRAP_SERVERS": "kafka:9092", "DEV_SEED_ENABLED": "true",
        "DEV_SEED_ADMIN_PASSWORD": secrets.token_urlsafe(24),
        "MAIL_USERNAME": "", "MAIL_PASSWORD": "", "MAIL_FROM": "",
    }
    created = []
    env = backend / ".env"
    if write_missing(env, render((backend / ".env.example").read_text(), values), secret=True):
        created.append(env)
    existing = read_properties(env)
    shared_secret = existing.get("AI_CALLBACK_SECRET", "").strip()
    if len(shared_secret) < 32 or shared_secret.startswith("<"):
        raise ValueError("Backend .env needs a valid AI_CALLBACK_SECRET before worker setup; existing files were preserved.")
    worker_env = worker / ".env"
    worker_values = {
        "AI_CALLBACK_SECRET": shared_secret, "BACKEND_BASE_URL": "http://backend:8080",
        "BACKEND_API_URL": "http://backend:8080/api/inspections/ai-callback",
        "KAFKA_BROKER": "kafka:9092",
    }
    if write_missing(worker_env, render((worker / ".env.example").read_text(), worker_values), secret=True):
        created.append(worker_env)
    if read_properties(worker_env).get("AI_CALLBACK_SECRET", "").strip() != shared_secret:
        raise ValueError("Backend/worker callback secrets differ; existing files were preserved. Synchronize them locally.")
    schema = (backend / "database/schema.sql").read_text()
    schema = re.sub(r"\bretailvision_db\b", "retailvision_dev", schema)
    for path, content in [
        (backend / "database/schema.local.sql", schema),
        (backend / "docker-compose.local.yml", (backend / "docker-compose.local.example.yml").read_text()),
    ]:
        if write_missing(path, content):
            created.append(path)
    return created


if __name__ == "__main__":
    try:
        for path in initialize():
            print(f"Created {path.relative_to(ROOT)}")
        print("Local configuration ready; existing files were preserved. See docs/development/macos.md.")
    except ValueError as error:
        raise SystemExit(str(error)) from error
