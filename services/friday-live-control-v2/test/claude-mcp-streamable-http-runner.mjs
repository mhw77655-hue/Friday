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
const {
  createMcpServer, recordMcpDiagnostic, getMcpDiagnostics, MCP_AGENT_ENDPOINTS
} = await import("../src/server.js");
recordMcpDiagnostic({
  actor: "ANTIGRAVITY",
  endpoint: "/antigravity/mcp",
  stage: "rpc",
  rpc_method: "notifications/cancelled",
  protocol_version: "2025-06-18",
  request_id_present: false,
  request_is_batch: false,
  status: 400
});
const diagnosticProbe = getMcpDiagnostics(1).recent_events[0];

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

async function inspectAgent(endpoint, clientName, idStart, headers) {
  const initializeResponse = await fetch(endpoint, {
    method: "POST",
    headers,
    body: JSON.stringify({
      jsonrpc: "2.0", id: idStart, method: "initialize",
      params: {
        protocolVersion: "2025-06-18",
        capabilities: {},
        clientInfo: { name: clientName, version: "1.0.0" }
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
    body: JSON.stringify({ jsonrpc: "2.0", id: idStart + 1, method: "tools/list", params: {} })
  });
  const toolsPayload = await readRpcResponse(toolsResponse);
  const capabilitiesResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: idStart + 2, method: "tools/call",
      params: { name: "friday_engineering_capabilities", arguments: {} }
    })
  });
  const capabilitiesPayload = await readRpcResponse(capabilitiesResponse);
  const capabilitiesText = capabilitiesPayload.result.content.find(item => item.type === "text")?.text;
  const capabilities = JSON.parse(capabilitiesText || "{}");
  const searchResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: idStart + 3, method: "tools/call",
      params: { name: "friday_tool_search", arguments: { query: "Obsidian", limit: 20 } }
    })
  });
  const searchPayload = await readRpcResponse(searchResponse);
  const searchText = searchPayload.result.content.find(item => item.type === "text")?.text;
  const businessResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: idStart + 4, method: "tools/call",
      params: { name: "friday_tool_search", arguments: { query: "business", limit: 20 } }
    })
  });
  const businessPayload = await readRpcResponse(businessResponse);
  const businessText = businessPayload.result.content.find(item => item.type === "text")?.text;
  return {
    initializeResponse, notificationResponse, toolsResponse, toolsPayload,
    capabilitiesResponse, capabilities, searchResponse, businessResponse,
    searchResults: JSON.parse(searchText || "[]"),
    businessResults: JSON.parse(businessText || "[]")
  };
}

const server = createServer(async (request, response) => {
  let mcp;
  let transport;
  try {
    const body = await readBody(request);
    // Production uses a stateless MCP server/transport for each HTTP POST.
    const path = new URL(request.url, "http://127.0.0.1").pathname;
    const agentRoute = MCP_AGENT_ENDPOINTS[path];
    mcp = createMcpServer({ actor: agentRoute?.actor || "CHATGPT" });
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
  const commandTool = toolsPayload.result.tools.find(tool => tool.name === "friday_engineering_command");
  if (!commandTool) throw new Error("Claude MCP command tool missing");
  const capabilitiesResponse = await fetch(endpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": protocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: 5, method: "tools/call",
      params: { name: "friday_engineering_capabilities", arguments: {} }
    })
  });
  const capabilitiesPayload = await readRpcResponse(capabilitiesResponse);
  const capabilitiesText = capabilitiesPayload.result.content.find(item => item.type === "text")?.text;
  const capabilities = JSON.parse(capabilitiesText || "{}");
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
  const chatgptCapabilitiesResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": chatgptProtocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: 6, method: "tools/call",
      params: { name: "friday_engineering_capabilities", arguments: {} }
    })
  });
  const chatgptCapabilitiesPayload = await readRpcResponse(chatgptCapabilitiesResponse);
  const chatgptCapabilitiesText = chatgptCapabilitiesPayload.result.content.find(item => item.type === "text")?.text;
  const chatgptCapabilities = JSON.parse(chatgptCapabilitiesText || "{}");
  const chatgptSearchResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": chatgptProtocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: 7, method: "tools/call",
      params: { name: "friday_tool_search", arguments: { query: "Obsidian", limit: 20 } }
    })
  });
  const chatgptSearchPayload = await readRpcResponse(chatgptSearchResponse);
  const chatgptSearchText = chatgptSearchPayload.result.content.find(item => item.type === "text")?.text;
  const chatgptSearchResults = JSON.parse(chatgptSearchText || "[]");
  const chatgptBusinessResponse = await fetch(chatgptEndpoint, {
    method: "POST",
    headers: { ...headers, "mcp-protocol-version": chatgptProtocolVersion },
    body: JSON.stringify({
      jsonrpc: "2.0", id: 8, method: "tools/call",
      params: { name: "friday_tool_search", arguments: { query: "business", limit: 20 } }
    })
  });
  const chatgptBusinessPayload = await readRpcResponse(chatgptBusinessResponse);
  const chatgptBusinessText = chatgptBusinessPayload.result.content.find(item => item.type === "text")?.text;
  const chatgptBusinessResults = JSON.parse(chatgptBusinessText || "[]");

  const gemini = await inspectAgent(
    `http://127.0.0.1:${server.address().port}/gemini/mcp`,
    "friday-gemini-mcp-test", 20, headers
  );
  const antigravity = await inspectAgent(
    `http://127.0.0.1:${server.address().port}/antigravity/mcp`,
    "friday-antigravity-mcp-test", 30, headers
  );

  console.log(JSON.stringify({
    initializeStatus: initializeResponse.status,
    initializedNotificationStatus: notificationResponse.status,
    toolsListStatus: toolsResponse.status,
    toolNames: toolsPayload.result.tools.map(tool => tool.name),
    commandDescriptionChars: commandTool.description.length,
    capabilitiesStatus: capabilitiesResponse.status,
    capabilitiesHasInlineContracts: Object.hasOwn(capabilities, "argument_contracts"),
    capabilitiesHasExpandedOperations: Array.isArray(capabilities.operations),
    capabilitiesOperationCount: capabilities.operation_count ?? capabilities.operations?.length ?? 0,
    diagnosticMethodPreserved: diagnosticProbe.actor === "ANTIGRAVITY" &&
      diagnosticProbe.endpoint === "/antigravity/mcp" &&
      diagnosticProbe.rpc_method === "notifications/cancelled" &&
      diagnosticProbe.protocol_version === "2025-06-18" &&
      diagnosticProbe.request_id_present === false,
    chatgptSharedObsidianSearch: chatgptSearchResults.some(item => item.id === "claude.obsidian.read"),
    chatgptBusinessIsolated: !chatgptSearchResults.some(item => item.id === "claude.business.snapshot"),
    gemini: {
      initialize: gemini.initializeResponse.status,
      tools: gemini.toolsResponse.status,
      compactCapabilities: !Object.hasOwn(gemini.capabilities, "argument_contracts") &&
        !Array.isArray(gemini.capabilities.operations),
      obsidianSearch: gemini.searchResults.some(item => item.id === "claude.obsidian.read"),
      businessSearch: gemini.businessResults.some(item => item.id === "claude.business.snapshot")
    },
    antigravity: {
      initialize: antigravity.initializeResponse.status,
      tools: antigravity.toolsResponse.status,
      compactCapabilities: !Object.hasOwn(antigravity.capabilities, "argument_contracts") &&
        !Array.isArray(antigravity.capabilities.operations),
      obsidianSearch: antigravity.searchResults.some(item => item.id === "claude.obsidian.read"),
      businessSearch: antigravity.businessResults.some(item => item.id === "claude.business.snapshot")
    },
    chatgptInitializeStatus: chatgptInitializeResponse.status,
    chatgptInitializedNotificationStatus: chatgptNotificationResponse.status,
    chatgptToolsListStatus: chatgptToolsResponse.status,
    chatgptToolNames: chatgptToolsPayload.result.tools.map(tool => tool.name),
    chatgptCapabilitiesStatus: chatgptCapabilitiesResponse.status,
    chatgptCapabilitiesHasInlineContracts: Object.hasOwn(chatgptCapabilities, "argument_contracts"),
    chatgptCapabilitiesHasExpandedOperations: Array.isArray(chatgptCapabilities.operations)
  }));
  if (initializeResponse.status !== 200 || ![200, 202, 204].includes(notificationResponse.status) ||
      toolsResponse.status !== 200 || !Array.isArray(toolsPayload?.result?.tools) ||
      commandTool.description.length > 900 ||
      capabilitiesResponse.status !== 200 ||
      Object.hasOwn(capabilities, "argument_contracts") ||
      Array.isArray(capabilities.operations) ||
      !Number.isInteger(capabilities.operation_count) || capabilities.operation_count < 1 ||
      diagnosticProbe.actor !== "ANTIGRAVITY" ||
      diagnosticProbe.endpoint !== "/antigravity/mcp" ||
      diagnosticProbe.rpc_method !== "notifications/cancelled" ||
      diagnosticProbe.protocol_version !== "2025-06-18" ||
      diagnosticProbe.request_id_present !== false ||
      chatgptInitializeResponse.status !== 200 ||
      ![200, 202, 204].includes(chatgptNotificationResponse.status) ||
      chatgptToolsResponse.status !== 200 || !Array.isArray(chatgptToolsPayload?.result?.tools) ||
      chatgptCapabilitiesResponse.status !== 200 ||
      Object.hasOwn(chatgptCapabilities, "argument_contracts") ||
      Array.isArray(chatgptCapabilities.operations) ||
      !Number.isInteger(chatgptCapabilities.operation_count) ||
      !chatgptSearchResults.some(item => item.id === "claude.obsidian.read") ||
      chatgptBusinessResults.some(item => item.id === "claude.business.snapshot") ||
      gemini.initializeResponse.status !== 200 ||
      ![200, 202, 204].includes(gemini.notificationResponse.status) ||
      gemini.toolsResponse.status !== 200 ||
      gemini.capabilitiesResponse.status !== 200 ||
      !Number.isInteger(gemini.capabilities.operation_count) ||
      !gemini.searchResults.some(item => item.id === "claude.obsidian.read") ||
      !gemini.businessResults.some(item => item.id === "claude.business.snapshot") ||
      antigravity.initializeResponse.status !== 200 ||
      ![200, 202, 204].includes(antigravity.notificationResponse.status) ||
      antigravity.toolsResponse.status !== 200 ||
      antigravity.capabilitiesResponse.status !== 200 ||
      !Number.isInteger(antigravity.capabilities.operation_count) ||
      !antigravity.searchResults.some(item => item.id === "claude.obsidian.read") ||
      !antigravity.businessResults.some(item => item.id === "claude.business.snapshot")) {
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
