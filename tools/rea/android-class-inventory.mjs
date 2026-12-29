export function extractAndroidClassMatches(result) {
  const structured = result?.structuredContent ?? result?.structured_content ?? {};
  const normalized = structured?.normalized_result ?? structured?.normalizedResult ?? {};
  const matches = normalized?.matches ?? structured?.matches ?? [];
  if (!Array.isArray(matches)) return [];
  return [...new Set(matches.filter((value) => typeof value === "string" && value.length > 0))];
}
