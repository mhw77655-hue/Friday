import importlib.util
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / ".ralph" / "code_trace.py"
SPEC = importlib.util.spec_from_file_location("friday_code_trace", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)

class CodeTraceTests(unittest.TestCase):
    def test_python_ast_tracks_nested_class_method(self):
        source = "class Worker:\n    def run(self):\n        return 1\n"
        symbols = MODULE.py_symbols("worker.py", source)
        self.assertEqual([(x["name"],x["start"],x["end"]) for x in symbols],
                         [("Worker",1,3),("Worker.run",2,3)])

    def test_kotlin_lexical_index_tracks_function_body(self):
        source = "class Engine {\n    fun runTask() {\n        helper()\n    }\n}\n"
        symbols = MODULE.lexical_symbols("Engine.kt", source)
        self.assertEqual([(x["name"],x["kind"]) for x in symbols],
                         [("Engine","type"),("runTask","function")])
        self.assertEqual((symbols[1]["start"],symbols[1]["end"]),(2,4))

    def test_stack_resolution_ignores_android_and_jdk_frames(self):
        by_path = {"mobile/app/src/main/java/ai/friday/VoiceService.kt": []}
        self.assertIsNone(MODULE.resolve_stack_location(
            "ThreadPoolExecutor.java", 1145,
            "at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1145)",
            by_path
        ))

    def test_stack_resolution_preserves_unresolved_friday_frames(self):
        result = MODULE.resolve_stack_location(
            "MissingFridayService.kt", 12,
            "at ai.friday.assistant.MissingFridayService.run(MissingFridayService.kt:12)",
            {}
        )
        self.assertEqual(result["resolution"], "friday_source_file_not_found")
        self.assertEqual(result["line"], 12)

    def test_stack_trace_resolves_kotlin_file_and_line(self):
        frames = list(MODULE.stack_locations("at ai.friday.Engine.run(Engine.kt:42)\n"))
        self.assertEqual(frames, [("Engine.kt", 42, "at ai.friday.Engine.run(Engine.kt:42)")])

    def test_logcat_prefixed_stack_frame_is_supported(self):
        line = "12-15 16:04:38.123  1234  1234 E AndroidRuntime: at ai.friday.Engine.run(Engine.kt:42)\\n"
        frames = list(MODULE.stack_locations(line))
        self.assertEqual(frames, [("Engine.kt", 42, line.strip())])

    def test_arbitrary_log_text_is_not_misclassified_as_a_stack_frame(self):
        frames = list(MODULE.stack_locations(
            "Skipped Aarch64AsmWorkerLaunchInstrumentedTest.kt:63\n"
            "source=VoiceService.kt:347\n"
        ))
        self.assertEqual(frames, [])

    def test_python_traceback_frame_is_supported(self):
        frames = list(MODULE.stack_locations('  File "/repo/tools/worker.py", line 42, in main\n'))
        self.assertEqual(frames, [("/repo/tools/worker.py", 42, '  File "/repo/tools/worker.py", line 42, in main')])

    def test_expected_voice_process_crash_is_classified_as_test_evidence(self):
        item = {"symbol": {"name": "crashNow", "path": "mobile/app/src/main/java/ai/friday/assistant/voice/VoiceService.kt"}}
        self.assertTrue(MODULE.is_expected_test_crash(item, "VOICE_SUBSTRATE_DEMO_CRASH"))
        self.assertFalse(MODULE.is_expected_test_crash(item, "unrelated runtime failure"))

    def test_repeated_locations_are_deduplicated_with_provenance(self):
        items = [
            {"input":"one.log","path":"Engine.kt","line":42,"resolution":"symbol_found","symbol":{"id":"Engine.run"}},
            {"input":"two.log","path":"Engine.kt","line":42,"resolution":"symbol_found","symbol":{"id":"Engine.run"}}
        ]
        result = MODULE.deduplicate_locations(items)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["occurrence_count"], 2)
        self.assertEqual(result[0]["inputs"], ["one.log", "two.log"])

if __name__=="__main__": unittest.main()
