import unittest
from pathlib import Path

ROOT = Path(__file__).parents[2]
BRIDGE = ROOT / "mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandBridge.kt"
IMPORTER = ROOT / "mobile/app/src/main/java/ai/friday/assistant/model/storage/UniversalGgufImporter.kt"


class ImportedModelIntegrityBeforeLoadTests(unittest.TestCase):
    def test_remote_import_activation_verifies_registered_bytes_before_backend_load(self):
        source = BRIDGE.read_text(encoding="utf-8")
        start = source.index("private suspend fun loadLocalGgufModel")
        end = source.index("\n    private ", start + 1)
        method = source[start:end]

        verify = method.index("importer.verifyRegistered(modelId, file)")
        activate = method.index("manager.loadImportedModel(")
        self.assertLess(
            verify,
            activate,
            "Imported GGUF bytes must be re-hashed and re-inspected before backend activation.",
        )
        self.assertIn(
            'throw IllegalStateException("imported_model_integrity_verification_failed")',
            method,
        )
        self.assertIn("verifiedRecord.displayName", method)
        self.assertIn("verifiedRecord.architecture", method)
        self.assertIn("verifiedRecord.bytes", method)

    def test_registered_verification_checks_digest_and_gguf_metadata(self):
        source = IMPORTER.read_text(encoding="utf-8")
        start = source.index("suspend fun verifyRegistered")
        end = source.index("\n    suspend fun importFromUri", start)
        verifier = source[start:end]

        for required_check in (
            "verifiedFile.length() != record.bytes",
            "MessageDigest.getInstance(\"SHA-256\")",
            "actual.equals(record.sha256, ignoreCase = true)",
            "inspection.architecture != record.architecture",
            "inspection.tensorCount != record.tensorCount",
            "inspection.tensorTypes.sorted() != record.quantizationTypes.sorted()",
        ):
            with self.subTest(required_check=required_check):
                self.assertIn(required_check, verifier)


if __name__ == "__main__":
    unittest.main()
