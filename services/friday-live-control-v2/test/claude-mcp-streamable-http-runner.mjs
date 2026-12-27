import { createServer } from "node:http";
import { once } from "node:events";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
process.env.NODE_ENV ??= "test";
const ownsStateDirectory = !process.env.FRIDAY_STATE_PATH;
const stateDirectory = ownsStateDirectory ? await mkdtemp(join(tmpdir(), "friday-mcp-runner-")) : null;
if (stateDirectory) process.env.FRIDAY_STATE_PATH = join(stateDirectory, "state.json");
const { createMcpServer } = await import("../src/server.js");

async function readBody(request) {
  const chunks = [];
  for await (const chunk of request) chunks.push(chunk);
  const raw = Buffer.concat(chunks).toString("utf8");
  return raw ? JSON.parse(raw) : undefined;
}

async function readRpcResponse(response) {
  const raw = await response.text();
  if (!raw) return null;
  if ((response.headers.get("content-type") || "").includes("text/event-stream")) {
    const dataLine = raw.split("\n").find(line => line.startsWith("data: "));
    if (!dataLine) throw new Error("MCP event stream omitted its data frame");
    return JSON.parse(dataLine.slice(6));
  }
  return JSON.parse(raw);
}

const server = createServer(async (request, response) => {
  let mcp;
  let transport;
  try {
    const body = await readBody(request);
    // Production uses a stateless MCP server/transport for each HTTP POST.
    const path = new URL(request.url, "http://127.0.0.1").pathname;
    mcp = createMcpServer({ actor: path === "/claude/mcp" ? "CLAUDE" : "CHATGPT" });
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
  const endpoint = `http://127.0.0.1:${server.address().port}/claude/mcp`;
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
        protocolVersion: "2025-06-18",
        capabilities: {},
        clientInfo: { name: "friday-claude-mcp-test", version: "1.0.0" }
      }
    })
  });
  const initialized = await readRpcResponse(initializeResponse);
  const protocolVersion = initialized.result.protocolVersion;

  const notificationResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({ jsonrpc: "2.0", method: "notifications/initialized", params: {} })
  });
  await notificationResponse.text();

  const toolsResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({ jsonrpc: "2.0", id: 2, method: "tools/list", params: {} })
  });
  const toolsPayload = await readRpcResponse(toolsResponse);
  const chatgptEndpoint = `http://127.0.0.1:${server.address().port}/mcp`;
  const chatgptInitializeResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers,
    body: JSON.stringify({
      jsonrpc: "2.0",
      id: 3,
      method: "initialize",
      params: {
        protocolVersion: "2025-06-18",
        capabilities: {},
        clientInfo: { name: "friday-chatgpt-mcp-test", version: "1.0.0" }
      }
    })
  });
  const chatgptInitialized = await readRpcResponse(chatgptInitializeResponse);
  const chatgptProtocolVersion = chatgptInitialized.result.protocolVersion;
  const chatgptNotificationResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": chatgptProtocolVersion },
    body: JSON.stringify({ jsonrpc: "2.0", method: "notifications/initialized", params: {} })
  });
  await chatgptNotificationResponse.text();
  const chatgptToolsResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": chatgptProtocolVersion },
    body: JSON.stringify({ jsonrpc: "2.0", id: 4, method: "tools/list", params: {} })
  });
  const chatgptToolsPayload = await readRpcResponse(chatgptToolsResponse);

  console.log(JSON.stringify({
    initializeStatus: initializeResponse.status,
    initializedNotificationStatus: notificationResponse.status,
    toolsListStatus: toolsResponse.status,
    toolNames: toolsPayload.result.tools.map(tool => tool.name),
    chatgptInitializeStatus: chatgptInitializeResponse.status,
    chatgptInitializedNotificationStatus: chatgptNotificationResponse.status,
    chatgptToolsListStatus: chatgptToolsResponse.status,
    chatgptToolNames: chatgptToolsPayload.result.tools.map(tool => tool.name)
  }));
  if (initializeResponse.status !== 200 || ![200, 202, 204].includes(notificationResponse.status) ||
      toolsResponse.status !== 200 || !Array.isArray(toolsPayload?.result?.tools) ||
      chatgptInitializeResponse.status !== 200 ||
      ![200, 202, 204].includes(chatgptNotificationResponse.status) ||
      chatgptToolsResponse.status !== 200 || !Array.isArray(chatgptToolsPayload?.result?.tools)) {
    process.exitCode = 1;
  }
} catch (error) {
  console.error(error?.stack || error);
  process.exitCode = 1;
} finally {
  server.closeAllConnections();
  await new Promise(resolve => server.close(resolve));
  if (stateDirectory) await rm(stateDirectory, { recursive: true, force: true });
}
process.exit(process.exitCode || 0);
