# RetailVision Local Development Deployment

Updated: 2026-10-11

## Safety boundary

This setup creates and persists only:

- `retailvision-mariadb-canonical`, host port `33307`, volume
  `retailvision_mariadb_canonical_data`;
- `retailvision-mongodb-dev`, host port `37018`, volume
  `retailvision_mongodb_dev_data`;
- MinIO bucket `retailvision-dev-private`;
- Kafka topics `retailvision.dev.inspection.requests` and
  `retailvision.dev.product-embedding.requests`, consumed by group
  `planogram-ai-worker-dev`.

The scripts reuse `retail-vision-kafka` and `retail-vision-minio`. They do not
recreate or delete them. They never start, write, migrate, or remove the legacy
`retail-vision-mariadb`, and they do not connect the backend to historical Atlas.
Never run `docker compose down -v` for this project.

## Requirements

- Windows PowerShell 5.1 or newer.
- Docker Desktop with Linux containers.
- Java 25.
- Python 3.12.
- Node.js 24 and npm.
- Existing `retail-vision-kafka` on port 9092 and `retail-vision-minio` on
  ports 9000/9001.
- Local YOLO checkpoint at
  `be/ai-worker/models/sku110k-yolo11-n640.pt`.

Check tools:

```powershell
docker version
java -version
python --version
node --version
npm --version
```

## First-time setup

From the repository root:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

The initializer:

1. backs up existing ignored backend/worker `.env` files once;
2. generates missing local-only passwords/secrets without printing them;
3. starts the existing Kafka and MinIO containers;
4. creates the canonical MariaDB and development MongoDB only when absent;
5. waits for health checks;
6. imports the unchanged canonical schema only when the target has zero tables;
7. requires exactly 13 tables and refuses a partial database.

`schema.sql` names `retailvision_db`. The initializer verifies the expected
three references and substitutes `retailvision_dev` only in the in-memory import
stream. The canonical file itself is never edited.

Create the persistent worker environment once:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram\be\ai-worker'
python -m venv .venv
& '.\.venv\Scripts\python.exe' -m pip install -r requirements.txt
```

Install frontend dependencies if `node_modules` is absent:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
npm install
```

## Daily startup

Run the infrastructure command once:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

It is idempotent: populated MariaDB is validated and never re-imported. Then use
three separate PowerShell windows.

Backend:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
& '.\scripts\local-dev\Start-RetailVisionBackend.ps1'
```

Wait for `Started PlanogrambackendApplication`. The script explicitly loads the
ignored `.env`, clears a machine-level `DEBUG` variable to avoid logging response
bodies/tokens, and retains `ddl-auto=validate`.

AI worker:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
& '.\scripts\local-dev\Start-RetailVisionWorker.ps1'
```

Wait for model loading and `Worker is ready. Waiting for messages...`. CPU model
startup and inference can take time; xFormers warnings are expected on CPU.

Frontend:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` to
`http://localhost:8080`.

## Development ADMIN seed

On the first backend start, the guarded idempotent seeder creates:

- Organization `org-local-dev`, ACTIVE;
- ADMIN `dev.admin`, ACTIVE;
- Store `store-local-demo` / `LOCAL-DEMO`.

The password exists only as `DEV_SEED_ADMIN_PASSWORD` in the ignored
`be/planogram-backend/.env`; the worker receives the same value through its
ignored `.env`. The persisted value is BCrypt. The seeder refuses any JDBC URL
whose database is not exactly `retailvision_dev`. Existing records are validated
and never have their password or business fields overwritten.

To inspect the local password for interactive login, read it locally without
copying it into source, chat, screenshots, or logs:

```powershell
Select-String -Path '.\be\planogram-backend\.env' -Pattern '^DEV_SEED_ADMIN_PASSWORD='
```

Verify the seed without exposing the hash or password:

```powershell
$envFile = '.\be\planogram-backend\.env'
$rootLine = Get-Content $envFile | Where-Object { $_.StartsWith('CANONICAL_MARIADB_ROOT_PASSWORD=') }
$rootPassword = $rootLine.Substring('CANONICAL_MARIADB_ROOT_PASSWORD='.Length)
docker exec -e "MYSQL_PWD=$rootPassword" retailvision-mariadb-canonical `
  mariadb -uroot -N -s retailvision_dev -e `
  "SELECT Username,Role,OrgID,IsActive FROM ``user`` WHERE UserID='user-local-admin'; SELECT StoreID,OrgID,StoreCode,IsActive FROM store WHERE StoreID='store-local-demo';"
```

If the ADMIN already exists, changing the environment password does not reset
it. Restore the original ignored `.env` or perform an explicitly reviewed local
password reset; the automatic seeder intentionally fails closed.

## Status and logs

```powershell
& '.\scripts\local-dev\Get-RetailVisionLocalStatus.ps1'
docker logs --tail 100 retailvision-mariadb-canonical
docker logs --tail 100 retailvision-mongodb-dev
docker logs --tail 100 retail-vision-kafka
docker logs --tail 100 retail-vision-minio
```

Canonical table count:

```powershell
$envFile = '.\be\planogram-backend\.env'
$rootLine = Get-Content $envFile | Where-Object { $_.StartsWith('CANONICAL_MARIADB_ROOT_PASSWORD=') }
$rootPassword = $rootLine.Substring('CANONICAL_MARIADB_ROOT_PASSWORD='.Length)
docker exec -e "MYSQL_PWD=$rootPassword" retailvision-mariadb-canonical `
  mariadb -uroot -N -s -e `
  "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='retailvision_dev';"
```

Expected result: `13`.

## Stop without data loss

Stop backend, worker, and frontend with `Ctrl+C` in their terminals. Then stop
only the task-owned database containers:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1'
```

To stop reused Kafka and MinIO too, without deleting them or their data:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1' -IncludeShared
```

Do not use `docker compose down -v`, `docker volume rm`, or remove any legacy
container.

## Backup canonical MariaDB

```powershell
& '.\scripts\local-dev\Backup-RetailVisionCanonical.ps1'
```

Backups are written to the ignored
`be/planogram-backend/backups` directory. Copy reviewed backups to an approved
external location when persistence beyond the workstation is required.

## Port conflicts

Required local ports are:

| Port | Service |
|---:|---|
| 33307 | Canonical MariaDB |
| 37018 | Development MongoDB |
| 9092 | Reused Kafka |
| 9000/9001 | Reused MinIO API/console |
| 8080 | Backend |
| 5173 | Frontend |

Inspect a conflict:

```powershell
Get-NetTCPConnection -State Listen -LocalPort 33307,37018,9092,9000,9001,8080,5173 |
  Select-Object LocalAddress,LocalPort,OwningProcess
Get-Process -Id <OwningProcess>
```

The initializer refuses to create a new database container when its requested
port is already owned. Do not remove the conflicting container automatically.

## Hibernate and build verification

Backend startup itself is the Hibernate validation check. It must log successful
JPA initialization and application startup without schema mutation. Additional
checks:

```powershell
Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram\be\planogram-backend'
& '.\mvnw.cmd' test

Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram\be\ai-worker'
& '.\.venv\Scripts\python.exe' -m unittest discover -p 'test*.py'

Set-Location 'C:\Users\ASUS\Desktop\Code\DA\planogram'
npm run build
```

## Running an AI E2E after READY

1. Start infrastructure, backend, worker, and frontend in that order.
2. Log in as `dev.admin`.
3. Create a Product through the UI/API.
4. Upload 2–3 real reference images and wait for READY embeddings.
5. Create a Planogram for `LOCAL-DEMO`.
6. Upload a real shelf image from Analyze and wait for COMPLETED/FAILED.
7. Inspect Results, bounding boxes, MongoDB session, MariaDB embedding rows, and
   the `retailvision-dev-private` bucket.

Do not call this Full AI E2E PASS unless real model inference and the complete
callback/result flow were run. P0-AI-E2E contains the last verified full result;
this document covers repeatable local deployment.

## Verified local baseline

P0-007 was verified on 2026-10-11 with the following local baseline:

- `retailvision-mariadb-canonical`: MariaDB 11.4.13, healthy, persistent, and
  containing exactly 13 canonical tables;
- `retailvision-mongodb-dev`: MongoDB 8, healthy and persistent;
- existing `retail-vision-kafka` and `retail-vision-minio`: reused without
  recreation, topic deletion, bucket-policy changes, or source-object cleanup;
- legacy `retail-vision-mariadb`: still present, stopped, and using its original
  `retail-vision-mariadb-data` volume;
- Hibernate schema validation and backend startup: PASS;
- seeded ADMIN login: PASS;
- Kafka topic connectivity and private MinIO upload/read: PASS;
- real AI worker model startup: PASS;
- frontend development server HTTP smoke and production build: PASS.

The infrastructure remains persistent across restarts. A browser-rendered UI
smoke was not part of this deployment verification, and no new Full AI E2E
claim is made here.
