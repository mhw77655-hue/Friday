import test from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, readFile, rm, writeFile } from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { loadState } from "../src/state-store.js";

async function withTempDirectory(run) {
  const directory = await mkdtemp(path.join(os.tmpdir(), "friday-state-store-"));
  try {
    await run(directory);
  } finally {
    await rm(directory, { recursive: true, force: true });
  }
}

test("a missing state file is not assumed to be a first run", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    await assert.rejects(loadState(file), /missing.*first-run.*refusing to reset/i);
  });
});

test("an explicitly authorized first run creates a durable initialization marker", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const state = await loadState(file, { allowFirstRun: true });
    assert.deepEqual(state, {
      devices: {},
      pairing: null,
      consumedPairingCodes: []
    });
    assert.equal(await readFile(file + ".initialized", "utf8"), "initialized\n");
  });
});

test("a deleted state file cannot reset an already initialized service", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    await writeFile(file + ".initialized", "initialized\n", "utf8");
    await assert.rejects(
      loadState(file, { allowFirstRun: true }),
      /missing.*after initialization.*refusing to reset/i
    );
  });
});

test("valid enrolled device and pairing state are preserved", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const expected = {
      devices: {
        "device-1": {
          publicKeyDerBase64: "AQID",
          enrolledAt: 1800000000000,
          revoked: false
        }
      },
      pairing: {
        code: "123456",
        expiresAt: 1800000600000,
        consumed: false
      },
      consumedPairingCodes: ["old-code"]
    };
    await writeFile(file, JSON.stringify(expected), "utf8");
    assert.deepEqual(await loadState(file), expected);
    assert.equal(await readFile(file + ".initialized", "utf8"), "initialized\n");
  });
});

test("malformed JSON fails closed and preserves the original bytes", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const original = "{ definitely not valid JSON";
    await writeFile(file, original, "utf8");
    await assert.rejects(loadState(file), /malformed.*refusing to reset/i);
    assert.equal(await readFile(file, "utf8"), original);
  });
});

test("invalid top-level state shape fails closed instead of replacing enrollment", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const original = JSON.stringify({
      devices: [],
      pairing: null,
      consumedPairingCodes: []
    });
    await writeFile(file, original, "utf8");
    await assert.rejects(loadState(file), /invalid.*state shape.*refusing to reset/i);
    assert.equal(await readFile(file, "utf8"), original);
  });
});

test("non-ENOENT read errors propagate and never initialize empty enrollment", async () => {
  const denied = Object.assign(new Error("permission denied"), { code: "EACCES" });
  await assert.rejects(
    loadState("/unreadable/state.json", { readFileImpl: async () => { throw denied; } }),
    /cannot be read.*EACCES.*refusing to reset/i
  );
});


test("a malformed initialization marker fails closed", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    await writeFile(file + ".initialized", "not initialized", "utf8");
    await assert.rejects(
      loadState(file, { allowFirstRun: true }),
      /initialization marker is malformed.*refusing to reset/i
    );
  });
});

test("failure to persist the first-run marker prevents startup", async () => {
  const denied = Object.assign(new Error("permission denied"), { code: "EACCES" });
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    await assert.rejects(
      loadState(file, {
        allowFirstRun: true,
        writeFileImpl: async () => { throw denied; }
      }),
      /initialization marker cannot be written.*EACCES.*refusing to reset/i
    );
  });
});

test("failure to durably sync the initialization marker prevents startup", async () => {
  const failed = Object.assign(new Error("disk sync failed"), { code: "EIO" });
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    await assert.rejects(
      loadState(file, {
        allowFirstRun: true,
        syncMarkerImpl: async () => { throw failed; }
      }),
      /initialization marker cannot be made durable.*EIO.*refusing to reset/i
    );
  });
});
