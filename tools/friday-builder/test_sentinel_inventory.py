from __future__ import annotations
import importlib.util
import tempfile
import unittest
from pathlib import Path

MODULE_PATH = Path(__file__).with_name("sentinel_inventory.py")
SPEC = importlib.util.spec_from_file_location("sentinel_inventory", MODULE_PATH)
assert SPEC is not None and SPEC.loader is not None
sentinel = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(sentinel)

class SentinelInventoryTests(unittest.TestCase):
    def test_discovers_manifest_components_permissions_and_persistent_resources(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            main = root / "mobile/app/src/main"
            java = main / "java/ai/friday"
            java.mkdir(parents=True)
            (main / "AndroidManifest.xml").write_text(
                """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="android.permission.INTERNET"/>
                <application>
                  <service android:name=".RuntimeService" android:exported="false"/>
                  <receiver android:name=".BootReceiver" android:exported="true"
                    android:permission="example.permission.BOOT"/>
                </application></manifest>""", encoding="utf-8")
            (java / "Stores.kt").write_text(
                '''
                val prefs = context.getSharedPreferences("friday_identity", Context.MODE_PRIVATE)
                val store = Room.databaseBuilder(context, FridayDb::class.java, "friday-memory.db").build()
                class MemorySyncWorker : CoroutineWorker()
                const val DATABASE_NAME = "legacy-cache.db"
                val host = "https://api.example.test/v1"
                ''', encoding="utf-8")
            data = sentinel.build_inventory(root)
            self.assertEqual(["android.permission.INTERNET"], data["permissions"])
            self.assertEqual(2, data["counts"]["manifest_components"])
            self.assertEqual("friday_identity", data["resources"]["shared_preferences"][0]["name"])
            self.assertEqual("friday-memory.db", data["resources"]["room_database"][0]["name"])
            self.assertEqual("legacy-cache.db", data["resources"]["sqlite_database"][0]["name"])
            self.assertEqual("MemorySyncWorker", data["resources"]["work_worker"][0]["name"])
            self.assertEqual("api.example.test", data["resources"]["network_host"][0]["name"])
            self.assertFalse(data["resources"]["room_database"][0]["runtime_verified"])

    def test_resolves_constant_preference_names_and_multiline_workers(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            main = root / "mobile/app/src/main"
            java = main / "java/ai/friday"
            java.mkdir(parents=True)
            (main / "AndroidManifest.xml").write_text(
                "<manifest><application/></manifest>", encoding="utf-8")
            (java / "Runtime.kt").write_text(
                '''
                private const val PREFS = "friday_runtime_state"
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                class FridayUpdateWorker(
                    appContext: Context,
                    params: WorkerParameters
                ) :
                    CoroutineWorker(appContext, params) {
                    override suspend fun doWork() = Result.success()
                }
                ''', encoding="utf-8")
            data = sentinel.build_inventory(root)
            names = {item["name"] for item in data["resources"]["shared_preferences"]}
            self.assertIn("friday_runtime_state", names)
            self.assertEqual(0, data["counts"]["dynamic_preference_names"])
            self.assertEqual(
                ["FridayUpdateWorker"],
                [item["name"] for item in data["resources"]["work_worker"]],
            )

    def test_discovers_sqlite_helper_defaults_app_private_files_and_go_hosts(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            main = root / "mobile/app/src/main"
            java = main / "java/ai/friday"
            java.mkdir(parents=True)
            (main / "AndroidManifest.xml").write_text(
                "<manifest><application/></manifest>", encoding="utf-8")
            (java / "Persistence.kt").write_text(
                '''
                class AndroidMemoryGraphStore(context: Context, dbName: String = "galaxy_memory_graph.db") {
                    private val helper = SQLiteOpenHelper(context, dbName, null, 2)
                    private val direct = SQLiteOpenHelper(context, "direct-memory.db", null, 1)
                    private val root = File(context.filesDir, "friday-memory")
                    private val storage = FileStorage(context.noBackupFilesDir)
                    private val tasks = storage.baseDir.resolve("tasks.jsonl")
                }
                ''', encoding="utf-8")
            bridge = root / "mobile/tunnel-bridge"
            bridge.mkdir(parents=True)
            (bridge / "bridge.go").write_text(
                'package main\nconst endpoint = "https://tunnels.openai.com/mcp"\n',
                encoding="utf-8")
            data = sentinel.build_inventory(root)
            sqlite_names = {item["name"] for item in data["resources"]["sqlite_database"]}
            self.assertIn("galaxy_memory_graph.db", sqlite_names)
            self.assertIn("direct-memory.db", sqlite_names)
            file_names = {item["name"] for item in data["resources"]["app_private_file"]}
            self.assertIn("friday-memory", file_names)
            self.assertIn("tasks.jsonl", file_names)
            self.assertEqual(1, data["counts"]["production_go_files"])
            hosts = {item["name"] for item in data["resources"]["network_host"]}
            self.assertIn("tunnels.openai.com", hosts)

    def test_refuses_to_claim_inventory_when_manifest_or_source_is_missing(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):
                sentinel.build_inventory(Path(directory))

    def test_reports_dynamic_preference_names_as_unresolved(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            main = root / "mobile/app/src/main"
            java = main / "java/ai/friday"
            java.mkdir(parents=True)
            (main / "AndroidManifest.xml").write_text(
                "<manifest><application/></manifest>", encoding="utf-8")
            (java / "Dynamic.kt").write_text(
                "fun store(name: String) = context.getSharedPreferences(name, 0)\n",
                encoding="utf-8")
            data = sentinel.build_inventory(root)
            self.assertEqual(1, data["counts"]["dynamic_preference_names"])
            self.assertEqual("name", data["unresolved"]["dynamic_preference_names"][0]["expression"])

if __name__ == "__main__":
    unittest.main()
