import { readFile } from "node:fs/promises";

function isRecord(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

function emptyState() {
  return {
    devices: {},
    pairing: null,
    consumedPairingCodes: []
  };
}

/**
 * Load the persisted owner/device trust state.
 *
 * Only ENOENT means first-run state. Any other read, parse or shape failure
 * must stop startup rather than silently replacing an enrolled device identity.
 * The source file is never modified by this function, so damaged bytes remain
 * available for explicit recovery.
 */
export async function loadState(statePath, { readFileImpl = readFile } = {}) {
  let raw;
  try {
    raw = await readFileImpl(statePath, "utf8");
  } catch (error) {
    if (error?.code === "ENOENT") return emptyState();
    const code = typeof error?.code === "string" ? error.code : "UNKNOWN";
    throw new Error(
      `Live Control state file cannot be read (${code}); refusing to reset enrolled identity.`,
      { cause: error }
    );
  }

  let parsed;
  try {
    parsed = JSON.parse(raw);
  } catch (error) {
    throw new Error(
      "Live Control state file is malformed; refusing to reset enrolled identity.",
      { cause: error }
    );
  }

  if (!isRecord(parsed)) {
    throw new Error("Live Control state has an invalid top-level state shape; refusing to reset enrolled identity.");
  }
  if (parsed.devices !== undefined && !isRecord(parsed.devices)) {
    throw new Error("Live Control state has an invalid devices state shape; refusing to reset enrolled identity.");
  }
  if (parsed.pairing !== undefined && parsed.pairing !== null && !isRecord(parsed.pairing)) {
    throw new Error("Live Control state has an invalid pairing state shape; refusing to reset enrolled identity.");
  }
  if (parsed.consumedPairingCodes !== undefined &&
      (!Array.isArray(parsed.consumedPairingCodes) ||
       parsed.consumedPairingCodes.some(code => typeof code !== "string"))) {
    throw new Error("Live Control state has an invalid consumed pairing codes shape; refusing to reset enrolled identity.");
  }

  return {
    devices: parsed.devices ?? {},
    pairing: parsed.pairing ?? null,
    consumedPairingCodes: parsed.consumedPairingCodes ?? []
  };
}
