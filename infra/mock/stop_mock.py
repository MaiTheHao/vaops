#!/usr/bin/env python3
import argparse
import os
import sys
from pathlib import Path

from pipeline.runner import run_pipeline

CONFIG_PATH = Path(__file__).resolve().parent / "pipelines.toml"

USAGE = """Usage: stop_mock.py [--with-db] [--purge] [--help]

Stops the mock backend started by run_mock.py (pid-based).

Options:
  --with-db   Also stop the mock database container (keeps data).
  --purge     Remove the mock database container and volume (implies --with-db).
  --help      Show this help and exit.
"""


def main() -> int:
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--with-db", action="store_true")
    parser.add_argument("--purge", action="store_true")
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
        "mock-down",
        {
            "with_db": args.with_db or args.purge,
            "purge": args.purge,
        },
        dict(os.environ),
    )


if __name__ == "__main__":
    sys.exit(main())
