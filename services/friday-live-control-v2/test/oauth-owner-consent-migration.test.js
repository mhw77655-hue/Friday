import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

const migration = readFileSync(new URL(
  "../supabase/migrations/20261228220537_friday_mcp_owner_consent_fail_closed.sql",
  import.meta.url
), "utf8");

test("Gemini and Antigravity owner consent fails closed without a subject", () => {
  assert.match(migration, /if requires_owner_consent then[\s\S]*?if jsonb_typeof\(claims->'sub'\) = 'string'[\s\S]*?if not has_owner_consent then\s+mapped_resource := null;/);
  assert.match(migration, /Gemini token without subject must fail closed/);
  assert.match(migration, /Gemini token without active consent must fail closed/);
  assert.match(migration, /Gemini token with active matching consent must map to Gemini audience/);
  assert.match(migration, /Gemini token with revoked consent must fail closed/);
});
