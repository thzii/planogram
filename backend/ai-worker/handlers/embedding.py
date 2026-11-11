from typing import TYPE_CHECKING

import numpy as np

from backend_client import report_embedding_result
from core.config import config
from handlers.media import download_image

if TYPE_CHECKING:
    from recognizer.dinov2_recognizer import DinoV2Recognizer


def _embedding_contract(event: dict) -> dict:
    contract = {
        "model_name": event.get("modelName"),
        "model_version": event.get("modelVersion"),
        "embedding_type": event.get("embeddingType"),
        "preprocessing_version": event.get("preprocessingVersion"),
    }
    expected = {
        "model_name": config.RECOGNIZER_MODEL_NAME,
        "model_version": config.RECOGNIZER_MODEL_VERSION,
        "embedding_type": config.RECOGNIZER_EMBEDDING_TYPE,
        "preprocessing_version": config.RECOGNIZER_PREPROCESSING_VERSION,
    }
    if contract != expected or event.get("vectorDimension") != config.RECOGNIZER_VECTOR_DIMENSION:
        raise ValueError("Embedding job model contract is incompatible with this worker")
    return contract


def process_embedding_event(event: dict, recognizer: "DinoV2Recognizer") -> None:
    """Generate one real embedding and report READY/FAILED using the event's contract."""
    embedding_id = event.get("embeddingId")
    org_id = event.get("orgId")
    if not embedding_id:
        raise ValueError("Embedding job is missing embeddingId")
    if not isinstance(org_id, str) or not org_id.strip():
        raise ValueError("Embedding job is missing orgId")
    contract = {
        "model_name": event.get("modelName"),
        "model_version": event.get("modelVersion"),
        "embedding_type": event.get("embeddingType"),
        "preprocessing_version": event.get("preprocessingVersion"),
    }
    try:
        contract = _embedding_contract(event)
        image_url = event.get("imageUrl")
        if not image_url:
            raise ValueError("Embedding job is missing imageUrl")
        embeddings = recognizer.extract_embeddings([download_image(image_url, org_id)])
        if len(embeddings) != 1:
            raise ValueError("Recognizer did not return exactly one embedding")
        vector = np.asarray(embeddings[0], dtype=np.float64)
        if vector.ndim != 1 or vector.size != config.RECOGNIZER_VECTOR_DIMENSION:
            raise ValueError("Generated embedding dimension mismatch")
        if not np.all(np.isfinite(vector)) or not np.isclose(
            np.linalg.norm(vector), 1.0, atol=0.01
        ):
            raise ValueError("Generated embedding is invalid or not L2-normalized")
    except Exception as error:
        # A rejected FAILED callback propagates so Kafka does not commit this job.
        report_embedding_result(
            embedding_id, "FAILED", org_id, failure_reason=str(error), **contract
        )
        return
    # Do not convert a callback/network failure into a generation failure. Leaving
    # the offset uncommitted lets the idempotent READY callback be retried.
    report_embedding_result(embedding_id, "READY", org_id, vector=vector.tolist(), **contract)
