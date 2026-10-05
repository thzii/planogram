"""Startup-focused tests that do not run model inference or require Kafka."""
from __future__ import annotations

import tempfile
import unittest
from pathlib import Path
from unittest.mock import MagicMock, patch

from core.config import AI_WORKER_DIR, AppConfig, config
from detector.yolo26_detector import YOLO26Detector, resolve_detector_device
from recognizer.dinov2_recognizer import (
    DinoV2Recognizer,
    resolve_recognizer_device,
)
import worker


class ConfigTest(unittest.TestCase):
    def test_default_detector_model_exists(self):
        settings = AppConfig(_env_file=None)
        self.assertEqual(
            Path(settings.DETECTOR_MODEL_PATH),
            AI_WORKER_DIR / "yolo26n.pt",
        )
        self.assertTrue(Path(settings.DETECTOR_MODEL_PATH).is_file())

    def test_relative_detector_path_is_resolved_from_worker_directory(self):
        settings = AppConfig(
            _env_file=None,
            DETECTOR_MODEL_PATH="models/custom.pt",
        )
        self.assertEqual(
            Path(settings.DETECTOR_MODEL_PATH),
            AI_WORKER_DIR / "models" / "custom.pt",
        )


class DetectorStartupTest(unittest.TestCase):
    @patch("detector.yolo26_detector.YOLO")
    def test_detector_loads_only_once(self, yolo):
        with patch.object(config, "DETECTOR_DEVICE", "cpu"):
            detector = YOLO26Detector()
        detector.load_model()
        detector.load_model()
        yolo.assert_called_once_with(config.DETECTOR_MODEL_PATH)

    @patch("detector.yolo26_detector.YOLO")
    def test_missing_detector_model_has_actionable_error(self, yolo):
        missing_path = Path(tempfile.gettempdir()) / "missing-planogram-model.pt"
        with patch.object(config, "DETECTOR_MODEL_PATH", str(missing_path)), patch.object(
            config, "DETECTOR_DEVICE", "cpu"
        ):
            detector = YOLO26Detector()
            with self.assertRaisesRegex(FileNotFoundError, "Set DETECTOR_MODEL_PATH"):
                detector.load_model()
        yolo.assert_not_called()

    def test_auto_device_falls_back_to_cpu(self):
        with patch("detector.yolo26_detector.torch.cuda.is_available", return_value=False):
            self.assertEqual(resolve_detector_device("auto"), "cpu")


class RecognizerStartupTest(unittest.TestCase):
    @patch("recognizer.dinov2_recognizer.torch.hub.load")
    def test_recognizer_loads_only_once_and_uses_eval(self, hub_load):
        model = MagicMock()
        model.to.return_value = model
        hub_load.return_value = model

        with patch.object(config, "RECOGNIZER_DEVICE", "cpu"):
            recognizer = DinoV2Recognizer()
        recognizer.load_model()
        recognizer.load_model()

        hub_load.assert_called_once()
        model.to.assert_called_once_with(recognizer.device)
        model.eval.assert_called_once_with()

    def test_auto_device_falls_back_to_cpu(self):
        with patch("recognizer.dinov2_recognizer.torch.cuda.is_available", return_value=False):
            self.assertEqual(str(resolve_recognizer_device("auto")), "cpu")


class WorkerStartupTest(unittest.TestCase):
    @patch("worker.create_kafka_consumer", return_value=[])
    @patch("worker.initialize_pipeline")
    def test_worker_initializes_models_before_kafka(self, initialize_pipeline, create_consumer):
        initialize_pipeline.return_value = (MagicMock(), MagicMock())

        worker.run_worker()

        initialize_pipeline.assert_called_once_with()
        create_consumer.assert_called_once_with()

    @patch("worker.KafkaConsumer", side_effect=RuntimeError("broker unavailable"))
    def test_kafka_startup_error_has_connection_context(self, _consumer):
        with self.assertRaisesRegex(RuntimeError, "Failed to connect to Kafka broker"):
            worker.create_kafka_consumer()


if __name__ == "__main__":
    unittest.main()
