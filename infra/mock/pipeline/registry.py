from __future__ import annotations

import importlib
import pkgutil
from typing import Any, Callable


PIPES: dict[str, Callable[[Any], None]] = {}
CONDITIONS: dict[str, Callable[[Any], bool]] = {}
_discovered = False


def pipe(name: str):
    def decorator(func):
        if name in PIPES:
            raise ValueError(f"Pipe already registered: {name}")
        PIPES[name] = func
        return func

    return decorator


def condition(name: str):
    def decorator(func):
        if name in CONDITIONS:
            raise ValueError(f"Condition already registered: {name}")
        CONDITIONS[name] = func
        return func

    return decorator


def get_pipe(name: str):
    return PIPES.get(name)


def get_condition(name: str):
    return CONDITIONS.get(name)


def discover_pipes() -> None:
    global _discovered
    if _discovered:
        return
    try:
        pipes_package = importlib.import_module("pipes")
    except ModuleNotFoundError:
        _discovered = True
        return
    for module_info in pkgutil.iter_modules(pipes_package.__path__):
        if module_info.name.startswith("_"):
            continue
        importlib.import_module(f"pipes.{module_info.name}")
    _discovered = True
