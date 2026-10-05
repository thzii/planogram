import numpy as np
from typing import List, Sequence

from matcher.base_matcher import BaseMatcher
from domain.models import CandidateEmbedding, RecognitionResult
from core.config import config

class CosineMatcher(BaseMatcher):
    """
    Implementation of product matching using Cosine Similarity on L2-normalized vectors.
    """
    
    def __init__(self):
        self.threshold = config.RECOGNIZER_MATCHING_THRESHOLD

    def match(
        self,
        embedding: List[float],
        candidate_embeddings: Sequence[CandidateEmbedding],
    ) -> RecognitionResult:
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
        
        product_scores: dict[str, float] = {}
        
        for candidate in candidate_embeddings:
            ref_vec_np = np.array(candidate.embedding)
            # Since vectors are L2-normalized in DINOv2 recognizer, dot product equals cosine similarity
            similarity = float(np.dot(target_vec, ref_vec_np))

            current_score = product_scores.get(candidate.product_id)
            if current_score is None or similarity > current_score:
                product_scores[candidate.product_id] = similarity

        best_product_id = None
        best_similarity = -1.0
        for product_id, product_score in product_scores.items():
            if product_score > best_similarity:
                best_similarity = product_score
                best_product_id = product_id

        # Threshold check
        is_unknown = best_similarity < self.threshold
        
        return RecognitionResult(
            product_id="UNKNOWN" if is_unknown else best_product_id,
            similarity=best_similarity,
            is_unknown=is_unknown,
            top_candidate_id=best_product_id,
            threshold_used=self.threshold
        )
