# Dev TLS certificates

Self-signed **localhost-only** certificate/key used by `infra/docker/compose.dev.yml`
and `infra/docker/nginx/nginx.conf` for HTTPS on `https://localhost:8443`.

| File | Purpose |
|---|---|
| `localhost.crt` | Public certificate (`CN=localhost`, SAN `DNS:localhost`, `IP:127.0.0.1`, `IP:::1`) |
| `localhost.key` | Private key (DEV ONLY — never use in production) |

Regenerate (idempotent; only replaces missing or expiring certificates):

```bash
# generate if missing / expiring within 7 days
infra/docker/scripts/gen-dev-tls.sh

# force regeneration (e.g. SAN/validity changes)
infra/docker/scripts/gen-dev-tls.sh --force
```

Production uses real certificates mounted via `TLS_CERT_FILE` / `TLS_KEY_FILE`
(see `infra/docker/.env.example` and `infra/docker/compose.prod.yml`).
