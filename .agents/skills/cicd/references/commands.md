# Commands — run & test

Run from repo root unless noted. Host has Java 25, Node 24, pnpm, `docker compose` v5. The Maven wrapper `./mvnw` is Maven 3.9.

## Run BE (native)

```bash
cd backend && ./mvnw spring-boot:run
```

- Default Spring profile is `dev` (`application.yaml`); server port 8080.
- Needs PostgreSQL at `127.0.0.1:5432`, db `vaops`, user `postgres`, pass `postgres` (defaults in `application.yaml`). The backend runs embedded Flyway migrations itself on startup; start PostgreSQL first via compose.
- Start only DB: `docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml up -d postgres`. Compose maps host `${DB_PORT}:5432`; keep `DB_PORT=5432` for a native BE — the backend then applies migrations at startup.
- Dev endpoints: `http://localhost:8080/hello`, API docs `http://localhost:8080/api-docs`, Swagger UI `http://localhost:8080/api-uidocs`. `/actuator/health` requires authentication.

## Run FE (native)

```bash
cd frontend && pnpm install --frozen-lockfile && pnpm start
```

- Dev server: `http://localhost:4200` (auto-reload). Dev CORS allows `http://localhost:4200`.
- Prod build: `pnpm run build` → `frontend/dist/frontend/`.

## Run system (compose.dev full stack)

```bash
docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml up -d --build
docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml ps
```

- Services: `postgres` (`${DB_PORT}:5432`, healthcheck), `backend` (8080:8080, waits for postgres healthy; runs embedded Flyway migrations from `backend/src/main/resources/db/migration/` at startup), `frontend`, `nginx` (`8082:80` HTTP → HTTPS redirect, `8443:443` TLS with self-signed dev cert).
- Nginx routes: `/` → frontend, `/api/` → backend (path kept, e.g. `/api/v1/...`).
- Entry point: `https://localhost:8443` (dev self-signed cert; use `curl -k` or trust `infra/docker/tls/localhost.crt`). `http://localhost:8082` redirects to HTTPS. Checks: `curl -s http://localhost:8080/hello` and `curl -skI https://localhost:8443/`.
- Dev TLS: `infra/docker/tls/localhost.crt` + `localhost.key` (localhost-only self-signed; never use in prod). Regenerate with `sh infra/docker/scripts/gen-dev-tls.sh` (add `--force` to overwrite).
- Isolated stack: add `-p <name>` before `-f`. Note: `container_name`s and ports in the compose file are still global; port conflicts happen if another stack holds 8080/8082/8443/DB_PORT.
- Wait/readiness: poll backend health before smoke tests; do not assume `up -d` means ready.
- Stop: same compose command with `down`. **Ask first** before `down -v` — it removes the `vaops_database_volume`.

## Tests / build

Backend:

```bash
cd backend && ./mvnw test                        # unit + integration (surefire)
cd backend && ./mvnw test -Dtest=UserServiceTest # single class
cd backend && ./mvnw clean package -DskipTests   # JAR -> backend/target
```

- Surefire reports: `backend/target/surefire-reports/*.txt` and `*.xml` (tests/failures/errors/skipped).
- No failsafe plugin / separate IT phase; ITs run in `./mvnw test`.

Frontend:

```bash
cd frontend && pnpm test       # ng test, @angular/build:unit-test (Vitest)
cd frontend && pnpm run build  # production build
```

- Currently no `*.spec.ts` / `*.test.ts`; "No tests found" is expected, not a defect to fix.

## E2E

- Not configured: no Playwright/Cypress/WebdriverIO dependency and no `e2e` script in `frontend/package.json`.
- If the user wants an E2E setup, propose it first and follow `.agents/skills/fe-code-convention/references/e2e-testing.md`; do not install unasked.
- Until configured, treat "e2e" as smoke checks against a running stack (`curl -k` against `:8443` / `curl` against `:8080`, `/api-docs`, auth flows) — report them as smoke, not a test runner.
