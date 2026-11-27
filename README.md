# RetailVision

RetailVision is a multi-tenant retail shelf inspection platform. It combines a
React frontend, a Spring Boot API, MariaDB, MongoDB, Kafka, MinIO, YOLO product
detection, RPC-trained DINO recognition, and block-level planogram compliance.

## Repository layout

```text
retailvision/
|-- frontend/                   React, TypeScript, and Vite
|-- backend/
|   |-- planogram-backend/      Spring Boot API and canonical SQL schema
|   `-- ai-worker/              Worker, custom YOLO11m, reports, training, and RPC DINO
|-- scripts/local-dev/          Local setup, startup, status, backup, and stop scripts
|-- docs/                       Project decisions, audit, and verification reports
`-- data/                       Local datasets (ignored by Git)
```

The canonical database definition is
[`backend/planogram-backend/database/schema.sql`](backend/planogram-backend/database/schema.sql).
Local credentials, dependencies, build outputs, and persistent service data are
not committed.

The AI worker also needs the separately distributed RPC artifact
`backend/ai-worker/models/simgcd_rpc/embedding.ts` (328 MiB).
Copy it from `planogram-final/export/embedding.ts` before starting the worker;
see [the model contract and setup](backend/ai-worker/models/simgcd_rpc/README.md).

## Prerequisites

For Mac Docker setup, follow the
[macOS setup guide](docs/development/macos.md) and
[daily runbook](backend/planogram-backend/RUN-MAC.local.md). The native setup
commands below describe the Windows/PowerShell environment.

Architecture and module ownership are documented in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

Source cleanup progress and current verification limits are recorded in
[the refactoring record](docs/REFACTORING_PLAN.md); regression commands are in
[the testing checklist](docs/TESTING.md).

- Windows PowerShell 5.1 or newer
- Docker Desktop using Linux containers
- Java 25
- Python 3.12
- Node.js 24 and npm
- Local YOLO checkpoint at
  `backend/ai-worker/models/sku110k_yolo11m_v1.pt`

Check the required tools:

```powershell
docker version
java -version
python --version
node --version
npm --version
```

## First-time setup

Clone the repository, open PowerShell at the repository root, and run:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

The initializer safely creates or starts the four required infrastructure
services:

| Container | Purpose | Host port |
|---|---|---:|
| `retailvision-mariadb-canonical` | Canonical relational data | 33307 |
| `retailvision-mongodb-dev` | Inspection sessions and history | 37018 |
| `retail-vision-kafka` | Inspection and embedding jobs | 9092 |
| `retail-vision-minio` | Product and inspection images | 9000/9001 |

It also creates ignored `.env` files, generates missing local secrets, imports
the canonical schema only into an empty database, and verifies exactly 14
tables. Re-running the initializer is safe and does not re-import a populated
database.

Install the AI Worker dependencies once:

```powershell
Set-Location '.\backend\ai-worker'
python -m venv .venv
& '.\.venv\Scripts\python.exe' -m pip install -r requirements.txt
Set-Location '..\..'
```

Install the frontend dependencies once:

```powershell
Set-Location '.\frontend'
npm install
Set-Location '..'
```

## Run the system

Start Docker Desktop first. From the repository root, initialize or start the
infrastructure:

```powershell
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

Then open three PowerShell terminals at the repository root.

Terminal 1 - backend:

```powershell
& '.\scripts\local-dev\Start-RetailVisionBackend.ps1'
```

Wait for `Started PlanogrambackendApplication`.

Terminal 2 - AI Worker:

```powershell
& '.\scripts\local-dev\Start-RetailVisionWorker.ps1'
```

Wait for `Worker is ready. Waiting for messages...`. CPU model loading and
inference may take some time.

Terminal 3 - frontend:

```powershell
& '.\scripts\local-dev\Start-RetailVisionFrontend.ps1'
```

Open `http://127.0.0.1:5173/login`. Vite proxies `/api` to the backend at
`http://localhost:8080`.

### Development login

On the first backend start, the local seeder creates:

- Organization: `org-local-dev`
- ADMIN username: `dev.admin`
- Store: `store-local-demo` / `LOCAL-DEMO`

The generated ADMIN password is stored only in the ignored backend `.env` file.
Read it locally when needed:

```powershell
Select-String -Path '.\backend\planogram-backend\.env' `
  -Pattern '^DEV_SEED_ADMIN_PASSWORD='
```

Do not paste credentials into source code, commits, screenshots, or logs.

## Check service status

```powershell
& '.\scripts\local-dev\Get-RetailVisionLocalStatus.ps1'
docker ps --filter 'name=retailvision' --filter 'name=retail-vision'
```

Useful infrastructure logs:

```powershell
docker logs --tail 100 retailvision-mariadb-canonical
docker logs --tail 100 retailvision-mongodb-dev
docker logs --tail 100 retail-vision-kafka
docker logs --tail 100 retail-vision-minio
```

The application ports are:

| Port | Service |
|---:|---|
| 33307 | Canonical MariaDB |
| 37018 | Development MongoDB |
| 9092 | Kafka |
| 9000 | MinIO API |
| 9001 | MinIO console |
| 8080 | Spring Boot backend |
| 5173 | Vite frontend |

## Stop without losing data

Stop the backend, worker, and frontend with `Ctrl+C` in their terminals. Stop
the project-owned database containers with:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1'
```

To stop Kafka and MinIO as well:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1' -IncludeShared
```

These commands stop containers without deleting their volumes.

## Tests and build

Backend:

```powershell
Set-Location '.\backend\planogram-backend'
& '.\mvnw.cmd' test
Set-Location '..\..'
```

AI Worker:

```powershell
Set-Location '.\backend\ai-worker'
& '.\.venv\Scripts\python.exe' -m unittest discover -s tests -p 'test*.py'
Set-Location '..\..'
```

Frontend:

```powershell
Set-Location '.\frontend'
npm run lint
npm run build
Set-Location '..'
```

## Backup

Create a canonical MariaDB backup with:

```powershell
& '.\scripts\local-dev\Backup-RetailVisionCanonical.ps1'
```

Backups are written to the ignored
`backend/planogram-backend/backups/` directory.

## Safety rules

- Never commit `.env`, passwords, tokens, private object URLs, or credentials.
- Never run `docker compose down -v` or `docker volume rm` for this project.
- Do not connect local development to legacy MariaDB or production MongoDB.
- Do not use Hibernate `ddl-auto=create` or `ddl-auto=update`.
- Do not run destructive integration fixtures against persistent demo data.

## Documentation

Start with [docs/README.md](docs/README.md) for current setup, architecture,
authorization and testing references. Executed checks and remaining limits are
recorded in [FINAL_REVIEW.md](docs/FINAL_REVIEW.md).
Earlier demo/milestone evidence is retained in [the archive](docs/archive/README.md).
