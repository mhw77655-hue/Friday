import test from "node:test";
import assert from "node:assert/strict";
import { compactEfficiencyResult, enforceEfficiencyBatchBudget, validateEfficiencyBatch } from "../src/claude-efficiency.js";

const readOnly = new Set(["claude.friday.runtime.status", "claude.github.status"]);

test("accepts a bounded batch of distinct read-only operations", () => {
  const steps = validateEfficiencyBatch([
    { operation: "claude.friday.runtime.status", arguments: {}, idempotency_key: "runtime-0001" },
    { operation: "claude.github.status", arguments: {}, idempotency_key: "github-0001" }
  ], readOnly);
  assert.equal(steps.length, 2);
});

test("rejects mutations, duplicate keys, malformed arguments and oversized batches", () => {
  assert.throws(() => validateEfficiencyBatch([
    { operation: "claude.friday.builder.kick", arguments: {}, idempotency_key: "builder-0001" }
  ], readOnly), /read_only_operation_required/);
  assert.throws(() => validateEfficiencyBatch([
    { operation: "claude.github.status", arguments: {}, idempotency_key: "same-key-01" },
    { operation: "claude.github.status", arguments: {}, idempotency_key: "same-key-01" }
  ], readOnly), /idempotency_key_invalid/);
  assert.throws(() => validateEfficiencyBatch([
    { operation: "claude.github.status", arguments: [], idempotency_key: "key-000001" }
  ], readOnly), /arguments_invalid/);
  assert.throws(() => validateEfficiencyBatch(Array.from({ length: 9 }, (_, i) => ({
    operation: "claude.github.status", arguments: {}, idempotency_key: "key-" + i.toString().padStart(6, "0")
  })), readOnly), /step_count_invalid/);
});

test("compacts large fields to byte counts and SHA-256 without leaking the content", () => {
  const secretText = "x".repeat(5000);
  const result = compactEfficiencyResult({ status: "ok", document: secretText });
  assert.equal(result.status, "ok");
  assert.equal(result.document.omitted, true);
  assert.equal(result.document.bytes, 5000);
  assert.match(result.document.sha256, /^[a-f0-9]{64}$/);
  assert.ok(!JSON.stringify(result).includes(secretText));
});

test("applies the depth cap to nested arrays as well as objects", () => {
  let nested = "deep-value";
  for (let i = 0; i < 12; i++) nested = [nested];
  const result = compactEfficiencyResult({ nested });
  const omitted = result.nested[0][0][0][0][0];
  assert.equal(omitted.omitted, true);
  assert.match(omitted.sha256, /^[a-f0-9]{64}$/);
});

test("caps the aggregate multi-read response at eight kibibytes", () => {
  const receipts = Array.from({ length: 8 }, (_, index) => ({
    operation: "claude.friday.runtime.status",
    status: "completed",
    elapsed_ms: index,
    result: { payload: "x".repeat(1500) }
  }));
  const bounded = enforceEfficiencyBatchBudget(receipts);
  const envelope = {
    schema: "friday-efficiency-batch-receipt-v1",
    steps_requested: bounded.length,
    steps_completed: bounded.length,
    steps_failed: 0,
    receipts: bounded
  };
  assert.ok(Buffer.byteLength(JSON.stringify(envelope), "utf8") <= 8 * 1024);
  assert.ok(bounded.some(receipt => receipt.result.omitted === true));
  assert.equal(receipts[7].result.payload.length, 1500);
});

test("caps wide arrays and deeply nested values", () => {
  const result = compactEfficiencyResult({ rows: Array.from({ length: 30 }, (_, i) => i), deep: { a: { b: { c: { d: { e: { f: "hidden" } } } } } } });
  assert.equal(result.rows.length, 13);
  assert.equal(result.rows[12].omitted_items, 18);
  assert.equal(result.deep.a.b.c.d.e.omitted, true);
});
