# Deploy / CI-CD — VAOPS

Workflows: `.github/workflows/` (overview in `README.md`).

**Gate:** ask for explicit confirmation before any production action. Never print secret values.

## Pipelines

Trigger: `push` / `pull_request` on `master` with path filters, plus `workflow_dispatch`.

| Workflow | Trigger paths | Stages |
|---|---|---|
| `backend-cicd.yml` | `backend/**`, workflow file | `test-and-build`: Java 25, `./mvnw test`, `./mvnw clean package -DskipTests`, upload JAR → on master push: `docker-build-push` (tags `:<sha>` and `:latest`) |
| `frontend-cicd.yml` | `frontend/**`, workflow file | `test-and-build`: pnpm 11, Node 24, `pnpm install --frozen-lockfile`, `pnpm run build`, upload `frontend/dist/frontend` → on master push: `docker-build-push` (tags `:<sha>` and `:latest`) |

- CI only: there is no GitHub Actions deployment job (`infra-cicd.yml` was removed; deployment is handled outside GitHub Actions, e.g. GitOps/K8s pulling `:<sha>` tags).
- Feature branches / PRs: tests + build only. Only `master` pushes build/push images.
- Stop if tests are red.

## Secrets / environment variables

- Active GitHub Actions secrets: see `.github/workflows/ENV.md` (only Docker Hub credentials are consumed by the workflows).
- Runtime env keys and their descriptions:
  - `infra/docker/compose.prod.yml` — production stack env (`${VAR}` keys).
  - `infra/docker/compose.dev.yml` — local dev stack env.
  - `infra/docker/.env.example` — annotated key reference (database roles, TLS, registry, CORS, JWT).
- Retired keys and their replacements: see `.github/workflows/ENV.md` ("Retired variables").
- Prefer immutable image tags via `BACKEND_TAG` / `FRONTEND_TAG` (`:<sha>`); never echo secret values.

## Manual prod operations (ask first)

- Prod stack with Compose: `docker compose --env-file .env.prod -f compose.prod.yml up -d` (run from the directory containing the prod compose/env files).
- Verify resolved config without deploying: `docker compose --env-file <env> -f infra/docker/compose.prod.yml config`.
- Rollback: set `BACKEND_TAG` / `FRONTEND_TAG` to the previous known-good SHA in the deployment env, then `docker compose ... up -d` for the affected service.
- Local image builds: `docker build -t <tag> backend/` and `docker build -t <tag> frontend/` (multi-stage Dockerfiles; BE JAR `vaops-backend.jar`, FE nginx on 4200).
