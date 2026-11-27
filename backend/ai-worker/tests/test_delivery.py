"""Verify callback/commit ordering without Kafka, storage or model inference."""

import unittest
from types import SimpleNamespace
from unittest.mock import MagicMock, patch

import worker


class DeliveryTest(unittest.TestCase):
    def consume(self, event, analysis_error=None, callback_error=None, embedding_error=None):
        consumer = MagicMock()
        consumer.__iter__.return_value = iter(
            [SimpleNamespace(value=event, topic="fixture", partition=0, offset=12)]
        )
        calls = MagicMock()
        calls.attach_mock(consumer.commit, "commit")
        with (
            patch.object(worker, "KafkaConsumer", return_value=consumer),
            patch.object(worker, "YOLODetector"),
            patch.object(worker, "SimGCDRPCRecognizer"),
            patch.object(worker, "AnalysisPipeline"),
            patch.object(
                worker,
                "analyze_inspection_event",
                return_value={"fixture": True},
                side_effect=analysis_error,
            ),
            patch.object(worker, "report_result", side_effect=callback_error) as report,
            patch.object(worker, "process_embedding_event", side_effect=embedding_error),
            patch.object(worker.traceback, "print_exc"),
        ):
            calls.attach_mock(report, "report")
            try:
                worker.run_worker()
            except RuntimeError:
                pass
        return consumer, report, calls

    def test_completed_callback_is_persisted_before_committing_next_offset(self):
        consumer, report, calls = self.consume({"sessionId": "s", "orgId": "org-a"})
        self.assertEqual(report.call_args.args[1], "COMPLETED")
        self.assertEqual([call[0] for call in calls.mock_calls], ["report", "report", "commit"])
        self.assertEqual(next(iter(consumer.commit.call_args.args[0].values())).offset, 13)

    def test_failed_analysis_is_reported_before_commit(self):
        consumer, report, calls = self.consume(
            {"sessionId": "s", "orgId": "org-a"}, analysis_error=ValueError("bad image")
        )
        self.assertEqual(report.call_args.args[1], "FAILED")
        self.assertEqual([call[0] for call in calls.mock_calls], ["report", "report", "commit"])
        consumer.commit.assert_called_once()

    def test_rejected_start_is_not_committed(self):
        consumer, report, _ = self.consume(
            {"sessionId": "s", "orgId": "org-a"}, callback_error=RuntimeError("offline")
        )
        report.assert_called_once()
        self.assertEqual(report.call_args.args[1], "PROCESSING")
        consumer.commit.assert_not_called()
        consumer.close.assert_called_once_with(autocommit=False)

    def test_rejected_failure_callback_is_not_committed(self):
        consumer, _, _ = self.consume(
            {"sessionId": "s", "orgId": "org-a"},
            analysis_error=ValueError("bad image"),
            callback_error=[None, RuntimeError("offline")],
        )
        consumer.commit.assert_not_called()
        consumer.close.assert_called_once_with(autocommit=False)

    def test_rejected_completion_is_not_overwritten_with_failed_or_committed(self):
        consumer, report, _ = self.consume(
            {"sessionId": "s", "orgId": "org-a"},
            callback_error=[None, RuntimeError("offline")],
        )
        self.assertEqual([c.args[1] for c in report.call_args_list], ["PROCESSING", "COMPLETED"])
        consumer.commit.assert_not_called()
        consumer.close.assert_called_once_with(autocommit=False)

    def test_embedding_handler_failure_stops_without_commit(self):
        consumer, report, _ = self.consume(
            {"eventType": "PRODUCT_IMAGE_EMBEDDING", "embeddingId": "e"},
            embedding_error=RuntimeError("callback rejected"),
        )
        consumer.commit.assert_not_called()
        report.assert_not_called()
        consumer.close.assert_called_once_with(autocommit=False)

    def test_embedding_completion_commits_once(self):
        consumer, report, _ = self.consume(
            {"eventType": "PRODUCT_IMAGE_EMBEDDING", "embeddingId": "e"}
        )
        consumer.commit.assert_called_once()
        report.assert_not_called()
