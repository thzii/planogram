# Getting Started

### Local backend startup

Run from `be/planogram-backend`, where the existing `docker-compose.yml` and
owner-managed `.env` are located. In PowerShell:

```powershell
Set-Location 'C:\Users\ADMIN\OneDrive - y1zrr\261\planogram\be\planogram-backend'
if (-not (Test-Path -LiteralPath '.env')) {
    Copy-Item -LiteralPath '.env.example' -Destination '.env'
}
# Fill every placeholder with owner-provided values before starting.
# Preserve an existing .env; do not replace it with the example.
mvn spring-boot:run
```

The project targets Java 25. Use the installed Maven, or
`.\mvnw.cmd spring-boot:run` if Maven Wrapper dependencies are already available. A successful
startup reports `Started PlanogrambackendApplication` and listens on port 8080.
Do not start a second backend if that port is already in use.

Spring optionally imports `file:./.env[.properties]`. A missing file is allowed,
but the required settings must then be supplied through process environment
variables. Environment variables take precedence over values in the imported
file. Use Java properties syntax: `KEY=value`, without shell `export` statements
or wrapping quotes. Backslashes follow properties-file escaping rules.

The template lists the existing MariaDB, MongoDB, MinIO and JWT keys. The JWT
signing key must satisfy the existing minimum of 32 characters. Placeholder
values are not usable credentials. Do not commit `.env` or share its contents.

SQL, MongoDB, Kafka at `localhost:9092`, and the configured MinIO endpoint must
already be reachable. This startup command does not start Docker services. Keep
the current Compose configuration, including `elestio/minio:latest`, its ports,
bucket configuration and storage volumes.

The canonical clean-database schema is `database/schema.sql`. Run it only
against an empty database; see `database/README.md` before migrating the legacy
root-level dump. Hibernate uses `ddl-auto: validate`; startup does not apply SQL migrations.
If startup reports missing properties, invalid JWT configuration, connection
errors or schema-validation errors, resolve the owner-provided environment or
approved schema prerequisites. Do not reset data or change `ddl-auto` to bypass
validation.

### AI worker callback authentication

`POST /api/inspections/ai-callback` requires BOTH the existing valid application
JWT and a separate `X-AI-Worker-Secret` header. The JWT supplies the authenticated
organization; the separate secret establishes worker trust. Ordinary browser
JWTs, including ADMIN, cannot submit AI results on their own. No browser should
receive or store the callback secret.

The owner must provide the same independently generated secret of at least 32
random characters as `AI_CALLBACK_SECRET` in the backend and worker environments.
There is no default credential. Missing/short backend configuration disables
callback acceptance while ordinary APIs retain their authentication behavior.
Rotate by replacing the value on both services and restarting them. Never reuse
`JWT_SECRET`, put the secret in a URL, log it, or commit actual `.env` files.
Use HTTPS when requests leave the local machine.

The worker still uses `BACKEND_JWT_TOKEN`, or `BACKEND_USERNAME` and
`BACKEND_PASSWORD` with `/api/auth/login`, for organization-scoped catalog reads.
Use an owner-provisioned account in the intended organization with the existing
read permissions; no new account or default password is created by this patch.
The callback derives its resource identifiers from the stored session and checks
the organization's planogram/store relationship. Completed and failed sessions
acknowledge sequential retries without replacing their persisted results.

### Private media and legacy compatibility

New uploads use a separate private bucket: `MINIO_PRIVATE_BUCKET`, or the existing
`MINIO_BUCKET` plus `-private` when unset. It must differ from the legacy bucket.
No Docker/storage deployment change is required. The backend creates a missing
private bucket on first upload. Any existing policy on that bucket causes reads
and uploads to fail closed for owner review; this code never changes bucket policies.

New keys are `organizations/{authenticatedOrg}/{products|inspections}/{UUID}.{format}`.
The original filename is never used as a key. Product-reference uploads require
ADMIN; inspection uploads permit ADMIN, FIELD_AGENT and SALES_MANAGER. JPEG, PNG,
GIF, BMP and WBMP must decode successfully, fit the existing 1 MiB upload limit,
and contain no more than 20 million pixels. SVG and direct uploads without an
installed ImageIO decoder (including WebP) are rejected; no image-codec dependency
is added. Analyze retains WebP input support by decoding it in the browser and
uploading PNG. The converted file must still fit the upload limit.

The `fileUrl` field is now a stable `/api/media/files/{org}/{folder}/{id}` application
URL for new uploads. Each read rechecks JWT organization ownership, with no-store
responses. No presigned token or storage credential is returned. Browser image
callers fetch authenticated blobs; worker original/reference downloads use its
existing organization JWT. Callback authentication from F05 is unchanged.

IMPORTANT: existing public buckets, objects, URLs and database rows are untouched.
Old public/external URLs continue working and remain publicly readable wherever
their current storage policy permits. F06 therefore protects NEW managed uploads,
not all historical images. Historical confidentiality requires an owner-reviewed
inventory, ownership mapping, copy/verification and URL-update migration before
removing legacy public access. No migration or policy change is executed here.
There is no generic media table or deletion endpoint; new ownership is established
at upload by the server-derived organization namespace, then linked through
existing product/session URL fields. Same-organization access is allowed; no new
per-user/store read policy is introduced. Configure backend storage credentials
with access to the new bucket, keep them server-side, and use HTTPS outside local
development. Runtime bucket policy and image rendering still require E2E validation.

### Inspection Results and polling authorization

`GET /api/inspections/{sessionId}` (used by both Results and Processing polling)
requires ADMIN, FIELD_AGENT or SALES_MANAGER and a verified JWT organization.
The service independently checks session organization, a planogram belonging to
that organization, matching session/planogram store, an existing store, and an
active organization-store assignment. Inaccessible or missing resources return
the same 404. Unsupported roles return 403; missing/invalid authentication returns
401. The existing store read model has organization-level assignments, not
per-user assignments, so an allowed user may read another creator's session at
an organization-assigned store. No creator-only rule is added. Revoked assignments
or deleted/mismatched resources make even historical sessions inaccessible.

SYSTEM_ADMIN and TRIAL_USER have no corresponding organization store/catalog
read permission and cannot use this session read endpoint. The dedicated F05
callback uses a separate private organization-scoped lookup after worker
authentication; browser read restrictions do not change callback behavior.
DTOs and authenticated F06 media URLs are unchanged. Media reads remain governed
by F06; this phase does not add session-level media authorization or migrate legacy
public images. History remains a demo page with no backend list endpoint.

### Reference Documentation

For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.1.1/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.1.1/maven-plugin/build-image.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.1.1/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Spring Data MongoDB](https://docs.spring.io/spring-boot/4.1.1/reference/data/nosql.html#data.nosql.mongodb)
* [Spring Boot DevTools](https://docs.spring.io/spring-boot/4.1.1/reference/using/devtools.html)
* [Validation](https://docs.spring.io/spring-boot/4.1.1/reference/io/validation.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.1.1/reference/web/servlet.html)

### Guides

The following guides illustrate how to use some features concretely:

* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)
* [Accessing Data with MongoDB](https://spring.io/guides/gs/accessing-data-mongodb/)
* [Validation](https://spring.io/guides/gs/validating-form-input/)
* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the
parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.

