import json
import logging
import time
import urllib.request

try:
    import cv2
    import numpy as np
    from kafka import KafkaConsumer

    from annotation_renderer import encode_jpeg, product_labels, render_annotated_image
    from backend_client import (
        BackendCallbackError,
        fetch_planogram,
        fetch_products,
        send_ai_callback,
        upload_inspection_image,
    )
    from core.compliance_calculator import (
        ComplianceCalculator,
        build_session_kpi_results,
    )
    from core.planogram_comparison import LayoutComparator, normalize_expected_products
    from core.config import config
    from core.pipeline import AnalysisPipeline
    from domain.models import ComparisonItem, ComplianceSummary
    from detector.yolo26_detector import YOLO26Detector
    from recognizer.dino_cosine_recognizer import DinoCosineRecognizer
except ModuleNotFoundError as exc:
    raise SystemExit(
        f"Missing required AI worker dependency: {exc.name}. "
        "Install dependencies with: python -m pip install -r "
        "be/ai-worker/requirements.txt"
    ) from None
except (ImportError, RuntimeError) as exc:
    raise SystemExit(
        "Failed to import AI worker runtime dependencies: "
        f"{exc}. Reinstall packages from be/ai-worker/requirements.txt."
    ) from None

logger = logging.getLogger(__name__)


def configure_logging() -> None:
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(name)s - %(message)s",
    )


def download_image(url: str) -> np.ndarray:
    """Download an image and convert it to an OpenCV RGB array."""
    with urllib.request.urlopen(url, timeout=30) as response:
        image = np.asarray(bytearray(response.read()), dtype="uint8")
    image = cv2.imdecode(image, cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError(f"Downloaded image could not be decoded: {url}")
    return cv2.cvtColor(image, cv2.COLOR_BGR2RGB)


def safe_error_message(exc: Exception, limit: int = 1000) -> str:
    """Create a bounded single-line error detail without sending a traceback."""
    detail = " ".join(str(exc).split()) or "No error detail available"
    message = f"{type(exc).__name__}: {detail}"
    return message[:limit] + ("..." if len(message) > limit else "")


def report_result(
    session_id: str,
    status: str,
    payload: dict | None = None,
    error_msg: str | None = None,
) -> int:
    """Send an AI result and return only after the backend accepts it."""
    data = {
        "sessionId": session_id,
        "status": status,
        "aiModelVersion": config.AI_MODEL_VERSION,
        "processingTimeMs": 0,
    }
    if payload:
        data.update(payload)
    if error_msg:
        data["errorMessage"] = error_msg

    return send_ai_callback(session_id, data)


def map_detected_objects(analyzed_objects: list, image_shape: tuple[int, ...]) -> list[dict]:
    """Map internal ProductPrediction objects to the existing backend DTO shape."""
    image_height, image_width = image_shape[:2]
    payload = []
    for analyzed_object in analyzed_objects:
        prediction = analyzed_object.prediction
        bbox = prediction.bbox
        payload.append(
            {
                "objectID": analyzed_object.detection_id,
                # Keep the existing backend/frontend UNKNOWN representation at
                # this boundary; internally ProductPrediction uses None.
                "productID": prediction.product_id or "UNKNOWN",
                "objectType": analyzed_object.detection.class_name,
                "detectedRowIndex": analyzed_object.detected_row,
                "detectedOrder": analyzed_object.detected_order,
                "bboxX": int(round(bbox.x / image_width * 100)),
                "bboxY": int(round(bbox.y / image_height * 100)),
                "bboxW": int(round(bbox.w / image_width * 100)),
                "bboxH": int(round(bbox.h / image_height * 100)),
                "confidenceScore": prediction.confidence,
            }
        )
    return payload


def map_comparison_results(
    comparison_items: list[ComparisonItem],
    image_shape: tuple[int, ...],
) -> list[dict]:
    """Map comparison results, including bbox-less missing items, to the backend."""
    image_height, image_width = image_shape[:2]
    payload = []
    for item in comparison_items:
        bbox = item.bbox
        payload.append(
            {
                "comparisonID": item.detection_id
                or f"missing:{item.expected_slot_id or 'unpositioned'}",
                "detectionID": item.detection_id,
                "status": item.status.value,
                "productID": item.product_id,
                "expectedRow": item.expected_row,
                "expectedOrder": item.expected_order,
                "expectedQuantity": item.expected_quantity,
                "detectedRow": item.detected_row,
                "detectedOrder": item.detected_order,
                "bboxX": int(round(bbox.x / image_width * 100)) if bbox else None,
                "bboxY": int(round(bbox.y / image_height * 100)) if bbox else None,
                "bboxW": int(round(bbox.w / image_width * 100)) if bbox else None,
                "bboxH": int(round(bbox.h / image_height * 100)) if bbox else None,
                "confidenceScore": item.confidence,
            }
        )
    return payload


def build_completed_payload(
    analyzed_objects: list,
    comparison_items: list[ComparisonItem],
    compliance: ComplianceSummary,
    image_shape: tuple[int, ...],
    processing_time_ms: int,
) -> dict:
    """Build the compatible callback payload from comparison-derived compliance."""
    return {
        "processingTimeMs": processing_time_ms,
        "totalComplianceScore": compliance.compliance_score,
        "complianceGrade": compliance.grade,
        "totalExpected": compliance.total_expected,
        "totalDetected": compliance.total_detected,
        "correctCount": compliance.correct_count,
        "missingCount": compliance.missing_count,
        "misplacedCount": compliance.misplaced_count,
        "unknownCount": compliance.unknown_count,
        "detectedObjects": map_detected_objects(analyzed_objects, image_shape),
        "comparisonResults": map_comparison_results(comparison_items, image_shape),
        "sessionKpiResults": build_session_kpi_results(
            comparison_items,
            compliance,
        ),
    }


def initialize_pipeline() -> tuple[AnalysisPipeline, DinoCosineRecognizer]:
    """Load each model exactly once before connecting to Kafka."""
    logger.info("AI worker starting...")

    detector = YOLO26Detector()
    detector.load_model()

    recognizer = DinoCosineRecognizer()
    recognizer.load_model()

    logger.info("Product recognizer ready (threshold=%.3f)", recognizer.threshold)
    logger.info("Candidate embeddings preloaded: 0 (built per inspection)")

    return AnalysisPipeline(detector, recognizer), recognizer


def create_kafka_consumer() -> KafkaConsumer:
    if not config.KAFKA_BROKER.strip():
        raise ValueError("KAFKA_BROKER is required")
    if not config.KAFKA_TOPIC.strip():
        raise ValueError("KAFKA_TOPIC is required")

    logger.info("Connecting to Kafka broker: %s", config.KAFKA_BROKER)
    try:
        consumer = KafkaConsumer(
            config.KAFKA_TOPIC,
            bootstrap_servers=[config.KAFKA_BROKER],
            auto_offset_reset="earliest",
            enable_auto_commit=True,
            group_id="planogram-ai-worker",
            value_deserializer=lambda value: json.loads(value.decode("utf-8")),
        )
    except Exception as exc:
        raise RuntimeError(
            f"Failed to connect to Kafka broker {config.KAFKA_BROKER!r} "
            f"for topic {config.KAFKA_TOPIC!r}: {exc}"
        ) from exc

    logger.info("Kafka consumer ready: topic=%s", config.KAFKA_TOPIC)
    return consumer


def process_session(
    event: dict,
    pipeline: AnalysisPipeline,
    recognizer: DinoCosineRecognizer,
) -> bool:
    """Process one session and report whether its final callback was accepted."""
    session_id = event.get("sessionId")
    if not session_id:
        logger.warning("Ignoring Kafka message without sessionId")
        return False

    logger.info("Processing session %s", session_id)
    start_time = time.time()

    try:
        image_url = event.get("originalImageUrl")
        if not image_url:
            raise ValueError("Image URL is missing")
        image = download_image(image_url)

        planogram_id = event.get("planogramId")
        if not planogram_id:
            raise ValueError("planogramId is missing")

        planogram = fetch_planogram(str(planogram_id))
        catalog_products = [
            product
            for product in fetch_products()
            if product.get("isActive") is not False
        ]
        product_catalog = {"products": catalog_products}
        logger.info(
            "Recognition catalog loaded: %d active products",
            len(catalog_products),
        )
        recognition_context = recognizer.build_context(
            product_catalog,
            download_image,
        )
        expected_planogram = normalize_expected_products(planogram)

        analyzed_objects = pipeline.run(
            image, recognition_context, expected_planogram
        )
        comparison_items = LayoutComparator().compare(
            expected_planogram,
            analyzed_objects,
        )
        compliance = ComplianceCalculator().calculate(comparison_items)

        annotated_image = render_annotated_image(
            image,
            comparison_items,
            product_labels(product_catalog),
        )
        annotated_bytes = encode_jpeg(annotated_image)
        result_image_url = upload_inspection_image(session_id, annotated_bytes)

        payload = build_completed_payload(
            analyzed_objects,
            comparison_items,
            compliance,
            image.shape,
            int((time.time() - start_time) * 1000),
        )
        payload["mediaAsset"] = {
            "resultImageUrl": result_image_url,
            "fileSize": len(annotated_bytes),
            "imageWidth": int(image.shape[1]),
            "imageHeight": int(image.shape[0]),
            "qualityWarnings": [],
        }
        logger.info("AI pipeline completed for session %s", session_id)
    except Exception as exc:
        error_message = safe_error_message(exc)
        logger.exception("AI pipeline failed for session %s: %s", session_id, error_message)
        logger.info("Sending FAILED callback for session %s", session_id)
        try:
            report_result(session_id, "FAILED", error_msg=error_message)
            logger.info("FAILED callback accepted for session %s", session_id)
        except BackendCallbackError as callback_exc:
            logger.error(
                "AI pipeline and FAILED callback both failed for session %s: %s",
                session_id,
                callback_exc,
            )
        return False

    try:
        report_result(session_id, "COMPLETED", payload)
    except BackendCallbackError as exc:
        logger.error(
            "AI processing succeeded, but result callback failed for session %s: %s",
            session_id,
            exc,
        )
        logger.error("Session %s was not marked completed", session_id)
        return False

    logger.info("Session %s completed successfully", session_id)
    return True


def run_worker() -> None:
    pipeline, recognizer = initialize_pipeline()
    consumer = create_kafka_consumer()

    auth_mode = (
        "JWT token"
        if config.BACKEND_JWT_TOKEN.strip()
        else "username/password"
        if config.BACKEND_USERNAME.strip() and config.BACKEND_PASSWORD
        else "not configured"
    )
    logger.info("Backend URL: %s (authentication: %s)", config.BACKEND_BASE_URL, auth_mode)
    logger.info("AI worker ready. Waiting for messages...")
    for message in consumer:
        process_session(message.value, pipeline, recognizer)


def main() -> int:
    configure_logging()
    try:
        run_worker()
    except (FileNotFoundError, RuntimeError, ValueError) as exc:
        logger.error("AI worker startup failed: %s", exc)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
