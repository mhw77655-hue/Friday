import test from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import { once } from "node:events";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";

// Import the real production factory without opening its production listener.
// Restore process environment immediately so sibling tests and child services
// do not inherit the test-only startup mode or state path.
const previousNodeEnv = process.env.NODE_ENV;
const previousStatePath = process.env.FRIDAY_STATE_PATH;
process.env.NODE_ENV = "test";
process.env.FRIDAY_STATE_PATH = `/tmp/friday-claude-mcp-layer-test-state-${process.pid}.json`;
const { createMcpServer } = await import("../src/server.js");
if (previousNodeEnv === undefined) delete process.env.NODE_ENV;
else process.env.NODE_ENV = previousNodeEnv;
if (previousStatePath === undefined) delete process.env.FRIDAY_STATE_PATH;
else process.env.FRIDAY_STATE_PATH = previousStatePath;

async function readBody(request) {
  const chunks = [];
  for await (const chunk of request) chunks.push(chunk);
  const raw = Buffer.concat(chunks).toString("utf8");
  return raw ? JSON.parse(raw) : undefined;
}

async function readRpcResponse(response) {
  const raw = await response.text();
  if (!raw) return null;
  const contentType = response.headers.get("content-type") || "";
  if (contentType.includes("text/event-stream")) {
    const dataLine = raw.split("\n").find(line => line.startsWith("data: "));
    assert.ok(dataLine, "MCP event stream must contain a data frame");
    return JSON.parse(dataLine.slice(6));
  }
  return JSON.parse(raw);
}

test("real CLAUDE MCP server initializes and lists tools over Streamable HTTP", async () => {
  const server = createServer(async (request, response) => {
    let mcp;
    let transport;
    try {
      const body = await readBody(request);
      // Match production's stateless handler: each HTTP POST gets a fresh
      // CLAUDE server and Streamable HTTP transport.
      mcp = createMcpServer({ actor: "CLAUDE" });
      transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
      await mcp.connect(transport);
      response.on("close", () => {
        void transport.close();
        void mcp.close();
      });
      await transport.handleRequest(request, response, body);
    } catch (error) {
      if (!response.headersSent) response.writeHead(500, { "content-type": "text/plain; charset=utf-8" });
      response.end(String(error?.stack || error));
    }
  });

  try {
    server.listen(0, "127.0.0.1");
    await once(server, "listening");
    const address = server.address();
    const endpoint = `http://127.0.0.1:${address.port}/mcp`;
    const headers = {
      "content-type": "application/json",
      "accept": "application/json, text/event-stream"
    };

    const initializeResponse = await fetch(endpoint, {
      method: "POST",
      headers,
      body: JSON.stringify({
        jsonrpc: "2.0",
        id: 1,
        method: "initialize",
        params: {
          protocolVersion: "2025-03-26",
          capabilities: {},
          clientInfo: { name: "friday-claude-mcp-test", version: "1.0.0" }
        }
      })
    });
    assert.equal(initializeResponse.status, 200);
    const initialized = await readRpcResponse(initializeResponse);
    assert.equal(initialized.result.serverInfo.name, "friday-claude-companion");

    const protocolVersion = initialized.result.protocolVersion;
    const notificationResponse = await fetch(endpoint, {
      method: "POST",
      headers: { ...headers, "mcp-protocol-version": protocolVersion },
      body: JSON.stringify({
        jsonrpc: "2.0",
        method: "notifications/initialized"
      })
    });
    const notificationBody = await notificationResponse.text();
    assert.ok([200, 202, 204].includes(notificationResponse.status),
      `notifications/initialized returned HTTP ${notificationResponse.status}: ${notificationBody}`);

    const toolsResponse = await fetch(endpoint, {
      method: "POST",
      headers: { ...headers, "mcp-protocol-version": protocolVersion },
      body: JSON.stringify({
        jsonrpc: "2.0",
        id: 2,
        method: "tools/list",
        params: {}
      })
    });
    assert.equal(toolsResponse.status, 200);
    const toolsPayload = await readRpcResponse(toolsResponse);
    const names = toolsPayload.result.tools.map(tool => tool.name);
    assert.deepEqual(names, [
      "friday_live_status",
      "friday_capabilities",
      "friday_engineering_capabilities",
      "friday_device_intelligence_scan",
      "friday_engineering_command",
      "friday_engineering_command_status",
      "friday_inspection_snapshot"
    ]);
  } finally {
    await new Promise(resolve => server.close(resolve));
  }
});
