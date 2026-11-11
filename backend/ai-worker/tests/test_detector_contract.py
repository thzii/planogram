"""Production detector input-contract tests."""

import unittest

import numpy as np

from detector.yolo26_detector import YOLO26Detector


class DetectorInputContractTest(unittest.TestCase):
    def test_worker_rgb_is_converted_to_ultralytics_bgr(self):
        rgb = np.array([[[10, 20, 30]]], dtype=np.uint8)
        bgr = YOLO26Detector._to_ultralytics_bgr(rgb)
        self.assertEqual([30, 20, 10], bgr[0, 0].tolist())
        self.assertTrue(bgr.flags["C_CONTIGUOUS"])

    def test_invalid_ndarray_is_rejected(self):
        with self.assertRaises(ValueError):
            YOLO26Detector._to_ultralytics_bgr(np.zeros((10, 10), dtype=np.uint8))

    def test_path_is_preserved(self):
        self.assertEqual("image.jpg", YOLO26Detector._to_ultralytics_bgr("image.jpg"))


if __name__ == "__main__":
    unittest.main()
