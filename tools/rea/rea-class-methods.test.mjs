import test from "node:test";
import assert from "node:assert/strict";
import { extractAndroidClassMethodNames } from "./rea-class-methods.mjs";
import { extractAndroidClassMatches } from "./android-class-inventory.mjs";
import { normalizeReaToolResult, summarizeReaToolError } from "./rea-tool-result.mjs";

test("extracts JADX methods from REA structured evidence", () => {
  const result = {
    structuredContent: {
      raw_result: {
        calls: [{
          operation: "get_class_summary",
          response: { content: [{ type: "text", text: JSON.stringify({ methods: [
            { name: "identity" }, { name: "readFile" }
          ] }) }] }
        }]
      }
    }
  };
  const names = extractAndroidClassMethodNames(result);
  assert.equal(names.has("identity"), true);
  assert.equal(names.has("readFile"), true);
  assert.equal(names.has("readSelectedFileLines"), false);
});

test("supports direct structured method inventory", () => {
  const names = extractAndroidClassMethodNames({ structuredContent: { methods: [{ raw_name: "runFixed" }] } });
  assert.equal(names.has("runFixed"), true);
});

test("supports text-only method inventory", () => {
  const names = extractAndroidClassMethodNames({ content: [{ type: "text", text: JSON.stringify({ methods: [{ name: "destroy" }] }) }] });
  assert.equal(names.has("destroy"), true);
});

test("fails closed when no method inventory is present", () => {
  assert.throws(() => extractAndroidClassMethodNames({ content: [{ type: "text", text: "not json" }] }), /method inventory/);
});

test("extracts discovered APK class names from normalized REA search evidence", () => {
  const matches = extractAndroidClassMatches({
    structuredContent: { normalized_result: { matches: [
      "ai.friday.assistant.ScreenBridge",
      "ai.friday.assistant.ShizukuBridge",
      "ai.friday.assistant.ScreenBridge"
    ] } }
  });
  assert.deepEqual(matches, [
    "ai.friday.assistant.ScreenBridge",
    "ai.friday.assistant.ShizukuBridge"
  ]);
});

test("accepts search evidence without normalized class matches as an empty inventory", () => {
  assert.deepEqual(extractAndroidClassMatches({ structuredContent: { total_classes: 18382 } }), []);
});

test("normalizes REA 7.2 snake_case tool result envelopes", () => {
  const result = normalizeReaToolResult({
    structured_content: { normalized_result: { package: "ai.friday.assistant" } },
    content: [{ type: "text", text: "package inspected" }],
    isError: false
  });
  assert.deepEqual(result.structuredContent, { normalized_result: { package: "ai.friday.assistant" } });
  assert.equal(result.content.length, 1);
  assert.equal(result.isError, false);
});

test("normalizes camelCase tool results and preserves typed errors", () => {
  const raw = {
    structuredContent: { package: "ai.friday.assistant" },
    content: [{ type: "text", text: "invalid apk" }],
    isError: true
  };
  const result = normalizeReaToolResult(raw);
  assert.deepEqual(result.structuredContent, { package: "ai.friday.assistant" });
  assert.equal(result.isError, true);
  assert.match(summarizeReaToolError(raw), /invalid apk/);
});

test("does not invent structured evidence for content-only results", () => {
  const result = normalizeReaToolResult({ content: [{ type: "text", text: "ok" }] });
  assert.equal(result.structuredContent, null);
  assert.equal(result.content[0].text, "ok");
  assert.equal(result.isError, false);
});
