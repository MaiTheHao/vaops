from __future__ import annotations

from pipeline.registry import pipe


@pipe("mock.print_summary")
def mock_print_summary(ctx):
    settings = ctx.settings
    pid = ctx.state.get("backend_pid")
    pid_path = settings["pid_path"]
    log_path = settings["log_path"]
    print(f"""
Mock environment is running.
  DB container : {settings['db_container']} ({settings['db_host']}:{settings['db_port_host']} -> {settings['db_port_container']}, db={settings['db_name']}, user={settings['db_user']})
  DB volume    : {settings['db_volume']}
  Backend URL  : {settings['base_url']}
  Swagger UI   : {settings['base_url'].rstrip('/')}/api-uidocs
  PID          : {pid} ({pid_path})
  Log file     : {log_path}

Demo accounts:
  admin    / Admin@123     (SUPER_ADMIN)
  manager  / Manager@123   (ADMIN)
  operator / Operator@123  (OPERATIONS)
  user     / User@123      (USER)

Run:    backend/scripts/verify_mock.py
Stop:   backend/scripts/stop_mock.py [--with-db] [--purge]
""")


@pipe("mock.print_stopped")
def mock_print_stopped(ctx):
    ctx.log("Done.")
