from abc import ABC, abstractmethod
from typing import List, Sequence

from domain.models import CandidateEmbedding, RecognitionResult

class BaseMatcher(ABC):
    """
    Abstract base class for product matching logic.
    Decouples matching algorithms from detector, recognizer, and validation logic.
    """

    @abstractmethod
    def match(
        self,
        embedding: List[float],
        candidate_embeddings: Sequence[CandidateEmbedding],
    ) -> RecognitionResult:
        """
        Matches an extracted embedding against a dictionary of candidate embeddings.
        
        Args:
            embedding (List[float]): The feature vector of the detected object.
            candidate_embeddings: Individual reference embeddings with SKU ownership.
            
        Returns:
            RecognitionResult: The matching result containing product_id (or UNKNOWN), score, etc.
        """
        pass
