const TASK_FIELDS = new Set([
  "task_id",
  "task_key",
  "goal",
  "instructions",
  "acceptance_criteria",
  "source_revision",
  "created_at_epoch_ms",
  "expires_at_epoch_ms"
]);

const TASK_ID_PATTERN = /^chatgpt-[0-9a-f]{32}$/;
const REVISION_PATTERN = /^[0-9a-f]{40}$/;
const TASK_KEY_PATTERN = /^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$/;
const CREDENTIAL_LIKE = /(?:\\bBearer\\s+[A-Za-z0-9._~-]{20,}\\b|\\b(?:sk|ghp|github_pat|gho|ghu|ghs)_[A-Za-z0-9_]{20,}\\b|-----BEGIN [A-Z ]*PRIVATE KEY-----)/i;

/**
 * Validate a public, bounded proposal before it crosses the authenticated
 * device session. A proposal is always imported as WAITING_APPROVAL on Android.
 */
export function validateTaskProposal(input, now = Date.now()) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(key => !TASK_FIELDS.has(key)) ||
      [...TASK_FIELDS].some(key => !Object.hasOwn(input, key))) {
    throw new Error("task_proposal_fields_invalid");
  }
  if (typeof input.task_id !== "string" || !TASK_ID_PATTERN.test(input.task_id) ||
      typeof input.task_key !== "string" || !TASK_KEY_PATTERN.test(input.task_key) ||
      typeof input.goal !== "string" || input.goal.trim().length < 1 || input.goal.length > 1_000 ||
      typeof input.instructions !== "string" || input.instructions.trim().length < 1 || input.instructions.length > 4_000 ||
      !Array.isArray(input.acceptance_criteria) || input.acceptance_criteria.length < 1 ||
      input.acceptance_criteria.length > 12 ||
      input.acceptance_criteria.some(item => typeof item !== "string" || item.trim().length < 1 || item.length > 500) ||
      typeof input.source_revision !== "string" || !REVISION_PATTERN.test(input.source_revision) ||
      !Number.isSafeInteger(input.created_at_epoch_ms) ||
      !Number.isSafeInteger(input.expires_at_epoch_ms)) {
    throw new Error("task_proposal_content_invalid");
  }
  if (Math.abs(now - input.created_at_epoch_ms) > 30_000 ||
      input.expires_at_epoch_ms <= now ||
      input.expires_at_epoch_ms > now + 24 * 60 * 60 * 1000 ||
      input.expires_at_epoch_ms <= input.created_at_epoch_ms) {
    throw new Error("task_proposal_expiry_invalid");
  }
  if ([input.goal, input.instructions, ...input.acceptance_criteria].some(value => CREDENTIAL_LIKE.test(value))) {
    throw new Error("task_proposal_credential_like_content_rejected");
  }
  const normalized = {
    task_id: input.task_id,
    task_key: input.task_key,
    goal: input.goal.trim(),
    instructions: input.instructions.trim(),
    acceptance_criteria: input.acceptance_criteria.map(item => item.trim()),
    source_revision: input.source_revision,
    created_at_epoch_ms: input.created_at_epoch_ms,
    expires_at_epoch_ms: input.expires_at_epoch_ms
  };
  if (Buffer.byteLength(JSON.stringify(normalized), "utf8") > 8 * 1024) {
    throw new Error("task_proposal_too_large");
  }
  return normalized;
}
