from abc import ABC, abstractmethod
from typing import Dict, List, Union

from domain.models import RecognitionResult


class BaseMatcher(ABC):
    """
    Abstract base class for product matching logic.
    Decouples matching algorithms from detector, recognizer, and validation logic.
    """

    @abstractmethod
    def match(
        self,
        embedding: List[float],
        candidate_embeddings: Dict[str, Union[List[float], List[List[float]]]],
    ) -> RecognitionResult:
        """
        Matches an extracted embedding against a dictionary of candidate embeddings.

        Args:
            embedding (List[float]): The feature vector of the detected object.
            candidate_embeddings (Dict[str, List[float]]): A dictionary mapping product_id to reference embedding.

        Returns:
            RecognitionResult: The matching result containing product_id (or UNKNOWN), score, etc.
        """
        pass
