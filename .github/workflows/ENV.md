# VAOPS Environment Variables & Secrets

## GitHub Repository Secrets (used by CI)

Configure these under **Settings > Secrets and variables > Actions**:

| Secret Name | Description | Used In Workflows |
| :--- | :--- | :--- |
| `DOCKER_USERNAME` | Docker Hub account username used for registry authentication and image tagging. | `backend-cicd.yml`, `frontend-cicd.yml` |
| `DOCKER_PASSWORD` | Docker Hub personal access token or password. | `backend-cicd.yml`, `frontend-cicd.yml` |

> The frontend API URL is resolved at runtime from `public/config.default.json` and `public/config.override.json` (served no-cache by nginx), so there is no build-time API URL secret or build-arg.

## Runtime environment variables (not consumed by GitHub Actions)

Keys and per-key descriptions live next to the services that use them:

- `infra/docker/compose.prod.yml` — production stack keys.
- `infra/docker/compose.dev.yml` — local dev stack keys.
- `infra/docker/.env.example` — annotated reference (database roles, TLS, registry, CORS, JWT).

Invariants to preserve in any deployment environment (Compose `.env.prod`, K8s `Secret`/`ConfigMap`):

- `BE_CORS_ALLOWED_ORIGINS` is required in prod and maps to backend `VAOPS_CORS_ALLOWED_ORIGINS` (startup fails if unset).
- `VAOPS_AUTH_JWT_ACCESS_SECRET` and `VAOPS_AUTH_JWT_REFRESH_SECRET` must be non-empty and differ from each other (`AuthProperties`).
- The backend runs Flyway as the migration role (`vaops_migrate`), then serves with the least-privilege app role (`vaops_app`); `POSTGRES_USER` is init/admin only.
- Prod gateway requires TLS certificate/key files.

## Retired variables

These are no longer used by any workflow or service; remove them from GitHub secrets / deployment configs if present:

| Retired Name | Reason |
| :--- | :--- |
| `TAILSCALE_CLIENT_ID`, `TAILSCALE_SECRET` | Old VPS/Tailscale deploy flow removed. |
| `VPS_IP`, `VPS_USERNAME`, `SSH_PRIVATE_KEY` | Old VPS deploy flow removed. |
| `NG_APP_API_URL` | Frontend resolves `apiUrl` at runtime from config JSON; no build-time arg. |
| `VAOPS_APP_ALLOWED_ORIGINS` | Wrong name for CORS; use `VAOPS_CORS_ALLOWED_ORIGINS` (via `BE_CORS_ALLOWED_ORIGINS` in Compose). |
| `CORS_ALLOWED_ORIGINS` | Replaced by `VAOPS_CORS_ALLOWED_ORIGINS` (via `BE_CORS_ALLOWED_ORIGINS` in Compose). |
