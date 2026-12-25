import test from "node:test";
import assert from "node:assert/strict";
import { engineeringResultToMcpContent } from "../src/remote-tablet-mcp-content.js";

const pixel = Buffer.from([0xff, 0xd8, 0xff, 0xd9]).toString("base64");

test("remote tablet screenshot receipt becomes a native MCP image block", () => {
  const result = {
    status: "completed",
    completed_steps: 2,
    receipts: [
      { index: 0, action: "snapshot", status: "completed", tree_sha256: "a".repeat(64) },
      {
        index: 1, action: "screenshot", status: "completed",
        screenshot_base64: pixel, screenshot_mime_type: "image/jpeg",
        screenshot_width: 800, screenshot_height: 1280
      }
    ]
  };
  const converted = engineeringResultToMcpContent(result);
  assert.equal(converted.content.length, 2);
  assert.equal(converted.content[0].type, "text");
  const summary = JSON.parse(converted.content[0].text);
  assert.equal(summary.receipts[1].screenshot_base64, undefined);
  assert.equal(summary.receipts[1].screenshot_mime_type, "image/jpeg");
  assert.deepEqual(converted.content[1], { type: "image", data: pixel, mimeType: "image/jpeg" });
});

test("rejects non-canonical, oversized or non-JPEG screenshot payloads", () => {
  const base = {
    status: "completed",
    receipts: [{
      action: "screenshot", screenshot_base64: pixel,
      screenshot_mime_type: "image/png", screenshot_width: 1, screenshot_height: 1
    }]
  };
  assert.throws(() => engineeringResultToMcpContent(base), /screenshot_mcp_payload_invalid/);
  assert.throws(() => engineeringResultToMcpContent({
    receipts: [{ ...base.receipts[0], screenshot_mime_type: "image/jpeg", screenshot_base64: "!!!!" }]
  }), /screenshot_mcp_payload_invalid/);  assert.throws(() => engineeringResultToMcpContent({
    receipts: [{ ...base.receipts[0], screenshot_mime_type: "image/jpeg",
      screenshot_base64: Buffer.from("not a JPEG").toString("base64") }]
  }), /screenshot_mcp_payload_invalid/);
  assert.throws(() => engineeringResultToMcpContent({
    receipts: [{ ...base.receipts[0], screenshot_mime_type: "image/jpeg", screenshot_base64: Buffer.alloc(20 * 1024 + 1).toString("base64") }]
  }), /screenshot_mcp_payload_invalid/);
});

test("non-tablet engineering results remain ordinary JSON text", () => {
  const result = { status: "completed", receipts: [] };
  const converted = engineeringResultToMcpContent(result);
  assert.deepEqual(converted, { content: [{ type: "text", text: JSON.stringify(result) }] });
});
