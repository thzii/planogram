"""Authenticated calls to the existing Spring Planogram API (JWT Bearer)."""
from __future__ import annotations

from typing import Any, Dict, Optional
from urllib.parse import urljoin

import requests

from core.config import config

_cached_login_token: Optional[str] = None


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
        timeout=10,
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
    response = requests.get(url, headers=auth_headers(), timeout=30)
    response.raise_for_status()
    data = response.json()
    if not isinstance(data, dict):
        raise ValueError("Planogram API returned a non-object JSON payload")
    return data
