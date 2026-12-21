#!/bin/sh
set -eu

: "${POSTGRES_USER:?POSTGRES_USER is required}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required}"
: "${POSTGRES_DB:?POSTGRES_DB is required}"
: "${DB_MIGRATE_USER:?DB_MIGRATE_USER is required}"
: "${DB_MIGRATE_PASSWORD:?DB_MIGRATE_PASSWORD is required}"
: "${DB_APP_USER:?DB_APP_USER is required}"
: "${DB_APP_PASSWORD:?DB_APP_PASSWORD is required}"

export PGPASSWORD="$POSTGRES_PASSWORD"

# Idempotent: safe to run before and after Flyway migrations.
psql -v ON_ERROR_STOP=1 \
  --host "${PGHOST:-postgres}" --port "${PGPORT:-5432}" \
  --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v db_name="$POSTGRES_DB" \
  -v migrate_user="$DB_MIGRATE_USER" -v migrate_password="$DB_MIGRATE_PASSWORD" \
  -v app_user="$DB_APP_USER" -v app_password="$DB_APP_PASSWORD" <<'EOSQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'migrate_user', :'migrate_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'migrate_user') \gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE', :'migrate_user', :'migrate_password') \gexec
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'app_user', :'app_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'app_user') \gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE', :'app_user', :'app_password') \gexec

REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db_name" TO :"migrate_user", :"app_user";
GRANT USAGE, CREATE ON SCHEMA public TO :"migrate_user";
GRANT USAGE ON SCHEMA public TO :"app_user";

-- Transfer ownership of any pre-existing objects to the migration role.
SELECT format('ALTER TABLE public.%I OWNER TO %I', tablename, :'migrate_user')
FROM pg_tables WHERE schemaname = 'public' \gexec
SELECT format('ALTER SEQUENCE public.%I OWNER TO %I', sequencename, :'migrate_user')
FROM pg_sequences WHERE schemaname = 'public' \gexec

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO :"app_user";
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO :"app_user";

SELECT format('REVOKE ALL PRIVILEGES ON TABLE public.flyway_schema_history FROM %I', :'app_user')
WHERE to_regclass('public.flyway_schema_history') IS NOT NULL \gexec

ALTER DEFAULT PRIVILEGES FOR ROLE :"migrate_user" IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO :"app_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"migrate_user" IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO :"app_user";
EOSQL
