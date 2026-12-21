from __future__ import annotations

import sys
from typing import Any

from .conditions import ConditionError, evaluate_condition
from .config import ConfigError, get_pipeline_spec, load_config
from .context import PipeContext
from .registry import discover_pipes, get_pipe


def _normalize_steps(raw_steps: list[Any], label: str) -> list[dict[str, Any]]:
    normalized: list[dict[str, Any]] = []
    for entry in raw_steps:
        if isinstance(entry, str):
            normalized.append({"pipe": entry})
        elif isinstance(entry, dict) and isinstance(entry.get("pipe"), str):
            normalized.append(entry)
        else:
            raise ConfigError(f"Invalid step in pipeline {label}: {entry!r}")
    return normalized


def _run_steps(ctx: PipeContext, steps: list[dict[str, Any]]) -> bool:
    for step in steps:
        pipe_name = step["pipe"]
        when = step.get("when")
        try:
            should_run = evaluate_condition(when, ctx)
        except ConditionError as error:
            ctx.log(f"ERROR: invalid condition for pipe '{pipe_name}': {error}")
            return False
        if not should_run:
            ctx.log(f"SKIP {pipe_name} (when: {when})")
            continue
        pipe_func = get_pipe(pipe_name)
        if pipe_func is None:
            ctx.log(f"ERROR: unknown pipe '{pipe_name}'")
            return False
        ctx.log(f"RUN  {pipe_name}")
        try:
            pipe_func(ctx)
        except Exception as error:
            ctx.log(f"ERROR: pipe '{pipe_name}' failed: {error}")
            if not step.get("continue_on_error", False):
                return False
            continue
        ctx.log(f"DONE {pipe_name}")
    return True


def run_pipeline(
    config_path: str,
    pipeline: str,
    cli_args: dict[str, Any],
    env: dict[str, str],
) -> int:
    discover_pipes()
    try:
        config = load_config(config_path)
        spec = get_pipeline_spec(config, pipeline)
        steps = _normalize_steps(spec.get("steps", []), pipeline)
        finally_steps = _normalize_steps(spec.get("finally", []), f"{pipeline}.finally")
        ctx = PipeContext.from_config(config_path, pipeline, cli_args, env)
    except Exception as error:
        print(f"[pipeline] ERROR: {error}", file=sys.stderr, flush=True)
        return 1

    steps_ok = _run_steps(ctx, steps)
    finally_ok = _run_steps(ctx, finally_steps)
    return 0 if steps_ok and finally_ok else 1
