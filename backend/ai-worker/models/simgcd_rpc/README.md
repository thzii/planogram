# RPC-trained recognition backbone

The current worker uses `SimGCDRPCRecognizer` with this local TorchScript artifact.
Both product-reference jobs and inspection crops use its 768-D normalized features.

- Model: `simgcd_dino_vitb16_rpc`, version `rpc-c15c7d0897674120`.
- DINO ViT-B/16 + CRISH E3; RPC subset, 40 SKU, 8,000 images total, 200 epochs,
  batch 128, last checkpoint.
- `manifest.json` binds artifact SHA-256, original checkpoint and dataset manifest.
- RPC test retrieval: 93.75% top-1, 83% coverage, 98.39% accepted accuracy.
  Pretrained DINO reference: 73.08%, 63%, 89.15% on the same pool.
- Final SS-KMeans: All 82%, Old 99.33%, New 64.67%.
- These are single-run RPC crop metrics. They are not shelf-photo accuracy or a
  controlled estimate of the effect of CRISH against SimGCD alone.

The 328 MiB `embedding.ts` is local and ignored by Git. To restore it on another
machine, copy it from the saved `planogram-final.tar.gz` export folder and verify
the manifest checksum. The small evaluation/provenance JSON files are retained.

Local activation verified on 2026-11-27: worker and backend running in Docker,
96 worker tests passed, and the real trained artifact passed inference on Mac CPU.
The active reference image in `org-local-dev` was regenerated as READY under
the new contract and read back through the candidate API. Same-reference retrieval
selected the correct product with cosine approximately 1.0. This self-match
verifies integration consistency, not shelf-photo accuracy.

The Spring backend and worker have the same new embedding contract. Historical
DINOv2 384-D references are preserved but are not compatible with this model.
After starting the updated backend/worker, queue active images for the local org:

```sh
cd backend/ai-worker
.venv/bin/python -m scripts.rebuild_rpc_references
```

This uses the local development admin credential without printing it. For another
organization, use `--username` with `RPC_REBUILD_PASSWORD` set to that account's
password. Existing READY RPC embeddings are reused; no vectors or user data are
deleted. Validate real shelf photos before calibrating threshold/margin.

Runtime check without services:

```sh
.venv/bin/python -m scripts.smoke_rpc
```
