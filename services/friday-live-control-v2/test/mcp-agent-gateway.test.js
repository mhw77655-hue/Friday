import test from "node:test";
import assert from "node:assert/strict";
import {
  MCP_AGENT_ENDPOINTS,
  recordMcpDiagnostic,
  getMcpDiagnostics,
  createMcpServer
} from "../src/server.js";

test("Claude, Gemini and Antigravity use distinct audience-bound MCP resources", () => {
  assert.deepEqual(MCP_AGENT_ENDPOINTS["/claude/mcp"], {
    actor: "CLAUDE",
    resourceMetadataPath: "/.well-known/oauth-protected-resource/claude/mcp",
    rateLabel: "claude-mcp"
  });
  assert.deepEqual(MCP_AGENT_ENDPOINTS["/gemini/mcp"], {
    actor: "GEMINI",
    resourceMetadataPath: "/.well-known/oauth-protected-resource/gemini/mcp",
    rateLabel: "gemini-mcp"
  });
  assert.deepEqual(MCP_AGENT_ENDPOINTS["/antigravity/mcp"], {
    actor: "ANTIGRAVITY",
    resourceMetadataPath: "/.well-known/oauth-protected-resource/antigravity/mcp",
    rateLabel: "antigravity-mcp"
  });
});

test("MCP diagnostics retain safe actor and protocol metadata without request content", () => {
  recordMcpDiagnostic({
    actor: "ANTIGRAVITY",
    endpoint: "/antigravity/mcp",
    stage: "rpc",
    http_method: "POST",
    rpc_method: "tools/call",
    protocol_version: "2025-03-26",
    request_id_present: true,
    request_is_batch: false,
    status: 400,
    code: "invalid_request",
    request_body: "must never be retained",
    token: "must never be retained"
  });
  const diagnostics = getMcpDiagnostics(1);
  const event = diagnostics.recent_events[0];
  assert.equal(event.actor, "ANTIGRAVITY");
  assert.equal(event.endpoint, "/antigravity/mcp");
  assert.equal(event.rpc_method, "tools/call");
  assert.equal(event.protocol_version, "2025-03-26");
  assert.equal(event.request_is_batch, false);
  assert.equal(event.status, 400);
  assert.equal("request_body" in event, false);
  assert.equal("token" in event, false);
});

test("only supported MCP agent identities can construct a server", () => {
  for (const actor of ["CHATGPT", "CLAUDE", "GEMINI", "ANTIGRAVITY"]) {
    assert.doesNotThrow(() => createMcpServer({ actor }));
  }
  assert.throws(() => createMcpServer({ actor: "UNKNOWN" }), /mcp_agent_actor_invalid/);
});
