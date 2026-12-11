import unittest

from ovh_paced_proxy import (
    DEFAULT_COOLDOWN_SECONDS,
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
        pacer = RequestPacer(spacing=35.0, clock=clock.now, sleeper=clock.sleep)
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
        self.assertEqual(clock.sleeps, [35.0])
        self.assertEqual(pacer.next_slot, 70.0)

    def test_cooldown_extends_existing_slot(self):
        clock = FakeClock()
        pacer = RequestPacer(spacing=35.0, clock=clock.now, sleeper=clock.sleep)
        with pacer.serialized_request():
            pacer.wait_for_slot_locked()
            pacer.extend_cooldown_locked(60.0)
        self.assertEqual(pacer.next_slot, 60.0)

    def test_retry_after_is_bounded(self):
        self.assertEqual(retry_after_seconds("90"), 90.0)
        self.assertEqual(retry_after_seconds("999"), 180.0)
        self.assertEqual(retry_after_seconds("invalid"), DEFAULT_COOLDOWN_SECONDS)
        self.assertEqual(retry_after_seconds(None), DEFAULT_COOLDOWN_SECONDS)

    def test_only_verified_ovh_endpoint_is_accepted(self):
        valid = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1"
        self.assertEqual(validate_upstream_base_url(valid), valid)
        with self.assertRaises(ValueError):
            validate_upstream_base_url("https://example.com/v1")
        with self.assertRaises(ValueError):
            validate_upstream_base_url("http://oai.endpoints.kepler.ai.cloud.ovh.net/v1")


if __name__ == "__main__":
    unittest.main()
