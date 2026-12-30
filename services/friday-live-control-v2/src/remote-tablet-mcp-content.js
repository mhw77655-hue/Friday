const MAX_SCREENSHOT_BYTES = 20 * 1024;
const MAX_SCREENSHOT_IMAGES = 2;
const MAX_MCP_TEXT_BYTES = 12 * 1024;
const OMIT_KEYS = /(screenshot_base64|content_base64|raw_text|transcript|full_text|ui_tree_raw|binary)/i;
const PRIORITY_KEYS = new Set([
  "status", "operation", "error", "message", "reason", "code",
  "completed", "completed_steps", "failed_steps", "response_truncated"
]);

function isCanonicalBase64(value) {
  if (typeof value !== "string" || value.length === 0 || value.length > Math.ceil(MAX_SCREENSHOT_BYTES / 3) * 4) {
    return false;
  }
  if (!/^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/.test(value)) {
    return false;
  }
  const decoded = Buffer.from(value, "base64");
  return decoded.length >= 4 &&
    decoded.length <= MAX_SCREENSHOT_BYTES &&
    decoded[0] === 0xff && decoded[1] === 0xd8 &&
    decoded[decoded.length - 2] === 0xff && decoded[decoded.length - 1] === 0xd9 &&
    decoded.toString("base64") === value;
}

function compactValue(value, { stringLimit, arrayLimit, keyLimit }, depth = 0) {
  if (depth > 5) return "[depth-limited]";
  if (typeof value === "string") {
    return value.length > stringLimit ? value.slice(0, stringLimit) + "…[truncated]" : value;
  }
  if (Array.isArray(value)) {
    const kept = value.slice(0, arrayLimit).map(item =>
      compactValue(item, { stringLimit, arrayLimit, keyLimit }, depth + 1));
    if (value.length > kept.length) kept.push({ __omitted_items: value.length - kept.length });
    return kept;
  }
  if (!value || typeof value !== "object") return value;

  const entries = Object.entries(value).filter(([key]) => !OMIT_KEYS.test(key));
  entries.sort(([left], [right]) =>
    Number(PRIORITY_KEYS.has(right)) - Number(PRIORITY_KEYS.has(left)));
  const kept = entries.slice(0, keyLimit);
  const result = Object.fromEntries(kept.map(([key, item]) => [
    key, compactValue(item, { stringLimit, arrayLimit, keyLimit }, depth + 1)
  ]));
  if (entries.length > kept.length) result.__omitted_keys = entries.length - kept.length;
  return result;
}

function boundedText(value) {
  const limits = [
    { stringLimit: 1_200, arrayLimit: 12, keyLimit: 32 },
    { stringLimit: 600, arrayLimit: 10, keyLimit: 24 },
    { stringLimit: 300, arrayLimit: 8, keyLimit: 16 },
    { stringLimit: 120, arrayLimit: 6, keyLimit: 12 },
    { stringLimit: 48, arrayLimit: 4, keyLimit: 8 }
  ];
  for (const config of limits) {
    const compacted = compactValue(value, config);
    const text = JSON.stringify(compacted);
    if (Buffer.byteLength(text, "utf8") <= MAX_MCP_TEXT_BYTES) {
      const changed = JSON.stringify(value) !== text;
      if (changed && compacted && typeof compacted === "object" && !Array.isArray(compacted)) {
        compacted.response_truncated = true;
        const withMarker = JSON.stringify(compacted);
        if (Buffer.byteLength(withMarker, "utf8") <= MAX_MCP_TEXT_BYTES) return withMarker;
      }
      return text;
    }
  }

  const fallback = {};
  if (value && typeof value === "object" && !Array.isArray(value)) {
    for (const key of ["status", "operation", "error", "code"]) {
      if (typeof value[key] === "string") fallback[key] = value[key].slice(0, 128);
    }
  }
  return JSON.stringify({
    ...fallback,
    response_truncated: true,
    message: "Detailed MCP result omitted because it exceeded Friday's 12 KiB text budget."
  });
}

/**
 * Convert remote tablet receipts into bounded MCP text and native image blocks.
 * The text budget applies to every Claude/ChatGPT engineering result, not only
 * tablet screenshots. Screenshots are validated, emitted separately and capped.
 */
export function boundedMcpTextResult(value, { isError = false } = {}) {
  return { isError, content: [{ type: "text", text: boundedText(value) }] };
}

export function engineeringResultToMcpContent(result) {
  if (!result || typeof result !== "object" || Array.isArray(result) ||
      !Array.isArray(result.receipts)) {
    return { content: [{ type: "text", text: boundedText(result) }] };
  }

  const images = [];
  let screenshotImagesOmitted = 0;
  const receipts = result.receipts.map(receipt => {
    if (!receipt || typeof receipt !== "object" || Array.isArray(receipt)) return receipt;
    const { screenshot_base64: data, ...metadata } = receipt;
    if (data === undefined || data === null) return metadata;

    if (!isCanonicalBase64(data) ||
        metadata.screenshot_mime_type !== "image/jpeg" ||
        !Number.isSafeInteger(metadata.screenshot_width) ||
        !Number.isSafeInteger(metadata.screenshot_height) ||
        metadata.screenshot_width < 1 || metadata.screenshot_width > 8192 ||
        metadata.screenshot_height < 1 || metadata.screenshot_height > 8192) {
      throw new Error("remote_tablet_screenshot_mcp_payload_invalid");
    }
    if (images.length < MAX_SCREENSHOT_IMAGES) {
      images.push({ type: "image", data, mimeType: "image/jpeg" });
    } else {
      screenshotImagesOmitted++;
      metadata.screenshot_omitted = true;
    }
    return metadata;
  });

  const textResult = { ...result, receipts };
  if (screenshotImagesOmitted > 0) {
    textResult.screenshot_images_omitted = screenshotImagesOmitted;
  }
  return {
    content: [
      { type: "text", text: boundedText(textResult) },
      ...images
    ]
  };
}
