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
`python -m scripts.smoke_bottle_shelf /path/to/two-shelf-18-bottle.jpg`.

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

New terminal callbacks describe the current configured pipeline as
`YOLO11n-SKU110K-448-DINOv2-Cosine-block-compliance-v2`: the existing YOLO11 Nano
SKU-110K checkpoint at `models/sku110k-yolo11-n640.pt`, default inference size 448, DINOv2
and cosine matching with the existing compliance pipeline. This is descriptive
metadata, not a checkpoint selector or the compliance contract identifier.
The compliance contract is `block-compliance-v2`. It groups visible objects into
geometric shelf rows, groups consecutive identical ProductIDs into observed
blocks, and matches those blocks against the immutable expected-block snapshot.
Quantity/presence metrics from v1 remain in the snapshot as supplementary KPIs.
Detector confidence remains 0.5. Recognition uses a 0.35 similarity threshold
and a 0.05 top-1/top-2 margin; both must be calibrated against labeled shelf
crops before an accuracy claim. If the configured pipeline is deliberately changed later, its descriptive
label needs review too.

`DETECTOR_IMAGE_SIZE` controls inference resolution and is included in callback
metadata. On the local 18-bottle, two-shelf regression image, 640 produced 24
partial detections; 448 produced 18 whole-bottle boxes and two rows of nine.
Larger is not always better for this checkpoint: 960 and 1280 also split bottles.
This calibration covers the local bottle shelf, not accuracy on all shelf types;
evaluate dense shelves separately before changing the resolution.

Run the real-model regression inside the worker with that shelf image:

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
