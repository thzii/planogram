from abc import ABC, abstractmethod
from typing import List
import numpy as np

class BaseRecognizer(ABC):
    """
    Abstract base class for visual representation/recognition models.
    """

    @abstractmethod
    def load_model(self) -> None:
        """Loads the model and preprocessing pipeline into memory."""
        pass

    @abstractmethod
    def extract_embeddings(self, crops: List[np.ndarray]) -> List[List[float]]:
        """
        Extracts visual embeddings for a list of cropped images.
        
        Args:
            crops (List[np.ndarray]): A list of image crops (RGB numpy arrays).
            
        Returns:
            List[List[float]]: A list of embedding vectors. The vectors should be L2-normalized 
                               if cosine similarity matching is used downstream.
        """
        pass
