import hashlib, json, sys, tempfile, unittest, threading, http.client
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "runtime"))
from friday_fabric.expert_fabric import ExpertKey, ExpertSpec, FridayExpertFabric, RoutePredictor
from friday_fabric.server import create_server

class FridayExpertFabricTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.payloads = {(0,0): b"AAAA", (0,1): b"BBBB", (1,0): b"CCCC", (1,1): b"DDDD"}
        self.specs = []
        for (layer, expert), payload in self.payloads.items():
            rel = f"weights/{layer}-{expert}.bin"
            path = self.root / rel; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(payload)
            self.specs.append(ExpertSpec(ExpertKey(layer, expert), rel, len(payload), sha256=hashlib.sha256(payload).hexdigest()))
    def tearDown(self): self.temp.cleanup()
    def test_mmap_read_cache_and_metrics(self):
        with FridayExpertFabric(self.root, self.specs, 8) as f:
            self.assertEqual(f.get_expert(ExpertKey(0,0)), b"AAAA")
            self.assertEqual(f.get_expert(ExpertKey(0,0)), b"AAAA")
            m=f.metrics(); self.assertEqual((m.bytes_read,m.cache_hits,m.cache_misses,m.cache_bytes),(4,1,1,4))
    def test_capacity_and_cold_eviction(self):
        with FridayExpertFabric(self.root, self.specs, 4) as f:
            f.get_expert(ExpertKey(0,0)); f.get_expert(ExpertKey(0,0)); f.get_expert(ExpertKey(0,1))
            self.assertLessEqual(f.metrics().cache_bytes,4); self.assertEqual(f.metrics().resident_experts,1)
    def test_prefetch_completes_before_demand(self):
        with FridayExpertFabric(self.root, self.specs, 8) as f:
            key=ExpertKey(1,1); self.assertEqual(f.prefetch([key],{key:.9})[key].result(),b"DDDD")
            self.assertEqual(f.get_expert(key),b"DDDD"); self.assertEqual(f.metrics().cache_hits,1); self.assertEqual(f.metrics().prefetch_useful,1)
    def test_exact_router_choices_are_preserved(self):
        with FridayExpertFabric(self.root, self.specs, 8) as f:
            loaded=f.load_routed_experts(0,[1]); self.assertEqual(set(loaded),{1}); self.assertEqual(loaded[1],b"BBBB")
    def test_adjacent_layer_predictor(self):
        p=RoutePredictor(); p.observe(0,[2,3]); p.observe(1,[7,8])
        self.assertEqual([x for x,_ in p.predict(0,[2,3],2)],[7,8])
    def test_manifest_rejects_traversal(self):
        manifest=self.root/"manifest.json"
        manifest.write_text(json.dumps({"format":"friday-expert-manifest-v1","experts":[
            {"layer":0,"expert":0,"path":"../escape","size_bytes":4}]}))
        with self.assertRaises(ValueError): FridayExpertFabric.from_manifest(self.root,manifest,8)
    def test_authenticated_http_data_plane(self):
        fabric = FridayExpertFabric(self.root, self.specs, 8)
        server = create_server(fabric, "127.0.0.1", 0, "test-secret")
        thread = threading.Thread(target=server.serve_forever, daemon=True); thread.start()
        try:
            port = server.server_address[1]
            conn = http.client.HTTPConnection("127.0.0.1", port)
            conn.request("GET", "/v1/status"); response = conn.getresponse()
            self.assertEqual(response.status, 200); self.assertEqual(json.loads(response.read())["service"], "friday-fabric")
            conn.request("GET", "/v1/experts/0/0"); response = conn.getresponse()
            self.assertEqual(response.status, 401); response.read()
            conn = http.client.HTTPConnection("127.0.0.1", port)
            conn.request("GET", "/v1/experts/0/0", headers={"Authorization":"Bearer test-secret"})
            response = conn.getresponse(); self.assertEqual(response.status, 200); self.assertEqual(response.read(), b"AAAA")
        finally:
            server.shutdown(); server.server_close(); thread.join(timeout=2); fabric.close()

    def test_failed_prefetch_is_not_counted_as_useful(self):
        key = ExpertKey(0, 0)
        spec = ExpertSpec(key, "weights/0-0.bin", 4, sha256="0" * 64)
        with FridayExpertFabric(self.root, [spec], 8) as f:
            future = f.prefetch([key], {key: 0.9})[key]
            with self.assertRaises(IOError):
                future.result()
            self.assertEqual(f.metrics().prefetch_useful, 0)
            self.assertEqual(f.metrics().prefetch_precision, 0.0)

    def test_shared_experts_must_fit_cache(self):
        spec=ExpertSpec(ExpertKey(0,0),"weights/0-0.bin",4,shared=True)
        with self.assertRaises(ValueError): FridayExpertFabric(self.root,[spec],3)

if __name__ == "__main__": unittest.main()
