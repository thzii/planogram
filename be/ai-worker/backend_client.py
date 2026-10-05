"""Authenticated calls to the existing Spring Planogram API (JWT Bearer)."""
from __future__ import annotations

import logging
from typing import Any, Dict, Optional
from urllib.parse import urljoin

import requests

from core.config import config

logger = logging.getLogger(__name__)

_cached_login_token: Optional[str] = None


class BackendCallbackError(RuntimeError):
    """Raised when the backend did not accept an AI result callback."""


class BackendMediaUploadError(RuntimeError):
    """Raised when the backend did not accept an annotated image upload."""


def _safe_response_body(response: requests.Response | None, limit: int = 500) -> str:
    if response is None:
        return "<unavailable>"
    body = " ".join((response.text or "").split())
    if not body:
        return "<empty>"
    return body[:limit] + ("..." if len(body) > limit else "")


def _base_url() -> str:
    return config.BACKEND_BASE_URL.rstrip("/") + "/"


def resolve_access_token() -> str:
    """
    Use BACKEND_JWT_TOKEN when set. Otherwise obtain accessToken from POST /api/auth/login
    with BACKEND_USERNAME / BACKEND_PASSWORD (same contract as the frontend).
    Does not invent credentials or bypass auth.
    """
    global _cached_login_token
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
    response = requests.post(
        login_url,
        json={"username": username, "password": password},
        timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
    )
    response.raise_for_status()
    payload = response.json() if response.content else {}
    token = payload.get("accessToken") if isinstance(payload, dict) else None
    if not token:
        raise RuntimeError("Login succeeded but response is missing accessToken.")
    _cached_login_token = str(token)
    return _cached_login_token


def auth_headers() -> Dict[str, str]:
    return {"Authorization": f"Bearer {resolve_access_token()}"}


def fetch_planogram(planogram_id: str) -> Dict[str, Any]:
    url = urljoin(_base_url(), f"api/planograms/{planogram_id}")
    response = requests.get(
        url,
        headers=auth_headers(),
        timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
    )
    response.raise_for_status()
    data = response.json()
    if not isinstance(data, dict):
        raise ValueError("Planogram API returned a non-object JSON payload")
    return data


def fetch_products() -> list[Dict[str, Any]]:
    """Fetch the authenticated organization's product recognition catalog."""
    url = urljoin(_base_url(), "api/products")
    response = requests.get(
        url,
        headers=auth_headers(),
        timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
    )
    response.raise_for_status()
    data = response.json()
    if not isinstance(data, list) or any(not isinstance(item, dict) for item in data):
        raise ValueError("Product API returned an invalid JSON payload")
    return data


def upload_inspection_image(session_id: str, image_bytes: bytes) -> str:
    """Upload an annotated JPEG through the existing authenticated media API."""
    endpoint = urljoin(_base_url(), "api/media/upload")
    try:
        response = requests.post(
            endpoint,
            headers=auth_headers(),
            files={
                "file": (
                    f"inspection-{session_id}-annotated.jpg",
                    image_bytes,
                    "image/jpeg",
                )
            },
            data={"purpose": "INSPECTION_IMAGE"},
            timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
        )
        response.raise_for_status()
        payload = response.json() if response.content else {}
    except Exception as exc:
        status_code = getattr(getattr(exc, "response", None), "status_code", "unknown")
        raise BackendMediaUploadError(
            f"Annotated image upload failed for session {session_id}: "
            f"HTTP {status_code} endpoint={endpoint}"
        ) from exc

    file_url = payload.get("fileUrl") if isinstance(payload, dict) else None
    if not file_url:
        raise BackendMediaUploadError(
            f"Annotated image upload response is missing fileUrl for session {session_id}"
        )
    return str(file_url)


def send_ai_callback(session_id: str, payload: Dict[str, Any]) -> int:
    """Send one non-retried callback and return the accepted HTTP status code."""
    endpoint = config.BACKEND_API_URL
    logger.info("Sending callback to backend: session=%s endpoint=%s", session_id, endpoint)

    try:
        headers = auth_headers()
    except Exception as exc:
        raise BackendCallbackError(
            f"Callback authentication failed for session {session_id} "
            f"at {endpoint}: {exc}"
        ) from exc

    response: requests.Response | None = None
    try:
        response = requests.post(
            endpoint,
            json=payload,
            headers=headers,
            timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
        )
        response.raise_for_status()
    except requests.Timeout as exc:
        raise BackendCallbackError(
            f"Callback timed out for session {session_id} at {endpoint} "
            f"after {config.BACKEND_REQUEST_TIMEOUT_SECONDS}s"
        ) from exc
    except requests.ConnectionError as exc:
        raise BackendCallbackError(
            f"Callback connection failed for session {session_id} at {endpoint}: {exc}"
        ) from exc
    except requests.HTTPError as exc:
        failed_response = exc.response if exc.response is not None else response
        status_code = getattr(failed_response, "status_code", "unknown")
        body = _safe_response_body(failed_response)
        raise BackendCallbackError(
            f"Callback failed for session {session_id}: HTTP {status_code} "
            f"endpoint={endpoint} body={body}"
        ) from exc
    except requests.RequestException as exc:
        raise BackendCallbackError(
            f"Callback request failed for session {session_id} at {endpoint}: {exc}"
        ) from exc

    logger.info(
        "Callback accepted: session=%s HTTP %s endpoint=%s",
        session_id,
        response.status_code,
        endpoint,
    )
    return response.status_code
