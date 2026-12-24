import { createHash } from "node:crypto";

const MAX_STEPS = 8;
const MAX_KEY_LENGTH = 128;
const MAX_RESULT_BYTES = 1800;
// Reserve envelope headroom so the complete MCP response stays below 8 KiB.
const MAX_BATCH_RESULT_BYTES = 7 * 1024;
const MAX_STRING_BYTES = 320;
const MAX_ARRAY_ITEMS = 12;
const MAX_OBJECT_KEYS = 32;
const MAX_DEPTH = 5;

export function validateEfficiencyBatch(steps, readOnlyOperations) {
  if (!Array.isArray(steps) || steps.length < 1 || steps.length > MAX_STEPS) {
    throw new Error("efficiency_batch_step_count_invalid");
  }
  const seen = new Set();
  return steps.map(step => {
    if (!step || typeof step !== "object" || Array.isArray(step)) {
      throw new Error("efficiency_batch_step_invalid");
    }
    const { operation, arguments: args = {}, idempotency_key: key } = step;
    if (typeof operation !== "string" || !readOnlyOperations.has(operation)) {
      throw new Error("efficiency_batch_read_only_operation_required");
    }
    if (!args || typeof args !== "object" || Array.isArray(args)) {
      throw new Error("efficiency_batch_arguments_invalid");
    }
    if (typeof key !== "string" || key.length < 8 || key.length > MAX_KEY_LENGTH ||
        !/^[A-Za-z0-9._:-]+$/.test(key) || seen.has(key)) {
      throw new Error("efficiency_batch_idempotency_key_invalid");
    }
    seen.add(key);
    return { operation, arguments: args, idempotency_key: key };
  });
}

function digest(value) {
  return createHash("sha256").update(typeof value === "string" ? value : JSON.stringify(value)).digest("hex");
}

function compact(value, depth = 0) {
  if (typeof value === "string") {
    const bytes = Buffer.byteLength(value, "utf8");
    if (bytes <= MAX_STRING_BYTES) return value;
    return { omitted: true, bytes, sha256: digest(value), retrieval: "repeat_the_original_read_operation_with_narrower_arguments" };
  }
  if (value === null || typeof value === "number" || typeof value === "boolean") return value;
  // Apply the depth bound before branching so nested arrays cannot bypass it.
  if (depth > MAX_DEPTH) return { omitted: true, sha256: digest(value), retrieval: "repeat_the_original_read_operation" };
  if (Array.isArray(value)) {
    const items = value.slice(0, MAX_ARRAY_ITEMS).map(item => compact(item, depth + 1));
    if (value.length > MAX_ARRAY_ITEMS) items.push({ omitted_items: value.length - MAX_ARRAY_ITEMS });
    return items;
  }
  if (typeof value === "object") {
    const entries = Object.entries(value);
    const output = {};
    for (const [key, item] of entries.slice(0, MAX_OBJECT_KEYS)) output[key] = compact(item, depth + 1);
    if (entries.length > MAX_OBJECT_KEYS) output._omitted_keys = entries.length - MAX_OBJECT_KEYS;
    return output;
  }
  return String(value);
}

export function enforceEfficiencyBatchBudget(receipts) {
  const bounded = receipts.map(receipt => ({ ...receipt }));
  let bytes = Buffer.byteLength(JSON.stringify(bounded), "utf8");
  for (let index = bounded.length - 1; index >= 0 && bytes > MAX_BATCH_RESULT_BYTES; index--) {
    const receipt = bounded[index];
    if (receipt.status !== "completed" || receipt.result === undefined) continue;
    const serialized = JSON.stringify(receipt.result) ?? "null";
    receipt.result = {
      omitted: true,
      compacted_result_bytes: Buffer.byteLength(serialized, "utf8"),
      sha256: digest(serialized),
      retrieval: "repeat_the_original_read_operation_with_narrower_arguments"
    };
    bytes = Buffer.byteLength(JSON.stringify(bounded), "utf8");
  }
  return bounded;
}

export function compactEfficiencyResult(value) {
  const raw = JSON.stringify(value);
  const rawBytes = Buffer.byteLength(raw ?? "null", "utf8");
  const compacted = compact(value);
  const serialized = JSON.stringify(compacted);
  if (Buffer.byteLength(serialized, "utf8") <= MAX_RESULT_BYTES) return compacted;
  return {
    compacted: true,
    original_bytes: rawBytes,
    sha256: digest(raw ?? "null"),
    top_level_keys: value && typeof value === "object" && !Array.isArray(value)
      ? Object.keys(value).slice(0, MAX_OBJECT_KEYS) : [],
    retrieval: "repeat_the_original_read_operation_with_narrower_arguments"
  };
}
