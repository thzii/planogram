"""Generation failures and callback failures have distinct retry semantics."""

import unittest
from unittest.mock import MagicMock, patch

from handlers import embedding


class EmbeddingHandlerTest(unittest.TestCase):
    def event(self):
        config = embedding.config
        return {
            "embeddingId": "embedding-1",
            "orgId": "org-a",
            "imageUrl": "fixture",
            "modelName": config.RECOGNIZER_MODEL_NAME,
            "modelVersion": config.RECOGNIZER_MODEL_VERSION,
            "embeddingType": config.RECOGNIZER_EMBEDDING_TYPE,
            "preprocessingVersion": config.RECOGNIZER_PREPROCESSING_VERSION,
            "vectorDimension": 3,
        }

    def test_ready_callback_failure_propagates_without_reporting_failed(self):
        recognizer = MagicMock()
        recognizer.extract_embeddings.return_value = [[1.0, 0.0, 0.0]]
        with (
            patch.object(embedding.config, "RECOGNIZER_VECTOR_DIMENSION", 3),
            patch.object(embedding, "download_image"),
            patch.object(
                embedding, "report_embedding_result", side_effect=RuntimeError("offline")
            ) as report,
        ):
            with self.assertRaisesRegex(RuntimeError, "offline"):
                embedding.process_embedding_event(self.event(), recognizer)
        report.assert_called_once()
        self.assertEqual(report.call_args.args[:3], ("embedding-1", "READY", "org-a"))

    def test_invalid_vector_reports_failed_without_inventing_a_ready_embedding(self):
        recognizer = MagicMock()
        recognizer.extract_embeddings.return_value = [[float("nan"), 0.0, 0.0]]
        with (
            patch.object(embedding.config, "RECOGNIZER_VECTOR_DIMENSION", 3),
            patch.object(embedding, "download_image"),
            patch.object(embedding, "report_embedding_result") as report,
        ):
            embedding.process_embedding_event(self.event(), recognizer)
        report.assert_called_once()
        self.assertEqual(report.call_args.args[:3], ("embedding-1", "FAILED", "org-a"))
        self.assertNotIn("vector", report.call_args.kwargs)
