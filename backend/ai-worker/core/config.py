from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class AppConfig(BaseSettings):
    # Detector Configuration
    DETECTOR_MODEL_PATH: str = "models/sku110k-yolo11-n640.pt"
    DETECTOR_CONF_THRESHOLD: float = 0.5
    # This SKU110K checkpoint splits large bottle facings into neck/label boxes
    # at 640+. Calibrated at 448 on the local two-shelf bottle regression image.
    # Keep configurable for shelves with smaller, more densely packed products.
    DETECTOR_IMAGE_SIZE: int = 448
    DETECTOR_DEVICE: str = "cpu"  # 'cpu', 'cuda', or 'mps'

    # Recognizer Configuration
    RECOGNIZER_MODEL_NAME: str = "dinov2_vits14"
    # Git ref used by torch.hub and persisted with every embedding.
    RECOGNIZER_MODEL_VERSION: str = "main"
    RECOGNIZER_EMBEDDING_TYPE: str = "IMAGE_FEATURE"
    RECOGNIZER_PREPROCESSING_VERSION: str = "dinov2-default-224-v1"
    RECOGNIZER_VECTOR_DIMENSION: int = 384
    # Cross-scene product crops score much lower than same-image pairs. Accept a
    # plausible match only when it also clearly beats the next product class.
    RECOGNIZER_MATCHING_THRESHOLD: float = 0.35
    RECOGNIZER_MIN_MARGIN: float = 0.05
    RECOGNIZER_DEVICE: str = "cpu"

    # Infrastructure
    KAFKA_BROKER: str = "localhost:9092"
    KAFKA_TOPIC: str = "retailvision.inspection.requests"
    KAFKA_EMBEDDING_TOPIC: str = "retailvision.product-embedding.requests"
    KAFKA_CONSUMER_GROUP: str = "planogram-ai-worker"
    BACKEND_BASE_URL: str = "http://localhost:8080"
    BACKEND_API_URL: str = "http://localhost:8080/api/inspections/ai-callback"
    # Shared service identity. Every request is additionally scoped by the job's orgId.
    AI_CALLBACK_SECRET: SecretStr = SecretStr("")

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


config = AppConfig()
