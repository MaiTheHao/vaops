from __future__ import annotations

import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

from pipeline.registry import pipe

REPO_ROOT = Path(__file__).resolve().parents[3]


def _run_command(args, *, input_text=None, capture=False):
    return subprocess.run(
        args,
        input=input_text,
        text=True,
        stdout=subprocess.PIPE if capture else None,
        stderr=subprocess.PIPE if capture else None,
    )


def _require_docker():
    if not shutil.which("docker"):
        raise RuntimeError("docker is required but not found on PATH")


def _docker_capture(*args):
    return _run_command(["docker", *args], capture=True)


def _docker_psql(ctx, *args, input_text=None):
    settings = ctx.settings
    return _run_command(
        [
            "docker", "exec", "-i", settings["db_container"],
            "psql", "-U", settings["db_user"], "-d", settings["db_name"],
            "-v", "ON_ERROR_STOP=1", *args,
        ],
        input_text=input_text,
    )


def _psql_capture(ctx, sql):
    settings = ctx.settings
    result = _run_command(
        [
            "docker", "exec", settings["db_container"],
            "psql", "-U", settings["db_user"], "-d", settings["db_name"],
            "-tAc", sql,
        ],
        capture=True,
    )
    if result.returncode != 0:
        return None
    return result.stdout.strip()


def _natural_key(path: Path):
    return [int(part) if part.isdigit() else part.lower() for part in re.split(r"(\d+)", path.name)]


@pipe("db.reset")
def db_reset(ctx):
    _require_docker()
    settings = ctx.settings
    container = settings["db_container"]
    volume = settings["db_volume"]
    ctx.log("Resetting mock database (removing container + volume)...")
    _docker_capture("rm", "-f", container)
    _docker_capture("volume", "rm", volume)


@pipe("db.ensure")
def db_ensure(ctx):
    _require_docker()
    settings = ctx.settings
    container = settings["db_container"]
    inspect = _docker_capture("inspect", container)
    if inspect.returncode == 0:
        running = _docker_capture("inspect", "-f", "{{.State.Running}}", container)
        if running.returncode == 0 and running.stdout.strip() == "true":
            ctx.log(f"Reusing running container {container}")
        else:
            ctx.log(f"Starting existing stopped container {container}")
            started = _docker_capture("start", container)
            if started.returncode != 0:
                raise RuntimeError(
                    f"Failed to start container {container}: {started.stderr.strip()}"
                )
        return

    ctx.log(f"Creating container {container} ({settings['db_image']})...")
    created = _docker_capture(
        "run", "-d",
        "--name", container,
        "-e", f"POSTGRES_USER={settings['db_user']}",
        "-e", f"POSTGRES_PASSWORD={settings['db_password']}",
        "-e", f"POSTGRES_DB={settings['db_name']}",
        "-p", f"{settings['db_host']}:{settings['db_port_host']}:{settings['db_port_container']}",
        "-v", f"{settings['db_volume']}:/var/lib/postgresql/data",
        settings["db_image"],
    )
    if created.returncode != 0:
        raise RuntimeError(
            f"Failed to create container {container}: {created.stderr.strip()}"
        )


@pipe("db.wait_ready")
def db_wait_ready(ctx):
    settings = ctx.settings
    container = settings["db_container"]
    timeout = int(settings.get("ready_timeout_s", 60))
    ctx.log(f"Waiting for PostgreSQL to accept connections (up to {timeout}s)...")
    for _ in range(timeout):
        check = _docker_capture(
            "exec", container, "pg_isready",
            "-U", settings["db_user"], "-d", settings["db_name"],
        )
        if check.returncode == 0:
            ctx.log("PostgreSQL is ready.")
            return
        time.sleep(1)
    logs = _docker_capture("logs", "--tail", "50", container)
    if logs.stdout:
        print(logs.stdout, file=sys.stderr)
    if logs.stderr:
        print(logs.stderr, file=sys.stderr)
    raise RuntimeError(f"PostgreSQL in {container} did not become ready within {timeout}s")


@pipe("db.migrate")
def db_migrate(ctx):
    settings = ctx.settings
    created = _docker_psql(
        ctx,
        "-q", "-c",
        "CREATE TABLE IF NOT EXISTS mock_migration_history (\n"
        "  version text PRIMARY KEY,\n"
        "  applied_at timestamptz NOT NULL DEFAULT now()\n"
        ");",
    )
    if created.returncode != 0:
        raise RuntimeError("Failed to create mock_migration_history table")

    migrations_dir = REPO_ROOT / settings["migrations_dir"]
    mock_seed_dir = REPO_ROOT / settings["mock_seed_dir"]
    migration_files = sorted(migrations_dir.glob("V*__*.sql"), key=_natural_key)
    mock_seed_files = sorted(mock_seed_dir.glob("M*__*.sql"), key=_natural_key)

    if not migration_files:
        raise RuntimeError(
            f"No migration files found in {migrations_dir} (expected V*__*.sql)"
        )

    applied_count = 0

    def apply_sql_file(path: Path):
        nonlocal applied_count
        base = path.name
        version = base.split("_", 1)[0]
        already = _psql_capture(
            ctx,
            f"SELECT 1 FROM mock_migration_history WHERE version = '{version}'",
        )
        if already == "1":
            ctx.log(f"Migration {version} already applied ({base})")
            return
        ctx.log(f"Applying migration {version} ({base})...")
        result = _docker_psql(ctx, input_text=path.read_text(encoding="utf-8"))
        if result.returncode != 0:
            raise RuntimeError(
                f"Migration {version} ({base}) failed. "
                "Database left in current state; fix and re-run (or use --reset)."
            )
        mark = _docker_psql(
            ctx,
            "-q", "-c",
            f"INSERT INTO mock_migration_history(version) VALUES ('{version}') "
            "ON CONFLICT (version) DO NOTHING;",
        )
        if mark.returncode != 0:
            raise RuntimeError(
                f"Failed to record migration {version} in mock_migration_history"
            )
        applied_count += 1

    for migration_file in migration_files:
        apply_sql_file(migration_file)
    for mock_seed_file in mock_seed_files:
        apply_sql_file(mock_seed_file)
    ctx.log(f"Migrations up to date ({applied_count} newly applied).")


@pipe("db.verify_seed")
def db_verify_seed(ctx):
    missing_perm_count = _psql_capture(
        ctx,
        """
  SELECT count(*)
  FROM roles r
  CROSS JOIN permissions p
  WHERE r.code IN ('ADMIN', 'SUPER_ADMIN')
    AND r.deleted_at IS NULL
    AND p.deleted_at IS NULL
    AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
    );
""",
    )
    if missing_perm_count:
        if missing_perm_count != "0":
            raise RuntimeError(
                f"Seed invariant failed: {missing_perm_count} missing "
                "ADMIN/SUPER_ADMIN role_permissions"
            )
        ctx.log("Seed invariant OK: 0 missing ADMIN/SUPER_ADMIN role_permissions.")
    else:
        ctx.log("WARN: could not evaluate ADMIN/SUPER_ADMIN role_permissions invariant.")

    counts = _psql_capture(
        ctx,
        """
  SELECT 'users=' || (SELECT count(*) FROM users WHERE deleted_at IS NULL)
      || ' roles=' || (SELECT count(*) FROM roles WHERE deleted_at IS NULL)
      || ' permissions=' || (SELECT count(*) FROM permissions WHERE deleted_at IS NULL);
""",
    )
    if counts:
        ctx.log(f"DB counts: {counts}")


def hard_cleanup_qa(ctx):
    if not shutil.which("docker"):
        return
    settings = ctx.settings
    try:
        inspect = _docker_capture("inspect", "-f", "{{.State.Running}}", settings["db_container"])
        if inspect.returncode == 0 and inspect.stdout.strip() == "true":
            _run_command(
                [
                    "docker", "exec", "-i", settings["db_container"],
                    "psql", "-U", settings["db_user"], "-d", settings["db_name"],
                    "-v", "ON_ERROR_STOP=1", "-q",
                ],
                input_text=(
                    "DELETE FROM users WHERE account_name = 'qa.tester';\n"
                    "DELETE FROM roles WHERE code = 'QA_TEST';\n"
                    "DELETE FROM permissions WHERE resource = 'QA';\n"
                ),
            )
    except Exception:
        pass


@pipe("db.hard_cleanup_qa")
def db_hard_cleanup_qa(ctx):
    hard_cleanup_qa(ctx)


@pipe("db.stop")
def db_stop(ctx):
    if not shutil.which("docker"):
        ctx.log("WARN: docker not found on PATH; skipped database container operations.")
        return
    settings = ctx.settings
    container = settings["db_container"]
    if _docker_capture("inspect", container).returncode == 0:
        ctx.log(f"Stopping container {container}...")
        _docker_capture("stop", container)
    else:
        ctx.log("Container does not exist.")


@pipe("db.purge")
def db_purge(ctx):
    if not shutil.which("docker"):
        ctx.log("WARN: docker not found on PATH; skipped database container operations.")
        return
    settings = ctx.settings
    container = settings["db_container"]
    volume = settings["db_volume"]
    ctx.log(f"Removing container {container} and volume {volume}...")
    _docker_capture("rm", "-f", container)
    _docker_capture("volume", "rm", volume)
