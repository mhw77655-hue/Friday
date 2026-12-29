/**
 * Extract the method names returned by REA's inspect_android_class response.
 * REA wraps JADX's class summary in a structured evidence envelope; retain a
 * text-content fallback for compatible server versions.
 */
export function extractAndroidClassMethodNames(result) {
  const candidates = [];
  const structured = result?.structuredContent;
  if (Array.isArray(structured?.methods)) candidates.push(structured);
  const calls = structured?.raw_result?.calls;
  if (Array.isArray(calls)) {
    for (const call of calls) {
      if (call?.operation !== "get_class_summary") continue;
      const content = call?.response?.content;
      if (Array.isArray(content)) {
        for (const item of content) {
          if (item?.type === "text" && typeof item.text === "string") candidates.push(item.text);
        }
      }
    }
  }
  if (Array.isArray(result?.content)) {
    for (const item of result.content) {
      if (item?.type === "text" && typeof item.text === "string") candidates.push(item.text);
    }
  }
  for (const candidate of candidates) {
    let summary = candidate;
    if (typeof candidate === "string") {
      try { summary = JSON.parse(candidate); } catch { continue; }
    }
    if (!Array.isArray(summary?.methods)) continue;
    const names = summary.methods
      .map((method) => method?.name ?? method?.raw_name)
      .filter((name) => typeof name === "string" && name.length > 0);
    if (names.length > 0) return new Set(names);
  }
  throw new Error("REA class inspection did not expose a usable method inventory.");
}
