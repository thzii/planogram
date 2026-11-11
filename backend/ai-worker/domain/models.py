from pydantic import BaseModel


class BoundingBox(BaseModel):
    x: int
    y: int
    w: int
    h: int


class DetectedObject(BaseModel):
    bbox: BoundingBox
    confidence: float
    class_id: int
    class_name: str


class Product(BaseModel):
    product_id: str
    product_name: str
    reference_image_url: str | None = None


class RecognitionResult(BaseModel):
    product_id: str  # "UNKNOWN" if no match
    similarity: float
    is_unknown: bool
    top_candidate_id: str | None = None
    threshold_used: float


class AnalyzedObject(BaseModel):
    detection_id: str
    detection: DetectedObject
    embedding: list[float]
    recognition: RecognitionResult | None = None
