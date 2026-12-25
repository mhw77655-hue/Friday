import { open, readFile, writeFile } from "node:fs/promises";
import { dirname } from "node:path";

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

async function hasInitializationMarker(markerPath, readFileImpl) {
  let marker;
  try {
    marker = await readFileImpl(markerPath, "utf8");
  } catch (error) {
    if (error?.code === "ENOENT") return false;
    const code = typeof error?.code === "string" ? error.code : "UNKNOWN";
    throw new Error(
      `Live Control initialization marker cannot be read (${code}); refusing to reset enrolled identity.`,
      { cause: error }
    );
  }
  if (marker !== "initialized\n") {
    throw new Error("Live Control initialization marker is malformed; refusing to reset enrolled identity.");
  }
  return true;
}

async function syncMarkerToDisk(markerPath) {
  const fileHandle = await open(markerPath, "r+");
  try {
    await fileHandle.sync();
  } finally {
    await fileHandle.close();
  }

  const directoryHandle = await open(dirname(markerPath), "r");
  try {
    await directoryHandle.sync();
  } finally {
    await directoryHandle.close();
  }
}

async function createInitializationMarker(markerPath, writeFileImpl, syncMarkerImpl) {
  try {
    await writeFileImpl(markerPath, "initialized\n", {
      encoding: "utf8",
      flag: "wx",
      mode: 0o600
    });
    try {
      await syncMarkerImpl(markerPath);
    } catch (error) {
      const code = typeof error?.code === "string" ? error.code : "UNKNOWN";
      throw new Error(
        `Live Control initialization marker cannot be made durable (${code}); refusing to reset enrolled identity.`,
        { cause: error }
      );
    }
    return true;
  } catch (error) {
    if (error?.code === "EEXIST") return false;
    if (String(error?.message || "").includes("cannot be made durable")) throw error;
    const code = typeof error?.code === "string" ? error.code : "UNKNOWN";
    throw new Error(
      `Live Control initialization marker cannot be written (${code}); refusing to reset enrolled identity.`,
      { cause: error }
    );
  }
}

/**
 * Load the persisted owner/device trust state.
 *
 * A missing state file is a first run only when explicitly authorized and no
 * initialization marker exists. The marker is retained beside the state file,
 * so deleting or losing state.json after enrollment cannot silently reset the
 * service's device trust. Any read, parse or shape failure stops startup.
 */
export async function loadState(
  statePath,
  {
    allowFirstRun = false,
    readFileImpl = readFile,
    writeFileImpl = writeFile,
    syncMarkerImpl = syncMarkerToDisk
  } = {}
) {
  const markerPath = statePath + ".initialized";
  let raw;
  try {
    raw = await readFileImpl(statePath, "utf8");
  } catch (error) {
    if (error?.code !== "ENOENT") {
      const code = typeof error?.code === "string" ? error.code : "UNKNOWN";
      throw new Error(
        `Live Control state file cannot be read (${code}); refusing to reset enrolled identity.`,
        { cause: error }
      );
    }

    if (await hasInitializationMarker(markerPath, readFileImpl)) {
      throw new Error("Live Control state file is missing after initialization; refusing to reset enrolled identity.");
    }
    if (!allowFirstRun) {
      throw new Error("Live Control state file is missing and first-run initialization is not explicitly allowed; refusing to reset enrolled identity.");
    }
    if (!await createInitializationMarker(markerPath, writeFileImpl, syncMarkerImpl)) {
      throw new Error("Live Control initialization marker already exists; refusing to reset enrolled identity.");
    }
    return emptyState();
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

  const markerExists = await hasInitializationMarker(markerPath, readFileImpl);
  if (!markerExists) {
    const created = await createInitializationMarker(markerPath, writeFileImpl, syncMarkerImpl);
    if (!created && !await hasInitializationMarker(markerPath, readFileImpl)) {
      throw new Error("Live Control initialization marker could not be established; refusing to start without continuity protection.");
    }
  }

  return {
    devices: parsed.devices ?? {},
    pairing: parsed.pairing ?? null,
    consumedPairingCodes: parsed.consumedPairingCodes ?? []
  };
}
