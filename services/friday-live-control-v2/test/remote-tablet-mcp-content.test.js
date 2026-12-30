import test from "node:test";
import assert from "node:assert/strict";
import { boundedMcpTextResult, engineeringResultToMcpContent } from "../src/remote-tablet-mcp-content.js";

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


test("all MCP text results are bounded even when no screenshot receipts exist", () => {
  const result = {
    status: "completed",
    operation: "claude.github.read_file",
    content: "x".repeat(200_000),
    nested: Object.fromEntries(Array.from({ length: 80 }, (_, index) => [
      `field_${index}`, "y".repeat(2_000)
    ]))
  };
  const converted = engineeringResultToMcpContent(result);
  assert.equal(converted.content.length, 1);
  assert.equal(converted.content[0].type, "text");
  assert.ok(Buffer.byteLength(converted.content[0].text, "utf8") <= 12 * 1024);
  const parsed = JSON.parse(converted.content[0].text);
  assert.equal(parsed.status, "completed");
  assert.equal(parsed.operation, "claude.github.read_file");
  assert.equal(parsed.response_truncated, true);
});

test("tablet receipts cap screenshot image blocks and preserve omitted-image count", () => {
  const result = {
    status: "completed",
    receipts: Array.from({ length: 5 }, (_, index) => ({
      index,
      action: "screenshot",
      status: "completed",
      screenshot_base64: pixel,
      screenshot_mime_type: "image/jpeg",
      screenshot_width: 800,
      screenshot_height: 1280
    }))
  };
  const converted = engineeringResultToMcpContent(result);
  assert.equal(converted.content.filter(item => item.type === "image").length, 2);
  const text = JSON.parse(converted.content[0].text);
  assert.equal(text.screenshot_images_omitted, 3);
  assert.ok(Buffer.byteLength(converted.content[0].text, "utf8") <= 12 * 1024);
});


test("generic MCP handler results obey the same 12 KiB text ceiling", () => {
  const converted = boundedMcpTextResult({
    status: "completed",
    operation: "friday.capabilities",
    manifest: Array.from({ length: 500 }, (_, index) => ({
      id: "capability-" + index,
      description: "x".repeat(2_000)
    }))
  });
  assert.equal(converted.content.length, 1);
  assert.ok(Buffer.byteLength(converted.content[0].text, "utf8") <= 12 * 1024);
  assert.equal(JSON.parse(converted.content[0].text).response_truncated, true);
});
