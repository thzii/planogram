import numpy as np
from typing import List, Dict, Union

from matcher.base_matcher import BaseMatcher
from domain.models import RecognitionResult
from core.config import config

class CosineMatcher(BaseMatcher):
    """
    Implementation of product matching using Cosine Similarity on L2-normalized vectors.
    """
    
    def __init__(self):
        self.threshold = config.RECOGNIZER_MATCHING_THRESHOLD

    def match(self, embedding: List[float], candidate_embeddings: Dict[str, Union[List[float], List[List[float]]]]) -> RecognitionResult:
        """
        Calculates dot product (cosine similarity for normalized vectors) between 
        the target embedding and all candidate embeddings.
        """
        if not candidate_embeddings:
            return RecognitionResult(
                product_id="UNKNOWN",
                similarity=0.0,
                is_unknown=True,
                threshold_used=self.threshold
            )

        target_vec = np.asarray(embedding, dtype=np.float64)
        if target_vec.ndim != 1 or not np.all(np.isfinite(target_vec)):
            raise ValueError("Query embedding must be a finite one-dimensional vector")
        
        best_product_id = None
        best_similarity = -1.0
        
        for p_id, raw_references in candidate_embeddings.items():
            ref_array = np.asarray(raw_references, dtype=np.float64)
            if ref_array.ndim == 1:
                ref_array = ref_array.reshape(1, -1)
            if ref_array.ndim != 2 or ref_array.shape[1] != target_vec.size:
                raise ValueError(f"Embedding dimension mismatch for product {p_id}")
            if ref_array.shape[0] == 0 or not np.all(np.isfinite(ref_array)):
                raise ValueError(f"Invalid reference embeddings for product {p_id}")
            # MAX gives every SKU one score regardless of how many references it owns.
            similarity = float(np.max(ref_array @ target_vec))
            
            if similarity > best_similarity:
                best_similarity = similarity
                best_product_id = p_id

        # Threshold check
        is_unknown = best_similarity < self.threshold
        
        return RecognitionResult(
            product_id="UNKNOWN" if is_unknown else best_product_id,
            similarity=best_similarity,
            is_unknown=is_unknown,
            top_candidate_id=best_product_id,
            threshold_used=self.threshold
        )
