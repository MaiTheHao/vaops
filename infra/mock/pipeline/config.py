from __future__ import annotations

import tomllib
from pathlib import Path
from typing import Any, Mapping


class ConfigError(ValueError):
    pass


def load_config(config_path: str | Path) -> dict[str, Any]:
    path = Path(config_path)
    if not path.is_file():
        raise ConfigError(f"Pipeline config not found: {path}")
    try:
        with path.open("rb") as handle:
            return tomllib.load(handle)
    except tomllib.TOMLDecodeError as error:
        raise ConfigError(f"Invalid TOML in {path}: {error}") from error


def _coerce(raw_value: Any, env_value: str) -> Any:
    if isinstance(raw_value, bool):
        lowered = env_value.strip().lower()
        if lowered in ("1", "true", "yes", "on"):
            return True
        if lowered in ("0", "false", "no", "off"):
            return False
        raise ConfigError(f"Invalid boolean env override: {env_value!r}")
    if isinstance(raw_value, int):
        try:
            return int(env_value)
        except ValueError as error:
            raise ConfigError(f"Invalid integer env override: {env_value!r}") from error
    if isinstance(raw_value, float):
        try:
            return float(env_value)
        except ValueError as error:
            raise ConfigError(f"Invalid float env override: {env_value!r}") from error
    return env_value


def resolve_settings(
    raw_settings: Mapping[str, Any] | None,
    env: Mapping[str, str],
) -> dict[str, Any]:
    settings: dict[str, Any] = dict(raw_settings or {})
    for key, raw_value in settings.items():
        env_key = key.upper()
        env_value = env.get(env_key)
        if env_value is not None and env_value != "":
            settings[key] = _coerce(raw_value, env_value)
    return settings


def get_pipeline_spec(config: Mapping[str, Any], pipeline: str) -> dict[str, Any]:
    pipelines = config.get("pipelines")
    if not isinstance(pipelines, dict) or pipeline not in pipelines:
        raise ConfigError(f"Pipeline not found in config: {pipeline}")
    spec = pipelines[pipeline]
    if not isinstance(spec, dict):
        raise ConfigError(f"Invalid pipeline definition: {pipeline}")
    if "finally" in spec and not isinstance(spec["finally"], list):
        raise ConfigError(f"Pipeline 'finally' must be a list: {pipeline}")
    if "steps" in spec and not isinstance(spec["steps"], list):
        raise ConfigError(f"Pipeline 'steps' must be a list: {pipeline}")
    return spec
