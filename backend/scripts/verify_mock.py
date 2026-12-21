#!/usr/bin/env python3
"""End-to-end verification of the mock backend (API contract / RBAC / seed data).

Usage: BASE_URL=<base-url> backend/scripts/verify_mock.py
"""
import os
import sys
from pathlib import Path

from pipeline.runner import run_pipeline

CONFIG_PATH = Path(__file__).resolve().parent / "pipelines.toml"


def main() -> int:
    return run_pipeline(
        str(CONFIG_PATH),
        "mock-verify",
        {},
        dict(os.environ),
    )


if __name__ == "__main__":
    sys.exit(main())
