import unittest
from io import BytesIO
from types import SimpleNamespace

from ovh_paced_proxy import (
    DEFAULT_COOLDOWN_SECONDS,
    Handler,
    RequestPacer,
    retry_after_seconds,
    validate_upstream_base_url,
)


class FakeClock:
    def __init__(self):
        self.value = 0.0
        self.sleeps = []

    def now(self):
        return self.value

    def sleep(self, seconds):
        self.sleeps.append(seconds)
        self.value += seconds


class PacerTests(unittest.TestCase):
    def test_spaces_requests_by_minimum_interval(self):
        clock = FakeClock()
        pacer = RequestPacer(spacing=60.0, clock=clock.now, sleeper=clock.sleep)
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
        self.assertEqual(clock.sleeps, [60.0])
        self.assertEqual(pacer.next_slot, 120.0)

    def test_cooldown_extends_existing_slot(self):
        clock = FakeClock()
        pacer = RequestPacer(spacing=60.0, clock=clock.now, sleeper=clock.sleep)
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
            pacer.extend_cooldown_locked(60.0)
        self.assertEqual(pacer.next_slot, 60.0)

    def test_rate_limit_cooldown_is_rejected_without_sleeping(self):
        clock = FakeClock()
        pacer = RequestPacer(spacing=60.0, clock=clock.now, sleeper=clock.sleep)
        with pacer.serialized_request():
            pacer.extend_cooldown_locked(90.0)
            self.assertEqual(pacer.quota_cooldown_remaining_locked(), 90.0)
        clock.value = 30.0
        with pacer.serialized_request():
            self.assertEqual(pacer.quota_cooldown_remaining_locked(), 60.0)
        self.assertEqual(clock.sleeps, [])

    def test_startup_quota_window_delays_first_upstream_call(self):
        clock = FakeClock()
        pacer = RequestPacer(
            spacing=60.0, clock=clock.now, sleeper=clock.sleep, initial_delay_seconds=60.0
        )
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
        self.assertEqual(clock.sleeps, [60.0])

    def test_retry_after_is_bounded(self):
        self.assertEqual(retry_after_seconds("90"), 90.0)
        self.assertEqual(retry_after_seconds("999"), 180.0)
        self.assertEqual(retry_after_seconds("invalid"), DEFAULT_COOLDOWN_SECONDS)
        self.assertEqual(retry_after_seconds(None), DEFAULT_COOLDOWN_SECONDS)

    def test_streaming_response_sends_headers_before_reading_chunks(self):
        class Writer:
            def __init__(self):
                self.parts = []
                self.flushes = 0

            def write(self, value):
                self.parts.append(value)

            def flush(self):
                self.flushes += 1

        class Response:
            status = 200
            headers = {"Content-Type": "text/event-stream"}

            def __init__(self, handler):
                self.handler = handler
                self.chunks = [b"data: first\n\n", b"data: [DONE]\n\n", b""]

            def read1(self, _size):
                self.assert_headers_sent()
                return self.chunks.pop(0)

            def assert_headers_sent(self):
                if not self.handler.headers_ended:
                    raise AssertionError("stream body was read before response headers were sent")

        writer = Writer()
        sent_headers = []
        fake_handler = SimpleNamespace(
            wfile=writer,
            close_connection=False,
            headers_ended=False,
            send_response=lambda status: self.assertEqual(status, 200),
            send_header=lambda key, value: sent_headers.append((key, value)),
            end_headers=lambda: setattr(fake_handler, "headers_ended", True),
            log_message=lambda *_args: None,
        )
        Handler.send_streaming_upstream(fake_handler, Response(fake_handler))
        self.assertTrue(fake_handler.close_connection)
        self.assertIn(("Content-Type", "text/event-stream"), sent_headers)
        self.assertIn(("Connection", "close"), sent_headers)
        self.assertNotIn("Content-Length", [key for key, _ in sent_headers])
        self.assertEqual(writer.parts, [b"data: first\\n\\n", b"data: [DONE]\\n\\n"])
        self.assertEqual(writer.flushes, 2)

    def test_buffered_upstream_response_forwards_retry_after_header(self):
        writer = BytesIO()
        sent_headers = []
        fake_handler = SimpleNamespace(
            wfile=writer,
            send_response=lambda _status: None,
            send_header=lambda key, value: sent_headers.append((key, value)),
            end_headers=lambda: None,
        )
        Handler.send_upstream(
            fake_handler,
            429,
            {"Content-Type": "application/json", "Retry-After": "120"},
            b'{"error":"rate_limited"}',
        )
        self.assertIn(("Retry-After", "120"), sent_headers)

    def test_only_verified_ovh_endpoint_is_accepted(self):
        valid = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1"
        self.assertEqual(validate_upstream_base_url(valid), valid)
        with self.assertRaises(ValueError):
            validate_upstream_base_url("https://example.com/v1")
        with self.assertRaises(ValueError):
            validate_upstream_base_url("http://oai.endpoints.kepler.ai.cloud.ovh.net/v1")


if __name__ == "__main__":
    unittest.main()
