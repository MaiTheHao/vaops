#!/usr/bin/env python3
import argparse
import os
import sys
from pathlib import Path

from pipeline.runner import run_pipeline

CONFIG_PATH = Path(__file__).resolve().parent / "pipelines.toml"

USAGE = """Usage: run_mock.py [--reset] [--no-build] [--help]

Starts the mock backend with its dedicated Postgres container and applies
SQL migrations idempotently.

Options:
  --reset      Remove the mock database container and volume before starting
               (fresh database).
  --no-build   Skip Maven packaging even if the jar is missing or stale.
  --help       Show this help and exit.

Demo accounts:
  admin / Admin@123        (SUPER_ADMIN)
  manager / Manager@123    (ADMIN)
  operator / Operator@123  (OPERATIONS)
  user / User@123          (USER)
"""


def main() -> int:
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--reset", action="store_true")
    parser.add_argument("--no-build", action="store_true")
    parser.add_argument("--help", "-h", action="store_true")
    try:
        args = parser.parse_args()
    except SystemExit:
        print(USAGE, file=sys.stderr)
        return 2

    if args.help:
        print(USAGE)
        return 0

    return run_pipeline(
        str(CONFIG_PATH),
        "mock-up",
        {"reset": args.reset, "no_build": args.no_build},
        dict(os.environ),
    )


if __name__ == "__main__":
    sys.exit(main())
