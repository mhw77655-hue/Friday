import http from "node:http";
import { createHash, randomBytes, randomUUID } from "node:crypto";
import { readFile, writeFile, mkdir } from "node:fs/promises";
import { dirname } from "node:path";
import { WebSocketServer } from "ws";
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { createClient } from "@supabase/supabase-js";
import { z } from "zod";
import { validateTaskProposal } from "./task-proposal.js";
import { ENGINEERING_MANIFEST_HASH, ENGINEERING_OPERATIONS, buildEngineeringCommand, validateEngineeringCommandResult } from "./engineering-command.js";
import { validateCapabilityManifestEnvelope } from "./capability-manifest.js";
import {
  constantTimeEqual,
  isFresh,
  validateInspectionSnapshot,
  verifyDeviceProof,
  validateOwnerClaims
} from "./security.js";

const PORT = Number(process.env.PORT || 8080);
const PUBLIC_HOST = process.env.PUBLIC_HOST || "";
const SUPABASE_URL = process.env.SUPABASE_URL || "";
const SUPABASE_PUBLISHABLE_KEY = process.env.SUPABASE_PUBLISHABLE_KEY || "";
const OWNER_EMAIL = (process.env.FRIDAY_OWNER_EMAIL || "").trim().toLowerCase();
const STATE_PATH = process.env.FRIDAY_STATE_PATH || "/data/state.json";
const MAX_BODY_BYTES = 32 * 1024;
const DEVICE_AUTH_WINDOW_MS = 60_000;
const SNAPSHOT_TIMEOUT_MS = 10_000;
const TASK_PROPOSAL_TIMEOUT_MS = 15_000;
const ENGINEERING_COMMAND_TIMEOUT_MS = 15_000;
const READ_ONLY_ENGINEERING_OPERATIONS = new Set([
  "tasks.list", "models.status", "runtime.status", "diagnostics.status",
  "diagnostics.failures", "diagnostics.process_exits", "events.observe",
  "objectives.status", "builder.status", "system.graph"
]);
const ENGINEERING_STATUS_TIMEOUT_MS = 8_000;


if (process.env.NODE_ENV === "production") {
  if (!PUBLIC_HOST || !SUPABASE_URL || !SUPABASE_PUBLISHABLE_KEY) {
    throw new Error("Production requires PUBLIC_HOST, SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY.");
  }
}

const supabase = SUPABASE_URL && SUPABASE_PUBLISHABLE_KEY
  ? createClient(SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, { auth: { persistSession: false, autoRefreshToken: false, detectSessionInUrl: false } })
  : null;

const state = await loadState();
const connectedDevices = new Map();
const pendingSnapshots = new Map();
const pendingTaskProposals = new Map();
const pendingTaskStatuses = new Map();
const pendingEngineeringCommands = new Map();
const pendingEngineeringStatuses = new Map();
const knownEngineeringCommands = new Map();
const rateBuckets = new Map();

function rateLimited(request, label, maximum, windowMs) {
  const key = label + ":" + (request.socket.remoteAddress || "unknown");
  const now = Date.now();
  const bucket = rateBuckets.get(key);
  if (!bucket || now - bucket.startedAt >= windowMs) {
    rateBuckets.set(key, { startedAt: now, count: 1 });
    return false;
  }
  bucket.count += 1;
  return bucket.count > maximum;
}

function audit(event, deviceId = null) {
  console.info(JSON.stringify({ event, device_id: deviceId, at_epoch_ms: Date.now() }));
}

function rejectPendingTaskStatuses(deviceId, reason) {
  for (const [requestId, pending] of pendingTaskStatuses) {
    if (pending.deviceId === deviceId) {
      pendingTaskStatuses.delete(requestId);
      pending.reject(new Error(reason));
    }
  }
}

function rejectPendingTaskProposals(deviceId, reason) {
  for (const [requestId, pending] of pendingTaskProposals) {
    if (pending.deviceId === deviceId) {
      pendingTaskProposals.delete(requestId);
      pending.reject(new Error(reason));
    }
  }
}

function rejectPendingEngineeringCommands(deviceId, reason) {
  for (const [requestId, pending] of pendingEngineeringCommands) {
    if (pending.deviceId === deviceId) {
      pendingEngineeringCommands.delete(requestId);
      pending.reject(new Error(reason));
    }
  }
  for (const [requestId, pending] of pendingEngineeringStatuses) {
    if (pending.deviceId === deviceId) {
      pendingEngineeringStatuses.delete(requestId);
      pending.reject(new Error(reason));
    }
  }
}

function rejectPendingSnapshots(deviceId, reason) {
  for (const [requestId, pending] of pendingSnapshots) {
    if (pending.deviceId === deviceId) {
      pendingSnapshots.delete(requestId);
      pending.reject(new Error(reason));
    }
  }
}

async function loadState() {
  try {
    const parsed = JSON.parse(await readFile(STATE_PATH, "utf8"));
    return {
      devices: parsed.devices && typeof parsed.devices === "object" ? parsed.devices : {},
      pairing: parsed.pairing ?? null,
      consumedPairingCodes: Array.isArray(parsed.consumedPairingCodes) ? parsed.consumedPairingCodes : []
    };
  } catch {
    return { devices: {}, pairing: null, consumedPairingCodes: [] };
  }
}

let persistChain = Promise.resolve();
function persistState() {
  persistChain = persistChain.then(async () => {
    await mkdir(dirname(STATE_PATH), { recursive: true });
    const temp = STATE_PATH + ".tmp";
    await writeFile(temp, JSON.stringify(state), { mode: 0o600 });
    const { rename } = await import("node:fs/promises");
    await rename(temp, STATE_PATH);
  });
  return persistChain;
}

function bearerToken(request) {
  const match = /^Bearer ([A-Za-z0-9._~-]{32,8192})$/.exec(request.headers.authorization || "");
  return match?.[1] || null;
}

function oauthChallenge({ invalid = false } = {}) {
  const resourceHost = PUBLIC_HOST || "example.supabase.co";
  const parameters = [
    `resource_metadata="https://${resourceHost}/.well-known/oauth-protected-resource"`,
    'scope="openid email offline_access"'
  ];
  if (invalid) {
    parameters.push('error="invalid_token"');
    parameters.push('error_description="Access token is not valid for Friday Live Inspection"');
  }
  return "Bearer " + parameters.join(", ");
}

async function ownerOnly(request, response, {
  resource = `https://${PUBLIC_HOST}/mcp`,
  requireClientId = true,
  challenge = true
} = {}) {
  const token = bearerToken(request);
  if (!token || !supabase) {
    if (challenge) response.setHeader("www-authenticate", oauthChallenge());
    sendJson(response, 401, { error: "oauth_required" });
    return null;
  }
  const { data, error } = await supabase.auth.getClaims(token);
  const claims = data?.claims;
  if (error || !claims) {
    if (challenge) response.setHeader("www-authenticate", oauthChallenge({ invalid: true }));
    sendJson(response, 401, { error: "invalid_access_token" });
    return null;
  }
  try {
    validateOwnerClaims(claims, {
      issuer: SUPABASE_URL + "/auth/v1",
      resource,
      ownerEmail: OWNER_EMAIL,
      requireClientId
    });
  } catch (validationError) {
    const denied = validationError?.message === "owner_access_denied";
    if (challenge && !denied) response.setHeader("www-authenticate", oauthChallenge({ invalid: true }));
    sendJson(response, denied ? 403 : 401, {
      error: denied ? "owner_access_not_configured_or_denied" : "invalid_access_token"
    });
    return null;
  }
  return claims;
}

function hostAllowed(request) {
  if (!PUBLIC_HOST) return process.env.NODE_ENV !== "production";
  return request.headers.host?.toLowerCase() === PUBLIC_HOST.toLowerCase();
}

function sendJson(response, status, value) {
  const body = JSON.stringify(value);
  response.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "content-length": Buffer.byteLength(body),
    "cache-control": "no-store",
    "x-content-type-options": "nosniff"
  });
  response.end(body);
}

async function readJson(request) {
  const chunks = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > MAX_BODY_BYTES) throw new Error("request_too_large");
    chunks.push(chunk);
  }
  return JSON.parse(Buffer.concat(chunks).toString("utf8"));
}

async function adminOnly(request, response) {
  // Admin browser pages use a normal Supabase owner session (aud=authenticated).
  // The remote MCP endpoint still requires the narrower Friday resource audience.
  return !!(await ownerOnly(request, response, { resource: "authenticated", requireClientId: false, challenge: false }));
}

function publicDeviceStatus(deviceId) {
  const registration = state.devices[deviceId];
  const connection = connectedDevices.get(deviceId);
  if (!registration || registration.revoked || !connection) {
    return { connected: false, enrolled: !!registration && !registration.revoked, revoked: !!registration?.revoked };
  }
  const snapshot = connection.latestSnapshot;
  return {
    connected: connection.socket.readyState === 1,
    enrolled: true,
    revoked: false,
    last_seen_at_epoch_ms: connection.lastSeenAt,
    snapshot_fresh: !!snapshot && isFresh(snapshot.captured_at_epoch_ms),
    source_revision: snapshot?.source_revision ?? null,
    app_version_name: snapshot?.app_version_name ?? null,
    snapshot_age_ms: snapshot ? Math.max(0, Date.now() - snapshot.captured_at_epoch_ms) : null,
    capability_manifest_source_revision: connection.capabilityManifestSourceRevision ?? null,
    capability_manifest_received_at_epoch_ms: connection.capabilityManifestReceivedAt ?? null,
    last_snapshot_requested_at_epoch_ms: connection.lastSnapshotRequestedAtEpochMs ?? null,
    last_snapshot_error_code: connection.lastSnapshotErrorCode ?? null
  };
}

function requestSnapshot(deviceId) {
  const connection = connectedDevices.get(deviceId);
  if (!connection || connection.socket.readyState !== 1) {
    throw new Error("Friday device is offline or inspection is not enabled.");
  }
  const requestId = randomUUID();
  connection.lastSnapshotRequestedAtEpochMs = Date.now();
  connection.lastSnapshotErrorCode = null;
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pendingSnapshots.delete(requestId);
      if (connectedDevices.get(deviceId) === connection) {
        connection.lastSnapshotErrorCode = "snapshot_response_timeout";
      }
      reject(new Error("Friday did not return a live snapshot before timeout."));
    }, SNAPSHOT_TIMEOUT_MS);
    pendingSnapshots.set(requestId, {
      deviceId,
      resolve: snapshot => { clearTimeout(timer); resolve(snapshot); },
      reject: error => { clearTimeout(timer); reject(error); }
    });
    connection.socket.send(JSON.stringify({ type: "snapshot_request", requestId }));
  });
}

function requestTaskProposal(deviceId, proposal) {
  const connection = connectedDevices.get(deviceId);
  if (!connection || connection.socket.readyState !== 1) {
    throw new Error("Friday device is offline or inspection is not enabled.");
  }
  const outstanding = [...pendingTaskProposals.values()].filter(item => item.deviceId === deviceId).length;
  if (outstanding >= 3) throw new Error("Friday already has the maximum number of pending task proposals.");
  const requestId = randomUUID();
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pendingTaskProposals.delete(requestId);
      reject(new Error("Friday did not acknowledge the task proposal before timeout."));
    }, TASK_PROPOSAL_TIMEOUT_MS);
    pendingTaskProposals.set(requestId, {
      deviceId,
      taskId: proposal.task_id,
      resolve: result => { clearTimeout(timer); resolve(result); },
      reject: error => { clearTimeout(timer); reject(error); }
    });
    connection.socket.send(JSON.stringify({ type: "task_proposal", requestId, proposal }));
  });
}

function requestTaskStatus(deviceId, taskId) {
  const connection = connectedDevices.get(deviceId);
  if (!connection || connection.socket.readyState !== 1) {
    throw new Error("Friday device is offline or inspection is not enabled.");
  }
  const requestId = randomUUID();
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pendingTaskStatuses.delete(requestId);
      reject(new Error("Friday did not return task status before timeout."));
    }, TASK_PROPOSAL_TIMEOUT_MS);
    pendingTaskStatuses.set(requestId, {
      deviceId,
      taskId,
      resolve: result => { clearTimeout(timer); resolve(result); },
      reject: error => { clearTimeout(timer); reject(error); }
    });
    connection.socket.send(JSON.stringify({ type: "task_status_request", requestId, task_id: taskId }));
  });
}


function requestEngineeringCommand(deviceId, command) {
  const connection = connectedDevices.get(deviceId);
  if (!connection || connection.socket.readyState !== 1) {
    throw new Error("Friday device is offline or live control is not enabled.");
  }
  if ([...pendingEngineeringCommands.values()].some(item => item.deviceId === deviceId)) {
    throw new Error("Friday already has an engineering command in flight; query its status before submitting another.");
  }
  const requestId = randomUUID();
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pendingEngineeringCommands.delete(requestId);
      resolve({ status: "PENDING", command_id: command.command_id, identity_sha256: command.identity_sha256 });
    }, ENGINEERING_COMMAND_TIMEOUT_MS);
    pendingEngineeringCommands.set(requestId, {
      deviceId,
      commandId: command.command_id,
      identitySha256: command.identity_sha256,
      resolve: result => { clearTimeout(timer); resolve(result); },
      reject: error => { clearTimeout(timer); reject(error); }
    });
    connection.socket.send(JSON.stringify({ type: "engineering_command", requestId, command }));
  });
}

function requestEngineeringCommandStatus(deviceId, commandId) {
  const connection = connectedDevices.get(deviceId);
  if (!connection || connection.socket.readyState !== 1) {
    throw new Error("Friday device is offline; engineering command status is unavailable.");
  }
  const requestId = randomUUID();
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pendingEngineeringStatuses.delete(requestId);
      reject(new Error("Friday did not return engineering command status before timeout."));
    }, ENGINEERING_STATUS_TIMEOUT_MS);
    pendingEngineeringStatuses.set(requestId, {
      deviceId,
      commandId,
      resolve: result => { clearTimeout(timer); resolve(result); },
      reject: error => { clearTimeout(timer); reject(error); }
    });
    connection.socket.send(JSON.stringify({
      type: "engineering_command_status_request", requestId, command_id: commandId
    }));
  });
}

function engineeringAuthorization(operation) {
  if (READ_ONLY_ENGINEERING_OPERATIONS.has(operation)) return "LIVE_CONTROL_SESSION";
  if (operation === "ui.snapshot" || operation === "ui.act") return "ENGINEERING_CONTROL_AND_FRIDAY_PACKAGE_SCOPE";
  if (operation === "builder.kick") return "ENGINEERING_CONTROL_AND_BUILDER_READINESS";
  return "ENGINEERING_CONTROL";
}

function activeConnectedDeviceId() {
  return [...connectedDevices.keys()].find(id =>
    state.devices[id] && !state.devices[id].revoked &&
    connectedDevices.get(id)?.socket.readyState === 1
  ) || null;
}

function createMcpServer() {
  const mcp = new McpServer({ name: "friday-live-control-v2", version: "2.0.0" });

  mcp.registerTool("friday_live_status", {
    description: "Read whether the enrolled Friday phone is currently connected and whether its last allowlisted snapshot is fresh. This tool never operates the phone.",
    inputSchema: {},
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async () => {
    const deviceId = activeConnectedDeviceId() || Object.keys(state.devices).find(id => !state.devices[id].revoked) || Object.keys(state.devices)[0];
    const result = deviceId ? (state.devices[deviceId].revoked
      ? { connected: false, enrolled: false, revoked: true }
      : publicDeviceStatus(deviceId)) : {
      connected: false, enrolled: false, revoked: false
    };
    return { content: [{ type: "text", text: JSON.stringify(result) }] };
  });

  mcp.registerTool("friday_capabilities", {
    description: "Read Friday’s packaged source-level capability manifest reported by the enrolled Android app. This is a declaration of wired source paths, not proof of runtime availability, granted permissions, installed models or physical-device acceptance. No phone action is performed.",
    inputSchema: {},
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async () => {
    const deviceId = activeConnectedDeviceId();
    const connection = deviceId ? connectedDevices.get(deviceId) : null;
    const manifest = connection?.latestCapabilityManifest;
    if (!manifest) return {
      isError: true,
      content: [{ type: "text", text: "Friday has not supplied a capability manifest in the current connected session." }]
    };
    return {
      content: [{ type: "text", text: JSON.stringify({
        evidence_type: "packaged_source_declaration",
        device_connected: connection.socket.readyState === 1,
        received_at_epoch_ms: connection.capabilityManifestReceivedAt,
        runtime_availability_verified: false,
        source_revision: connection.capabilityManifestSourceRevision,
        manifest
      }) }]
    };
  });


  mcp.registerTool("friday_engineering_capabilities", {
    description: "List the exact typed operation IDs supported by the Live Control v2 Android executor, along with the manifest hash and the authorization class enforced on-device. This is a source declaration, not proof that every operation is currently available on the phone.",
    inputSchema: {},
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async () => {
    const deviceId = activeConnectedDeviceId();
    const connection = deviceId ? connectedDevices.get(deviceId) : null;
    return {
      content: [{ type: "text", text: JSON.stringify({
        manifest_hash: ENGINEERING_MANIFEST_HASH,
        source_revision: connection?.capabilityManifestSourceRevision ?? null,
        runtime_availability_verified: false,
        operations: [...ENGINEERING_OPERATIONS].map(id => ({
          id,
          authorization: engineeringAuthorization(id)
        }))
      }) }]
    };
  });

  mcp.registerTool("friday_submit_task", {
    description: "Submit one bounded PUBLIC engineering/research task proposal to Friday's Android Task Inbox. Requires the phone's separate owner-enabled task-intake permission and a live authenticated session. Friday persists it as WAITING_APPROVAL; this tool cannot approve, execute, tap, type, run shell commands, modify files or control the phone. Never include private user/device data, conversation history, credentials, personal information or sensitive content.",
    inputSchema: {
      task_key: z.string().min(8).max(128).regex(/^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$/),
      goal: z.string().min(1).max(1000),
      instructions: z.string().min(1).max(4000),
      acceptance_criteria: z.array(z.string().min(1).max(500)).min(1).max(12),
      expires_in_minutes: z.number().int().min(5).max(1440).optional()
    },
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async ({ task_key, goal, instructions, acceptance_criteria, expires_in_minutes }) => {
    const deviceId = activeConnectedDeviceId();
    const connection = deviceId ? connectedDevices.get(deviceId) : null;
    if (!deviceId || !connection || connection.socket.readyState !== 1) {
      return { isError: true, content: [{ type: "text", text: "Friday is not connected. No task was submitted." }] };
    }
    const sourceRevision = connection.capabilityManifestSourceRevision;
    if (!sourceRevision) {
      return { isError: true, content: [{ type: "text", text: "Friday has not supplied a source revision in this live session. No task was submitted." }] };
    }
    const now = Date.now();
    const taskId = "chatgpt-" + createHash("sha256")
      .update(deviceId + "\n" + task_key)
      .digest("hex").slice(0, 32);
    let proposal;
    try {
      proposal = validateTaskProposal({
        task_id: taskId,
        task_key,
        goal,
        instructions,
        acceptance_criteria,
        source_revision: sourceRevision,
        created_at_epoch_ms: now,
        expires_at_epoch_ms: now + (expires_in_minutes ?? 60) * 60_000
      }, now);
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Task proposal invalid." }] };
    }
    try {
      const result = await requestTaskProposal(deviceId, proposal);
      if (!result.accepted) {
        return { isError: true, content: [{ type: "text", text: "Friday declined task intake: " + result.error_code }] };
      }
      audit("task_proposal_imported", deviceId);
      return { content: [{ type: "text", text: JSON.stringify({
        task_id: taskId,
        status: result.status,
        persisted_on_device: true,
        requires_owner_review: result.status === "WAITING_APPROVAL",
        executed: false,
        source_revision: sourceRevision
      }) }] };
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Task proposal delivery failed." }] };
    }
  });

  mcp.registerTool("friday_task_status", {
    description: "Read the allowlisted status and owner-review decision for a ChatGPT-originated proposal in Friday's durable local Task Inbox. Requires the currently authenticated, owner-enabled inspection session. Returns no task instructions, private context or arbitrary result payloads.",
    inputSchema: {
      task_id: z.string().regex(/^chatgpt-[0-9a-f]{32}$/)
    },
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async ({ task_id }) => {
    const deviceId = activeConnectedDeviceId();
    if (!deviceId || !connectedDevices.has(deviceId)) {
      return { isError: true, content: [{ type: "text", text: "Friday is not connected. Task status is unavailable." }] };
    }
    try {
      const result = await requestTaskStatus(deviceId, task_id);
      if (!result.found) {
        return { isError: true, content: [{ type: "text", text: "Friday has no matching ChatGPT proposal in its local Task Inbox." }] };
      }
      return { content: [{ type: "text", text: JSON.stringify(result) }] };
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Task status unavailable." }] };
    }
  });


  mcp.registerTool("friday_engineering_command", {
    description: "Execute one allowlisted, typed operation against Friday over the new live-control channel. Use stable idempotency keys. The Android executor independently enforces its allowlist and standing engineering-control grant. Read-only operations can run with the existing owner-enabled connection; model changes, memory access/writes, UI inspection/actions, inventory refresh and Builder kick require the pre-existing Allow ChatGPT engineering control grant. Never attempt shell commands, arbitrary files or generic Android control.",
    inputSchema: {
      operation: z.enum([...ENGINEERING_OPERATIONS]),
      arguments: z.record(z.string(), z.unknown()).optional(),
      idempotency_key: z.string().min(8).max(128)
    },
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async ({ operation, arguments: commandArguments, idempotency_key }) => {
    const deviceId = activeConnectedDeviceId();
    const connection = deviceId ? connectedDevices.get(deviceId) : null;
    if (!deviceId || !connection || connection.socket.readyState !== 1) {
      return { isError: true, content: [{ type: "text", text: "Friday is not connected to Live Control v2. No command was sent." }] };
    }
    const sourceRevision = connection.capabilityManifestSourceRevision;
    if (!sourceRevision) {
      return { isError: true, content: [{ type: "text", text: "Friday has not supplied a source revision in this live session. No command was sent." }] };
    }
    let command;
    try {
      command = buildEngineeringCommand(operation, commandArguments ?? {}, idempotency_key, sourceRevision);
      knownEngineeringCommands.set(command.command_id, command.identity_sha256);
      while (knownEngineeringCommands.size > 256) {
        knownEngineeringCommands.delete(knownEngineeringCommands.keys().next().value);
      }
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Engineering command was invalid." }] };
    }
    try {
      audit("engineering_command_submitted", deviceId);
      const result = await requestEngineeringCommand(deviceId, command);
      if (result.status === "PENDING") {
        audit("engineering_command_pending", deviceId);
        return { content: [{ type: "text", text: JSON.stringify({
          command_id: command.command_id, status: "PENDING",
          message: "Friday has not returned the execution result yet. Query friday_engineering_command_status."
        }) }] };
      }
      audit("engineering_command_result_received", deviceId);
      if (result.status === "rejected" || result.status === "failed") {
        return { isError: true, content: [{ type: "text", text: JSON.stringify(result) }] };
      }
      return { content: [{ type: "text", text: JSON.stringify(result) }] };
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Engineering command transport failed." }] };
    }
  });

  mcp.registerTool("friday_engineering_command_status", {
    description: "Retrieve the bounded result of a command previously submitted through Live Control v2.",
    inputSchema: { command_id: z.string().regex(/^cmd-[0-9a-f]{32}$/) },
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async ({ command_id }) => {
    const deviceId = activeConnectedDeviceId();
    if (!deviceId || !connectedDevices.has(deviceId)) {
      return { isError: true, content: [{ type: "text", text: "Friday is not connected. Command status is unavailable." }] };
    }
    try {
      const result = await requestEngineeringCommandStatus(deviceId, command_id);
      audit("engineering_command_status_read", deviceId);
      if (!result.found) return { content: [{ type: "text", text: JSON.stringify({
        command_id, status: result.status || "PENDING"
      }) }] };
      return { content: [{ type: "text", text: JSON.stringify(result.result) }] };
    } catch (error) {
      return { isError: true, content: [{ type: "text", text: error instanceof Error ? error.message : "Engineering command status unavailable." }] };
    }
  });

  mcp.registerTool("friday_inspection_snapshot", {
    description: "Request a fresh, privacy-minimised, read-only snapshot from the currently enrolled Friday phone. Fails if the phone is offline, the session is revoked, or fresh evidence is unavailable.",
    inputSchema: {},
    _meta: { securitySchemes: [{ type: "oauth2", scopes: ["openid", "email", "offline_access"] }] }
  }, async () => {
    const deviceId = activeConnectedDeviceId();
    if (!deviceId) return {
      isError: true,
      content: [{ type: "text", text: "No enrolled Friday device is available." }]
    };
    try {
      const snapshot = await requestSnapshot(deviceId);
      return { content: [{ type: "text", text: JSON.stringify(snapshot) }] };
    } catch (error) {
      return {
        isError: true,
        content: [{ type: "text", text: error instanceof Error ? error.message : "Live inspection unavailable." }]
      };
    }
  });
  return mcp;
}

const httpServer = http.createServer(async (request, response) => {
  try {
    const url = new URL(request.url || "/", "https://" + (request.headers.host || "localhost"));
    if (url.pathname !== "/health" && !hostAllowed(request)) {
      return sendJson(response, 421, { error: "host_not_allowed" });
    }

    if (request.method === "GET" && (url.pathname === "/.well-known/oauth-protected-resource" || url.pathname === "/.well-known/oauth-protected-resource/mcp")) {
      return sendJson(response, 200, {
        resource: "https://" + PUBLIC_HOST + "/mcp",
        authorization_servers: [SUPABASE_URL + "/auth/v1"],
        scopes_supported: ["openid", "email", "offline_access"],
        bearer_methods_supported: ["header"],
        resource_documentation: "https://" + PUBLIC_HOST + "/"
      });
    }

    if (request.method === "GET" && url.pathname === "/") {
      return sendJson(response, 200, { service: "friday-live-inspection", status: "ok", authentication: "Supabase OAuth 2.1" });
    }

    if (request.method === "GET" && url.pathname === "/oauth/consent") {
      const template = await readFile(new URL("./oauth-consent.html", import.meta.url), "utf8");
      const html = template
        .replace("__SUPABASE_URL__", JSON.stringify(SUPABASE_URL))
        .replace("__SUPABASE_PUBLISHABLE_KEY__", JSON.stringify(SUPABASE_PUBLISHABLE_KEY));
      response.writeHead(200, { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff" });
      response.end(html);
      return;
    }

    if (request.method === "GET" && url.pathname === "/admin/pairing") {
      const template = await readFile(new URL("./admin-pairing.html", import.meta.url), "utf8");
      const html = template
        .replace("__SUPABASE_URL__", JSON.stringify(SUPABASE_URL))
        .replace("__SUPABASE_PUBLISHABLE_KEY__", JSON.stringify(SUPABASE_PUBLISHABLE_KEY));
      response.writeHead(200, { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff" });
      response.end(html);
      return;
    }

    if (request.method === "GET" && url.pathname === "/owner/status") {
      if (!await adminOnly(request, response)) return;
      return sendJson(response, 200, { owner: true });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return sendJson(response, 200, { service: "friday-live-inspection", status: "ok" });
    }

    if (request.method === "POST" && url.pathname === "/admin/pairing-code") {
      if (rateLimited(request, "pairing", 4, 10 * 60_000)) return sendJson(response, 429, { error: "rate_limited" });
      if (!await adminOnly(request, response)) return;
      const code = randomBytes(18).toString("base64url");
      state.pairing = { code, expiresAt: Date.now() + 10 * 60_000, consumed: false };
      await persistState();
      return sendJson(response, 200, { pairing_code: code, expires_at_epoch_ms: state.pairing.expiresAt });
    }

    if (request.method === "POST" && url.pathname === "/device/enroll") {
      if (rateLimited(request, "enroll", 6, 10 * 60_000)) return sendJson(response, 429, { error: "rate_limited" });
      const body = await readJson(request);
      const deviceId = String(body.deviceId || "");
      const publicKey = String(body.publicKeyDerBase64 || "");
      if (!/^[0-9a-f-]{36}$/i.test(deviceId) || publicKey.length > 4096) {
        return sendJson(response, 400, { error: "invalid_device_identity" });
      }
      const existing = state.devices[deviceId];
      if (existing && !existing.revoked && constantTimeEqual(existing.publicKeyDerBase64, publicKey)) {
        return sendJson(response, 200, { device_id: deviceId, enrolled: true });
      }
      try {
        const { createPublicKey } = await import("node:crypto");
        const parsed = createPublicKey({ key: Buffer.from(publicKey, "base64"), format: "der", type: "spki" });
        if (parsed.asymmetricKeyType !== "ec" ||
            parsed.asymmetricKeyDetails?.namedCurve !== "prime256v1") throw new Error("wrong_key");
      } catch {
        return sendJson(response, 400, { error: "invalid_device_public_key" });
      }
      const pairing = state.pairing;
      if (!pairing || pairing.consumed || pairing.expiresAt < Date.now() ||
          !constantTimeEqual(String(body.pairingCode || ""), pairing.code)) {
        return sendJson(response, 403, { error: "pairing_code_invalid_or_expired" });
      }
      for (const [otherId, other] of Object.entries(state.devices)) {
        if (!other.revoked) {
          other.revoked = true;
          other.revokedAt = Date.now();
          const old = connectedDevices.get(otherId);
          if (old) old.socket.close(4001, "replaced_by_new_pairing");
          connectedDevices.delete(otherId);
          rejectPendingSnapshots(otherId, "Friday device was replaced by a new pairing.");
        }
      }
      state.devices[deviceId] = { publicKeyDerBase64: publicKey, enrolledAt: Date.now(), revoked: false };
      pairing.consumed = true;
      await persistState();
      audit("device_enrolled", deviceId);
      return sendJson(response, 201, { device_id: deviceId, enrolled: true });
    }
    if (request.method === "POST" && url.pathname === "/device/revoke") {
      if (rateLimited(request, "device-revoke", 10, 60_000)) return sendJson(response, 429, { error: "rate_limited" });
      const body = await readJson(request);
      const deviceId = String(body.deviceId || "");
      const timestamp = Number(body.timestamp);
      const registration = state.devices[deviceId];
      if (!registration || registration.revoked || !Number.isSafeInteger(timestamp) ||
          Math.abs(Date.now() - timestamp) > DEVICE_AUTH_WINDOW_MS) {
        return sendJson(response, 403, { error: "device_revoke_not_authorized" });
      }
      const signed = "friday-inspection-revoke-v1\n" + deviceId + "\n" + timestamp;
      if (!verifyDeviceProof(registration.publicKeyDerBase64, signed, String(body.signature || ""))) {
        return sendJson(response, 403, { error: "device_revoke_proof_invalid" });
      }
      registration.revoked = true;
      registration.revokedAt = Date.now();
      const connection = connectedDevices.get(deviceId);
      if (connection) {
        connection.socket.send(JSON.stringify({ type: "revoked" }));
        connection.socket.close(4001, "revoked");
        connectedDevices.delete(deviceId);
      }
      rejectPendingSnapshots(deviceId, "Friday inspection access was revoked.");
      await persistState();
      audit("device_revoked", deviceId);
      return sendJson(response, 200, { device_id: deviceId, revoked: true });
    }
    if (request.method === "POST" && url.pathname === "/admin/revoke") {
      if (rateLimited(request, "admin-revoke", 10, 60_000)) return sendJson(response, 429, { error: "rate_limited" });
      if (!await adminOnly(request, response)) return;
      const body = await readJson(request);
      const deviceId = String(body.deviceId || "");
      if (!state.devices[deviceId]) return sendJson(response, 404, { error: "device_not_found" });
      state.devices[deviceId].revoked = true;
      state.devices[deviceId].revokedAt = Date.now();
      const connection = connectedDevices.get(deviceId);
      if (connection) {
        connection.socket.close(4001, "revoked");
        connectedDevices.delete(deviceId);
      }
      await persistState();
      return sendJson(response, 200, { device_id: deviceId, revoked: true });
    }

    if (request.method === "POST" && url.pathname === "/mcp") {
      if (rateLimited(request, "mcp", 60, 60_000)) return sendJson(response, 429, { error: "rate_limited" });
      const owner = await ownerOnly(request, response);
      if (!owner) return;
      const body = await readJson(request);
      audit("mcp_request");
      const mcp = createMcpServer();
      const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
      await mcp.connect(transport);
      response.on("close", () => { void transport.close(); void mcp.close(); });
      return await transport.handleRequest(request, response, body);
    }

    if (request.method === "GET" && url.pathname === "/mcp") {
      return sendJson(response, 405, { error: "method_not_allowed" });
    }
    return sendJson(response, 404, { error: "not_found" });
  } catch (error) {
    const status = error instanceof SyntaxError ? 400 :
      error?.message === "request_too_large" ? 413 : 500;
    return sendJson(response, status, { error: status === 500 ? "internal_error" : "invalid_request" });
  }
});

const websocketServer = new WebSocketServer({ noServer: true, maxPayload: 128 * 1024 });
httpServer.on("upgrade", (request, socket, head) => {
  if (rateLimited(request, "device-ws", 20, 60_000) || !hostAllowed(request) || new URL(request.url || "/", "https://" + (request.headers.host || "localhost")).pathname !== "/device") {
    socket.destroy();
    return;
  }
  websocketServer.handleUpgrade(request, socket, head, ws => websocketServer.emit("connection", ws, request));
});

// Heartbeat: ping every authenticated device socket; a socket that missed the
// previous pong is terminated so a half-open phone connection cannot linger as
// a stale "connected" session. The close handler rejects its pending requests.
const DEVICE_HEARTBEAT_MS = 30_000;
const heartbeatTimer = setInterval(() => {
  for (const [deviceId, connection] of connectedDevices) {
    if (connection.alive === false) {
      audit("device_heartbeat_timeout", deviceId);
      connection.socket.terminate();
      continue;
    }
    connection.alive = false;
    try { connection.socket.ping(); } catch { connection.socket.terminate(); }
  }
}, DEVICE_HEARTBEAT_MS);
heartbeatTimer.unref();

websocketServer.on("connection", socket => {
  const nonce = randomBytes(32).toString("base64url");
  socket.send(JSON.stringify({ type: "challenge", nonce, serverTime: Date.now() }));
  let authenticatedDeviceId = null;
  const authTimer = setTimeout(() => socket.close(4003, "authentication_timeout"), 15_000);

  socket.on("pong", () => {
    const connection = authenticatedDeviceId ? connectedDevices.get(authenticatedDeviceId) : null;
    if (connection?.socket === socket) {
      connection.alive = true;
      connection.lastSeenAt = Date.now();
    }
  });

  socket.on("message", async raw => {
    let message;
    try { message = JSON.parse(raw.toString("utf8")); } catch { socket.close(4002, "invalid_message"); return; }

    if (!authenticatedDeviceId) {
      if (message.type !== "authenticate") { socket.close(4003, "authentication_required"); return; }
      const deviceId = String(message.deviceId || "");
      const timestamp = Number(message.timestamp);
      const registration = state.devices[deviceId];
      if (!registration || registration.revoked || !Number.isSafeInteger(timestamp) ||
          Math.abs(Date.now() - timestamp) > DEVICE_AUTH_WINDOW_MS) {
        socket.close(4003, "device_not_authorized");
        return;
      }
      const signed = "friday-inspection-v1\n" + nonce + "\n" + deviceId + "\n" + timestamp;
      if (!verifyDeviceProof(registration.publicKeyDerBase64, signed, String(message.signature || ""))) {
        socket.close(4003, "device_proof_invalid");
        return;
      }
      clearTimeout(authTimer);
      authenticatedDeviceId = deviceId;
      const old = connectedDevices.get(deviceId);
      if (old) {
        old.socket.close(4004, "replaced_by_new_session");
        for (const [requestId, pending] of pendingSnapshots) {
          if (pending.deviceId === deviceId) {
            pendingSnapshots.delete(requestId);
            pending.reject(new Error("Friday inspection session was replaced."));
          }
        }
      }
      connectedDevices.set(deviceId, {
        socket, alive: true, lastSeenAt: Date.now(),
        latestSnapshot: null, latestCapabilityManifest: null,
        capabilityManifestSourceRevision: null, capabilityManifestReceivedAt: null,
        lastSnapshotRequestedAtEpochMs: null, lastSnapshotErrorCode: null
      });
      rejectPendingTaskProposals(deviceId, "Friday inspection session was replaced.");
      rejectPendingTaskStatuses(deviceId, "Friday inspection session was replaced.");
      rejectPendingEngineeringCommands(deviceId, "Friday live-control session was replaced.");
      audit("device_connected", deviceId);
      socket.send(JSON.stringify({ type: "authenticated", deviceId }));
      return;
    }

    const connection = connectedDevices.get(authenticatedDeviceId);
    if (!connection || connection.socket !== socket) return;
    connection.lastSeenAt = Date.now();
    connection.alive = true;

    if (message.type === "revoke") {
      const registration = state.devices[authenticatedDeviceId];
      if (registration) {
        registration.revoked = true;
        registration.revokedAt = Date.now();
        await persistState();
      }
      socket.send(JSON.stringify({ type: "revoked" }));
      socket.close(4001, "revoked");
      connectedDevices.delete(authenticatedDeviceId);
      rejectPendingSnapshots(authenticatedDeviceId, "Friday inspection access was revoked.");
      rejectPendingTaskProposals(authenticatedDeviceId, "Friday inspection access was revoked.");
      rejectPendingTaskStatuses(authenticatedDeviceId, "Friday inspection access was revoked.");
      rejectPendingEngineeringCommands(authenticatedDeviceId, "Friday live-control access was revoked.");
      audit("device_revoked", authenticatedDeviceId);
      return;
    }

    if (message.type === "capability_manifest") {
      try {
        const envelope = validateCapabilityManifestEnvelope(message);
        connection.latestCapabilityManifest = envelope.manifest;
        connection.capabilityManifestSourceRevision = envelope.source_revision;
        connection.capabilityManifestReceivedAt = Date.now();
        audit("capability_manifest_received", authenticatedDeviceId);
        socket.send(JSON.stringify({ type: "capability_manifest_ack", schema_version: envelope.manifest.schema_version }));
        // Capture one initial allowlisted snapshot as soon as the device has
        // proved its source revision. This makes status useful without a
        // separate manual inspection call.
        void requestSnapshot(authenticatedDeviceId).catch(() => {});
      } catch {
        connection.latestCapabilityManifest = null;
        connection.capabilityManifestSourceRevision = null;
        connection.capabilityManifestReceivedAt = null;
        audit("capability_manifest_rejected", authenticatedDeviceId);
        socket.send(JSON.stringify({ type: "capability_manifest_rejected" }));
      }
      return;
    }

    if (message.type === "task_status_result" && typeof message.requestId === "string") {
      const pending = pendingTaskStatuses.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      pendingTaskStatuses.delete(message.requestId);
      if (message.task_id !== pending.taskId || typeof message.found !== "boolean") {
        pending.reject(new Error("Friday returned an invalid task status response."));
      } else if (!message.found) {
        pending.resolve({ found: false, task_id: pending.taskId });
      } else {
        const status = String(message.status || "");
        if (!["WAITING_APPROVAL", "PENDING", "RUNNING", "COMPLETED", "FAILED", "CANCELLED"].includes(status) ||
            typeof message.requires_approval !== "boolean" ||
            !Number.isSafeInteger(message.created_at_epoch_ms) || message.executed !== false) {
          pending.reject(new Error("Friday returned invalid task status evidence."));
        } else {
          pending.resolve({
            found: true,
            task_id: pending.taskId,
            source: "chatgpt-cloud",
            capability: "review_external_agent_proposal",
            status,
            requires_approval: message.requires_approval,
            created_at_epoch_ms: message.created_at_epoch_ms,
            completed_at_epoch_ms: Number.isSafeInteger(message.completed_at_epoch_ms)
              ? message.completed_at_epoch_ms : null,
            decision: ["accepted_for_consideration", "declined"].includes(String(message.decision || ""))
              ? String(message.decision) : null,
            executed: message.executed === false
          });
        }
      }
      return;
    }

    if (message.type === "task_proposal_result" && typeof message.requestId === "string") {
      const pending = pendingTaskProposals.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      pendingTaskProposals.delete(message.requestId);
      const accepted = message.accepted === true;
      const taskIdMatches = message.task_id === pending.taskId;
      const status = String(message.status || "");
      const validStatus = ["WAITING_APPROVAL", "PENDING", "RUNNING", "COMPLETED", "FAILED", "CANCELLED"].includes(status);
      const errorCode = String(message.error_code || "");
      if ((accepted && (!taskIdMatches || !validStatus)) ||
          (!accepted && !/^[a-z0-9_]{1,64}$/.test(errorCode))) {
        pending.reject(new Error("Friday returned an invalid task proposal acknowledgement."));
      } else {
        pending.resolve(accepted
          ? { accepted: true, task_id: pending.taskId, status }
          : { accepted: false, error_code: errorCode });
      }
      return;
    }


    if (message.type === "engineering_command_result" && typeof message.requestId === "string") {
      const pending = pendingEngineeringCommands.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      pendingEngineeringCommands.delete(message.requestId);
      if (message.accepted === false) {
        const errorCode = String(message.error_code || "");
        if (!/^[a-z0-9_]{1,64}$/.test(errorCode)) {
          pending.reject(new Error("Friday returned an invalid engineering command rejection."));
        } else {
          pending.resolve({ status: "rejected", command_id: pending.commandId, error_code: errorCode });
        }
        return;
      }
      const result = message.result;
      if (result?.status === "pending" &&
          result.command_id === pending.commandId &&
          result.identity_sha256 === pending.identitySha256) {
        pending.resolve({ status: "PENDING", command_id: pending.commandId });
        return;
      }
      try {
        pending.resolve(validateEngineeringCommandResult(result, pending));
      } catch (error) {
        pending.reject(error);
      }
      return;
    }

    if (message.type === "engineering_command_status_result" && typeof message.requestId === "string") {
      const pending = pendingEngineeringStatuses.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      pendingEngineeringStatuses.delete(message.requestId);
      if (message.command_id !== pending.commandId || typeof message.found !== "boolean") {
        pending.reject(new Error("Friday returned invalid engineering command status evidence."));
      } else if (!message.found) {
        pending.resolve({ found: false, status: String(message.status || "PENDING") });
      } else {
        try {
          const identitySha256 = knownEngineeringCommands.get(pending.commandId) || null;
          const result = validateEngineeringCommandResult(message.result, {
            commandId: pending.commandId,
            identitySha256
          });
          pending.resolve({ found: true, result });
        } catch (error) {
          pending.reject(error);
        }
      }
      return;
    }

    if (message.type === "snapshot_error" && typeof message.requestId === "string") {
      const pending = pendingSnapshots.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      pendingSnapshots.delete(message.requestId);
      const errorCode = typeof message.error_code === "string" && /^[a-z0-9_]{1,64}$/.test(message.error_code)
        ? message.error_code : "snapshot_capture_failed";
      connection.lastSnapshotErrorCode = errorCode;
      audit("snapshot_capture_failed", authenticatedDeviceId);
      pending.reject(new Error("Friday snapshot capture failed: " + errorCode + "."));
      return;
    }

    if (message.type === "snapshot" && typeof message.requestId === "string") {
      const pending = pendingSnapshots.get(message.requestId);
      if (!pending || pending.deviceId !== authenticatedDeviceId) return;
      try {
        const snapshot = validateInspectionSnapshot(message.snapshot);
        connection.latestSnapshot = snapshot;
        connection.lastSnapshotErrorCode = null;
        audit("snapshot_received", authenticatedDeviceId);
        pendingSnapshots.delete(message.requestId);
        pending.resolve(snapshot);
      } catch {
        pendingSnapshots.delete(message.requestId);
        connection.lastSnapshotErrorCode = "snapshot_invalid_or_stale";
        pending.reject(new Error("Friday returned invalid or stale inspection evidence."));
      }
    }
  });

  socket.on("close", () => {
    clearTimeout(authTimer);
    if (authenticatedDeviceId) {
      const current = connectedDevices.get(authenticatedDeviceId);
      const ownedSession = current?.socket === socket;
      if (ownedSession) {
        connectedDevices.delete(authenticatedDeviceId);
        rejectPendingSnapshots(authenticatedDeviceId, "Friday inspection session disconnected.");
        rejectPendingTaskProposals(authenticatedDeviceId, "Friday inspection session disconnected.");
        rejectPendingTaskStatuses(authenticatedDeviceId, "Friday inspection session disconnected.");
        rejectPendingEngineeringCommands(authenticatedDeviceId, "Friday live-control session disconnected.");
        audit("device_disconnected", authenticatedDeviceId);
      }
    }
  });
});

httpServer.listen(PORT, "0.0.0.0", () => {
  console.log("Friday Live Control v2 listening on port " + PORT);
});
