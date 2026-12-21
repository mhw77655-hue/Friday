import test from "node:test";
import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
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
    "friday_device_intelligence_scan",
    "friday_engineering_command",
    "friday_engineering_command_status",
    "friday_inspection_snapshot"
  ]);
});
