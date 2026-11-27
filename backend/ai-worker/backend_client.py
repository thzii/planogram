"""Job-scoped service calls to the Spring Planogram API."""

from __future__ import annotations

import urllib.request
from typing import Any, Dict, Optional, Sequence
from urllib.parse import urljoin, urlsplit

import requests

from core.config import config


def _send(method: str, url: str, **kwargs):
    """Never propagate credential-bearing request/response objects or remote text."""
    try:
        return getattr(requests, method)(url, **kwargs)
    except requests.RequestException as error:
        kind = (
            requests.Timeout
            if isinstance(error, requests.Timeout)
            else (
                requests.ConnectionError
                if isinstance(error, requests.ConnectionError)
                else requests.RequestException
            )
        )
        raise kind("Backend request failed") from None


def _check_response(response):
    try:
        response.raise_for_status()
    except requests.HTTPError:
        safe_response = requests.Response()
        safe_response.status_code = response.status_code
        raise requests.HTTPError(
            f"Backend request failed (HTTP {response.status_code})", response=safe_response
        ) from None
    if isinstance(response.status_code, int) and 300 <= response.status_code < 400:
        raise requests.HTTPError("Backend redirects are not accepted")


def _response_json(response):
    try:
        return response.json()
    except ValueError:
        raise RuntimeError("Backend returned invalid JSON") from None


def _base_url() -> str:
    return config.BACKEND_BASE_URL.rstrip("/") + "/"


def worker_headers(org_id: str) -> Dict[str, str]:
    secret = config.AI_CALLBACK_SECRET.get_secret_value()
    if len(secret) < 32 or not secret.strip():
        raise RuntimeError("AI_CALLBACK_SECRET must be configured with at least 32 characters.")
    if not isinstance(org_id, str) or not org_id.strip():
        raise ValueError("Worker organization is required")
    return {"X-AI-Worker-Secret": secret, "X-Organization-Id": org_id.strip()}


def _worker_request(method: str, url: str, org_id: str, **kwargs):
    response = _send(method, url, headers=worker_headers(org_id), allow_redirects=False, **kwargs)
    _check_response(response)
    return response


def download_media(url: str, org_id: str) -> bytes:
    """Authenticate managed media with job-scoped worker identity, never a user JWT."""
    parsed = urlsplit(url)
    backend = urlsplit(config.BACKEND_BASE_URL)
    managed = parsed.path.startswith("/api/media/files/")
    if managed:
        if parsed.query or parsed.fragment or parsed.username or parsed.password:
            raise ValueError("Invalid managed media URL")
        if parsed.netloc and (parsed.scheme, parsed.netloc) != (backend.scheme, backend.netloc):
            raise ValueError("Managed media URL must use the configured backend")
        if not parsed.netloc and (parsed.scheme or not url.startswith("/api/media/files/")):
            raise ValueError("Invalid managed media URL")
        path_org = parsed.path[len("/api/media/files/") :].split("/", 1)[0]
        if path_org != org_id:
            raise ValueError("Managed media organization does not match the job")
        response = _worker_request("get", urljoin(_base_url(), parsed.path), org_id, timeout=30)
        if not 200 <= response.status_code < 300:
            raise requests.HTTPError("Managed media request was not accepted")
        return response.content
    with urllib.request.urlopen(url, timeout=30) as response:
        return response.read()


def callback_headers(org_id: str) -> Dict[str, str]:
    return worker_headers(org_id)


def report_result(
    session_id: str,
    status: str,
    org_id: str,
    payload: dict | None = None,
    error_msg: str | None = None,
):
    """Return only after the backend accepts persistence; propagate all failures."""
    data = {
        "sessionId": session_id,
        "status": status,
        "aiModelVersion": (
            f"{config.DETECTOR_MODEL_VERSION}-{config.DETECTOR_IMAGE_SIZE}-"
            f"{config.RECOGNIZER_MODEL_NAME}-{config.RECOGNIZER_MODEL_VERSION}-"
            "Cosine-planogram-audit-v4"
        ),
        "processingTimeMs": 0,
    }
    if payload:
        data.update(payload)
    if error_msg:
        data["failureReason"] = error_msg
    _worker_request("post", config.BACKEND_API_URL, org_id, json=data, timeout=10)


def fetch_candidate_embeddings(org_id: str) -> list[dict]:
    """Fetch compatible embeddings only for the job's explicit organization."""
    response = _worker_request(
        "get",
        urljoin(_base_url(), "api/ai/recognition/candidates"),
        org_id,
        params={
            "modelName": config.RECOGNIZER_MODEL_NAME,
            "modelVersion": config.RECOGNIZER_MODEL_VERSION,
            "embeddingType": config.RECOGNIZER_EMBEDDING_TYPE,
            "preprocessingVersion": config.RECOGNIZER_PREPROCESSING_VERSION,
            "vectorDimension": config.RECOGNIZER_VECTOR_DIMENSION,
        },
        timeout=30,
    )
    data = _response_json(response)
    if not isinstance(data, list) or any(not isinstance(candidate, dict) for candidate in data):
        raise ValueError("Embedding candidate API returned an invalid payload")
    return data


def report_embedding_result(
    embedding_id: str,
    status: str,
    org_id: str,
    *,
    model_name: str,
    model_version: str,
    embedding_type: str,
    preprocessing_version: str,
    vector: Optional[Sequence[float]] = None,
    failure_reason: Optional[str] = None,
):
    """Persist a worker result through the job-scoped worker API."""
    data: Dict[str, Any] = {
        "status": status,
        "modelName": model_name,
        "modelVersion": model_version,
        "embeddingType": embedding_type,
        "preprocessingVersion": preprocessing_version,
    }
    if vector is not None:
        data["vector"] = list(vector)
    if failure_reason:
        data["failureReason"] = failure_reason
    url = urljoin(_base_url(), f"api/ai/product-image-embeddings/{embedding_id}/result")
    _worker_request("post", url, org_id, json=data, timeout=30)
