"""Bounded inference check of the configured real RPC artifact, without services."""

import json
import time
from pathlib import Path

import numpy as np
import torch

from core.config import config
from recognizer.simgcd_rpc_recognizer import SimGCDRPCRecognizer


def main():
    torch.set_num_threads(2)
    started = time.monotonic()
    model = SimGCDRPCRecognizer(config.RECOGNIZER_ARTIFACT_DIR, batch_size=2)
    model.load_model()
    image = np.random.default_rng(1).integers(0, 256, (256, 180, 3), dtype=np.uint8)
    vectors = np.asarray(model.extract_embeddings([image, image]), dtype=np.float64)
    assert vectors.shape == (2, config.RECOGNIZER_VECTOR_DIMENSION)
    assert np.isfinite(vectors).all()
    assert np.allclose(np.linalg.norm(vectors, axis=1), 1.0, atol=1e-4)
    assert np.allclose(vectors[0], vectors[1], atol=1e-5)
    assert model.extract_embeddings([]) == []
    report = {
        "status": "passed",
        "model": config.RECOGNIZER_MODEL_NAME,
        "version": config.RECOGNIZER_MODEL_VERSION,
        "device": str(model.device),
        "dimension": int(vectors.shape[1]),
        "samples": int(vectors.shape[0]),
        "seconds": round(time.monotonic() - started, 3),
        "note": "Real trained artifact; synthetic RGB runtime check, not an accuracy evaluation.",
    }
    Path(config.RECOGNIZER_ARTIFACT_DIR, "local-runtime-check.json").write_text(
        json.dumps(report, indent=2) + "\n"
    )
    print(json.dumps(report))


if __name__ == "__main__":
    main()
