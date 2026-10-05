import logging

import torch
import torchvision.transforms as T
from typing import List
import numpy as np
from PIL import Image

from recognizer.base_recognizer import BaseRecognizer
from core.config import config

logger = logging.getLogger(__name__)


def resolve_recognizer_device(requested_device: str) -> torch.device:
    requested = requested_device.strip().lower()
    if requested in {"", "auto"}:
        return torch.device("cuda" if torch.cuda.is_available() else "cpu")
    if requested == "cuda" and not torch.cuda.is_available():
        logger.warning("CUDA requested for DINOv2 but unavailable; falling back to CPU")
        return torch.device("cpu")
    if requested == "mps":
        mps = getattr(torch.backends, "mps", None)
        if mps is None or not mps.is_available():
            logger.warning("MPS requested for DINOv2 but unavailable; falling back to CPU")
            return torch.device("cpu")
    if requested not in {"cpu", "cuda", "mps"}:
        raise ValueError(
            f"Unsupported RECOGNIZER_DEVICE={requested_device!r}. "
            "Use auto, cpu, cuda, or mps."
        )
    return torch.device(requested)


class DinoV2Recognizer(BaseRecognizer):
    """
    Implementation of BaseRecognizer using DINOv2.
    """
    
    def __init__(self):
        self.model = None
        self.transform = None
        self.device = resolve_recognizer_device(config.RECOGNIZER_DEVICE)
        
    def load_model(self) -> None:
        """
        Loads the DINOv2 model from torch hub and sets up the preprocessing pipeline.
        """
        if self.model is not None and self.transform is not None:
            logger.info("Embedding model already loaded; reusing %s", config.RECOGNIZER_MODEL_NAME)
            return

        logger.info("Loading embedding model: %s", config.RECOGNIZER_MODEL_NAME)
        logger.info("Embedding device: %s", self.device)
        try:
            # torch.hub caches the repository and weights, so this is loaded once per worker.
            self.model = torch.hub.load(
                "facebookresearch/dinov2",
                config.RECOGNIZER_MODEL_NAME,
                trust_repo=True,
            )
            self.model = self.model.to(self.device)
            self.model.eval()
        except Exception as exc:
            self.model = None
            raise RuntimeError(
                "Failed to load DINOv2 embedding model "
                f"{config.RECOGNIZER_MODEL_NAME!r} on {self.device}: {exc}. "
                "Check internet access or the local torch hub cache."
            ) from exc
        
        # Standard DINOv2 preprocessing
        self.transform = T.Compose([
            T.Resize(256, interpolation=T.InterpolationMode.BICUBIC),
            T.CenterCrop(224),
            T.ToTensor(),
            T.Normalize(mean=(0.485, 0.456, 0.406), std=(0.229, 0.224, 0.225)),
        ])
        logger.info("Embedding model loaded: %s", config.RECOGNIZER_MODEL_NAME)

    @torch.inference_mode()
    def extract_embeddings(self, crops: List[np.ndarray]) -> List[List[float]]:
        """
        Extracts and normalizes embeddings for the given crops.
        """
        if self.model is None or self.transform is None:
            raise RuntimeError("Model is not loaded. Call load_model() first.")
            
        if not crops:
            return []

        # Preprocess crops
        tensors = []
        for crop in crops:
            # Convert numpy array (assumed RGB) to PIL Image for torchvision transforms
            pil_image = Image.fromarray(crop)
            tensor = self.transform(pil_image)
            tensors.append(tensor)
            
        batch_tensor = torch.stack(tensors).to(self.device)
        
        # Forward pass
        embeddings = self.model(batch_tensor)
        
        # Normalize embeddings (L2 normalization for Cosine Similarity)
        embeddings = torch.nn.functional.normalize(embeddings, p=2, dim=1)
        
        # Convert back to list of floats
        return embeddings.cpu().numpy().tolist()
