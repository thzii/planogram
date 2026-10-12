import torch
import torchvision.transforms as T
from typing import List
import numpy as np
from PIL import Image

from recognizer.base_recognizer import BaseRecognizer
from core.config import config

class DinoV2Recognizer(BaseRecognizer):
    """
    Implementation of BaseRecognizer using DINOv2.
    """
    
    def __init__(self):
        self.model = None
        self.transform = None
        self.device = torch.device(config.RECOGNIZER_DEVICE)
        
    def load_model(self) -> None:
        """
        Loads the DINOv2 model from torch hub and sets up the preprocessing pipeline.
        """
        if config.RECOGNIZER_PREPROCESSING_VERSION != "dinov2-default-224-v1":
            raise ValueError("Unsupported DINOv2 preprocessing version")
        # The configured Git ref is both loaded and persisted; changing it creates
        # a distinct embedding contract instead of silently mixing vectors.
        repository = f"facebookresearch/dinov2:{config.RECOGNIZER_MODEL_VERSION}"
        self.model = torch.hub.load(repository, config.RECOGNIZER_MODEL_NAME)
        self.model = self.model.to(self.device)
        self.model.eval()
        
        # Standard DINOv2 preprocessing
        self.transform = T.Compose([
            T.Resize(256, interpolation=T.InterpolationMode.BICUBIC),
            T.CenterCrop(224),
            T.ToTensor(),
            T.Normalize(mean=(0.485, 0.456, 0.406), std=(0.229, 0.224, 0.225)),
        ])

    @torch.no_grad()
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
