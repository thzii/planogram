from abc import ABC, abstractmethod
from typing import List, Union
import numpy as np

from domain.models import DetectedObject

class BaseDetector(ABC):
    """
    Abstract base class for all object detectors in the AI Pipeline.
    Ensures that any detector (YOLO26, or future models) adheres to the same contract.
    """
    
    @abstractmethod
    def load_model(self) -> None:
        """Loads the model weights and initializes the inference engine into memory."""
        pass

    @abstractmethod
    def detect(self, image: Union[np.ndarray, str]) -> List[DetectedObject]:
        """
        Runs object detection on the given image.
        
        Args:
            image (Union[np.ndarray, str]): The input image, either as a numpy array (RGB) 
                                            or a file path/URL.
        
        Returns:
            List[DetectedObject]: A list of detected objects containing bounding boxes,
                                  confidences, and class information.
        """
        pass
