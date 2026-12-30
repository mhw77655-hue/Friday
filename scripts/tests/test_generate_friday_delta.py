import hashlib
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from generate_friday_delta import generate_delta


class DeltaGeneratorTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.base = self.root / "base.apk"
        self.target = self.root / "target.apk"
        self.base.write_bytes(b"base-apk-bytes" * 100)
        self.target.write_bytes(b"target-apk-bytes" * 100)
        self.base_meta = self.root / "base.json"
        self.target_meta = self.root / "target.json"
        self.patch = self.root / "delta.bsdiff"
        cert = "A" * 64
        self.base_meta.write_text(json.dumps({
            "application_id": "ai.friday.assistant", "version_code": 10,
            "certificate_sha256": cert, "apk_sha256": hashlib.sha256(self.base.read_bytes()).hexdigest()
        }))
        self.target_meta.write_text(json.dumps({
            "application_id": "ai.friday.assistant", "version_code": 11,
            "certificate_sha256": cert, "apk_sha256": hashlib.sha256(self.target.read_bytes()).hexdigest()
        }))

    def tearDown(self):
        self.temp.cleanup()

    def test_adds_delta_metadata_for_smaller_patch(self):
        def fake_bsdiff(argv, check):
            Path(argv[3]).write_bytes(b"BSDIFF40" + b"x" * 40)
        with patch("generate_friday_delta.subprocess.run", side_effect=fake_bsdiff):
            result = generate_delta(self.base, self.base_meta, self.target,
                                    self.target_meta, self.patch)
        self.assertTrue(result["available"])
        metadata = json.loads(self.target_meta.read_text())
        self.assertEqual(metadata["delta"]["base_version_code"], 10)
        self.assertEqual(metadata["delta"]["algorithm"], "BSDIFF40")
        self.assertEqual(metadata["delta"]["target_apk_size_bytes"], self.target.stat().st_size)
        self.assertEqual(metadata["delta"]["patch_sha256"], hashlib.sha256(self.patch.read_bytes()).hexdigest())

    def test_omits_patch_when_not_smaller_than_target(self):
        def fake_bsdiff(argv, check):
            Path(argv[3]).write_bytes(b"BSDIFF40" + b"x" * 2000)
        with patch("generate_friday_delta.subprocess.run", side_effect=fake_bsdiff):
            result = generate_delta(self.base, self.base_meta, self.target,
                                    self.target_meta, self.patch)
        self.assertFalse(result["available"])
        self.assertFalse(self.patch.exists())
        self.assertNotIn("delta", json.loads(self.target_meta.read_text()))

    def test_rejects_wrong_base_bytes(self):
        self.base.write_bytes(b"wrong")
        with self.assertRaisesRegex(ValueError, "delta_base_apk_hash_mismatch"):
            generate_delta(self.base, self.base_meta, self.target,
                           self.target_meta, self.patch)

    def test_normalizes_signer_fingerprint_format(self):
        metadata = json.loads(self.target_meta.read_text())
        metadata["certificate_sha256"] = ":".join(["aa"] * 32)
        self.target_meta.write_text(json.dumps(metadata))
        def fake_bsdiff(argv, check):
            Path(argv[3]).write_bytes(b"BSDIFF40" + b"x" * 40)
        with patch("generate_friday_delta.subprocess.run", side_effect=fake_bsdiff):
            result = generate_delta(self.base, self.base_meta, self.target,
                                    self.target_meta, self.patch)
        self.assertTrue(result["available"])

    def test_rejects_signer_mismatch(self):
        metadata = json.loads(self.target_meta.read_text())
        metadata["certificate_sha256"] = "B" * 64
        self.target_meta.write_text(json.dumps(metadata))
        with self.assertRaisesRegex(ValueError, "delta_signing_identity_mismatch"):
            generate_delta(self.base, self.base_meta, self.target,
                           self.target_meta, self.patch)


if __name__ == "__main__":
    unittest.main()
