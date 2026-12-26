import { mkdir, open, readFile, rename, unlink, writeFile } from "node:fs/promises";
import { randomUUID } from "node:crypto";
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
    const initialState = emptyState();
    // Persist the empty schema before recording initialization. If the process
    // crashes between these operations, the next start can safely load this
    // valid file and finish marker creation instead of treating it as lost state.
    await persistStateFile(statePath, initialState);
    if (!await createInitializationMarker(markerPath, writeFileImpl, syncMarkerImpl) &&
        !await hasInitializationMarker(markerPath, readFileImpl)) {
      throw new Error("Live Control initialization marker could not be established; refusing to reset enrolled identity.");
    }
    return initialState;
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
  if (!Object.prototype.hasOwnProperty.call(parsed, "devices") || !isRecord(parsed.devices)) {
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


/**
 * Atomically persist owner/device trust state and make both file contents and
 * the directory entry durable before reporting success.
 *
 * A unique O_EXCL temporary file prevents stale temp files or symlinks from
 * being followed. The temporary file is fsynced before rename; the parent
 * directory is fsynced after rename so the replacement survives a crash.
 */
export async function persistStateFile(
  statePath,
  state,
  {
    mkdirImpl = mkdir,
    openImpl = open,
    renameImpl = rename,
    unlinkImpl = unlink,
    idFactory = randomUUID
  } = {}
) {
  const directory = dirname(statePath);
  await mkdirImpl(directory, { recursive: true });
  const tempPath = `${statePath}.${idFactory()}.tmp`;
  let fileHandle = null;
  let tempExists = false;
  let renamed = false;

  try {
    fileHandle = await openImpl(tempPath, "wx", 0o600);
    tempExists = true;
    await fileHandle.writeFile(JSON.stringify(state), "utf8");
    await fileHandle.sync();
    await fileHandle.close();
    fileHandle = null;

    await renameImpl(tempPath, statePath);
    tempExists = false;
    renamed = true;

    const directoryHandle = await openImpl(directory, "r");
    try {
      await directoryHandle.sync();
    } finally {
      await directoryHandle.close();
    }
  } catch (error) {
    if (fileHandle) {
      try { await fileHandle.close(); } catch {}
    }
    if (tempExists) {
      try { await unlinkImpl(tempPath); } catch (cleanupError) {
        if (cleanupError?.code !== "ENOENT") {
          error.cleanupError = cleanupError;
        }
      }
    }
    const stage = renamed
      ? "after atomic replacement; directory durability is unconfirmed"
      : "before atomic replacement";
    throw new Error(`Live Control state persistence failed ${stage}; refusing to report a durable save.`, {
      cause: error
    });
  }
}


/**
 * Serialize state saves without letting one failed write permanently poison
 * the queue. Each caller receives its own operation result; the internal tail
 * absorbs a rejection only so later writes can still be attempted.
 */
export function createSerialPersistenceQueue(persist) {
  if (typeof persist !== "function") {
    throw new TypeError("A persistence function is required.");
  }
  let tail = Promise.resolve();
  return (...args) => {
    const operation = tail.then(() => persist(...args));
    tail = operation.catch(() => {});
    return operation;
  };
}
