import numpy as np
from typing import List, Dict

from matcher.base_matcher import BaseMatcher
from domain.models import RecognitionResult
from core.config import config

class CosineMatcher(BaseMatcher):
    """
    Implementation of product matching using Cosine Similarity on L2-normalized vectors.
    """
    
    def __init__(self):
        self.threshold = config.RECOGNIZER_MATCHING_THRESHOLD

    def match(self, embedding: List[float], candidate_embeddings: Dict[str, List[float]]) -> RecognitionResult:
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

        target_vec = np.array(embedding)
        
        best_product_id = None
        best_similarity = -1.0
        
        for p_id, ref_vec in candidate_embeddings.items():
            ref_vec_np = np.array(ref_vec)
            # Since vectors are L2-normalized in DINOv2 recognizer, dot product equals cosine similarity
            similarity = float(np.dot(target_vec, ref_vec_np))
            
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
