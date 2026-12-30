export function normalizeReaToolResult(result) {
  return {
    structuredContent: result?.structuredContent ?? result?.structured_content ?? null,
    content: Array.isArray(result?.content) ? result.content : [],
    isError: result?.isError === true || result?.is_error === true,
  };
}

export function summarizeReaToolError(result, maxChars = 4000) {
  const normalized = normalizeReaToolResult(result);
  const summary = {
    isError: normalized.isError,
    content: normalized.content,
    structuredContent: normalized.structuredContent,
    error: result?.error ?? result?.message ?? null,
  };
  let serialized;
  try { serialized = JSON.stringify(summary); }
  catch { serialized = String(summary); }
  return serialized.slice(0, maxChars);
}
