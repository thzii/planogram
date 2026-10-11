"""Authenticated calls to the existing Spring Planogram API (JWT Bearer)."""
from __future__ import annotations

from typing import Any, Dict, Optional, Sequence
from threading import RLock
from urllib.parse import urljoin
from urllib.parse import urlsplit
import urllib.request

import requests

from core.config import config

_cached_login_token: Optional[str] = None
_auth_lock = RLock()
_login_generation = 0


def _send(method: str, url: str, **kwargs):
    """Never propagate credential-bearing request/response objects or remote text."""
    try:
        return getattr(requests, method)(url, **kwargs)
    except requests.RequestException as error:
        kind = requests.Timeout if isinstance(error, requests.Timeout) else (
            requests.ConnectionError if isinstance(error, requests.ConnectionError) else requests.RequestException)
        raise kind("Backend request failed") from None


def _check_response(response):
    try:
        response.raise_for_status()
    except requests.HTTPError:
        safe_response = requests.Response()
        safe_response.status_code = response.status_code
        raise requests.HTTPError(f"Backend request failed (HTTP {response.status_code})", response=safe_response) from None
    if isinstance(response.status_code, int) and 300 <= response.status_code < 400:
        raise requests.HTTPError("Backend redirects are not accepted")


def _response_json(response):
    try:
        return response.json()
    except ValueError:
        raise RuntimeError("Backend returned invalid JSON") from None


def _base_url() -> str:
    return config.BACKEND_BASE_URL.rstrip("/") + "/"


def resolve_access_token() -> str:
    """
    Use BACKEND_JWT_TOKEN when set. Otherwise obtain accessToken from POST /api/auth/login
    with BACKEND_USERNAME / BACKEND_PASSWORD (same contract as the frontend).
    Does not invent credentials or bypass auth.
    """
    with _auth_lock:
        return _resolve_access_token()


def _resolve_access_token() -> str:
    global _cached_login_token, _login_generation
    static_token = (config.BACKEND_JWT_TOKEN or "").strip()
    if static_token:
        return static_token

    if _cached_login_token:
        return _cached_login_token

    username = (config.BACKEND_USERNAME or "").strip()
    password = config.BACKEND_PASSWORD or ""
    if not username or not password:
        raise RuntimeError(
            "Worker authentication is not configured. Set BACKEND_JWT_TOKEN "
            "or BACKEND_USERNAME and BACKEND_PASSWORD for POST /api/auth/login."
        )

    login_url = urljoin(_base_url(), "api/auth/login")
    _login_generation += 1
    response = _send("post",
        login_url,
        json={"username": username, "password": password},
        timeout=10,
        allow_redirects=False,
    )
    _check_response(response)
    payload = _response_json(response) if response.content else {}
    token = payload.get("accessToken") if isinstance(payload, dict) else None
    if not isinstance(token, str) or not token.strip():
        raise RuntimeError("Login succeeded but response is missing accessToken.")
    _cached_login_token = str(token)
    return _cached_login_token


def _authorized_request(method: str, url: str, *, callback: bool = False, **kwargs):
    global _cached_login_token
    with _auth_lock:
        headers = callback_headers() if callback else auth_headers()
        generation = _login_generation
    response = _send(method, url, headers=headers, allow_redirects=False, **kwargs)
    credentials = (config.BACKEND_USERNAME or "").strip() and config.BACKEND_PASSWORD
    if response.status_code == 401 and not (config.BACKEND_JWT_TOKEN or "").strip() and credentials:
        if callback:
            # F05 also returns 401 for a bad secret. Re-login only when JWT itself is rejected.
            probe = _send("get", urljoin(_base_url(), "api/auth/me"),
                          headers={"Authorization": headers.get("Authorization", "")},
                          timeout=10, allow_redirects=False)
            if probe.status_code != 401:
                _check_response(response)
        with _auth_lock:
            if generation == _login_generation:
                _cached_login_token = None
                resolve_access_token()
            elif not _cached_login_token:
                # A concurrent request already attempted and failed this renewal.
                raise RuntimeError("Worker re-authentication failed")
            headers = callback_headers() if callback else auth_headers()
        response = _send(method, url, headers=headers, allow_redirects=False, **kwargs)
    _check_response(response)
    return response


def auth_headers() -> Dict[str, str]:
    return {"Authorization": f"Bearer {resolve_access_token()}"}


def download_media(url: str) -> bytes:
    """Authenticate only managed backend media; never send JWTs to external URLs."""
    parsed = urlsplit(url)
    backend = urlsplit(config.BACKEND_BASE_URL)
    managed = parsed.path.startswith('/api/media/files/')
    if managed:
        if parsed.query or parsed.fragment or parsed.username or parsed.password:
            raise ValueError('Invalid managed media URL')
        if parsed.netloc and (parsed.scheme, parsed.netloc) != (backend.scheme, backend.netloc):
            raise ValueError('Managed media URL must use the configured backend')
        if not parsed.netloc and (parsed.scheme or not url.startswith('/api/media/files/')):
            raise ValueError('Invalid managed media URL')
        response = _authorized_request("get", urljoin(_base_url(), parsed.path), timeout=30)
        if not 200 <= response.status_code < 300:
            raise requests.HTTPError('Managed media request was not accepted')
        return response.content
    with urllib.request.urlopen(url, timeout=30) as response:
        return response.read()


def callback_headers() -> Dict[str, str]:
    secret = config.AI_CALLBACK_SECRET.get_secret_value()
    if len(secret) < 32 or not secret.strip():
        raise RuntimeError("AI_CALLBACK_SECRET must be configured with at least 32 characters.")
    return {**auth_headers(), "X-AI-Worker-Secret": secret}


def report_result(session_id: str, status: str, payload: dict | None = None, error_msg: str | None = None):
    """Return only after the backend accepts persistence; propagate all failures."""
    data = {'sessionId': session_id, 'status': status,
            'aiModelVersion': 'YOLO11n-SKU110K-640-DINOv2-Cosine-block-compliance-v2', 'processingTimeMs': 0}
    if payload:
        data.update(payload)
    if error_msg:
        data['failureReason'] = error_msg
    _authorized_request("post", config.BACKEND_API_URL, callback=True, json=data, timeout=10)


def fetch_planogram(planogram_id: str) -> Dict[str, Any]:
    url = urljoin(_base_url(), f"api/planograms/{planogram_id}")
    response = _authorized_request("get", url, timeout=30)
    data = _response_json(response)
    if not isinstance(data, dict):
        raise ValueError("Planogram API returned a non-object JSON payload")
    return data


def fetch_products() -> list[dict]:
    """Reuse the authenticated organization catalog so extras can be recognized."""
    response = _authorized_request("get", urljoin(_base_url(), 'api/products'), timeout=30)
    data = _response_json(response)
    if not isinstance(data, list) or any(not isinstance(p, dict) or not p.get('productId') for p in data):
        raise ValueError('Product API returned an invalid catalog')
    return [product for product in data if product.get('isActive') is not False]


def fetch_candidate_embeddings() -> list[dict]:
    """Fetch the authenticated organization's compatible persisted embeddings."""
    response = _authorized_request(
        "get",
        urljoin(_base_url(), "api/ai/recognition/candidates"),
        callback=True,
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
    *,
    model_name: str,
    model_version: str,
    embedding_type: str,
    preprocessing_version: str,
    vector: Optional[Sequence[float]] = None,
    failure_reason: Optional[str] = None,
):
    """Persist a worker result only through the tenant-scoped worker API."""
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
    _authorized_request("post", url, callback=True, json=data, timeout=30)
