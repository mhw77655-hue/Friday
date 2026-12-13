#!/usr/bin/env python3
"""Apply the small, audited Android runtime profile to the pinned OmniRoute source tree."""
from pathlib import Path
import argparse

parser = argparse.ArgumentParser()
parser.add_argument("--root", required=True, help="Checked-out OmniRoute source directory")
ROOT = Path(parser.parse_args().root).resolve()


def replace_once(path: str, old: str, new: str) -> None:
    target = ROOT / path
    source = target.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one patch point in {path}, found {count}")
    target.write_text(source.replace(old, new, 1), encoding="utf-8")


# Friday uses Node's built-in SQLite driver. The desktop better-sqlite3 health
# probe forks a process, which is not available in the embedded Android runtime.
replace_once(
    "src/lib/db/adapters/driverFactory.ts",
    'const openSyncDriver = createSyncDriverFactory(requireSqliteDriver, createBetterSqliteProbe({}));',
    '''const openSyncDriver =
  process.env.FRIDAY_ANDROID_EMBEDDED === "1"
    ? createSyncDriverFactory(requireSqliteDriver, () => false)
    : createSyncDriverFactory(requireSqliteDriver, createBetterSqliteProbe({}));''',
)

# Run the same database health logic in the one embedded Node instance rather
# than using child_process.fork(). Integrity scanning is skipped on Android;
# migrations and the remaining structural checks still run.
replace_once(
    "src/lib/db/healthCheckRunner.ts",
    'import { fork } from "node:child_process";',
    '''import { tryOpenSync } from "./adapters/driverFactory";
import { runDbHealthCheck, notePagerCorruption } from "./healthCheck";
import { createManagedDbBackup } from "./managedBackup";''',
)
replace_once(
    "src/lib/db/healthCheckRunner.ts",
    "export async function runDbHealthInChild(\n",
    '''function runDbHealthInProcess(job: DbHealthJob): DbHealthCheckResult {
  const db = tryOpenSync(job.filePath, {
    fileMustExist: true,
    readonly: !job.autoRepair,
    timeout: 5_000,
  });
  if (!db) throw new Error("Friday Android SQLite driver is unavailable");
  try {
    if (job.pagerCorruption) {
      notePagerCorruption(job.pagerCorruption.source, job.pagerCorruption.message);
    }
    const healthOptions = {
      skipIntegrityCheck: true,
      expectedSchemaVersion: "1",
    };
    let result = runDbHealthCheck(db, { ...healthOptions, autoRepair: false });
    if (job.autoRepair && result.issues.length > 0) {
      if (!createManagedDbBackup(db, "health-check-repair", job.backupDir)) {
        throw new Error("Database health repair backup failed");
      }
      db.immediate(() => {
        result = runDbHealthCheck(db, {
          ...healthOptions,
          autoRepair: true,
          createBackupBeforeRepair: () => true,
        });
      });
      result.backupCreated = true;
    }
    result.autoRepair = job.autoRepair;
    return result;
  } finally {
    db.close();
  }
}

export async function runDbHealthInChild(
''',
)
replace_once(
    "src/lib/db/healthCheckRunner.ts",
    '''  if (options.signal?.aborted) throw new Error("Database health check cancelled");
  const resolved = options.workerFile
''',
    '''  if (options.signal?.aborted) throw new Error("Database health check cancelled");
  if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") {
    return runDbHealthInProcess(job);
  }
  const resolved = options.workerFile
''',
)

# The Android process is the lifecycle owner. Never try to restart the Node
# server through pm2, a PID file, or a shell command from inside OmniRoute.
replace_once(
    "src/lib/system/processManagerRestart.ts",
    '''export async function restartRunningServer(
  deps: RestartManagerDeps = {}
): Promise<RestartOutcome> {
''',
    '''export async function restartRunningServer(
  deps: RestartManagerDeps = {}
): Promise<RestartOutcome> {
  if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") {
    return {
      method: "none",
      status: "restart-required",
      message: "Friday owns the embedded Android runtime lifecycle; restart it from Friday Settings.",
    };
  }
''',
)

# Upstream already sets images.unoptimized=true; preserve that setting.\n\n# Desktop-only process managers, container sandboxes and ACP child processes
# are not part of Friday's embedded inference surface.
replace_once(
    "src/lib/versionManager/processManager.ts",
    '''export async function startProcess(
  binaryPath: string,
  port?: number,
  configDir?: string
): Promise<{ pid: number; port: number }> {
''',
    '''export async function startProcess(
  binaryPath: string,
  port?: number,
  configDir?: string
): Promise<{ pid: number; port: number }> {
  if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") {
    throw new Error("External process managers are disabled in Friday's embedded Android runtime.");
  }
''',
)
replace_once(
    "src/lib/acp/manager.ts",
    '''  spawn(agentId: string, options: AcpSpawnOptions = {}): AcpSession {
    options = parseSpawnOptions(options);
''',
    '''  spawn(agentId: string, options: AcpSpawnOptions = {}): AcpSession {
    if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") {
      throw new Error("ACP child processes are not available in Friday's embedded Android runtime.");
    }
    options = parseSpawnOptions(options);
''',
)
replace_once(
    "src/lib/skills/sandbox.ts",
    '''  async run(
    image: string,
    command: string[],
    env: Record<string, string> = {},
    configOverride: Partial<SandboxConfig> = {}
  ): Promise<SandboxResult> {
''',
    '''  async run(
    image: string,
    command: string[],
    env: Record<string, string> = {},
    configOverride: Partial<SandboxConfig> = {}
  ): Promise<SandboxResult> {
    if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") {
      throw new Error("Container-based skill sandboxes are disabled in Friday's embedded Android runtime.");
    }
''',
)
replace_once(
    "src/lib/opencodeFreeRelay.ts",
    '''export async function startOpencodeFreeRelay(): Promise<RelayStartResult> {
''',
    '''export async function startOpencodeFreeRelay(): Promise<RelayStartResult> {
  if (process.env.FRIDAY_ANDROID_EMBEDDED === "1") return { status: "disabled" };
''',
)

print("OmniRoute Android mobile profile patches applied.")
