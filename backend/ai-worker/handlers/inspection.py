import time

from backend_client import fetch_candidate_embeddings
from candidate_embeddings import parse_persisted_candidates, require_usable_candidates
from core.audit import audit_planogram
from handlers.media import download_image


def planogram_input_for_event(event: dict) -> dict:
    """Use the immutable creation-time snapshot carried by the tenant-scoped job."""
    snapshot = event.get("inspectionSnapshot")
    if snapshot is None:
        raise ValueError("Inspection job is missing inspectionSnapshot; recreate this legacy job")
    if (
        not isinstance(snapshot, dict)
        or snapshot.get("snapshotVersion") != "inspection-snapshot-v1"
    ):
        raise ValueError("Inspection snapshot version is unsupported")
    if snapshot.get("planogramId") != event.get("planogramId") or snapshot.get(
        "storeId"
    ) != event.get("storeId"):
        raise ValueError("Inspection snapshot identifiers do not match the event")
    products = snapshot.get("products")
    layout = snapshot.get("layout")
    if not isinstance(products, list) or any(
        not isinstance(item, dict) or not item.get("productId") for item in products
    ):
        raise ValueError("Inspection snapshot products are invalid")
    if not isinstance(layout, dict):
        raise ValueError("Inspection snapshot layout is invalid")
    return {
        "planogramId": snapshot.get("planogramId"),
        "storeId": snapshot.get("storeId"),
        "code": snapshot.get("planogramCode"),
        "name": snapshot.get("planogramName"),
        "zoneCode": snapshot.get("zoneCode"),
        "zoneName": snapshot.get("zoneName"),
        "layout": layout,
        "compliancePolicy": snapshot.get("compliancePolicy"),
        "captureEvidence": snapshot.get("captureEvidence"),
        "shelfGeometry": snapshot.get("shelfGeometry"),
        "products": products,
        "competitorProducts": snapshot.get("competitorProductIds") or [],
        "kpiRules": snapshot.get("kpiRules") or {},
        "targetMetrics": snapshot.get("targetMetrics") or {},
    }


def analyze_inspection_event(event: dict, pipeline, start_time: float) -> dict:
    org_id = event["orgId"]
    # 1. Download Image
    image_url = event.get("originalImageUrl")
    if not image_url:
        raise ValueError("Image URL is missing")

    image = download_image(image_url, org_id)

    planogram_id = event.get("planogramId")
    planogram = planogram_input_for_event(event)
    if planogram.get("planogramId") != str(planogram_id):
        raise ValueError("Planogram response identifier mismatch")
    if planogram.get("storeId") != event.get("storeId"):
        raise ValueError("Planogram store does not match the inspection")
    reference_pool = {p["productId"]: p for p in planogram.get("products") or []}
    candidate_embeddings = require_usable_candidates(
        parse_persisted_candidates(fetch_candidate_embeddings(org_id))
    )
    # Geometry and comparison use original pixel boxes, not rounded percentages.
    geometry = planogram.get("shelfGeometry")
    if geometry is not None:
        from core.comparison.shelves import validate_geometry, zone_pixels

        validate_geometry(geometry, image.shape[1], image.shape[0])
        x1, y1, x2, y2 = zone_pixels(geometry)
        analyzed_objects = pipeline.analyze(image[y1:y2, x1:x2], candidate_embeddings)
        # Restore full-image coordinates for comparison and result overlays.
        for obj in analyzed_objects:
            obj.detection.bbox.x += x1
            obj.detection.bbox.y += y1
    else:
        analyzed_objects = pipeline.analyze(image, candidate_embeddings)
    compliance, placements, compliance_score, recognition_score, kpi_results = audit_planogram(
        planogram, pipeline.comparison_detections(analyzed_objects), candidate_embeddings
    )
    missing_catalog = set(reference_pool) - set(candidate_embeddings)
    if missing_catalog:
        compliance["limitations"].append(
            "Some catalog products lack usable references; unrecognized extras remain unknown."
        )
    for product_result in compliance["products"]:
        product_result["productName"] = reference_pool.get(product_result["productId"], {}).get(
            "productName"
        )

    # 4. Format Output for AiResultRequest
    # Convert bbox pixel → percentage at callback boundary only.
    # Backend DetectedObject.bbox* is Integer; Frontend Results.tsx renders as %.
    image_height, image_width = image.shape[:2]
    detected_objs_payload = []
    for obj in analyzed_objects:
        detected_objs_payload.append(
            {
                "objectID": obj.detection_id,
                "productID": obj.recognition.product_id,
                "objectType": obj.detection.class_name,
                **placements[obj.detection_id],
                "recognitionSimilarity": obj.recognition.similarity,
                "bboxX": int(round(obj.detection.bbox.x / image_width * 100)),
                "bboxY": int(round(obj.detection.bbox.y / image_height * 100)),
                "bboxW": int(round(obj.detection.bbox.w / image_width * 100)),
                "bboxH": int(round(obj.detection.bbox.h / image_height * 100)),
                "confidenceScore": obj.detection.confidence,
            }
        )

    payload = {
        "processingTimeMs": int((time.time() - start_time) * 1000),
        "totalComplianceScore": compliance_score,
        "complianceGrade": None,  # No authoritative grade thresholds exist.
        "recognitionScore": recognition_score,
        "complianceResult": compliance,
        "mediaAsset": {"imageWidth": image_width, "imageHeight": image_height},
        "detectedObjects": detected_objs_payload,
        "sessionKpiResults": kpi_results,
    }

    return payload
