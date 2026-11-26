# AI worker

The consumer owns Kafka delivery, terminal callbacks and offset commits.
`handlers/inspection.py` builds inspection results from the immutable snapshot;
`handlers/embedding.py` owns embedding generation; `handlers/media.py` decodes
images. Models and comparison remain in detector/recognizer/matcher/core.

Run from this directory with Python 3.12:

```sh
python -m pip install -r requirements-dev.txt
ruff check .
ruff format --check .
python -m unittest discover -s tests -p 'test*.py'
python -u worker.py
```

Runtime dependencies in `requirements.txt` are pinned to versions exercised by
unit tests on macOS ARM64. CI checks Linux CPU separately; full model accuracy
and live Kafka/storage verification remain separate checks. Update dependencies
with matching regression evidence. Smoke tools run as modules, for example
`python -m scripts.smoke_detector /path/to/shelf.jpg`. This uses the same model
and settings as the worker and saves a preview plus JSON under
`training/artifacts/inference/`.

## Worker authentication

Keep the existing owner-managed `.env`. `.env.example` documents the required
authentication settings and contains no usable credentials.

The worker is a shared service, not a tenant user. It never stores a tenant JWT,
username, or password. Backend requests use `AI_CALLBACK_SECRET` plus the `orgId`
carried by each trusted Kafka job (`X-Organization-Id`). The backend validates the
secret, binds that organization to the request, and keeps all repository ownership
checks active. Inspection jobs must carry their immutable `inspectionSnapshot`;
legacy jobs without one must be recreated.

Redirects are rejected and errors contain only static diagnostics/status, without
request objects or response bodies. Missing or short secrets fail before any
backend request is sent.
Normal browser JWTs alone cannot submit callbacks. Callback redirects are rejected
to avoid forwarding credentials. Keep `BACKEND_API_URL` pointed at the trusted
backend; use HTTPS outside local development.

Never expose the secret to frontend code, URLs, logs, source control or browser
storage. Rotate by replacing the value on both backend and worker and restarting
them.
The AI pipeline, callback JSON and explicit Kafka commit behavior remain unchanged.

New managed media URLs (`/api/media/files/...`) are downloaded through the configured
backend with the same service secret and job organization. Redirects, cross-tenant
paths, and managed URLs on another host are rejected.
Legacy external/public URLs retain their existing unauthenticated download behavior.
Original and product reference images use this same download boundary; model,
embedding and matching logic are unchanged. The current worker does not upload
annotated images, and this patch does not add that feature.

New inspection events include `inspection-snapshot-v1`. The worker validates its
Store/Planogram identifiers and uses the embedded layout and Product blocks as
the comparator input, so edits made after queueing cannot change that inspection.
Events created before P3-003 keep the authenticated Planogram API fallback; the
worker never backfills or recomputes completed historical sessions.

## Pipeline metadata and inspection states

New terminal callbacks describe the configured pipeline as
`YOLO11m-SKU110K-v1-960-DINOv2-Cosine-block-compliance-v2`: the custom YOLO11 Medium
SKU-110K checkpoint at `models/sku110k_yolo11m_v1.pt`, inference size 960, DINOv2
and cosine matching. `DETECTOR_MODEL_VERSION` identifies the checkpoint in this
label; update it together with `DETECTOR_MODEL_PATH` when switching models.
Historical analysis sessions retain their original labels and results.

The compliance contract remains `block-compliance-v2`: geometric shelf rows and
consecutive ProductID blocks are compared against the immutable inspection snapshot.
Detector confidence is
0.5, and `DETECTOR_MAX_DETECTIONS=1000` preserves capacity for dense shelves.
Recognition uses a 0.35 similarity threshold and a 0.05 top-1/top-2 margin.
The custom checkpoint's SKU-110K test results do not establish accuracy on local
shelf photos; evaluate those separately before calibrating confidence or IoU.

The current checkpoint and its reports live together in this worker:

```text
models/
  sku110k_yolo11m_v1.pt
  sku110k_yolo11m_v1/
    manifest.json      SHA-256, test metrics and runtime settings
    args.yaml          Original training configuration
    results.csv        Per-epoch training/validation metrics
    results.png        Training curves
    bootstrap-v1.log   Original full log (local, ignored by Git)
training/
  train.py             Standalone NVIDIA training/evaluation workflow
  run_gpu.sh
  requirements.txt
  README.md
```

The checkpoint and compact reports belong to the source tree. Full logs, local
previews, datasets, downloaded initialization weights and generated training runs
are ignored by Git. `manifest.json` records the verified checkpoint SHA-256.
See [the model record](models/sku110k_yolo11m_v1/README.md) and
[the training workflow](training/README.md).

Keep the local `.env` synchronized with the detector settings in `.env.example`.
Restart an existing worker after changing its checkpoint/configuration. Docker's
local worker mounts this directory at `/app`, including `models/`.

The old Nano checkpoint's 448-pixel bottle calibration does not apply to this
model. The optional real-model regression below still checks the original
18-bottle fixture and may expose differences with the new checkpoint:

```sh
python -m scripts.smoke_bottle_shelf /path/to/two-shelf-18-bottle.jpg
```

Row mapping is deliberately conservative: top-to-bottom geometric groups receive
1-based Planogram rows only when their count agrees with `layout.rows`. Missing
visible rows, ambiguous vertical grouping, invalid ExpectedRow/ExpectedOrder, and
missing compatible embeddings produce explicit UNAVAILABLE/AMBIGUOUS results.
Consecutive detections with the same ProductID form one observed block. Therefore,
adjacent expected blocks with the same ProductID are AMBIGUOUS when the image has
no observable boundary; the comparator never fabricates a split.

Within a mapped row, ProductID occurrences are paired and order inversions are
MISPLACED. Missing or extra blocks do not shift all later blocks into false order
errors. Remaining same-SKU blocks on another row are MISPLACED; unmatched expected
and recognized blocks are MISSING and EXTRA. The primary score is Correct Expected
Blocks / Evaluatable Expected Blocks. Historical `quantity-presence-v1` sessions
remain readable and are never recalculated.

The backend stores callback `aiModelVersion` in `AnalysisSession.AiModelVersion`.
It does not validate that label against an allowlist. The current Results response
DTO does not expose it, and the frontend does not branch on it. Historical labels
are retained; no stored sessions are rewritten. Terminal callback replay protection
also preserves an already persisted historical result.

The normal inspection lifecycle is `PENDING -> COMPLETED / FAILED`. Creation
persists PENDING before publishing the Kafka request. Worker startup/consumption
does not send a PROCESSING callback. The backend accepts terminal callbacks from
either PENDING or PROCESSING; PROCESSING remains supported for existing sessions,
but is not required for completion. Frontend polling accepts both waiting states,
stops on either terminal state and navigates to Results only on COMPLETED.

A publish failure, stopped worker or callback that never arrives can leave a
session PENDING indefinitely. Kafka publication is asynchronous and the producer
does not await its acknowledgement. There is no inspection timeout/watchdog or
automatic backend failure transition in the current flow. On worker processing
failure, an accepted FAILED callback is committed; a rejected/unreachable callback
stops the worker without committing that message. This is an operational limitation,
not evidence that an extra PROCESSING transition is needed.
