from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Callable

from .config import get_pipeline_spec, load_config, resolve_settings


@dataclass
class PipeContext:
    settings: dict[str, Any]
    args: dict[str, Any]
    env: dict[str, str]
    state: dict[str, Any] = field(default_factory=dict)
    log: Callable[[str], None] = field(
        default_factory=lambda: lambda message: print(message, flush=True)
    )

    @classmethod
    def from_config(
        cls,
        config_path: str,
        pipeline: str,
        cli_args: dict[str, Any],
        env: dict[str, str],
    ) -> "PipeContext":
        config = load_config(config_path)
        settings = resolve_settings(config.get("settings"), env)
        spec = get_pipeline_spec(config, pipeline)
        prefix = spec.get("log_prefix")

        def logger(message: str) -> None:
            if prefix:
                print(f"{prefix} {message}", flush=True)
            else:
                print(message, flush=True)

        return cls(
            settings=settings,
            args=dict(cli_args),
            env=dict(env),
            state={},
            log=logger,
        )
