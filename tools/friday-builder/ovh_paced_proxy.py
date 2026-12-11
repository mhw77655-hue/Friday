#!/usr/bin/env python3
"""Serialized loopback proxy for Friday's anonymous OVH Builder endpoint.

Explicit HTTP 429 responses are safe quota rejections and receive bounded
cooldown/retry. Ambiguous transport failures are never replayed.
"""
from __future__ import annotations

import argparse
from contextlib import contextmanager
import json
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DEFAULT_UPSTREAM = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1"
MIN_SPACING_SECONDS = 60.0
DEFAULT_COOLDOWN_SECONDS = 60.0
MAX_REQUEST_BYTES = 2 * 1024 * 1024
MAX_RESPONSE_BYTES = 8 * 1024 * 1024
UPSTREAM_TIMEOUT_SECONDS = 180


class RequestPacer:
    def __init__(
        self, spacing=MIN_SPACING_SECONDS, clock=time.monotonic, sleeper=time.sleep,
        initial_delay_seconds=0.0
    ):
        if spacing < 1.0 or spacing > 120.0:
            raise ValueError("spacing must be between 1 and 120 seconds")
        self.spacing = spacing
        self.clock = clock
        self.sleeper = sleeper
        self.lock = threading.Lock()
        self.next_slot = self.clock() + max(0.0, float(initial_delay_seconds))
        self.quota_blocked_until = 0.0

    @contextmanager
    def serialized_request(self):
        # Hold the lock for the complete upstream exchange so parallel callers
        # cannot race the free provider's per-IP/model request quota.
        with self.lock:
            yield

    def wait_for_slot_locked(self):
        if not self.lock.locked():
            raise RuntimeError("request pacing lock must be held")
        now = self.clock()
        delay = max(0.0, self.next_slot - now)
        if delay:
            self.sleeper(delay)
            now = self.clock()
        self.next_slot = now + self.spacing

    def quota_cooldown_remaining_locked(self):
        if not self.lock.locked():
            raise RuntimeError("request pacing lock must be held")
        return max(0.0, self.quota_blocked_until - self.clock())

    def extend_cooldown_locked(self, seconds):
        if not self.lock.locked():
            raise RuntimeError("request pacing lock must be held")
        bounded = min(max(float(seconds), 1.0), 180.0)
        self.quota_blocked_until = max(self.quota_blocked_until, self.clock() + bounded)
        self.next_slot = max(self.next_slot, self.quota_blocked_until)


def retry_after_seconds(value, default=DEFAULT_COOLDOWN_SECONDS):
    if not value:
        return default
    try:
        return min(max(float(value.strip()), 1.0), 180.0)
    except (TypeError, ValueError):
        return default


def validate_upstream_base_url(value):
    parsed = urllib.parse.urlparse(value)
    if (parsed.scheme != "https"
            or parsed.hostname != "oai.endpoints.kepler.ai.cloud.ovh.net"
            or parsed.path.rstrip("/") != "/v1"
            or parsed.username or parsed.password
            or parsed.query or parsed.fragment):
        raise ValueError("Only the verified OVHcloud /v1 HTTPS endpoint is allowed.")
    return value.rstrip("/")


class ProxyServer(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def __init__(self, address, handler, upstream_base_url):
        super().__init__(address, handler)
        self.upstream_base_url = validate_upstream_base_url(upstream_base_url)
        # Leave one full anonymous-provider quota window before the first call.
        self.pacer = RequestPacer(initial_delay_seconds=60.0)


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    server: ProxyServer

    def log_message(self, fmt, *args):
        # Never log prompts, model output, request bodies or credentials.
        print("ovh-proxy: " + (fmt % args), flush=True)

    def do_GET(self):
        if self.path != "/healthz":
            self.send_json(404, {"error": "not_found"})
            return
        self.send_json(200, {"status": "ok", "queue": "serialized"})

    def do_POST(self):
        parsed = urllib.parse.urlparse(self.path)
        if not parsed.path.startswith("/v1/") or parsed.query or parsed.fragment:
            self.send_json(404, {"error": "unsupported_path"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_json(400, {"error": "invalid_content_length"})
            return
        if length <= 0 or length > MAX_REQUEST_BYTES:
            self.send_json(413, {"error": "request_size_rejected"})
            return
        body = self.rfile.read(length)
        if len(body) != length:
            self.send_json(400, {"error": "incomplete_request"})
            return

        try:
            request_payload = json.loads(body)
        except (TypeError, ValueError):
            request_payload = {}
        stream_requested = isinstance(request_payload, dict) and request_payload.get("stream") is True

        upstream_url = self.server.upstream_base_url + parsed.path[len("/v1"):]
        headers = {
            "Content-Type": self.headers.get("Content-Type", "application/json"),
            "Accept": self.headers.get("Accept", "application/json"),
            "User-Agent": "Friday-OpenCode-Paced-Proxy/1.0",
        }
        # Serialize the full upstream request so concurrent agent calls share one quota.
        with self.server.pacer.serialized_request():
            remaining = self.server.pacer.quota_cooldown_remaining_locked()
            if remaining > 0:
                retry_after = max(1, int(remaining + 0.999))
                self.send_json(
                    429,
                    {"error": "provider_rate_limited", "retry_after_seconds": retry_after},
                    retry_after_seconds=retry_after,
                )
                return
            self.server.pacer.wait_for_slot_locked()
            request = urllib.request.Request(upstream_url, data=body, headers=headers, method="POST")
            try:
                with urllib.request.urlopen(request, timeout=UPSTREAM_TIMEOUT_SECONDS) as response:
                    if stream_requested:
                        # Send headers immediately, then relay SSE chunks as they
                        # arrive. Buffering the entire stream made OpenCode's
                        # response-header timer expire before it saw any headers.
                        self.send_streaming_upstream(response)
                        return
                    response_body = response.read(MAX_RESPONSE_BYTES + 1)
                    if len(response_body) > MAX_RESPONSE_BYTES:
                        self.send_json(502, {"error": "upstream_response_too_large"})
                        return
                    self.send_upstream(response.status, response.headers, response_body)
                    return
            except urllib.error.HTTPError as error:
                response_body = error.read(MAX_RESPONSE_BYTES + 1)
                if error.code == 429:
                    # Never replay a quota rejection inside the proxy. Return it
                    # immediately and block subsequent calls until Retry-After.
                    cooldown = retry_after_seconds(error.headers.get("Retry-After"))
                    self.server.pacer.extend_cooldown_locked(cooldown)
                    if len(response_body) > MAX_RESPONSE_BYTES:
                        self.send_json(502, {"error": "upstream_error_response_too_large"})
                    else:
                        self.send_upstream(
                            error.code,
                            error.headers,
                            response_body,
                            retry_after_seconds=max(1, int(cooldown + 0.999)),
                        )
                    return
                if len(response_body) > MAX_RESPONSE_BYTES:
                    self.send_json(502, {"error": "upstream_error_response_too_large"})
                else:
                    self.send_upstream(error.code, error.headers, response_body)
                return
            except (urllib.error.URLError, TimeoutError, OSError):
                # The endpoint may have accepted the request. Never replay ambiguity.
                self.send_json(502, {"error": "upstream_outcome_unknown"})
                return

    def send_streaming_upstream(self, response):
        self.send_response(response.status)
        content_type = response.headers.get("Content-Type")
        if content_type:
            self.send_header("Content-Type", content_type)
        retry_after = response.headers.get("Retry-After")
        if retry_after:
            self.send_header("Retry-After", retry_after)
        self.send_header("Cache-Control", "no-store")
        # A close-delimited HTTP/1.1 body lets the client consume each SSE
        # chunk immediately without buffering or inventing a content length.
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        total = 0
        try:
            while True:
                chunk = response.read1(16 * 1024)
                if not chunk:
                    break
                total += len(chunk)
                if total > MAX_RESPONSE_BYTES:
                    self.log_message("stream stopped after response size limit (%d bytes)", total)
                    break
                self.wfile.write(chunk)
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, TimeoutError, OSError) as error:
            # Headers have already been sent; close the incomplete stream and
            # let the bounded caller timeout/recovery path report the failure.
            self.log_message("stream interrupted (%s)", type(error).__name__)

    def send_upstream(self, status, headers, body, retry_after_seconds=None):
        self.send_response(status)
        content_type = headers.get("Content-Type")
        if content_type:
            self.send_header("Content-Type", content_type)
        retry_after = retry_after_seconds if retry_after_seconds is not None else headers.get("Retry-After")
        if retry_after:
            self.send_header("Retry-After", str(retry_after))
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def send_json(self, status, payload, retry_after_seconds=None):
        body = json.dumps(payload, separators=(",", ":")).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        if retry_after_seconds is not None:
            self.send_header("Retry-After", str(retry_after_seconds))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--upstream-base-url", default=DEFAULT_UPSTREAM)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    if args.host != "127.0.0.1" or not 1024 <= args.port <= 65535:
        parser.error("Proxy must bind loopback on an unprivileged port.")
    server = ProxyServer((args.host, args.port), Handler, args.upstream_base_url)
    print("Serialized OVH model proxy listening on loopback.", flush=True)
    try:
        server.serve_forever(poll_interval=0.5)
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
