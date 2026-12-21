#!/bin/sh
set -eu

# Generate the self-signed DEV TLS certificate used by infra/docker/compose.dev.yml.
# NEVER use these files in production.
#
# Usage:
#   infra/docker/scripts/gen-dev-tls.sh           # generate only if missing/expiring (<7 days)
#   infra/docker/scripts/gen-dev-tls.sh --force   # always regenerate

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
TLS_DIR="${TLS_DIR:-$SCRIPT_DIR/../tls}"
CERT="${TLS_CERT_NAME:-$TLS_DIR/localhost.crt}"
KEY="${TLS_KEY_NAME:-$TLS_DIR/localhost.key}"

mkdir -p "$TLS_DIR"

if [ "${1:-}" != "--force" ] && [ -f "$CERT" ] && [ -f "$KEY" ] \
  && openssl x509 -checkend 604800 -noout -in "$CERT" >/dev/null 2>&1; then
  echo "Dev TLS certificate is valid: $CERT"
  exit 0
fi

openssl req -x509 -newkey rsa:2048 -nodes -sha256 -days 365 \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1,IP:::1" \
  -keyout "$KEY" -out "$CERT" >/dev/null 2>&1
chmod 600 "$KEY"
chmod 644 "$CERT"

echo "Generated dev TLS certificate: $CERT"
echo "Generated dev TLS private key: $KEY"
