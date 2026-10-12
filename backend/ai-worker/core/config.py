from pydantic_settings import BaseSettings, SettingsConfigDict
from pydantic import SecretStr

class AppConfig(BaseSettings):
    # Detector Configuration
    DETECTOR_MODEL_PATH: str = "models/sku110k-yolo11-n640.pt"
    DETECTOR_CONF_THRESHOLD: float = 0.5
    DETECTOR_IMAGE_SIZE: int = 640
    DETECTOR_DEVICE: str = "cpu" # 'cpu', 'cuda', or 'mps'

    # Recognizer Configuration
    RECOGNIZER_MODEL_NAME: str = "dinov2_vits14"
    # Git ref used by torch.hub and persisted with every embedding.
    RECOGNIZER_MODEL_VERSION: str = "main"
    RECOGNIZER_EMBEDDING_TYPE: str = "IMAGE_FEATURE"
    RECOGNIZER_PREPROCESSING_VERSION: str = "dinov2-default-224-v1"
    RECOGNIZER_VECTOR_DIMENSION: int = 384
    RECOGNIZER_MATCHING_THRESHOLD: float = 0.85
    RECOGNIZER_DEVICE: str = "cpu"

    # Infrastructure
    KAFKA_BROKER: str = "localhost:9092"
    KAFKA_TOPIC: str = "retailvision.inspection.requests"
    KAFKA_EMBEDDING_TOPIC: str = "retailvision.product-embedding.requests"
    KAFKA_CONSUMER_GROUP: str = "planogram-ai-worker"
    BACKEND_BASE_URL: str = "http://localhost:8080"
    BACKEND_API_URL: str = "http://localhost:8080/api/inspections/ai-callback"
    # Worker auth: prefer a pre-issued JWT; otherwise login via the existing /api/auth/login flow.
    BACKEND_JWT_TOKEN: str = ""
    BACKEND_USERNAME: str = ""
    BACKEND_PASSWORD: str = ""
    # Separate callback trust; application JWT still supplies authenticated tenant context.
    AI_CALLBACK_SECRET: SecretStr = SecretStr("")

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

config = AppConfig()
