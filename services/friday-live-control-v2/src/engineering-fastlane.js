const MAX_BATCH_OPERATIONS = 8;
const MAX_ARGUMENT_BYTES = 16_384;
const MAX_RESULT_ARRAY_ITEMS = 12;
const MAX_RESULT_STRING_CHARS = 1_600;
const OMIT_RESULT_KEY = /(screenshot_base64|content_base64|raw_text|transcript|full_text|ui_tree_raw|binary)/i;

export function searchEngineeringTools({
  query,
  operations,
  readOnlyOperations,
  argumentContracts = {},
  authorization = () => "owner_authorized",
  specializedTools = [],
  operationMetadata = {},
  limit = 12
}) {
  const tokens = String(query ?? "").toLowerCase().trim().split(/\s+/).filter(Boolean);
  if (!tokens.length) return [];
  const candidates = [
    ...specializedTools.map(tool => ({ ...tool, kind: tool.kind ?? "tool" })),
    ...[...operations].map(id => ({
      id,
      kind: "operation",
      description: operationMetadata[id]?.description ?? "",
      keywords: [id.replace(/[._-]+/g, " "), ...(operationMetadata[id]?.keywords ?? [])],
      authorization: authorization(id),
      read_only: readOnlyOperations.has(id),
      arguments_contract: argumentContracts[id] ?? null
    }))
  ];
  return candidates.map(candidate => {
    const haystack = [candidate.id, candidate.description, ...(candidate.keywords ?? [])]
      .join(" ").toLowerCase();
    const score = tokens.reduce((total, token) => total + (haystack.includes(token) ? 1 : 0), 0);
    return { candidate, score };
  }).filter(item => item.score > 0)
    .sort((a, b) => b.score - a.score || a.candidate.id.localeCompare(b.candidate.id))
    .slice(0, Number.isInteger(limit) ? Math.max(1, Math.min(20, limit)) : 12)
    .map(item => item.candidate);
}

function assertSafeBatchJson(value, depth = 0) {
  if (depth > 8) throw new Error("engineering_batch_arguments_invalid");
  if (Array.isArray(value)) {
    if (value.length > 100) throw new Error("engineering_batch_arguments_invalid");
    for (const item of value) assertSafeBatchJson(item, depth + 1);
    return;
  }
  if (!value || typeof value !== "object") return;
  for (const [key, item] of Object.entries(value)) {
    if (["__proto__", "prototype", "constructor"].includes(key)) {
      throw new Error("engineering_batch_arguments_invalid");
    }
    assertSafeBatchJson(item, depth + 1);
  }
}

export function validateEngineeringBatch(items, operationSet, readOnlySet) {
  if (!Array.isArray(items) || items.length < 1 || items.length > MAX_BATCH_OPERATIONS) {
    throw new Error("engineering_batch_size_invalid");
  }
  return items.map(item => {
    if (!item || typeof item !== "object" || Array.isArray(item) ||
        typeof item.operation !== "string" || !operationSet.has(item.operation) ||
        !readOnlySet.has(item.operation)) {
      throw new Error("engineering_batch_operation_not_read_only");
    }
    const args = item.arguments ?? {};
    if (!args || typeof args !== "object" || Array.isArray(args)) {
      throw new Error("engineering_batch_arguments_invalid");
    }
    assertSafeBatchJson(args);
    if (Buffer.byteLength(JSON.stringify(args), "utf8") > MAX_ARGUMENT_BYTES) {
      throw new Error("engineering_batch_arguments_invalid");
    }
    return { operation: item.operation, arguments: args };
  });
}

export function compactEngineeringResult(value, depth = 0) {
  if (depth > 5) return "[depth-limited]";
  if (typeof value === "string") {
    return value.length > MAX_RESULT_STRING_CHARS
      ? value.slice(0, MAX_RESULT_STRING_CHARS) + "…[truncated]"
      : value;
  }
  if (Array.isArray(value)) {
    if (value.length <= MAX_RESULT_ARRAY_ITEMS) {
      return value.map(item => compactEngineeringResult(item, depth + 1));
    }
    const kept = value.slice(0, MAX_RESULT_ARRAY_ITEMS - 1)
      .map(item => compactEngineeringResult(item, depth + 1));
    kept.push({ __omitted_items: value.length - kept.length });
    return kept;
  }
  if (!value || typeof value !== "object") return value;
  const entries = Object.entries(value).filter(([key]) => !OMIT_RESULT_KEY.test(key));
  const kept = entries.slice(0, 40);
  const result = Object.fromEntries(kept.map(([key, item]) => [
    key, compactEngineeringResult(item, depth + 1)
  ]));
  if (entries.length > kept.length) result.__omitted_keys = entries.length - kept.length;
  return result;
}
