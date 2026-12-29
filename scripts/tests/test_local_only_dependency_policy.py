#!/usr/bin/env python3
"""Fail the Android build if a proprietary ML Kit SDK is reintroduced.

Friday's runtime policy is open-source and on-device. This guard specifically
covers the bundled Google ML Kit face-detection SDK, which is not open source
and was only referenced by an unreachable VisionScreen prototype.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "mobile" / "app"


class LocalOnlyDependencyPolicyTest(unittest.TestCase):
    def test_no_proprietary_mlkit_or_cameraX_dependency_or_import(self):
        candidates = [APP / "build.gradle.kts"]
        source = APP / "src" / "main" / "java"
        candidates.extend(source.rglob("*.kt"))
        forbidden = ("com.google.mlkit", "androidx.camera")
        offenders = []
        for path in candidates:
            if not path.is_file():
                continue
            text = path.read_text(encoding="utf-8", errors="replace")
            if any(marker in text for marker in forbidden):
                offenders.append(str(path.relative_to(ROOT)))
        self.assertEqual(
            [],
            offenders,
            "Unused proprietary ML Kit/CameraX dependencies must not ship in the app: "
            + ", ".join(offenders),
        )

    def test_no_camera_permission_or_cameraX_dependencies_without_a_camera_feature(self):
        manifest = (APP / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
        gradle = (APP / "build.gradle.kts").read_text(encoding="utf-8")
        self.assertNotIn("android.permission.CAMERA", manifest)
        self.assertNotIn("androidx.camera:", gradle)

    def test_vision_prototype_is_not_a_production_entry_point(self):
        nav = APP / "src" / "main" / "java" / "ai" / "friday" / "assistant" / "ui" / "navigation" / "FridayNavHost.kt"
        text = nav.read_text(encoding="utf-8")
        self.assertNotIn("VisionScreen", text)
        self.assertNotIn("vision", text.lower())
        source = APP / "src" / "main" / "java"
        references = []
        for path in source.rglob("*.kt"):
            source_text = path.read_text(encoding="utf-8", errors="replace")
            if "VisionScreen" in source_text or "CameraPresenceController" in source_text:
                references.append(str(path.relative_to(ROOT)))
        self.assertEqual([], references, "Unreachable ML Kit vision prototype references remain: " + ", ".join(references))


if __name__ == "__main__":
    unittest.main(verbosity=2)
