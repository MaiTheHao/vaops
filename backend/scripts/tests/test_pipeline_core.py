import sys
import tempfile
import unittest
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parents[1]
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

from pipeline.conditions import ConditionError, evaluate_condition
from pipeline.context import PipeContext
from pipeline.registry import condition, pipe
from pipeline.runner import run_pipeline


@condition("u1_condition_flag_on")
def _condition_flag_on(ctx):
    return ctx.args.get("flag_on") is True


class ConditionEvaluatorTest(unittest.TestCase):
    def test_condition_evaluator_supports_boolean_ops(self):
        ctx = PipeContext(
            settings={},
            args={"with_db": True, "purge": False, "flag_on": True},
            env={},
        )

        self.assertTrue(evaluate_condition("with_db and not purge", ctx))
        self.assertFalse(evaluate_condition("purge or not with_db", ctx))
        self.assertTrue(evaluate_condition("u1_condition_flag_on or purge", ctx))
        self.assertTrue(evaluate_condition("", ctx))

    def test_condition_evaluator_rejects_arbitrary_code(self):
        ctx = PipeContext(settings={}, args={}, env={})

        with self.assertRaises(ConditionError):
            evaluate_condition("__import__('os').system('echo hacked')", ctx)
        with self.assertRaises(ConditionError):
            evaluate_condition("(lambda: True)()", ctx)
        with self.assertRaises(ConditionError):
            evaluate_condition("unknown_name", ctx)


class ConfigLoaderTest(unittest.TestCase):
    def test_config_loads_settings_and_env_override(self):
        with tempfile.TemporaryDirectory() as tmp:
            config_path = Path(tmp) / "pipelines.toml"
            config_path.write_text(
                """
[settings]
mock_port = 9001
base_url = "http://127.0.0.1:9001"
flag_enabled = false

[pipelines.demo]
log_prefix = "[demo]"
steps = []
"""
            )
            ctx = PipeContext.from_config(
                str(config_path),
                "demo",
                {},
                {"MOCK_PORT": "9999", "BASE_URL": "http://example:1234", "FLAG_ENABLED": "true"},
            )

        self.assertEqual(ctx.settings["mock_port"], 9999)
        self.assertEqual(ctx.settings["base_url"], "http://example:1234")
        self.assertTrue(ctx.settings["flag_enabled"])


class RunnerTest(unittest.TestCase):
    def test_runner_skips_steps_when_false_and_runs_finally(self):
        calls = []

        @pipe("test.u1_skip_a")
        def skip_a(ctx):
            calls.append("a")

        @pipe("test.u1_skip_b")
        def skip_b(ctx):
            calls.append("b")

        @pipe("test.u1_skip_finally")
        def skip_finally(ctx):
            calls.append("finally")

        with tempfile.TemporaryDirectory() as tmp:
            config_path = Path(tmp) / "pipelines.toml"
            config_path.write_text(
                """
[settings]
mock_port = 9001

[pipelines.demo]
steps = [
  { pipe = "test.u1_skip_a", when = "flag_on" },
  { pipe = "test.u1_skip_b", when = "flag_off" },
]
finally = ["test.u1_skip_finally"]
"""
            )
            exit_code = run_pipeline(
                str(config_path),
                "demo",
                {"flag_on": True, "flag_off": False},
                {},
            )

        self.assertEqual(exit_code, 0)
        self.assertEqual(calls, ["a", "finally"])

    def test_runner_fails_fast_on_exception(self):
        calls = []

        @pipe("test.u1_fail_first")
        def fail_first(ctx):
            calls.append("first")
            raise RuntimeError("boom")

        @pipe("test.u1_fail_after")
        def fail_after(ctx):
            calls.append("after")

        @pipe("test.u1_fail_finally")
        def fail_finally(ctx):
            calls.append("finally")

        with tempfile.TemporaryDirectory() as tmp:
            config_path = Path(tmp) / "pipelines.toml"
            config_path.write_text(
                """
[settings]
mock_port = 9001

[pipelines.demo]
steps = [
  { pipe = "test.u1_fail_first" },
  { pipe = "test.u1_fail_after" },
]
finally = ["test.u1_fail_finally"]
"""
            )
            exit_code = run_pipeline(str(config_path), "demo", {}, {})

        self.assertEqual(exit_code, 1)
        self.assertEqual(calls, ["first", "finally"])

    def test_runner_reports_unknown_pipe(self):
        with tempfile.TemporaryDirectory() as tmp:
            config_path = Path(tmp) / "pipelines.toml"
            config_path.write_text(
                """
[settings]
mock_port = 9001

[pipelines.demo]
steps = [
  { pipe = "does.not.exist" },
]
"""
            )
            exit_code = run_pipeline(str(config_path), "demo", {}, {})

        self.assertEqual(exit_code, 1)


if __name__ == "__main__":
    unittest.main()
