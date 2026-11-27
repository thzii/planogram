"""Artifact and embedding contract checks without network or production weights."""

import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import numpy as np
import torch
from torch import nn

from core.config import config
from recognizer.simgcd_rpc_recognizer import SimGCDRPCRecognizer


class UnitEncoder(nn.Module):
    def __init__(self):
        super().__init__()
        self.linear = nn.Linear(3, 768)

    def forward(self, images):
        return nn.functional.normalize(self.linear(images.mean((-2, -1))), dim=-1)


class RPCRecognizerTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)
        self.root = Path(self.folder.name)
        model = torch.jit.trace(UnitEncoder().eval(), torch.zeros(1, 3, 224, 224))
        torch.jit.save(model, str(self.root / "embedding.ts"))
        self.manifest = {
            "model_name": "simgcd_dino_vitb16_rpc",
            "model_version": "rpc-fixture",
            "embedding_type": "IMAGE_FEATURE",
            "preprocessing_version": "simgcd-rpc-center-224-v1",
            "vector_dimension": 768,
            "artifact_sha256": hashlib.sha256(
                (self.root / "embedding.ts").read_bytes()
            ).hexdigest(),
        }
        (self.root / "manifest.json").write_text(json.dumps(self.manifest))
        settings = patch.multiple(
            config,
            RECOGNIZER_DEVICE="cpu",
            RECOGNIZER_MODEL_NAME=self.manifest["model_name"],
            RECOGNIZER_MODEL_VERSION="rpc-fixture",
            RECOGNIZER_EMBEDDING_TYPE="IMAGE_FEATURE",
            RECOGNIZER_PREPROCESSING_VERSION=self.manifest["preprocessing_version"],
            RECOGNIZER_VECTOR_DIMENSION=768,
        )
        settings.start()
        self.addCleanup(settings.stop)

    def test_real_artifact_batches_are_finite_unit_vectors(self):
        model = SimGCDRPCRecognizer(self.root, batch_size=2)
        model.load_model()
        crop = np.zeros((100, 180, 3), dtype=np.uint8)
        vectors = np.asarray(model.extract_embeddings([crop] * 3))
        self.assertEqual(vectors.shape, (3, 768))
        self.assertTrue(np.isfinite(vectors).all())
        np.testing.assert_allclose(np.linalg.norm(vectors, axis=1), 1, atol=1e-4)
        np.testing.assert_allclose(vectors[0], vectors[2], atol=1e-5)
        self.assertEqual(model.extract_embeddings([]), [])

    def test_rejects_contract_mismatch_and_corrupted_weights(self):
        with patch.object(config, "RECOGNIZER_MODEL_VERSION", "old-dinov2"):
            with self.assertRaisesRegex(ValueError, "contract"):
                SimGCDRPCRecognizer(self.root).load_model()
        (self.root / "embedding.ts").write_bytes(b"corrupt")
        with self.assertRaisesRegex(ValueError, "checksum"):
            SimGCDRPCRecognizer(self.root).load_model()

    def test_rejects_invalid_crops_and_unloaded_model(self):
        model = SimGCDRPCRecognizer(self.root)
        with self.assertRaises(RuntimeError):
            model.extract_embeddings([])
        model.load_model()
        for crop in (
            np.zeros((4, 4), dtype=np.uint8),
            np.zeros((4, 4, 3)),
            np.zeros((0, 4, 3), dtype=np.uint8),
        ):
            with self.assertRaises(ValueError):
                model.extract_embeddings([crop])


if __name__ == "__main__":
    unittest.main()
