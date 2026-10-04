"""Build CosineMatcher candidate_embeddings from Planogram product references."""
from __future__ import annotations

from typing import Callable, Dict, List, Tuple

import numpy as np

from recognizer.base_recognizer import BaseRecognizer


def collect_reference_products(planogram: dict) -> List[Tuple[str, str]]:
    """
    Keep only products with productId and non-empty referenceImageUrl.
    Products without a reference image are skipped explicitly (no fake embeddings).
    """
    selected: List[Tuple[str, str]] = []
    seen: set[str] = set()
    for product in planogram.get("products") or []:
        product_id = product.get("productId")
        raw_url = product.get("referenceImageUrl")
        reference_url = raw_url.strip() if isinstance(raw_url, str) else ""

        if not product_id:
            print("Skip planogram product: missing productId")
            continue
        product_id = str(product_id)
        if not reference_url:
            print(f"Skip product {product_id}: empty/missing referenceImageUrl")
            continue
        if product_id in seen:
            continue
        seen.add(product_id)
        selected.append((product_id, reference_url))
    return selected


def build_candidate_embeddings(
    planogram: dict,
    recognizer: BaseRecognizer,
    download_image_fn: Callable[[str], np.ndarray],
) -> Dict[str, List[float]]:
    """
    Download each reference image, extract one DINOv2 embedding, return
    {productId: embedding} for AnalysisPipeline / CosineMatcher.
    """
    references = collect_reference_products(planogram)
    if not references:
        print("No products with referenceImageUrl; candidate_embeddings={}")
        return {}

    product_ids: List[str] = []
    crops: List[np.ndarray] = []
    for product_id, reference_url in references:
        try:
            crop = download_image_fn(reference_url)
            if crop is None or crop.size == 0:
                raise ValueError("decoded image is empty")
            product_ids.append(product_id)
            crops.append(crop)
        except Exception as exc:
            print(f"Skip product {product_id}: reference download/decode failed: {exc}")

    if not crops:
        print("All reference downloads failed; candidate_embeddings={}")
        return {}

    embeddings = recognizer.extract_embeddings(crops)
    candidates: Dict[str, List[float]] = {}
    for product_id, embedding in zip(product_ids, embeddings):
        candidates[product_id] = embedding

    print(
        f"Built candidate_embeddings for {len(candidates)}/{len(references)} reference products"
    )
    return candidates
