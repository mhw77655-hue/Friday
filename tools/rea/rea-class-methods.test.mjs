import test from "node:test";
import assert from "node:assert/strict";
import { extractAndroidClassMethodNames } from "./rea-class-methods.mjs";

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
