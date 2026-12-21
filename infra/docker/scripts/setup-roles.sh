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
REVOKE CREATE ON DATABASE :"db_name" FROM :"app_user";
REVOKE CREATE ON SCHEMA public FROM :"app_user";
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

-- On a fresh volume Flyway creates flyway_schema_history after this script runs, and
-- ALTER DEFAULT PRIVILEGES below would grant the app role DML on it. Revoke it as
-- soon as Flyway creates the table so the app role can never modify schema history.
-- The trigger function must NOT live in schema public: Flyway's baseline-on-migrate
-- treats a non-empty public schema as pre-existing and would baseline at V1 on a
-- fresh database, skipping V1__init_iam_system.sql.
CREATE SCHEMA IF NOT EXISTS vaops_internal;
REVOKE ALL ON SCHEMA vaops_internal FROM PUBLIC;
SELECT format('REVOKE ALL ON SCHEMA vaops_internal FROM %I', :'app_user') \gexec
SELECT format('REVOKE ALL ON SCHEMA vaops_internal FROM %I', :'migrate_user') \gexec

SELECT format($fn$
CREATE OR REPLACE FUNCTION vaops_internal.vaops_revoke_app_flyway_history()
RETURNS event_trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog
AS $body$
DECLARE
  history_oid oid := to_regclass('public.flyway_schema_history');
BEGIN
  IF history_oid IS NOT NULL AND EXISTS (
    SELECT 1 FROM pg_event_trigger_ddl_commands()
    WHERE objid = history_oid AND command_tag = 'CREATE TABLE'
  ) THEN
    EXECUTE format('REVOKE ALL PRIVILEGES ON TABLE public.flyway_schema_history FROM %%I', %L);
  END IF;
END;
$body$;
$fn$, :'app_user') \gexec
REVOKE ALL ON FUNCTION vaops_internal.vaops_revoke_app_flyway_history() FROM PUBLIC;
DROP EVENT TRIGGER IF EXISTS vaops_revoke_app_flyway_history;
DROP FUNCTION IF EXISTS public.vaops_revoke_app_flyway_history();
CREATE EVENT TRIGGER vaops_revoke_app_flyway_history
  ON ddl_command_end
  WHEN TAG IN ('CREATE TABLE', 'CREATE TABLE AS', 'SELECT INTO')
  EXECUTE FUNCTION vaops_internal.vaops_revoke_app_flyway_history();

ALTER DEFAULT PRIVILEGES FOR ROLE :"migrate_user" IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO :"app_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"migrate_user" IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO :"app_user";
EOSQL
