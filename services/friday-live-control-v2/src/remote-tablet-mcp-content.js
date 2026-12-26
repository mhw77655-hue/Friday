const MAX_SCREENSHOT_BYTES = 20 * 1024;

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

/**
 * Convert bounded remote-tablet screenshot receipts into native MCP image blocks.
 * The text receipt deliberately omits base64 so the model receives a viewable image,
 * not a large opaque string. Only the exact JPEG contract emitted by Friday is accepted.
 */
export function engineeringResultToMcpContent(result) {
  if (!result || typeof result !== "object" || Array.isArray(result)) {
    return { content: [{ type: "text", text: JSON.stringify(result) }] };
  }
  if (!Array.isArray(result.receipts)) {
    return { content: [{ type: "text", text: JSON.stringify(result) }] };
  }

  const images = [];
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
    images.push({ type: "image", data, mimeType: "image/jpeg" });
    return metadata;
  });

  return {
    content: [
      { type: "text", text: JSON.stringify({ ...result, receipts }) },
      ...images
    ]
  };
}
