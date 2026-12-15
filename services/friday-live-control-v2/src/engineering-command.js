import { createHash } from "node:crypto";

export const LEGACY_ENGINEERING_MANIFEST_HASH = "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5";

export const ENGINEERING_OPERATIONS = new Set([
  "memory.query", "memory.history", "memory.add_fact", "tasks.list", "models.status",
  "models.set_active_provider", "models.load_model", "models.unload_model", "models.refresh_health",
  "runtime.status", "diagnostics.status", "diagnostics.process_exits", "diagnostics.failures",
  "events.observe", "ui.snapshot", "ui.act", "ui.enable_accessibility", "ui.second_screen.start", "ui.second_screen.status", "ui.second_screen.screenshot", "ui.second_screen.tap", "ui.second_screen.type", "ui.second_screen.swipe", "ui.second_screen.key", "ui.second_screen.stop", "system.graph", "runtime.refresh_inventory",
  "objectives.status", "builder.status", "builder.kick", "device.packages.scan", "device.packages.page"
]);

export const ENGINEERING_READ_ONLY_OPERATIONS = new Set([
  "tasks.list", "models.status", "runtime.status", "diagnostics.status",
  "diagnostics.failures", "diagnostics.process_exits", "events.observe",
  "objectives.status", "builder.status", "system.graph"
]);

export const ENGINEERING_ARGUMENT_CONTRACTS = Object.freeze({
  "models.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "models.load_model": Object.freeze({
    required: Object.freeze(["provider_type", "model_id"]),
    optional: Object.freeze([]),
    local_gguf_model_id: Object.freeze({
      catalog_ids: Object.freeze(["qwen3-0.6b", "qwen3.5-2b-uncensored"]),
      imported_id_format: "uuid"
    })
  }),
  "models.refresh_health": Object.freeze({
    required: Object.freeze([]),
    optional: Object.freeze(["self_test"])
  }),
  "ui.enable_accessibility": Object.freeze({ required: Object.freeze(["allow_existing_services"]), optional: Object.freeze([]) }),
  "ui.second_screen.start": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "ui.second_screen.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "ui.second_screen.screenshot": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "ui.second_screen.tap": Object.freeze({ required: Object.freeze(["display_id", "x", "y"]), optional: Object.freeze([]) }),
  "ui.second_screen.type": Object.freeze({ required: Object.freeze(["display_id", "text"]), optional: Object.freeze([]) }),
  "ui.second_screen.swipe": Object.freeze({ required: Object.freeze(["display_id", "x1", "y1", "x2", "y2", "duration_ms"]), optional: Object.freeze([]) }),
  "ui.second_screen.key": Object.freeze({ required: Object.freeze(["display_id", "key_code"]), optional: Object.freeze([]) }),
  "ui.second_screen.stop": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "device.packages.scan": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "device.packages.page": Object.freeze({ required: Object.freeze(["offset", "limit"]), optional: Object.freeze([]) })
});

const engineeringManifestPayload = JSON.stringify({
  manifest_version: 3,
  command_schema: "friday-engineering-command-v2",
  operations: [...ENGINEERING_OPERATIONS].sort(),
  read_only: [...ENGINEERING_READ_ONLY_OPERATIONS].sort(),
  argument_contracts: ENGINEERING_ARGUMENT_CONTRACTS
});
export const ENGINEERING_MANIFEST_HASH = createHash("sha256")
  .update(engineeringManifestPayload)
  .digest("hex");

function usesV3Manifest(operation, args) {
  return (operation === "models.load_model" && args.provider_type === "LOCAL_GGUF") ||
    (operation === "models.refresh_health" && args.self_test === true);
}

function quoteEngineeringJsonString(value) {
  return JSON.stringify(value)
    .replaceAll("\u2028", "\\u2028")
    .replaceAll("\u2029", "\\u2029");
}

export function canonicalEngineeringJson(value) {
  if (value === null) return "null";
  if (typeof value === "string") return quoteEngineeringJsonString(value);
  if (typeof value === "boolean") return value ? "true" : "false";
  if (typeof value === "number") {
    if (!Number.isSafeInteger(value)) throw new Error("engineering_argument_number_invalid");
    return Object.is(value, -0) ? "0" : String(value);
  }
  if (Array.isArray(value)) return "[" + value.map(canonicalEngineeringJson).join(",") + "]";
  if (typeof value === "object") {
    const keys = Object.keys(value).sort();
    if (keys.some(key => [...key].some(character => character.codePointAt(0) > 0x7f))) throw new Error("engineering_argument_key_invalid");
    return "{" + keys.map(key => JSON.stringify(key) + ":" + canonicalEngineeringJson(value[key])).join(",") + "}";
  }
  throw new Error("engineering_argument_type_invalid");
}

export function buildEngineeringCommand(operation, argumentsValue, idempotencyKey, sourceRevision, now = Date.now()) {
  if (!ENGINEERING_OPERATIONS.has(operation)) throw new Error("engineering_operation_not_allowlisted");
  if (typeof idempotencyKey !== "string" || !/^[A-Za-z0-9._:-]{8,128}$/.test(idempotencyKey)) {
    throw new Error("engineering_command_idempotency_invalid");
  }
  if (!/^[0-9a-f]{40}$/.test(String(sourceRevision || ""))) {
    throw new Error("friday_source_revision_unavailable");
  }
  const args = argumentsValue && typeof argumentsValue === "object" && !Array.isArray(argumentsValue)
    ? argumentsValue : {};
  const argumentKeys = Object.keys(args).sort();
  if (["ui.second_screen.start", "ui.second_screen.status",
       "ui.second_screen.screenshot", "ui.second_screen.stop"].includes(operation) && argumentKeys.length !== 0) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "ui.enable_accessibility" &&
      (argumentKeys.length !== 1 || argumentKeys[0] !== "allow_existing_services" ||
       typeof args.allow_existing_services !== "boolean")) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "ui.second_screen.tap" &&
      (argumentKeys.length !== 3 || argumentKeys[0] !== "display_id" ||
       argumentKeys[1] !== "x" || argumentKeys[2] !== "y" ||
       !Number.isSafeInteger(args.display_id) || args.display_id < 1 ||
       !Number.isSafeInteger(args.x) || args.x < 0 || args.x > 1080 ||
       !Number.isSafeInteger(args.y) || args.y < 0 || args.y > 2412)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "ui.second_screen.swipe" &&
      (argumentKeys.length !== 6 || argumentKeys.join(",") !== "display_id,duration_ms,x1,x2,y1,y2" ||
       !Number.isSafeInteger(args.display_id) || args.display_id < 1 ||
       !Number.isSafeInteger(args.x1) || args.x1 < 0 || args.x1 >= 540 ||
       !Number.isSafeInteger(args.x2) || args.x2 < 0 || args.x2 >= 540 ||
       !Number.isSafeInteger(args.y1) || args.y1 < 0 || args.y1 >= 1200 ||
       !Number.isSafeInteger(args.y2) || args.y2 < 0 || args.y2 >= 1200 ||
       !Number.isSafeInteger(args.duration_ms) || args.duration_ms < 100 || args.duration_ms > 2000)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "ui.second_screen.key" &&
      (argumentKeys.length !== 2 || argumentKeys[0] !== "display_id" || argumentKeys[1] !== "key_code" ||
       !Number.isSafeInteger(args.display_id) || args.display_id < 1 ||
       ![4, 19, 20, 21, 22, 61, 62, 66, 67, 82].includes(args.key_code))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "ui.second_screen.type" &&
      (argumentKeys.length !== 2 || argumentKeys[0] !== "display_id" ||
       argumentKeys[1] !== "text" || !Number.isSafeInteger(args.display_id) ||
       args.display_id < 1 || typeof args.text !== "string" ||
       args.text.length < 1 || args.text.length > 200 || /[^\x20-\x7e]/.test(args.text))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "models.status" && argumentKeys.length !== 0) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "models.load_model") {
    if (argumentKeys.length !== 2 || argumentKeys[0] !== "model_id" ||
        argumentKeys[1] !== "provider_type" ||
        typeof args.provider_type !== "string" || typeof args.model_id !== "string") {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (args.provider_type === "LOCAL_GGUF") {
      const allowedCatalogIds = new Set(["qwen3-0.6b", "qwen3.5-2b-uncensored"]);
      const importedId = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/.test(args.model_id);
      if (!importedId && !allowedCatalogIds.has(args.model_id)) {
        throw new Error("engineering_command_arguments_invalid");
      }
    }
  }
  if (operation === "models.refresh_health" &&
      (argumentKeys.some(key => key !== "self_test") ||
       (Object.hasOwn(args, "self_test") && typeof args.self_test !== "boolean"))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "device.packages.scan" && argumentKeys.length !== 0) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "device.packages.page" &&
      (argumentKeys.length !== 2 || argumentKeys[0] !== "limit" || argumentKeys[1] !== "offset" ||
       !Number.isSafeInteger(args.offset) || args.offset < 0 ||
       !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 30)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "runtime.refresh_inventory") {
    const action = args.device_packages_action;
    if (action === undefined) {
      if (argumentKeys.length !== 0) throw new Error("engineering_command_arguments_invalid");
    } else if (action === "scan") {
      if (argumentKeys.length !== 1) throw new Error("engineering_command_arguments_invalid");
    } else if (action === "page") {
      if (argumentKeys.length !== 3 || argumentKeys[0] !== "device_packages_action" ||
          argumentKeys[1] !== "limit" || argumentKeys[2] !== "offset" ||
          !Number.isSafeInteger(args.offset) || args.offset < 0 ||
          !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 30) {
        throw new Error("engineering_command_arguments_invalid");
      }
    } else {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
  if (Buffer.byteLength(canonicalEngineeringJson(args), "utf8") > 8 * 1024) {
    throw new Error("engineering_command_arguments_too_large");
  }
  const manifestHash = usesV3Manifest(operation, args)
    ? ENGINEERING_MANIFEST_HASH
    : LEGACY_ENGINEERING_MANIFEST_HASH;
  // This field order intentionally matches Android's commandIdentityPayload.
  const identityPayload = '{"operation":' + quoteEngineeringJsonString(operation) +
    ',"arguments":' + canonicalEngineeringJson(args) +
    ',"manifest_hash":' + quoteEngineeringJsonString(manifestHash) +
    ',"source_revision":' + quoteEngineeringJsonString(sourceRevision.toLowerCase()) +
    ',"idempotency_key":' + quoteEngineeringJsonString(idempotencyKey) + '}';
  const identitySha256 = createHash("sha256").update(identityPayload).digest("hex");
  const commandId = "cmd-" + createHash("sha256").update(idempotencyKey).digest("hex").slice(0, 32);
  return {
    schema: "friday-engineering-command-v2",
    command_id: commandId,
    operation,
    arguments: args,
    manifest_hash: manifestHash,
    source_revision: sourceRevision.toLowerCase(),
    idempotency_key: idempotencyKey,
    identity_sha256: identitySha256,
    created_at_epoch_ms: now,
    expires_at_epoch_ms: now + 120_000
  };
}

export function validateEngineeringCommandResult(result, pending) {
  if (!result || typeof result !== "object" || Array.isArray(result) ||
      result.schema !== "friday-engineering-command-result-v1" ||
      result.command_id !== pending.commandId ||
      (pending.identitySha256
        ? result.identity_sha256 !== pending.identitySha256
        : !/^[0-9a-f]{64}$/.test(String(result.identity_sha256 || ""))) ||
      !["completed", "failed", "rejected"].includes(result.status) ||
      !Number.isSafeInteger(result.completed_at_epoch_ms) ||
      (result.failure_code !== undefined && !/^[a-z][a-z0-9_]{1,63}$/.test(result.failure_code)) ||
      (result.result !== undefined && (!result.result || typeof result.result !== "object" || Array.isArray(result.result))) ||
      Buffer.byteLength(JSON.stringify(result), "utf8") > 64 * 1024) {
    throw new Error("Friday returned invalid engineering command evidence.");
  }
  return result;
}
