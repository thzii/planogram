from pathlib import Path

from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


AI_WORKER_DIR = Path(__file__).resolve().parents[1]


def resolve_worker_path(value: str) -> str:
    """Resolve relative worker assets against be/ai-worker, not the shell cwd."""
    path = Path(value).expanduser()
    if not path.is_absolute():
        path = AI_WORKER_DIR / path
    return str(path.resolve())

class AppConfig(BaseSettings):
    # Detector Configuration
    DETECTOR_MODEL_PATH: str = str(AI_WORKER_DIR / "yolo26n.pt")
    DETECTOR_CONF_THRESHOLD: float = 0.5
    DETECTOR_IMAGE_SIZE: int = 640
    DETECTOR_DEVICE: str = "auto"  # 'auto', 'cpu', 'cuda', or 'mps'

    # Recognizer Configuration
    RECOGNIZER_MODEL_NAME: str = "dinov2_vits14"
    RECOGNIZER_MATCHING_THRESHOLD: float = 0.60
    RECOGNIZER_DEVICE: str = "auto"
    AI_MODEL_VERSION: str = "YOLO26-DINOv2-Cosine-v1"

    # Spatial assignment
    ROW_GROUPING_CENTER_Y_FACTOR: float = Field(default=0.5, gt=0, le=2.0)

    # Infrastructure
    KAFKA_BROKER: str = "localhost:9092"
    KAFKA_TOPIC: str = "retailvision.inspection.requests"
    BACKEND_BASE_URL: str = "http://localhost:8080"
    BACKEND_API_URL: str = "http://localhost:8080/api/inspections/ai-callback"
    BACKEND_REQUEST_TIMEOUT_SECONDS: float = Field(default=10.0, gt=0)
    # Worker auth: prefer a pre-issued JWT; otherwise login via the existing /api/auth/login flow.
    BACKEND_JWT_TOKEN: str = ""
    BACKEND_USERNAME: str = ""
    BACKEND_PASSWORD: str = ""

    @field_validator("DETECTOR_MODEL_PATH", mode="before")
    @classmethod
    def resolve_detector_model_path(cls, value: object) -> str:
        if value is None or not str(value).strip():
            return str(AI_WORKER_DIR / "yolo26n.pt")
        return resolve_worker_path(str(value).strip())

    model_config = SettingsConfigDict(
        env_file=AI_WORKER_DIR / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

config = AppConfig()
