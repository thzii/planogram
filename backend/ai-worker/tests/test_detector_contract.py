"""Production detector input-contract tests."""

import unittest
from unittest.mock import Mock, patch

import numpy as np

from core.config import config
from detector.yolo_detector import YOLODetector


class DetectorInputContractTest(unittest.TestCase):
    def test_load_uses_configured_checkpoint(self):
        detector = YOLODetector()
        with patch("detector.yolo_detector.YOLO") as yolo:
            detector.load_model()
        yolo.assert_called_once_with(config.DETECTOR_MODEL_PATH)
        self.assertIs(detector.model, yolo.return_value)

    def test_inference_preserves_dense_shelf_settings(self):
        detector = YOLODetector()
        detector.model = Mock()
        detector.model.predict.return_value = []
        with (
            patch.object(config, "DETECTOR_IMAGE_SIZE", 960),
            patch.object(config, "DETECTOR_MAX_DETECTIONS", 1000),
        ):
            self.assertEqual([], detector.detect("shelf.jpg"))
        detector.model.predict.assert_called_once_with(
            source="shelf.jpg",
            conf=config.DETECTOR_CONF_THRESHOLD,
            imgsz=960,
            max_det=1000,
            device=config.DETECTOR_DEVICE,
            verbose=False,
        )

    def test_worker_rgb_is_converted_to_ultralytics_bgr(self):
        rgb = np.array([[[10, 20, 30]]], dtype=np.uint8)
        bgr = YOLODetector._to_ultralytics_bgr(rgb)
        self.assertEqual([30, 20, 10], bgr[0, 0].tolist())
        self.assertTrue(bgr.flags["C_CONTIGUOUS"])

    def test_invalid_ndarray_is_rejected(self):
        with self.assertRaises(ValueError):
            YOLODetector._to_ultralytics_bgr(np.zeros((10, 10), dtype=np.uint8))

    def test_path_is_preserved(self):
        self.assertEqual("image.jpg", YOLODetector._to_ultralytics_bgr("image.jpg"))


if __name__ == "__main__":
    unittest.main()
