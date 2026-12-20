# Deploy / CI-CD — VAOPS

Workflows: `.github/workflows/` (overview in `README.md`, secrets in `ENV.md`).

**Gate:** ask for explicit confirmation before any production/VPS action. Never print secret values.

## Pipelines

Trigger: `push` / `pull_request` on `master` with path filters, plus `workflow_dispatch`.

| Workflow | Trigger paths | Stages |
|---|---|---|
| `backend-cicd.yml` | `backend/**`, workflow file | `test-and-build`: Java 25, `./mvnw test`, `./mvnw clean package -DskipTests`, upload JAR → on master push: `docker-build-push` (tags `:<sha>` and `:latest`) → `deploy`: Tailscale OAuth + SSH, set `BACKEND_TAG=<sha>`, pull, compose update |
| `frontend-cicd.yml` | `frontend/**`, workflow file | `test-and-build`: pnpm 11, Node 24, `pnpm install --frozen-lockfile`, `pnpm run build`, upload `frontend/dist/frontend` → on master push: `docker-build-push` (build arg `NG_APP_API_URL`) → `deploy`: set `FRONTEND_TAG=<sha>`, pull, restart frontend |
| `infra-cicd.yml` | `infra/**`, workflow file | `deploy` only (master push): Tailscale → `rsync infra/` to `~/workspace/infra/` on VPS → generate remote `.env.prod` (DB, CORS, JWT secrets) → `docker compose up -d` + nginx reload + prune dangling images |

- Deploy runs only on push to `master`. Feature branches / PRs: tests + build only.
- Prod tags: `compose.prod.yml` uses `${BACKEND_TAG:-latest}` / `${FRONTEND_TAG:-latest}`.
- Stop if tests are red.

## Secrets (GitHub repo settings, see `ENV.md`)

`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `TAILSCALE_CLIENT_ID`, `TAILSCALE_SECRET`, `VPS_IP`, `VPS_USERNAME`, `SSH_PRIVATE_KEY`, `NG_APP_API_URL`, `DB_PORT`, `DB_NAME`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `BE_CORS_ALLOWED_ORIGINS`, `VAOPS_AUTH_JWT_ACCESS_SECRET`, `VAOPS_AUTH_JWT_REFRESH_SECRET`, optional `VAOPS_AUTH_JWT_PREVIOUS_*`.

- JWT access and refresh secrets must be non-empty and different.
- Never echo these values in output.

## Manual prod operations (ask first; VPS via Tailscale SSH)

- Prod stack on VPS in `~/workspace/infra`: `docker compose --env-file .env.prod -f compose.prod.yml up -d`.
- Verify resolved tags locally without deploying: `DOCKER_USERNAME=<user> BACKEND_TAG=<sha> FRONTEND_TAG=<sha> docker compose --env-file <env> -f infra/docker/compose.prod.yml config`.
- Rollback: set `BACKEND_TAG` / `FRONTEND_TAG` to the previous known-good SHA in the VPS env, then `docker compose ... up -d` for the affected service.
- Local image builds: `docker build -t <tag> backend/` and `docker build -t <tag> frontend/` (multi-stage Dockerfiles; BE JAR `vaops-backend.jar`, FE nginx on 4200).
