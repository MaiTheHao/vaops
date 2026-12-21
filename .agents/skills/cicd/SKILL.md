---
name: cicd
description: VAOPS CI/CD and dev-run skill. Use when the user says "Run system", "Run FE", "Run BE", "run tests", "run unit/it/e2e", "deploy", "CI", "retrieve logs", "chạy hệ thống", "chạy BE", "chạy FE", "chạy test", or "lấy log" for this repo. Covers local run (compose.dev + native Maven/pnpm), test execution, GitHub Actions workflows, deploy/rollback, and log retrieval.
---

# VAOPS CI/CD & Run (cicd)

Run, test, deploy and read logs for VAOPS. Report evidence: exact command, exit code, test totals, URL/port.

## Repo map

| Area | Path | Stack |
|---|---|---|
| Backend | `backend/` | Java 25, Spring Boot 4, Maven wrapper `./mvnw`, port 8080 |
| Frontend | `frontend/` | Angular 22, pnpm, dev port 4200 |
| Infra | `infra/docker/` (`compose.dev.yml`, `compose.prod.yml`, `nginx.conf`), Flyway migrations `backend/src/main/resources/db/migration/` | Docker Compose, PostgreSQL 17, Flyway (embedded in backend) |
| CI/CD | `.github/workflows/{backend,frontend,infra}-cicd.yml`, `README.md`, `ENV.md` | GitHub Actions |

## Routing

| User intent | Do | Details |
|---|---|---|
| Run BE / backend | `cd backend && ./mvnw spring-boot:run` | `references/commands.md` |
| Run FE / frontend | `cd frontend && pnpm install --frozen-lockfile && pnpm start` | `references/commands.md` |
| Run system / full stack | `docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml up -d --build` → `https://localhost:8443` (self-signed dev TLS) | `references/commands.md` |
| Run unit / IT tests | BE `cd backend && ./mvnw test` · FE `cd frontend && pnpm test` | `references/commands.md` |
| Run e2e | Not configured — check evidence, propose setup or smoke checks | `references/commands.md` |
| Deploy / release / rollback | CI on push `master`; manual prod procedure | `references/deploy.md` |
| Retrieve logs | Compose logs, surefire reports, `gh run view --log-failed` | `references/logs.md` |

Load **only** the reference file you need.

## Gates (non-negotiable)

1. **Ask before** deploying to prod/VPS, running `docker compose down -v` (deletes DB volume), resetting DB, or touching remote hosts. Local `up -d`, tests and builds are fine.
2. **Never print secrets** (`.env*` values, `ENV.md` values, JWT secrets, tokens).
3. Never `git commit` / `git push` unless the user asks.
4. Tests/build: report exit code + totals. Red or missing tool → say **FAILED/BLOCKED** with evidence; never claim success without a run.
5. Do not install E2E frameworks unasked.

## Current repo facts

- BE tests: 26 `*Test.java` under `backend/src/test`; surefire only (no failsafe, no Testcontainers). `./mvnw test` covers unit + integration.
- FE tests: `pnpm test` → `ng test` (`@angular/build:unit-test`, Vitest); currently zero `*.spec.ts`/`*.test.ts` → "No tests found" is the current expected state.
- No E2E framework (Playwright/Cypress/...).
- Compose.dev project name is `vaops-dev`; pass `-p <name>` for an isolated stack.
- `gh` CLI is **not installed** locally; see `references/logs.md` for fallback.

## References

- `references/commands.md` — run / test / smoke commands + prerequisites
- `references/deploy.md` — workflows, prod compose, rollback, secrets rules
- `references/logs.md` — local, container and CI log retrieval
