"""Authenticated loopback HTTP control/data plane for Friday Expert Fabric."""
from __future__ import annotations
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import hmac, json, os, re
from .expert_fabric import ExpertKey, FridayExpertFabric

def make_handler(fabric: FridayExpertFabric, token: str):
    if not token: raise ValueError("FRIDAY_FABRIC_TOKEN must be configured")
    class Handler(BaseHTTPRequestHandler):
        server_version = "FridayFabric/1"
        def log_message(self, fmt, *args): return
        def send_json(self, status, value):
            body = json.dumps(value, separators=(",", ":")).encode()
            self.send_response(status); self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body))); self.send_header("Cache-Control", "no-store")
            self.end_headers(); self.wfile.write(body)
        def authorized(self):
            supplied = self.headers.get("Authorization", "")
            return hmac.compare_digest(supplied.encode(), ("Bearer " + token).encode())
        def do_GET(self):
            if self.path == "/v1/status":
                return self.send_json(200, {"service":"friday-fabric","version":1,"storage":"mmap-nvme","inference":"not-provided-by-fabric"})
            if not self.authorized(): return self.send_json(401, {"error":"unauthorized"})
            if self.path == "/v1/metrics":
                return self.send_json(200, fabric.metrics().__dict__)
            match = re.fullmatch(r"/v1/experts/(\d+)/(\d+)", self.path)
            if match:
                try: payload = fabric.get_expert(ExpertKey(int(match.group(1)), int(match.group(2))))
                except KeyError: return self.send_json(404, {"error":"expert_not_found"})
                except Exception: return self.send_json(500, {"error":"expert_load_failed"})
                self.send_response(200); self.send_header("Content-Type","application/octet-stream")
                self.send_header("Content-Length",str(len(payload))); self.send_header("Cache-Control","no-store")
                self.end_headers(); self.wfile.write(payload); return
            return self.send_json(404, {"error":"not_found"})
        def do_POST(self):
            if not self.authorized(): return self.send_json(401, {"error":"unauthorized"})
            if self.path != "/v1/prefetch": return self.send_json(404, {"error":"not_found"})
            try:
                length = int(self.headers.get("Content-Length","0"))
                if length <= 0 or length > 65536: raise ValueError("invalid request size")
                body = json.loads(self.rfile.read(length))
                keys = [ExpertKey(int(x["layer"]), int(x["expert"])) for x in body["experts"]]
                if any(key not in fabric.specs for key in keys): raise ValueError("unknown expert")
            except Exception: return self.send_json(400, {"error":"invalid_prefetch_request"})
            futures = fabric.prefetch(keys)
            return self.send_json(202, {"accepted":[{"layer":k.layer,"expert":k.expert} for k in futures]})
    return Handler

def create_server(fabric: FridayExpertFabric, host: str, port: int, token: str):
    if host not in ("127.0.0.1", "::1", "localhost") and os.environ.get("FRIDAY_FABRIC_ALLOW_REMOTE") != "1":
        raise ValueError("remote binding requires FRIDAY_FABRIC_ALLOW_REMOTE=1 and a TLS reverse proxy")
    return ThreadingHTTPServer((host, port), make_handler(fabric, token))

def main():
    import argparse
    parser = argparse.ArgumentParser(description="Friday native expert storage fabric")
    parser.add_argument("--root", default=os.environ.get("FRIDAY_MODEL_ROOT"))
    parser.add_argument("--manifest", default=os.environ.get("FRIDAY_EXPERT_MANIFEST"))
    parser.add_argument("--host", default=os.environ.get("FRIDAY_FABRIC_HOST","127.0.0.1"))
    parser.add_argument("--port", type=int, default=int(os.environ.get("FRIDAY_FABRIC_PORT","8096")))
    parser.add_argument("--cache-bytes", type=int, default=int(os.environ.get("FRIDAY_FABRIC_CACHE_BYTES","1073741824")))
    args = parser.parse_args()
    token = os.environ.get("FRIDAY_FABRIC_TOKEN","")
    if not args.root or not args.manifest or not token: parser.error("root, manifest and FRIDAY_FABRIC_TOKEN are required")
    fabric = FridayExpertFabric.from_manifest(args.root,args.manifest,args.cache_bytes)
    server = create_server(fabric,args.host,args.port,token)
    try: server.serve_forever()
    except KeyboardInterrupt: pass
    finally:
        server.shutdown(); server.server_close(); fabric.close()

if __name__ == "__main__": main()
