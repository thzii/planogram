"""Build reference embeddings for the current DINOv2/cosine recognizer."""
from __future__ import annotations

import logging
from typing import Callable, List

import numpy as np

from recognizer.base_recognizer import BaseRecognizer
from domain.models import CandidateEmbedding

logger = logging.getLogger(__name__)


def collect_reference_products(product_catalog: dict) -> List[tuple[str, str | None, str]]:
    """
    Collect every unique reference image for every product. New object-list
    references are preferred; legacy referenceImageUrl remains a fallback.
    """
    selected: List[tuple[str, str | None, str]] = []
    seen: set[tuple[str, str]] = set()
    for product in product_catalog.get("products") or []:
        product_id = product.get("productId")
        if not product_id:
            logger.warning("Skipping catalog product with missing productId")
            continue
        product_id = str(product_id)

        references: list[tuple[str | None, str]] = []
        for reference in product.get("referenceImages") or []:
            if not isinstance(reference, dict):
                continue
            raw_url = reference.get("imageUrl")
            reference_url = raw_url.strip() if isinstance(raw_url, str) else ""
            if not reference_url:
                continue
            raw_reference_id = reference.get("referenceImageId")
            reference_id = (
                str(raw_reference_id) if raw_reference_id is not None else None
            )
            references.append((reference_id, reference_url))

        raw_legacy_url = product.get("referenceImageUrl")
        legacy_url = (
            raw_legacy_url.strip() if isinstance(raw_legacy_url, str) else ""
        )
        if legacy_url:
            references.append((None, legacy_url))

        if not references:
            logger.warning("Skipping product %s: missing referenceImageUrl", product_id)
            continue

        for reference_id, reference_url in references:
            deduplication_key = (product_id, reference_url)
            if deduplication_key in seen:
                continue
            seen.add(deduplication_key)
            selected.append((product_id, reference_id, reference_url))
    return selected


def build_candidate_embeddings(
    product_catalog: dict,
    recognizer: BaseRecognizer,
    download_image_fn: Callable[[str], np.ndarray],
) -> List[CandidateEmbedding]:
    """
    Download and encode each reference image independently.
    """
    references = collect_reference_products(product_catalog)
    if not references:
        logger.info("Candidate embeddings loaded: 0 (no reference images)")
        return []

    product_ids: List[str] = []
    reference_ids: List[str | None] = []
    image_urls: List[str] = []
    crops: List[np.ndarray] = []
    for product_id, reference_id, reference_url in references:
        try:
            crop = download_image_fn(reference_url)
            if crop is None or crop.size == 0:
                raise ValueError("decoded image is empty")
            product_ids.append(product_id)
            reference_ids.append(reference_id)
            image_urls.append(reference_url)
            crops.append(crop)
        except Exception as exc:
            logger.warning(
                "Skipping product %s: reference download/decode failed: %s",
                product_id,
                exc,
            )

    if not crops:
        logger.warning("Candidate embeddings loaded: 0 (all reference images failed)")
        return []

    embeddings = recognizer.extract_embeddings(crops)
    candidates = [
        CandidateEmbedding(
            product_id=product_id,
            reference_image_id=reference_id,
            image_url=image_url,
            embedding=embedding,
        )
        for product_id, reference_id, image_url, embedding in zip(
            product_ids,
            reference_ids,
            image_urls,
            embeddings,
        )
    ]

    logger.info(
        "Candidate embeddings loaded: %d/%d references across %d products",
        len(candidates),
        len(references),
        len({candidate.product_id for candidate in candidates}),
    )
    return candidates
