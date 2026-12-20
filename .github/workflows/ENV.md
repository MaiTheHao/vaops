# VAOPS Required Environment Secrets

To ensure the GitHub Actions CI pipelines execute successfully, configure the following secrets under **Settings > Secrets and variables > Actions**:

## GitHub Repository Secrets (used by CI)

| Secret Name | Description | Used In Workflows |
| :--- | :--- | :--- |
| `DOCKER_USERNAME` | Docker Hub account username used for registry authentication and image tagging. | `backend-cicd.yml`, `frontend-cicd.yml` |
| `DOCKER_PASSWORD` | Docker Hub personal access token or password. | `backend-cicd.yml`, `frontend-cicd.yml` |

> **Note:** The frontend API URL is resolved at runtime from `public/config.default.json` and `public/config.override.json` (served no-cache by nginx), so no build-time API URL secret or build-arg is required; the frontend image is environment-agnostic.

## Legacy / Runtime Secrets (no longer consumed by GitHub Actions)

The following secrets are **not referenced by any workflow** since the VPS deployment workflow was removed. Back them up in a secure secret store and migrate them to Kubernetes `Secret` resources (or External Secrets / Sealed Secrets) before removing them from GitHub during the K8s cutover:

| Secret Name | Purpose |
| :--- | :--- |
| `TAILSCALE_CLIENT_ID` | Legacy Tailscale OAuth client ID (VPS access). Safe to remove once VPS is decommissioned. |
| `TAILSCALE_SECRET` | Legacy Tailscale OAuth secret (VPS access). |
| `VPS_IP` | Legacy production VPS IP address. |
| `VPS_USERNAME` | Legacy VPS SSH username. |
| `SSH_PRIVATE_KEY` | Legacy VPS SSH private key. |
| `DB_PORT` | PostgreSQL database port (e.g. `5432`). |
| `DB_NAME` | Production database name. |
| `POSTGRES_USER` | Production database superuser/username. |
| `POSTGRES_PASSWORD` | Production database user password. |
| `BE_CORS_ALLOWED_ORIGINS` | Allowed origins for backend CORS (e.g. `https://vaops.id.vn`). |
| `VAOPS_AUTH_JWT_ACCESS_SECRET` | Signing key for JWT access tokens. Must be non-empty and must differ from `VAOPS_AUTH_JWT_REFRESH_SECRET`. |
| `VAOPS_AUTH_JWT_REFRESH_SECRET` | Signing key for JWT refresh tokens. Must be non-empty and must differ from `VAOPS_AUTH_JWT_ACCESS_SECRET`. |
| `VAOPS_AUTH_JWT_PREVIOUS_ACCESS_SECRET` | Optional previous access-token secret accepted during key rotation. Leave unset outside a rotation window. |
| `VAOPS_AUTH_JWT_PREVIOUS_REFRESH_SECRET` | Optional previous refresh-token secret accepted during key rotation. Leave unset outside a rotation window. |

> **Note:** The backend validates that the access and refresh secrets are both present and distinct (`AuthProperties`). The legacy deploy workflow failed early if they were empty or equal; ensure the same invariant holds in the Kubernetes `Secret` values.
