"""Focused persisted-embedding and multi-reference recognition tests."""

from __future__ import annotations

import unittest
from unittest.mock import MagicMock, patch

from candidate_embeddings import parse_persisted_candidates, require_usable_candidates
from matcher.cosine_matcher import CosineMatcher


def candidate(product_id: str, vector: list[float], **overrides) -> dict:
    value = {
        "productId": product_id,
        "productImageId": f"image-{product_id}",
        "embeddingId": f"embedding-{product_id}",
        "modelName": "test-model",
        "modelVersion": "test-version",
        "embeddingType": "IMAGE_FEATURE",
        "preprocessingVersion": "test-preprocess",
        "vectorDimension": 3,
        "vector": vector,
    }
    value.update(overrides)
    return value


class PersistedCandidateTest(unittest.TestCase):
    def configured(self):
        from candidate_embeddings import config

        return patch.multiple(
            config,
            RECOGNIZER_MODEL_NAME="test-model",
            RECOGNIZER_MODEL_VERSION="test-version",
            RECOGNIZER_EMBEDDING_TYPE="IMAGE_FEATURE",
            RECOGNIZER_PREPROCESSING_VERSION="test-preprocess",
            RECOGNIZER_VECTOR_DIMENSION=3,
        )

    def test_groups_multiple_active_references_for_same_sku(self):
        with self.configured():
            grouped = parse_persisted_candidates(
                [
                    candidate("sku-a", [1.0, 0.0, 0.0]),
                    candidate("sku-a", [0.0, 1.0, 0.0], embeddingId="second"),
                    candidate("sku-b", [0.0, 0.0, 1.0]),
                ]
            )
        self.assertEqual(len(grouped["sku-a"]), 2)
        self.assertEqual(len(grouped["sku-b"]), 1)

    def test_rejects_model_preprocessing_dimension_and_non_finite_mismatch(self):
        invalid = [
            candidate("sku", [1.0, 0.0, 0.0], modelVersion="other"),
            candidate("sku", [1.0, 0.0, 0.0], preprocessingVersion="other"),
            candidate("sku", [1.0, 0.0], vectorDimension=2),
            candidate("sku", [float("nan"), 0.0, 0.0]),
        ]
        with self.configured():
            for value in invalid:
                with self.subTest(value=value):
                    with self.assertRaises(ValueError):
                        parse_persisted_candidates([value])

    def test_catalog_candidate_does_not_depend_on_planogram_membership_and_has_no_cache(self):
        with self.configured():
            first = parse_persisted_candidates([candidate("outside-planogram", [1.0, 0.0, 0.0])])
            second = parse_persisted_candidates([])
        self.assertIn("outside-planogram", first)
        self.assertEqual({}, second)

    def test_no_usable_embeddings_is_a_system_error(self):
        with self.assertRaises(RuntimeError):
            require_usable_candidates({})


class MultiReferenceMatcherTest(unittest.TestCase):
    def setUp(self):
        self.matcher = CosineMatcher()
        self.matcher.threshold = 0.8
        self.matcher.min_margin = 0.05

    def test_single_reference_and_different_skus(self):
        result = self.matcher.match(
            [1.0, 0.0, 0.0],
            {
                "sku-a": [[1.0, 0.0, 0.0]],
                "sku-b": [[0.0, 1.0, 0.0]],
            },
        )
        self.assertEqual("sku-a", result.product_id)
        self.assertAlmostEqual(1.0, result.similarity)

    def test_multiple_references_use_max_without_quantity_bias(self):
        result = self.matcher.match(
            [0.0, 1.0, 0.0],
            {
                "many-images": [[1.0, 0.0, 0.0]] * 20,
                "best-image": [[0.0, 1.0, 0.0]],
            },
        )
        self.assertEqual("best-image", result.product_id)

    def test_low_similarity_is_unknown_but_keeps_top_candidate(self):
        result = self.matcher.match([1.0, 0.0, 0.0], {"sku": [[0.5, 0.8660254, 0.0]]})
        self.assertTrue(result.is_unknown)
        self.assertEqual("UNKNOWN", result.product_id)
        self.assertEqual("sku", result.top_candidate_id)

    def test_ambiguous_top_two_are_unknown_even_above_threshold(self):
        result = self.matcher.match(
            [1.0, 0.0, 0.0],
            {
                "sku-a": [[0.90, 0.4358899, 0.0]],
                "sku-b": [[0.88, 0.4749737, 0.0]],
            },
        )
        self.assertTrue(result.is_unknown)
        self.assertEqual("sku-a", result.top_candidate_id)

    def test_clear_margin_is_recognized(self):
        result = self.matcher.match(
            [1.0, 0.0, 0.0],
            {
                "sku-a": [[0.90, 0.4358899, 0.0]],
                "sku-b": [[0.70, 0.7141428, 0.0]],
            },
        )
        self.assertFalse(result.is_unknown)
        self.assertEqual("sku-a", result.product_id)

    def test_cross_scene_score_with_clear_margin_is_recognized(self):
        matcher = CosineMatcher()
        matcher.threshold = 0.35
        matcher.min_margin = 0.05
        result = matcher.match(
            [1.0, 0.0, 0.0],
            {
                "correct": [[0.37, 0.92903175, 0.0]],
                "wrong": [[0.20, 0.97979590, 0.0]],
            },
        )
        self.assertFalse(result.is_unknown)
        self.assertEqual("correct", result.product_id)

    def test_dimension_mismatch_is_system_error_not_unknown(self):
        with self.assertRaises(ValueError):
            self.matcher.match([1.0, 0.0, 0.0], {"sku": [[1.0, 0.0]]})


class BackendEmbeddingContractTest(unittest.TestCase):
    def test_candidate_request_uses_worker_auth_and_explicit_contract(self):
        import backend_client

        response = MagicMock()
        response.json.return_value = []
        with patch.object(backend_client, "_worker_request", return_value=response) as request:
            backend_client.fetch_candidate_embeddings("org-a")
        args, kwargs = request.call_args
        self.assertEqual("org-a", args[2])
        self.assertEqual(
            backend_client.config.RECOGNIZER_MODEL_VERSION, kwargs["params"]["modelVersion"]
        )
        self.assertEqual(
            backend_client.config.RECOGNIZER_VECTOR_DIMENSION, kwargs["params"]["vectorDimension"]
        )

    def test_ready_callback_contains_vector_and_model_contract(self):
        import backend_client

        with patch.object(backend_client, "_worker_request") as request:
            backend_client.report_embedding_result(
                "embedding",
                "READY",
                "org-a",
                model_name="model",
                model_version="version",
                embedding_type="IMAGE_FEATURE",
                preprocessing_version="preprocess",
                vector=[1.0, 0.0, 0.0],
            )
        self.assertEqual("org-a", request.call_args.args[2])
        payload = request.call_args.kwargs["json"]
        self.assertEqual("READY", payload["status"])
        self.assertEqual([1.0, 0.0, 0.0], payload["vector"])


if __name__ == "__main__":
    unittest.main()
