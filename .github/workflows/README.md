# VAOPS GitHub Actions CI Workflows

This directory contains the GitHub Actions CI pipeline definitions for the **VAOPS** project. The workflows verify each change inside Docker and publish immutable, commit-tagged container images to Docker Hub for deployment on Kubernetes.

---

## Workflows Overview

### 1. Backend CI (`backend-cicd.yml`)
* **Trigger**:
  * `push` or `pull_request` affecting `.github/workflows/backend-cicd.yml` or `backend/**` on the `master` branch (plus manual `workflow_dispatch`).
* **Pipeline Stages**:
  * **`test`**: Builds the `test` stage of `backend/Dockerfile` with Docker Buildx, running `./mvnw test` inside the container (no host JDK setup, no artifact upload). Maven dependencies are cached via the BuildKit cache mount on `/root/.m2`.
  * **`docker-build-push`** *(master branch push only, requires `test`)*: Builds the `production` stage of `backend/Dockerfile` — compiling the JAR inside the image — and pushes it to Docker Hub tagged with `${github.sha}` and `latest`. The `build` stage is reused from the shared GitHub Actions (GHA) layer cache.

---

### 2. Frontend CI (`frontend-cicd.yml`)
* **Trigger**:
  * `push` or `pull_request` affecting `.github/workflows/frontend-cicd.yml` or `frontend/**` on the `master` branch (plus manual `workflow_dispatch`).
* **Pipeline Stages**:
  * **`verify`**: Builds the `build` stage of `frontend/Dockerfile` with Docker Buildx, compiling the Angular bundle inside the container (no host pnpm/Node setup, no artifact upload). pnpm dependencies are cached via the BuildKit cache mount on the pnpm store.
  * **`docker-build-push`** *(master branch push only, requires `verify`)*: Builds the `production` stage of `frontend/Dockerfile` — reusing the cached `deps` layer — and pushes it to Docker Hub tagged with `${github.sha}` and `latest`. Runtime configuration (`apiUrl`) is served from `config.*.json`, so the image is environment-agnostic and no build args are passed.

---

> **Note:** The legacy VPS deployment workflow (`infra-cicd.yml`) and the `deploy` jobs of the backend/frontend workflows have been removed as part of the migration to Kubernetes. Deployment is handled outside GitHub Actions (e.g. GitOps pulling the `${github.sha}` tags).

---

## Environment Variables & Repository Secrets

For a detailed list and description of all required GitHub Repository Secrets, please see [ENV.md](./ENV.md).
