import test from "node:test";
import assert from "node:assert/strict";
import { spawn, spawnSync } from "node:child_process";
import { createServer as createNetServer } from "node:net";
import { request as httpRequest } from "node:http";
import { once } from "node:events";
import { fileURLToPath } from "node:url";

test("real CLAUDE MCP server initializes and lists tools over Streamable HTTP", () => {
  // Run the integration harness in a child process so its test-only NODE_ENV
  // cannot leak into sibling tests or services they spawn.
  const runner = fileURLToPath(new URL("./claude-mcp-streamable-http-runner.mjs", import.meta.url));
  const result = spawnSync(process.execPath, [runner], {
    encoding: "utf8",
    timeout: 20_000,
    env: {
      ...process.env,
      FRIDAY_MCP_TEST_NO_LISTEN: "1",
      FRIDAY_STATE_PATH: `/tmp/friday-claude-mcp-layer-test-state-${process.pid}.json`
    }
  });
  assert.equal(result.status, 0, result.stderr || result.stdout || "MCP integration runner failed");
  const output = JSON.parse(result.stdout.trim().split("\n").at(-1));
  assert.equal(output.initializeStatus, 200);
  assert.ok([200, 202, 204].includes(output.initializedNotificationStatus));
  assert.equal(output.toolsListStatus, 200);
  assert.deepEqual(output.toolNames, [
    "friday_live_status",
    "friday_capabilities",
    "friday_engineering_capabilities",
    "friday_tool_search",
    "friday_engineering_batch",
    "friday_tablet_control",
    "friday_device_intelligence_scan",
    "friday_engineering_command",
    "friday_engineering_command_status",
    "friday_inspection_snapshot",
    "friday_connection_diagnostics"
  ]);
  assert.equal(output.chatgptInitializeStatus, 200);
  assert.ok([200, 202, 204].includes(output.chatgptInitializedNotificationStatus));
  assert.equal(output.chatgptToolsListStatus, 200);
  for (const sharedTool of [
    "friday_live_status",
    "friday_capabilities",
    "friday_engineering_capabilities",
    "friday_tool_search",
    "friday_engineering_batch",
    "friday_tablet_control",
    "friday_device_intelligence_scan",
    "friday_engineering_command",
    "friday_engineering_command_status",
    "friday_inspection_snapshot",
    "friday_connection_diagnostics"
  ]) {
    assert.ok(output.chatgptToolNames.includes(sharedTool), `ChatGPT MCP is missing ${sharedTool}`);
  }
});


async function reserveLocalPort() {
  const probe = createNetServer();
  probe.listen(0, "127.0.0.1");
  await once(probe, "listening");
  const port = probe.address().port;
  await new Promise(resolve => probe.close(resolve));
  return port;
}

test("production Claude MCP route challenges unauthenticated initialize and serves matching resource metadata", async () => {
  const port = await reserveLocalPort();
  const host = `127.0.0.1:${port}`;
  const endpoint = `http://127.0.0.1:${port}`;
  const serverPath = fileURLToPath(new URL("../src/server.js", import.meta.url));
  const child = spawn(process.execPath, [serverPath], {
    env: {
      ...process.env,
      NODE_ENV: "test",
      PORT: String(port),
      PUBLIC_HOST: host,
      SUPABASE_URL: "https://auth.example.test",
      SUPABASE_PUBLISHABLE_KEY: "",
      FRIDAY_OWNER_EMAIL: "owner@example.test",
      FRIDAY_STATE_PATH: `/tmp/friday-claude-mcp-auth-route-${process.pid}.json`,
      FRIDAY_MCP_TEST_NO_LISTEN: "0"
    },
    stdio: ["ignore", "ignore", "pipe"]
  });
  let stderr = "";
  child.stderr.setEncoding("utf8");
  child.stderr.on("data", chunk => { stderr += chunk; });
  try {
    let healthy = false;
    for (let attempt = 0; attempt < 60; attempt++) {
      if (child.exitCode !== null) throw new Error(`MCP server exited early: ${stderr}`);
      try {
        const response = await fetch(`${endpoint}/health`);
        if (response.ok) { healthy = true; break; }
      } catch {}
      await new Promise(resolve => setTimeout(resolve, 100));
    }
    assert.equal(healthy, true, `MCP server did not become healthy: ${stderr}`);

    const initializeResponse = await fetch(`${endpoint}/claude/mcp`, {
      method: "POST",
      headers: { "content-type": "application/json", accept: "application/json, text/event-stream" },
      body: JSON.stringify({
        jsonrpc: "2.0",
        id: 1,
        method: "initialize",
        params: {
          protocolVersion: "2025-06-18",
          capabilities: {},
          clientInfo: { name: "friday-unauthenticated-route-test", version: "1.0.0" }
        }
      })
    });
    assert.equal(initializeResponse.status, 401);
    const challenge = initializeResponse.headers.get("www-authenticate") || "";
    assert.ok(
      challenge.includes(`resource_metadata="https://${host}/.well-known/oauth-protected-resource/claude/mcp"`),
      `missing Claude resource metadata challenge: ${challenge}`
    );

    const metadataResponse = await fetch(
      `${endpoint}/.well-known/oauth-protected-resource/claude/mcp`
    );
    assert.equal(metadataResponse.status, 200);
    const metadata = await metadataResponse.json();
    assert.equal(metadata.resource, `https://${host}/claude/mcp`);
    assert.deepEqual(metadata.authorization_servers, ["https://auth.example.test/auth/v1"]);

    const wrongHostStatus = await new Promise((resolve, reject) => {
      const request = httpRequest({
        hostname: "127.0.0.1",
        port,
        path: "/",
        method: "GET",
        headers: { host: "wrong-host.example.test" }
      }, response => {
        response.resume();
        response.once("end", () => resolve(response.statusCode));
      });
      request.once("error", reject);
      request.end();
    });
    assert.equal(wrongHostStatus, 421);
  } finally {
    if (child.exitCode === null) {
      child.kill("SIGTERM");
      await Promise.race([
        once(child, "exit"),
        new Promise(resolve => setTimeout(resolve, 1_000))
      ]);
    }
  }
});
