# Worker authentication

Keep the existing owner-managed `.env`. `.env.example` documents the required
authentication settings and contains no usable credentials.

Catalog/planogram reads retain the existing application JWT flow:
`BACKEND_JWT_TOKEN`, or `BACKEND_USERNAME` / `BACKEND_PASSWORD` via
`POST /api/auth/login`. The account's JWT organization remains the tenant boundary.
No account or password is created automatically. In username/password mode, a 401
triggers one serialized login and one retry of the original request. Concurrent
401s share that renewal attempt. JWT expiry is enforced by the backend rather than
decoding unverified claims locally. Static `BACKEND_JWT_TOKEN` mode never falls back
to another account: an expired/rejected static token needs owner replacement.
No access-token lifetime is extended, and refresh cookies are not used by the worker.

Callback 401s first check `/api/auth/me` using only the rejected JWT. Re-login is
attempted only if that check also returns 401; a callback-secret rejection with a
valid JWT is propagated without login/replay. A failed probe/login or second 401
stops the request. Login and authenticated backend redirects are rejected. Errors
contain static diagnostics/status only, without request objects or response bodies.

Callbacks additionally require `AI_CALLBACK_SECRET`, an owner-provided independent
secret of at least 32 random characters matching the backend setting. The client
sends it only in `X-AI-Worker-Secret` on the callback request, alongside the existing
Bearer JWT. Missing/short secrets fail before a callback or login request is sent.
Normal browser JWTs alone cannot submit callbacks. Callback redirects are rejected
to avoid forwarding credentials. Keep `BACKEND_API_URL` pointed at the trusted
backend; use HTTPS outside local development.

Never expose the secret to frontend code, URLs, logs, source control or browser
storage. Rotate by replacing the value on both backend and worker and restarting
them. This patch does not modify actual `.env` files or provide a runtime secret.
The AI pipeline, callback JSON and explicit Kafka commit behavior remain unchanged.

New managed media URLs (`/api/media/files/...`) are downloaded through the configured
backend with the existing organization Bearer JWT. The callback secret is never
sent for media reads. Redirects and managed URLs on another host are rejected.
Legacy external/public URLs retain their existing unauthenticated download behavior.
Original and product reference images use this same download boundary; model,
embedding and matching logic are unchanged. The current worker does not upload
annotated images, and this patch does not add that feature.

## Pipeline metadata and inspection states

New terminal callbacks describe the current configured pipeline as
`YOLO11n-SKU110K-640-DINOv2-Cosine-compliance-v1`: the existing YOLO11 Nano
SKU-110K checkpoint at `models/sku110k-yolo11-n640.pt`, image size 640, DINOv2
and cosine matching with the existing compliance pipeline. This is descriptive
metadata, not a checkpoint selector or the compliance contract identifier.
The compliance contract remains `quantity-presence-v1`. Detector confidence
remains 0.5 and recognition similarity threshold remains 0.85. If the configured
pipeline is deliberately changed later, its descriptive label needs review too.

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
