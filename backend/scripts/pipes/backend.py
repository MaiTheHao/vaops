from __future__ import annotations

import os
import re
import shutil
import signal
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

from pipeline.registry import condition, pipe

REPO_ROOT = Path(__file__).resolve().parents[3]
BACKEND_ROOT = Path(__file__).resolve().parents[2]


def _run_command(args, *, cwd=None, capture=False):
    return subprocess.run(
        args,
        cwd=cwd,
        text=True,
        stdout=subprocess.PIPE if capture else None,
        stderr=subprocess.PIPE if capture else None,
    )


def _resolve_path(ctx, key: str) -> Path:
    return REPO_ROOT / ctx.settings[key]


def _pid_alive(pid: int) -> bool:
    try:
        os.kill(pid, 0)
        return True
    except PermissionError:
        return True
    except (ProcessLookupError, ValueError):
        return False


def _stop_pid(ctx, pid: int):
    if not _pid_alive(pid):
        return
    ctx.log(f"Stopping previous backend (pid {pid})...")
    try:
        os.kill(pid, signal.SIGTERM)
    except OSError:
        return
    for _ in range(10):
        if not _pid_alive(pid):
            return
        time.sleep(1)
    ctx.log(f"Process {pid} did not stop after 10s; sending SIGKILL.")
    try:
        os.kill(pid, signal.SIGKILL)
    except OSError:
        pass
    time.sleep(1)


def _tail_log(ctx, lines: int, stream):
    try:
        content = _resolve_path(ctx, "log_path").read_text(
            encoding="utf-8", errors="replace"
        ).splitlines()
    except OSError:
        return
    for line in content[-lines:]:
        print(line, file=stream)


@condition("build_needed")
def build_needed(ctx) -> bool:
    jar_path = _resolve_path(ctx, "jar_path")
    if not jar_path.is_file():
        return True
    jar_mtime = jar_path.stat().st_mtime
    sources = [BACKEND_ROOT / "pom.xml"]
    src_main = BACKEND_ROOT / "src" / "main"
    if src_main.exists():
        sources.extend(path for path in src_main.rglob("*") if path.is_file())
    return any(
        path.stat().st_mtime > jar_mtime for path in sources if path.exists()
    )


@pipe("backend.require_jar")
def backend_require_jar(ctx):
    ctx.log("Skipping Maven build (--no-build).")
    jar_path = _resolve_path(ctx, "jar_path")
    if not jar_path.is_file():
        raise RuntimeError(f"Jar not found at {jar_path} and --no-build was specified.")


@pipe("backend.build_if_needed")
def backend_build_if_needed(ctx):
    jar_path = _resolve_path(ctx, "jar_path")
    if not build_needed(ctx):
        ctx.log(f"Jar is up to date: {jar_path}")
        return
    if not shutil.which("java"):
        raise RuntimeError("java is required but not found on PATH")
    ctx.log("Building backend jar (./mvnw -q -DskipTests package)...")
    build = _run_command(
        ["./mvnw", "-q", "-DskipTests", "package"],
        cwd=str(BACKEND_ROOT),
    )
    if build.returncode != 0:
        raise RuntimeError("Maven build failed")
    if not jar_path.is_file():
        raise RuntimeError(f"Build finished but jar not found at {jar_path}")
    ctx.log(f"Build complete: {jar_path}")


@pipe("backend.stop_previous")
def backend_stop_previous(ctx):
    pid_path = _resolve_path(ctx, "pid_path")
    if pid_path.is_file():
        old_pid = pid_path.read_text().strip()
        if old_pid.isdigit():
            _stop_pid(ctx, int(old_pid))
        pid_path.unlink(missing_ok=True)

    if shutil.which("ss"):
        ss = _run_command(["ss", "-ltn"], capture=True)
        port = ctx.settings["mock_port"]
        if re.search(rf"[:.]{port}\s", ss.stdout or ""):
            ctx.log(
                f"WARN: port {port} still appears to be in use; attempting to start anyway."
            )


def _health_up(url: str) -> bool:
    try:
        with urllib.request.urlopen(url, timeout=3) as response:
            return "UP" in response.read().decode("utf-8", errors="replace")
    except Exception:
        return False


@pipe("backend.start")
def backend_start(ctx):
    if not shutil.which("java"):
        raise RuntimeError("java is required but not found on PATH")
    settings = ctx.settings
    jar_path = _resolve_path(ctx, "jar_path")
    log_path = _resolve_path(ctx, "log_path")
    pid_path = _resolve_path(ctx, "pid_path")
    log_path.parent.mkdir(parents=True, exist_ok=True)
    pid_path.parent.mkdir(parents=True, exist_ok=True)

    ctx.log(f"Starting mock backend on port {settings['mock_port']}...")
    log_handle = log_path.open("w", encoding="utf-8")
    try:
        process = subprocess.Popen(
            [
                "java", "-jar", str(jar_path),
                f"--server.port={settings['mock_port']}",
                f"--vaops.databases.primary.host={settings['db_host']}",
                f"--vaops.databases.primary.port={settings['db_port_host']}",
                f"--vaops.databases.primary.name={settings['db_name']}",
                f"--vaops.databases.primary.username={settings['db_user']}",
                f"--vaops.databases.primary.password={settings['db_password']}",
                "--spring.flyway.enabled=false",
                "--spring.jpa.show-sql=false",
            ],
            stdin=subprocess.DEVNULL,
            stdout=log_handle,
            stderr=subprocess.STDOUT,
            start_new_session=True,
        )
    finally:
        log_handle.close()
    pid_path.write_text(str(process.pid) + "\n")
    ctx.state["backend_process"] = process
    ctx.state["backend_pid"] = process.pid


@pipe("backend.wait_health")
def backend_wait_health(ctx):
    settings = ctx.settings
    process = ctx.state["backend_process"]
    pid = ctx.state["backend_pid"]
    timeout = int(settings.get("health_timeout_s", 90))
    health_url = f"{settings['base_url'].rstrip('/')}/actuator/health"
    pid_path = _resolve_path(ctx, "pid_path")
    ctx.log(f"Waiting for backend health endpoint (up to {timeout}s)...")

    for _ in range(timeout):
        if process.poll() is not None:
            _tail_log(ctx, 80, sys.stderr)
            pid_path.unlink(missing_ok=True)
            raise RuntimeError(f"Backend process (pid {pid}) exited during startup.")
        if _health_up(health_url):
            return
        time.sleep(1)

    _tail_log(ctx, 80, sys.stderr)
    try:
        process.terminate()
    except OSError:
        pass
    pid_path.unlink(missing_ok=True)
    raise RuntimeError(f"Backend did not become healthy within {timeout}s. Last 80 log lines:")


@pipe("backend.stop_pid")
def backend_stop_pid(ctx):
    pid_path = _resolve_path(ctx, "pid_path")
    if not pid_path.is_file():
        ctx.log(f"No pid file found ({pid_path}); backend already stopped.")
        return
    raw_pid = pid_path.read_text().strip()
    if raw_pid.isdigit() and _pid_alive(int(raw_pid)):
        pid = int(raw_pid)
        ctx.log(f"Stopping mock backend (pid {pid})...")
        try:
            os.kill(pid, signal.SIGTERM)
        except OSError:
            pass
        stopped = False
        for _ in range(10):
            if not _pid_alive(pid):
                stopped = True
                break
            time.sleep(1)
        if not stopped:
            ctx.log(f"Process {pid} did not stop after 10s; sending SIGKILL.")
            try:
                os.kill(pid, signal.SIGKILL)
            except OSError:
                pass
            time.sleep(1)
    else:
        ctx.log(f"No live process for pid file ({pid_path}); already stopped.")
    pid_path.unlink(missing_ok=True)
