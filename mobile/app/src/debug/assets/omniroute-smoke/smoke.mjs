import { createServer } from "node:http";
import { DatabaseSync } from "node:sqlite";
import { mkdirSync } from "node:fs";
import { join } from "node:path";
import { homedir, tmpdir } from "node:os";

const dataDirectory = process.env.DATA_DIR;
mkdirSync(dataDirectory, { recursive: true });

const database = new DatabaseSync(join(dataDirectory, "runtime-smoke.sqlite"));
database.exec(
  "CREATE TABLE IF NOT EXISTS runtime_probe (id INTEGER PRIMARY KEY, value TEXT NOT NULL)"
);
database.prepare(
  "INSERT OR REPLACE INTO runtime_probe (id, value) VALUES (1, ?)"
).run("sqlite-ok");
const sqliteValue = database.prepare(
  "SELECT value FROM runtime_probe WHERE id = 1"
).get().value;

const host = process.env.HOSTNAME || "127.0.0.1";
const port = Number(process.env.PORT || "20128");
const server = createServer((_request, response) => {
  response.writeHead(200, { "content-type": "application/json; charset=utf-8" });
  response.end(JSON.stringify({
    platform: process.platform,
    version: process.version,
    mobile: process.versions.mobile ?? null,
    cwd: process.cwd(),
    home: homedir(),
    tmp: tmpdir(),
    sqlite: sqliteValue
  }));
});

server.listen(port, host);
process.on("SIGTERM", () => {
  server.close(() => {
    database.close();
    process.exit(0);
  });
});
