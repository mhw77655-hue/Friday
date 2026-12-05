import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "runtime"))
from friday_fabric.expert_fabric import ExpertKey
from friday_fabric.placement import PlacementCandidate, plan_residency


class ExpertPlacementPlannerTest(unittest.TestCase):
    def candidate(self, layer, expert, size, rate, latency, **kwargs):
        return PlacementCandidate(
            ExpertKey(layer, expert), size, rate, latency, **kwargs
        )

    def test_selects_highest_measured_latency_savings_per_byte(self):
        slow_small = self.candidate(0, 0, 100, 10, 20)
        fast_large = self.candidate(0, 1, 500, 10, 5)
        plan = plan_residency([fast_large, slow_small], 100)
        self.assertEqual(plan.resident, (ExpertKey(0, 0),))
        self.assertAlmostEqual(plan.estimated_ms_saved_per_second, 200)

    def test_accounts_for_prefetch_overlap_and_confidence(self):
        hidden = self.candidate(0, 0, 10, 100, 5, prefetch_overlap_ms=5)
        uncertain = self.candidate(0, 1, 10, 100, 5, confidence=0.1)
        plan = plan_residency([hidden, uncertain], 10)
        self.assertEqual(plan.resident, (ExpertKey(0, 1),))
        self.assertAlmostEqual(plan.estimated_ms_saved_per_second, 50)

    def test_mandatory_experts_are_reserved_first(self):
        shared = self.candidate(0, 0, 8, 0, 0, mandatory=True)
        optional = self.candidate(0, 1, 8, 100, 10)
        plan = plan_residency([optional, shared], 8)
        self.assertEqual(plan.resident, (ExpertKey(0, 0),))
        self.assertEqual(plan.rejected, ((ExpertKey(0, 1), "capacity"),))

    def test_mandatory_overflow_fails_closed(self):
        items = [self.candidate(0, i, 8, 1, 1, mandatory=True) for i in range(2)]
        with self.assertRaises(ValueError):
            plan_residency(items, 8)

    def test_deterministic_tie_break_and_input_order_independence(self):
        a = self.candidate(1, 2, 10, 2, 10)
        b = self.candidate(1, 1, 10, 2, 10)
        expected = (ExpertKey(1, 1),)
        self.assertEqual(plan_residency([a, b], 10).resident, expected)
        self.assertEqual(plan_residency([b, a], 10).resident, expected)

    def test_rejects_duplicate_keys_and_invalid_measurements(self):
        a = self.candidate(0, 0, 10, 1, 1)
        with self.assertRaises(ValueError):
            plan_residency([a, a], 10)
        with self.assertRaises(ValueError):
            self.candidate(0, 1, 10, -1, 1)

    def test_zero_benefit_is_not_claimed_as_residency_gain(self):
        cold = self.candidate(0, 0, 10, 0, 50)
        plan = plan_residency([cold], 10)
        self.assertEqual(plan.resident, ())
        self.assertEqual(plan.rejected, ((ExpertKey(0, 0), "no_measurable_latency_benefit"),))
        self.assertEqual(plan.estimated_ms_saved_per_second, 0)


if __name__ == "__main__":
    unittest.main()
