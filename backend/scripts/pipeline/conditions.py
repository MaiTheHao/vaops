from __future__ import annotations

import ast

from .registry import get_condition


class ConditionError(ValueError):
    pass


def evaluate_condition(expression: str | None, ctx) -> bool:
    if expression is None or str(expression).strip() == "":
        return True
    try:
        tree = ast.parse(str(expression), mode="eval")
    except SyntaxError as error:
        raise ConditionError(f"Invalid condition syntax: {error}") from error
    return bool(_eval_node(tree.body, ctx))


def _eval_node(node: ast.AST, ctx) -> object:
    if isinstance(node, ast.BoolOp):
        if isinstance(node.op, ast.And):
            return all(_eval_node(value, ctx) for value in node.values)
        if isinstance(node.op, ast.Or):
            return any(_eval_node(value, ctx) for value in node.values)
        raise ConditionError(f"Unsupported boolean operator: {type(node.op).__name__}")
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.Not):
        return not _eval_node(node.operand, ctx)
    if isinstance(node, ast.Name):
        name = node.id
        condition_func = get_condition(name)
        if condition_func is not None:
            return bool(condition_func(ctx))
        if name in ctx.args:
            return bool(ctx.args[name])
        raise ConditionError(f"Unknown condition or flag: {name}")
    if isinstance(node, ast.Constant) and isinstance(node.value, bool):
        return node.value
    raise ConditionError(f"Unsupported condition expression: {type(node).__name__}")
