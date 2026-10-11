"""Unit tests for Planogram → candidate_embeddings bridge (no DINOv2 / Kafka)."""
from __future__ import annotations

import unittest
from unittest.mock import MagicMock, patch

import numpy as np

from candidate_embeddings import build_candidate_embeddings, collect_reference_products
from core.pipeline import AnalysisPipeline


class CollectReferenceProductsTest(unittest.TestCase):
    def test_skips_missing_and_empty_reference_urls(self):
        planogram = {
            "products": [
                {"productId": "p1", "referenceImageUrl": " https://cdn.example/a.jpg "},
                {"productId": "p2", "referenceImageUrl": ""},
                {"productId": "p3", "referenceImageUrl": None},
                {"productId": "p4"},
                {"referenceImageUrl": "https://cdn.example/orphan.jpg"},
                {"productId": "p1", "referenceImageUrl": "https://cdn.example/dup.jpg"},
            ]
        }
        self.assertEqual(
            collect_reference_products(planogram),
            [("p1", "https://cdn.example/a.jpg")],
        )

    def test_empty_products_yields_empty_list(self):
        self.assertEqual(collect_reference_products({}), [])
        self.assertEqual(collect_reference_products({"products": None}), [])


class BuildCandidateEmbeddingsTest(unittest.TestCase):
    def test_builds_map_and_skips_failed_downloads(self):
        planogram = {
            "products": [
                {"productId": "good", "referenceImageUrl": "http://ok/img.jpg"},
                {"productId": "bad", "referenceImageUrl": "http://fail/img.jpg"},
                {"productId": "skip", "referenceImageUrl": ""},
            ]
        }
        crop = np.zeros((8, 8, 3), dtype=np.uint8)

        def download(url: str):
            if "fail" in url:
                raise RuntimeError("404")
            return crop

        recognizer = MagicMock()
        recognizer.extract_embeddings.return_value = [[0.1, 0.2]]

        result = build_candidate_embeddings(planogram, recognizer, download)
        self.assertEqual(result, {"good": [0.1, 0.2]})
        recognizer.extract_embeddings.assert_called_once()
        crops = recognizer.extract_embeddings.call_args[0][0]
        self.assertEqual(len(crops), 1)

    def test_no_fake_embeddings_when_nothing_to_embed(self):
        recognizer = MagicMock()
        result = build_candidate_embeddings({"products": [{"productId": "x"}]}, recognizer, lambda u: None)
        self.assertEqual(result, {})
        recognizer.extract_embeddings.assert_not_called()


class AuthAndFetchTest(unittest.TestCase):
    def test_static_jwt_is_used_without_login(self):
        import backend_client

        backend_client._cached_login_token = None
        with patch.object(backend_client.config, "BACKEND_JWT_TOKEN", "real-jwt"), patch.object(
            backend_client.config, "BACKEND_USERNAME", ""
        ), patch.object(backend_client.config, "BACKEND_PASSWORD", ""), patch.object(
            backend_client.requests, "post"
        ) as post:
            token = backend_client.resolve_access_token()
            self.assertEqual(token, "real-jwt")
            post.assert_not_called()

    def test_login_uses_existing_auth_contract(self):
        import backend_client

        backend_client._cached_login_token = None
        with patch.object(backend_client.config, "BACKEND_JWT_TOKEN", ""), patch.object(
            backend_client.config, "BACKEND_USERNAME", "worker"
        ), patch.object(backend_client.config, "BACKEND_PASSWORD", "secret"), patch.object(
            backend_client.config, "BACKEND_BASE_URL", "http://localhost:8080"
        ), patch.object(backend_client.requests, "post") as post:
            response = MagicMock()
            response.content = b'{"accessToken":"from-login"}'
            response.json.return_value = {"accessToken": "from-login"}
            post.return_value = response
            token = backend_client.resolve_access_token()
            self.assertEqual(token, "from-login")
            post.assert_called_once()
            args, kwargs = post.call_args
            self.assertEqual(args[0], "http://localhost:8080/api/auth/login")
            self.assertEqual(kwargs["json"], {"username": "worker", "password": "secret"})

    def test_missing_credentials_do_not_bypass_auth(self):
        import backend_client

        backend_client._cached_login_token = None
        with patch.object(backend_client.config, "BACKEND_JWT_TOKEN", ""), patch.object(
            backend_client.config, "BACKEND_USERNAME", ""
        ), patch.object(backend_client.config, "BACKEND_PASSWORD", ""):
            with self.assertRaises(RuntimeError):
                backend_client.resolve_access_token()

    def test_fetch_planogram_sends_bearer_header(self):
        import backend_client

        with patch.object(backend_client, "auth_headers", return_value={"Authorization": "Bearer abc"}), patch.object(
            backend_client.requests, "get"
        ) as get, patch.object(backend_client.config, "BACKEND_BASE_URL", "http://localhost:8080"):
            response = MagicMock()
            response.json.return_value = {"planogramId": "pg-1", "products": []}
            get.return_value = response
            data = backend_client.fetch_planogram("pg-1")
            self.assertEqual(data["planogramId"], "pg-1")
            get.assert_called_once()
            args, kwargs = get.call_args
            self.assertEqual(args[0], "http://localhost:8080/api/planograms/pg-1")
            self.assertEqual(kwargs["headers"]["Authorization"], "Bearer abc")


class PipelineContractTest(unittest.TestCase):
    def test_pipeline_accepts_built_candidate_map(self):
        detector = MagicMock()
        detector.detect.return_value = []
        recognizer = MagicMock()
        matcher = MagicMock()
        pipeline = AnalysisPipeline(detector, recognizer, matcher)
        image = np.zeros((16, 16, 3), dtype=np.uint8)
        objects, score, kpis = pipeline.run(image, {"p1": [1.0, 0.0]}, [])
        self.assertEqual(objects, [])
        self.assertIsNone(score)  # No expectations cannot yield a compliance score.
        self.assertTrue(kpis)


class InspectionSnapshotBridgeTest(unittest.TestCase):
    def test_snapshot_is_used_without_fetching_mutable_planogram(self):
        import worker

        event = {
            "planogramId": "pg-1",
            "storeId": "store-1",
            "inspectionSnapshot": {
                "snapshotVersion": "inspection-snapshot-v1",
                "planogramId": "pg-1",
                "storeId": "store-1",
                "planogramName": "Frozen name",
                "layout": {"rows": 1, "columns": 2},
                "products": [{"planogramProductId": "block-1", "productId": "p1",
                              "skuCode": "SKU-OLD", "productName": "Frozen product",
                              "expectedRow": 1, "expectedOrder": 1, "expectedQuantity": 2}],
                "competitorProductIds": [],
                "kpiRules": {},
                "targetMetrics": {},
            },
        }
        with patch.object(worker, "fetch_planogram") as fetch:
            result = worker.planogram_input_for_event(event)
        fetch.assert_not_called()
        self.assertEqual(result["name"], "Frozen name")
        self.assertEqual(result["products"][0]["skuCode"], "SKU-OLD")

    def test_legacy_event_retains_mutable_fetch_fallback(self):
        import worker

        with patch.object(worker, "fetch_planogram", return_value={"planogramId": "pg-legacy"}) as fetch:
            result = worker.planogram_input_for_event({"planogramId": "pg-legacy"})
        fetch.assert_called_once_with("pg-legacy")
        self.assertEqual(result["planogramId"], "pg-legacy")

    def test_mismatched_snapshot_identifiers_are_rejected(self):
        import worker

        event = {"planogramId": "pg-1", "storeId": "store-1", "inspectionSnapshot": {
            "snapshotVersion": "inspection-snapshot-v1", "planogramId": "pg-other",
            "storeId": "store-1", "layout": {}, "products": []}}
        with self.assertRaises(ValueError):
            worker.planogram_input_for_event(event)


if __name__ == "__main__":
    unittest.main()
