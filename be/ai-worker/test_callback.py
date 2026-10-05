"""Unit tests for reliable AI result callbacks without a live backend or Kafka."""
from __future__ import annotations

import unittest
from unittest.mock import MagicMock, patch

import numpy as np
import requests

import worker
from backend_client import (
    BackendCallbackError,
    send_ai_callback,
    upload_inspection_image,
)
from core.config import config


class BackendCallbackTest(unittest.TestCase):
    @patch("backend_client.auth_headers", return_value={"Authorization": "Bearer test"})
    @patch("backend_client.requests.post")
    def test_uploads_annotated_image_through_media_api(self, post, _auth_headers):
        response = MagicMock(status_code=200, content=b'{"fileUrl":"https://cdn/result.jpg"}')
        response.json.return_value = {"fileUrl": "https://cdn/result.jpg"}
        response.raise_for_status.return_value = None
        post.return_value = response

        result = upload_inspection_image("session-1", b"jpeg-bytes")

        self.assertEqual(result, "https://cdn/result.jpg")
        _, kwargs = post.call_args
        self.assertEqual(kwargs["data"], {"purpose": "INSPECTION_IMAGE"})
        self.assertEqual(kwargs["files"]["file"][1], b"jpeg-bytes")
        self.assertEqual(kwargs["files"]["file"][2], "image/jpeg")

    @patch("backend_client.auth_headers", return_value={"Authorization": "Bearer test"})
    @patch("backend_client.requests.post")
    def test_accepts_2xx_and_uses_configured_timeout(self, post, _auth_headers):
        response = MagicMock(status_code=204)
        response.raise_for_status.return_value = None
        post.return_value = response

        status_code = send_ai_callback("session-1", {"status": "COMPLETED"})

        self.assertEqual(status_code, 204)
        post.assert_called_once_with(
            config.BACKEND_API_URL,
            json={"status": "COMPLETED"},
            headers={"Authorization": "Bearer test"},
            timeout=config.BACKEND_REQUEST_TIMEOUT_SECONDS,
        )

    @patch("backend_client.auth_headers", return_value={"Authorization": "Bearer test"})
    @patch("backend_client.requests.post")
    def test_rejects_http_error_responses(self, post, _auth_headers):
        for status_code in (400, 401, 500):
            with self.subTest(status_code=status_code):
                response = MagicMock(status_code=status_code, text="backend rejected request")
                response.raise_for_status.side_effect = requests.HTTPError(response=response)
                post.return_value = response

                with self.assertRaisesRegex(
                    BackendCallbackError, rf"HTTP {status_code}.*backend rejected request"
                ):
                    send_ai_callback("session-http-error", {"status": "COMPLETED"})

    @patch("backend_client.auth_headers", return_value={"Authorization": "Bearer test"})
    @patch("backend_client.requests.post", side_effect=requests.Timeout("too slow"))
    def test_timeout_is_callback_failure(self, _post, _auth_headers):
        with self.assertRaisesRegex(BackendCallbackError, "timed out"):
            send_ai_callback("session-timeout", {"status": "COMPLETED"})

    @patch("backend_client.auth_headers", return_value={"Authorization": "Bearer test"})
    @patch(
        "backend_client.requests.post",
        side_effect=requests.ConnectionError("connection refused"),
    )
    def test_connection_error_is_callback_failure(self, _post, _auth_headers):
        with self.assertRaisesRegex(BackendCallbackError, "connection failed"):
            send_ai_callback("session-connection", {"status": "COMPLETED"})

    @patch("backend_client.auth_headers", side_effect=RuntimeError("login rejected"))
    def test_authentication_error_is_explicit(self, _auth_headers):
        with self.assertRaisesRegex(BackendCallbackError, "authentication failed"):
            send_ai_callback("session-auth", {"status": "COMPLETED"})


class WorkerCallbackFlowTest(unittest.TestCase):
    @patch("worker.send_ai_callback", return_value=200)
    def test_failed_report_contains_status_and_error_information(self, callback):
        status_code = worker.report_result(
            "session-failed",
            "FAILED",
            error_msg="RuntimeError: inference failed",
        )

        self.assertEqual(status_code, 200)
        callback.assert_called_once()
        session_id, payload = callback.call_args.args
        self.assertEqual(session_id, "session-failed")
        self.assertEqual(payload["status"], "FAILED")
        self.assertEqual(payload["errorMessage"], "RuntimeError: inference failed")
        self.assertEqual(payload["aiModelVersion"], config.AI_MODEL_VERSION)

    @patch("worker.report_result", return_value=200)
    @patch("worker.download_image", side_effect=RuntimeError("image unavailable"))
    def test_ai_failure_sends_failed_callback_with_safe_error(self, _download, report):
        result = worker.process_session(
            self._event(),
            pipeline=MagicMock(),
            recognizer=MagicMock(),
        )

        self.assertFalse(result)
        report.assert_called_once()
        self.assertEqual(report.call_args.args[:2], ("session-1", "FAILED"))
        self.assertIn("RuntimeError: image unavailable", report.call_args.kwargs["error_msg"])

    @patch(
        "worker.report_result",
        side_effect=BackendCallbackError("Callback failed: HTTP 500"),
    )
    @patch("worker.upload_inspection_image", return_value="https://cdn/result.jpg")
    @patch("worker.fetch_products", return_value=[])
    @patch("worker.fetch_planogram", return_value={"products": []})
    @patch("worker.download_image", return_value=np.zeros((10, 10, 3), dtype=np.uint8))
    def test_callback_failure_after_ai_success_does_not_log_completion(
        self,
        _download,
        _fetch_planogram,
        _fetch_products,
        _upload,
        _report,
    ):
        pipeline = MagicMock()
        pipeline.run.return_value = []

        with self.assertLogs("worker", level="INFO") as captured:
            result = worker.process_session(self._event(), pipeline, MagicMock())

        logs = "\n".join(captured.output)
        self.assertFalse(result)
        self.assertIn("AI processing succeeded, but result callback failed", logs)
        self.assertIn("was not marked completed", logs)
        self.assertNotIn("completed successfully", logs)

    @patch("worker.report_result", return_value=200)
    @patch("worker.upload_inspection_image", return_value="https://cdn/result.jpg")
    @patch("worker.fetch_products", return_value=[])
    @patch("worker.fetch_planogram", return_value={"products": []})
    @patch("worker.download_image", return_value=np.zeros((10, 10, 3), dtype=np.uint8))
    def test_worker_logs_completion_only_after_callback_is_accepted(
        self,
        _download,
        _fetch_planogram,
        _fetch_products,
        _upload,
        report,
    ):
        pipeline = MagicMock()
        pipeline.run.return_value = []

        with self.assertLogs("worker", level="INFO") as captured:
            result = worker.process_session(self._event(), pipeline, MagicMock())

        self.assertTrue(result)
        report.assert_called_once()
        self.assertEqual(report.call_args.args[1], "COMPLETED")
        self.assertIn("completed successfully", "\n".join(captured.output))

    @patch("worker.report_result", return_value=200)
    @patch("worker.upload_inspection_image", return_value="https://cdn/result.jpg")
    @patch("worker.fetch_products", return_value=[])
    @patch(
        "worker.fetch_planogram",
        return_value={
            "products": [
                {
                    "planogramProductId": "slot-a",
                    "productId": "A",
                    "expectedRow": 1,
                    "expectedOrder": 1,
                    "expectedQuantity": 10,
                }
            ]
        },
    )
    @patch("worker.download_image", return_value=np.zeros((10, 10, 3), dtype=np.uint8))
    def test_completed_callback_contains_bbox_less_missing_comparison(
        self,
        _download,
        _fetch_planogram,
        _fetch_products,
        _upload,
        report,
    ):
        pipeline = MagicMock()
        pipeline.run.return_value = []

        result = worker.process_session(self._event(), pipeline, MagicMock())

        self.assertTrue(result)
        payload = report.call_args.args[2]
        self.assertEqual(len(payload["comparisonResults"]), 1)
        missing = payload["comparisonResults"][0]
        self.assertEqual(missing["status"], "MISSING")
        self.assertEqual(missing["productID"], "A")
        self.assertEqual((missing["expectedRow"], missing["expectedOrder"]), (1, 1))
        self.assertIsNone(missing["detectionID"])
        self.assertIsNone(missing["bboxX"])
        self.assertEqual(payload["totalComplianceScore"], 0.0)
        self.assertEqual(payload["complianceGrade"], "F")
        self.assertEqual(payload["totalExpected"], 1)
        self.assertEqual(payload["totalDetected"], 0)
        self.assertEqual(payload["missingCount"], 1)
        self.assertEqual(
            payload["mediaAsset"]["resultImageUrl"],
            "https://cdn/result.jpg",
        )

    @patch("worker.report_result", return_value=200)
    @patch("worker.upload_inspection_image", return_value="https://cdn/result.jpg")
    @patch(
        "worker.fetch_products",
        return_value=[
            {
                "productId": "catalog-product",
                "skuCode": "CATALOG-1",
                "isActive": True,
                "referenceImages": [
                    {
                        "referenceImageId": "catalog-ref",
                        "imageUrl": "https://cdn/catalog.jpg",
                    }
                ],
            },
            {
                "productId": "inactive-product",
                "isActive": False,
                "referenceImages": [],
            },
        ],
    )
    @patch(
        "worker.fetch_planogram",
        return_value={
            "products": [
                {
                    "planogramProductId": "slot-a",
                    "productId": "expected-product",
                    "expectedRow": 1,
                    "expectedOrder": 1,
                }
            ]
        },
    )
    @patch("worker.download_image", return_value=np.zeros((10, 10, 3), dtype=np.uint8))
    def test_recognition_uses_active_catalog_not_expected_planogram(
        self,
        _download,
        _fetch_planogram,
        _fetch_products,
        _upload,
        _report,
    ):
        pipeline = MagicMock()
        pipeline.run.return_value = []
        recognizer = MagicMock()
        recognition_context = object()
        recognizer.build_context.return_value = recognition_context

        result = worker.process_session(self._event(), pipeline, recognizer)

        self.assertTrue(result)
        catalog = recognizer.build_context.call_args.args[0]
        self.assertEqual(
            [product["productId"] for product in catalog["products"]],
            ["catalog-product"],
        )
        self.assertIs(pipeline.run.call_args.args[1], recognition_context)
        expected_products = pipeline.run.call_args.args[2]
        self.assertEqual(
            [product.product_id for product in expected_products],
            ["expected-product"],
        )

    @staticmethod
    def _event() -> dict:
        return {
            "sessionId": "session-1",
            "originalImageUrl": "https://example.test/image.jpg",
            "planogramId": "planogram-1",
        }


if __name__ == "__main__":
    unittest.main()
