# Logs — retrieval

## Local compose stack

```bash
# from repo root; add -p <name> for an isolated project
docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml ps
docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml logs --tail=200 backend
docker compose --env-file infra/docker/.env.dev -f infra/docker/compose.dev.yml logs -f frontend nginx
```

- Containers: `vaops-backend-dev`, `vaops-frontend-dev`, `vaops-nginx-dev`, `vaops-db-dev`. Embedded Flyway migrations are logged by the backend container.
- Fallback: `docker logs --tail 200 vaops-backend-dev`.

## Test / build artifacts

- Backend surefire: `backend/target/surefire-reports/*.txt` (tests/failures/errors/skipped) and `*.xml`.
- Frontend: stdout of `pnpm run build` / `pnpm test`.

## GitHub Actions

`gh` is **not installed** on this host. If it is installed:

```bash
gh run list --limit 10
gh run view <run-id> --log-failed
gh run view <run-id> --log > /tmp/opencode/run-<run-id>.log
```

Without `gh`: ask the user to paste logs or use GitHub UI (repo → Actions → run), or API fallback (repo slug from `git remote get-url origin`):

```bash
curl -s -H "Authorization: Bearer $GITHUB_TOKEN" \
  "https://api.github.com/repos/<owner>/<repo>/actions/runs?per_page=5"
curl -sL -H "Authorization: Bearer $GITHUB_TOKEN" \
  "https://api.github.com/repos/<owner>/<repo>/actions/runs/<run-id>/logs" \
  -o /tmp/opencode/run-<run-id>.zip
```

- Never print `$GITHUB_TOKEN` or other secrets.

## Remote / production host (only after explicit confirmation)

- There is no GitHub Actions deploy workflow; connect via the team's approved host access path and, in the production compose directory: `docker compose -f compose.prod.yml logs --tail=200 backend`.
- Bound output with `--tail` / `--since`; never dump unbounded logs.

## Reporting

- Show a bounded tail of the relevant lines only. On failure include exit code and key error lines.
