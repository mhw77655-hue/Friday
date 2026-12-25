import test from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, readFile, rm, writeFile } from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { loadState, persistStateFile } from "../src/state-store.js";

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
    assert.deepEqual(JSON.parse(await readFile(file, "utf8")), state);
    assert.deepEqual(await loadState(file), state);
  });
});

test("a parseable state file without the devices registry fails closed", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const original = JSON.stringify({ pairing: null, consumedPairingCodes: [] });
    await writeFile(file, original, "utf8");
    await assert.rejects(loadState(file), /invalid.*devices.*state shape.*refusing to reset/i);
    assert.equal(await readFile(file, "utf8"), original);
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


test("state persistence atomically renames only after file and directory fsync", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const events = [];
    const openImpl = async (target, flags, mode) => {
      events.push(flags === "wx" ? "open-temp" : "open-directory");
      if (flags === "wx") {
        assert.equal(mode, 0o600);
        return {
          writeFile: async (contents, encoding) => {
            assert.equal(encoding, "utf8");
            assert.deepEqual(JSON.parse(contents), { devices: { phone: true } });
            events.push("write");
          },
          sync: async () => events.push("file-sync"),
          close: async () => events.push("file-close")
        };
      }
      return {
        sync: async () => events.push("directory-sync"),
        close: async () => events.push("directory-close")
      };
    };
    await persistStateFile(file, { devices: { phone: true } }, {
      idFactory: () => "fixed-id",
      mkdirImpl: async () => events.push("mkdir"),
      openImpl,
      renameImpl: async (from, to) => {
        assert.equal(from, file + ".fixed-id.tmp");
        assert.equal(to, file);
        events.push("rename");
      }
    });
    assert.deepEqual(events, [
      "mkdir", "open-temp", "write", "file-sync", "file-close",
      "rename", "open-directory", "directory-sync", "directory-close"
    ]);
  });
});

test("state persistence cleans up an unsynced temp file and never replaces the state", async () => {
  const events = [];
  const failed = Object.assign(new Error("disk sync failed"), { code: "EIO" });
  await assert.rejects(
    persistStateFile("/state/state.json", { devices: {} }, {
      idFactory: () => "fault",
      mkdirImpl: async () => events.push("mkdir"),
      openImpl: async () => ({
        writeFile: async () => events.push("write"),
        sync: async () => { events.push("file-sync"); throw failed; },
        close: async () => events.push("file-close")
      }),
      renameImpl: async () => events.push("rename"),
      unlinkImpl: async target => events.push("unlink:" + target)
    }),
    /persistence failed before atomic replacement.*durable save/i
  );
  assert.deepEqual(events, [
    "mkdir", "write", "file-sync", "file-close", "unlink:/state/state.json.fault.tmp"
  ]);
});

test("directory fsync failure is reported after atomic replacement", async () => {
  const events = [];
  const failed = Object.assign(new Error("directory sync failed"), { code: "EIO" });
  await assert.rejects(
    persistStateFile("/state/state.json", { devices: {} }, {
      idFactory: () => "dir-fault",
      mkdirImpl: async () => events.push("mkdir"),
      openImpl: async (_target, flags) => ({
        writeFile: async () => events.push("write"),
        sync: async () => {
          events.push(flags === "wx" ? "file-sync" : "directory-sync");
          if (flags === "r") throw failed;
        },
        close: async () => events.push(flags === "wx" ? "file-close" : "directory-close")
      }),
      renameImpl: async () => events.push("rename")
    }),
    /persistence failed after atomic replacement; directory durability is unconfirmed/i
  );
  assert.deepEqual(events, [
    "mkdir", "write", "file-sync", "file-close", "rename",
    "directory-sync", "directory-close"
  ]);
});

test("state persistence writes a real JSON file and leaves no temporary file", async () => {
  await withTempDirectory(async directory => {
    const file = path.join(directory, "state.json");
    const expected = { devices: { phone: { revoked: false } }, pairing: null, consumedPairingCodes: [] };
    await persistStateFile(file, expected);
    assert.deepEqual(JSON.parse(await readFile(file, "utf8")), expected);
    const { readdir } = await import("node:fs/promises");
    assert.deepEqual(await readdir(directory), ["state.json"]);
  });
});


test("a failed state save does not poison later queued persistence operations", async () => {
  const { createSerialPersistenceQueue } = await import("../src/state-store.js");
  const events = [];
  const queue = createSerialPersistenceQueue(async label => {
    events.push("start:" + label);
    if (label === "first") throw new Error("disk unavailable");
    events.push("saved:" + label);
  });

  const first = queue("first");
  const second = queue("second");
  await assert.rejects(first, /disk unavailable/);
  await assert.doesNotReject(second);
  assert.deepEqual(events, ["start:first", "start:second", "saved:second"]);
});
