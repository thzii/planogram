# macOS development

## First setup

Install Docker Desktop and Python 3 (only needed on the host to generate local
configuration). From the repository root:

```sh
python3 scripts/local-dev/setup-local.py
cd backend/planogram-backend
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

The setup command creates missing backend/worker `.env` files with generated,
matching local credentials, the local SQL initialization copy and the Compose
override from its versioned template. Existing files are preserved. A callback
secret mismatch is reported without displaying either secret.

The initialization SQL targets `retailvision_dev`; it runs only on an empty
MariaDB volume. Existing databases need migrations rather than reinitialization.
The development admin is seeded on backend startup. Read its password locally
from `DEV_SEED_ADMIN_PASSWORD` in the backend `.env`.

Provide the local model at
`backend/ai-worker/models/sku110k-yolo11-n640.pt` before starting the worker.
The recognizer downloads its configured model on first use. Startup may take
time for dependency installation, image pulls and model downloads.

## Daily use

See [the daily Mac runbook](../../backend/planogram-backend/RUN-MAC.local.md)
for startup, restart, logs and environment changes. Open
`http://127.0.0.1:5173/login` when the backend and frontend are ready.

Stop services with `docker compose -f docker-compose.yml -f docker-compose.local.yml stop`
from the backend directory. Persistent volumes contain the application data.

## Verification

Run [the regression checks](../TESTING.md). The worker uses Python 3.12, the
backend JDK 25, and frontend Node 24. Docker supplies these runtimes.
The versioned worker image is `backend/ai-worker/Dockerfile.dev`; an existing
owner-managed override may still reference `Dockerfile.local`. Update that
reference to `Dockerfile.dev` when adopting the maintained template.
