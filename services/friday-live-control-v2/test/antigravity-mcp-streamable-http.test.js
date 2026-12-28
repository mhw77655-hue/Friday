import test from "node:test";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { createServer as createNetServer } from "node:net";
import { once } from "node:events";
import { fileURLToPath } from "node:url";

async function reserveLocalPort() {
  const probe = createNetServer();
  probe.listen(0, "127.0.0.1");
  await once(probe, "listening");
  const port = probe.address().port;
  await new Promise(resolve => probe.close(resolve));
  return port;
}

test("Antigravity MCP route is independently protected and publishes matching OAuth resource metadata", async () => {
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
      FRIDAY_STATE_PATH: `/tmp/friday-antigravity-mcp-auth-route-${process.pid}.json`,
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

    const initialize = await fetch(`${endpoint}/antigravity/mcp`, {
      method: "POST",
      headers: { "content-type": "application/json", accept: "application/json, text/event-stream" },
      body: JSON.stringify({
        jsonrpc: "2.0",
        id: 1,
        method: "initialize",
        params: {
          protocolVersion: "2025-06-18",
          capabilities: {},
          clientInfo: { name: "antigravity-unauthenticated-route-test", version: "1.0.0" }
        }
      })
    });
    assert.equal(initialize.status, 401);
    const challenge = initialize.headers.get("www-authenticate") || "";
    assert.ok(
      challenge.includes(`resource_metadata="https://${host}/.well-known/oauth-protected-resource/antigravity/mcp"`),
      `missing Antigravity resource metadata challenge: ${challenge}`
    );

    const metadataResponse = await fetch(
      `${endpoint}/.well-known/oauth-protected-resource/antigravity/mcp`
    );
    assert.equal(metadataResponse.status, 200);
    const metadata = await metadataResponse.json();
    assert.equal(metadata.resource, `https://${host}/antigravity/mcp`);
    assert.deepEqual(metadata.authorization_servers, ["https://auth.example.test/auth/v1"]);
    assert.deepEqual(metadata.bearer_methods_supported, ["header"]);

    const getStatus = await fetch(`${endpoint}/antigravity/mcp`);
    assert.equal(getStatus.status, 405);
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
