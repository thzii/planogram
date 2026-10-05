from enum import Enum

from pydantic import BaseModel, Field

class BoundingBox(BaseModel):
    x: int
    y: int
    w: int
    h: int

    @property
    def center_x(self) -> float:
        return self.x + self.w / 2

    @property
    def center_y(self) -> float:
        return self.y + self.h / 2

    @property
    def bottom(self) -> int:
        return self.y + self.h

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


class CandidateEmbedding(BaseModel):
    """One reference image embedding associated with its owning SKU."""

    product_id: str
    reference_image_id: str | None = None
    image_url: str
    embedding: list[float]


class ProductPrediction(BaseModel):
    """Stable recognition output for one detection.

    bbox uses top-left ``x, y, width, height`` pixels. confidence is a bounded
    recognition score in [0, 1], not a calibrated probability. Unknown products
    use ``product_id=None`` so downstream code can rely on ``is_unknown``.
    """

    bbox: BoundingBox
    product_id: str | None
    confidence: float = Field(ge=0.0, le=1.0)
    is_unknown: bool

class AnalyzedObject(BaseModel):
    detection_id: str
    detection: DetectedObject
    prediction: ProductPrediction
    detected_row: int | None = None
    detected_order: int | None = None


class ComplianceStatus(str, Enum):
    CORRECT = "CORRECT"
    MISPLACED = "MISPLACED"
    MISSING = "MISSING"
    UNKNOWN = "UNKNOWN"


class ExpectedProduct(BaseModel):
    """One expected sequence entry from the backend planogram."""

    slot_id: str
    product_id: str
    expected_row: int = Field(gt=0)
    expected_order: int = Field(gt=0)
    expected_quantity: int | None = Field(default=None, ge=0)


class ComparisonItem(BaseModel):
    """Traceable item-level output for a detection or a missing expectation."""

    status: ComplianceStatus
    product_id: str | None
    detection_id: str | None = None
    expected_slot_id: str | None = None
    expected_row: int | None = None
    expected_order: int | None = None
    expected_quantity: int | None = None
    detected_row: int | None = None
    detected_order: int | None = None
    bbox: BoundingBox | None = None
    confidence: float | None = Field(default=None, ge=0.0, le=1.0)


class ComplianceSummary(BaseModel):
    """Aggregate compliance derived exclusively from comparison items."""

    total_expected: int = Field(ge=0)
    total_detected: int = Field(ge=0)
    correct_count: int = Field(ge=0)
    missing_count: int = Field(ge=0)
    misplaced_count: int = Field(ge=0)
    unknown_count: int = Field(ge=0)
    compliance_score: float = Field(ge=0.0, le=100.0)
    grade: str

