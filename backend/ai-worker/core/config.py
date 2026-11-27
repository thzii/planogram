from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class AppConfig(BaseSettings):
    # Detector Configuration
    DETECTOR_MODEL_PATH: str = "models/sku110k_yolo11m_v1.pt"
    DETECTOR_MODEL_VERSION: str = "YOLO11m-SKU110K-v1"
    DETECTOR_CONF_THRESHOLD: float = 0.5
    # Match the custom SKU-110K model's training/evaluation resolution.
    DETECTOR_IMAGE_SIZE: int = 960
    DETECTOR_MAX_DETECTIONS: int = 1000
    DETECTOR_DEVICE: str = "cpu"  # 'cpu', 'cuda', or 'mps'

    # Recognizer Configuration
    RECOGNIZER_MODEL_NAME: str = "simgcd_dino_vitb16_rpc"
    # Exported artifact identity, persisted with every reference embedding.
    RECOGNIZER_MODEL_VERSION: str = "rpc-c15c7d0897674120"
    RECOGNIZER_EMBEDDING_TYPE: str = "IMAGE_FEATURE"
    RECOGNIZER_PREPROCESSING_VERSION: str = "simgcd-rpc-center-224-v1"
    RECOGNIZER_VECTOR_DIMENSION: int = 768
    RECOGNIZER_ARTIFACT_DIR: str = "models/simgcd_rpc"
    RECOGNIZER_BATCH_SIZE: int = 16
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
