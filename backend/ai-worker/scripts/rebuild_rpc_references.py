"""Queue the current RPC embedding contract for active images in one user's org.

Uses existing tenant-scoped APIs; keeps historical embeddings and never edits
database rows directly. Default credentials come from the local backend .env and
are never printed. Start the updated backend and worker before running.
"""

import argparse
import json
import os
import time
from pathlib import Path
from urllib.parse import quote

import requests
from dotenv import dotenv_values

from core.config import config


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--username")
    parser.add_argument("--wait-seconds", type=int, default=180)
    args = parser.parse_args()
    local = dotenv_values(Path(__file__).resolve().parents[2] / "planogram-backend/.env")
    username = args.username or local.get("DEV_SEED_ADMIN_USERNAME", "dev.admin")
    password = os.environ.get("RPC_REBUILD_PASSWORD") or local.get("DEV_SEED_ADMIN_PASSWORD")
    if not password:
        raise SystemExit("Provide RPC_REBUILD_PASSWORD or the local dev admin seed credential")
    session = requests.Session()
    base = args.base_url.rstrip("/") + "/api"

    def api(method, path, **kwargs):
        response = session.request(method, base + path, timeout=30, allow_redirects=False, **kwargs)
        if not 200 <= response.status_code < 300:
            raise RuntimeError(f"API operation {method} failed: HTTP {response.status_code}")
        return response.json()

    login = api("POST", "/auth/login", json={"username": username, "password": password})
    if not login.get("orgId"):
        raise RuntimeError("Use an organization-scoped account, not a system administrator")
    session.headers["Authorization"] = "Bearer " + login["accessToken"]
    pending = []
    expected = {
        "modelName": config.RECOGNIZER_MODEL_NAME,
        "modelVersion": config.RECOGNIZER_MODEL_VERSION,
        "embeddingType": config.RECOGNIZER_EMBEDDING_TYPE,
        "preprocessingVersion": config.RECOGNIZER_PREPROCESSING_VERSION,
        "vectorDimension": config.RECOGNIZER_VECTOR_DIMENSION,
    }
    for product in api("GET", "/products"):
        if not product.get("isActive"):
            continue
        product_path = "/products/" + quote(product["productId"], safe="") + "/images"
        for image in api("GET", product_path):
            if image.get("status") != "ACTIVE":
                continue
            image_path = (
                product_path + "/" + quote(image["productImageId"], safe="") + "/embeddings"
            )
            row = api("POST", image_path)
            if any(row.get(k) != value for k, value in expected.items()):
                raise RuntimeError(
                    "Backend and worker embedding contracts differ; restart backend with the updated configuration"
                )
            if row["status"] == "FAILED":
                row = api("POST", image_path + "/" + quote(row["embeddingId"], safe="") + "/retry")
            pending.append((image_path, row["embeddingId"]))
    deadline = time.monotonic() + args.wait_seconds
    states = {}
    while True:
        states = {}
        for path, embedding_id in pending:
            rows = api("GET", path)
            status = next(
                (r["status"] for r in rows if r["embeddingId"] == embedding_id), "MISSING"
            )
            states[status] = states.get(status, 0) + 1
        if states.get("PROCESSING", 0) == 0 or time.monotonic() >= deadline:
            break
        time.sleep(2)
    print(
        json.dumps(
            {
                "organization": login["orgId"],
                "images": len(pending),
                "states": states,
                "model": config.RECOGNIZER_MODEL_NAME,
                "version": config.RECOGNIZER_MODEL_VERSION,
            }
        )
    )
    if any(states.get(state, 0) for state in ("FAILED", "MISSING", "PROCESSING")):
        raise SystemExit(
            "Some references are not READY; inspect worker logs and rerun this idempotent command"
        )


if __name__ == "__main__":
    main()
