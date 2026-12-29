import assert from "node:assert/strict";
import {spawnSync} from "node:child_process";
import {randomBytes, randomUUID} from "node:crypto";
import {mkdtempSync, readFileSync, rmSync, writeFileSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {DatabaseSync} from "node:sqlite";
import {after, before, test} from "node:test";
import {crc32} from "node:zlib";

const root = new URL("../../../", import.meta.url);
const scratch = mkdtempSync(join(tmpdir(), "presswerk-sqlite-import-"));
const override = join(scratch, "compose.yml");
const project = `presswerk-import-test-${randomUUID()}`;
const compose = ["compose", "-p", project, "-f", "docker-compose.yml", "-f", override];
const env = {...process.env, PRESSWERK_DB_PASSWORD: "import-test-only", DATABASE_PASSWORD: "import-test-only", PGPASSWORD: "import-test-only"};
const postgresMigrations = ["V1__create_orders_and_client_config.sql", "V2__allow_duplicate_orders.sql"].map(name => ({
    name,
    sql: readFileSync(new URL(`src/main/resources/db/migration/postgresql/${name}`, root), "utf8")
}));
const sqliteSchema = readFileSync(new URL("../resources/sqlite/v0.12.0.sql", import.meta.url), "utf8");
let address;

function command(program, args) {
    const result = spawnSync(program, args, {cwd: root, env, encoding: "utf8"});
    assert.ifError(result.error);
    return result;
}

function success(program, args) {
    const result = command(program, args);
    assert.equal(result.status, 0, result.stderr);
    return result.stdout.trim();
}

function url(database) {
    return `postgresql://${address}/${database}`;
}

function sql(database, statement) {
    return success("psql", ["-XqAtw", "-v", "ON_ERROR_STOP=1", "-U", "presswerk", "-d", url(database), "-c", statement]);
}

function importFile(file, database) {
    return command("node", ["mise-tasks/db/import", file, url(database), "presswerk"]);
}

function createTarget(database, schema = "public", migrations = postgresMigrations) {
    sql("postgres", `CREATE DATABASE ${database}`);
    const setup = schema === "public" ? "" : `CREATE SCHEMA ${schema}; SET search_path TO ${schema};`;
    const history = migrations.map(({name, sql}, index) =>
        `('${index + 1}', 'SQL', '${name}', ${crc32(sql.replace(/[\r\n]/g, "")) | 0}, true)`);
    sql(database, `${setup}
        ${migrations.map(migration => migration.sql).join("\n")}
        CREATE TABLE flyway_schema_history (version text, type text, script text, checksum int, success boolean);
        INSERT INTO flyway_schema_history VALUES ${history.join(", ")};
    `);
}

before(() => {
    writeFileSync(override, "services:\n  db:\n    ports: ['127.0.0.1::5432']\n");
    success("docker", [...compose, "up", "-d", "--wait", "db"]);
    address = success("docker", [...compose, "port", "db", "5432"]);
});

after(() => {
    try {
        success("docker", [...compose, "down", "--volumes"]);
    } finally {
        rmSync(scratch, {recursive: true, force: true});
    }
});

function source(name, change = () => {}) {
    const file = join(scratch, `${name}.db`);
    const sqlite = new DatabaseSync(file);
    try {
        sqlite.exec(sqliteSchema);
        sqlite.exec(`
            INSERT INTO orders (id, artist, album, price, version, preorder, ordered_at, release_date, inserted_at, updated_at)
            VALUES (9007199254740993, 'Artist', 'Album', 999999999.99, 3, 1, '2026-10-02', '2027-01-05',
                    '2026-10-02 13:14:15.123456789', '2026-10-03T13:14:15.012Z'),
                   (9007199254740994, 'artist', 'Album', NULL, 1, 0, NULL, '0000-02-29',
                    '2026-10-02T13:14:15Z', '2026-10-03 14:15:16');
            UPDATE sqlite_sequence SET seq = 9007199254740999 WHERE name = 'orders';
            UPDATE client_config SET value = 'USD', version = 4 WHERE key = 'currency';
        `);
        change(sqlite);
    } finally {
        sqlite.close();
    }
    return file;
}

for (const [name, checksum] of Object.entries({release: 1690461753, alternate: -1508791703})) {
    test(`imports the v0.12.0 snapshot with the ${name} V7 checksum`, () => {
        const file = source(name, db => db.exec(`UPDATE flyway_schema_history SET checksum = ${checksum} WHERE version = '7'`));
        const original = readFileSync(file);
        const target = `import_${name}`;
        createTarget(target);
        sql("postgres", `ALTER DATABASE ${target} SET timezone TO 'Pacific/Auckland'`);

        const result = importFile(file, target);

        assert.equal(result.status, 0, result.stderr);
        assert.match(result.stdout, /Imported 2 orders and 2 settings\. Next order ID: 9007199254741000/);
        assert.deepEqual(readFileSync(file), original);
        assert.equal(sql(target, "SELECT id, artist, price, version, preorder FROM orders ORDER BY id"),
            "9007199254740993|Artist|999999999.99|3|t\n9007199254740994|artist||1|f");
        assert.equal(sql(target, `
            SELECT ordered_at, release_date, inserted_at AT TIME ZONE 'UTC', updated_at AT TIME ZONE 'UTC'
            FROM orders ORDER BY id
        `), "2026-10-02|2027-01-05|2026-10-02 13:14:15.123457|2026-10-03 13:14:15.012\n"
            + "|0001-02-29 BC|2026-10-02 13:14:15|2026-10-03 14:15:16");
        assert.equal(sql(target, "SELECT value, version FROM client_config WHERE key = 'currency'"), "USD|4");
        assert.equal(sql(target, `
            INSERT INTO orders (album, inserted_at, updated_at) VALUES ('New order', '2026-10-02T13:14:15Z', '2026-10-02T13:14:15Z')
            RETURNING id
        `), "9007199254741000");
    });
}

test("imports a long album title without truncating it", () => {
    const album = randomBytes(4096).toString("hex");
    const file = source("long-album", db => {
        const update = db.prepare("UPDATE orders SET album = ? WHERE id = 9007199254740993");
        update.setReadBigInts(true);
        update.run(album);
    });
    const target = "import_long_album";
    createTarget(target);

    const result = importFile(file, target);

    assert.equal(result.status, 0, result.stderr);
    assert.equal(sql(target, "SELECT album FROM orders WHERE id = 9007199254740993"), album);
});

test("rejects schema drift in SQLite", () => {
    const file = source("wrong-source", db => db.exec("DROP INDEX orders_status_index"));
    const result = importFile(file, "postgres");
    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /Expected the Presswerk SQLite V7 schema/);
});

test("rejects a different SQLite V7 checksum", () => {
    const file = source("wrong-checksum", db => db.exec("UPDATE flyway_schema_history SET checksum = 123 WHERE version = '7'"));
    const result = importFile(file, "postgres");
    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /Unexpected SQLite migration history/);
});

test("preserves existing orders and IDs when removing the duplicate constraint", () => {
    const target = "upgrade_existing_orders";
    const [initial, upgrade] = postgresMigrations;
    createTarget(target, "public", [initial]);
    const insert = `INSERT INTO orders (artist, album, notes, inserted_at, updated_at)
                    VALUES ('Artist', 'Album', 'Original pressing', now(), now()) RETURNING id`;
    const originalId = sql(target, insert);

    sql(target, upgrade.sql);

    const duplicateId = sql(target, insert.replace("Original pressing", "Replacement pressing"));
    assert.notEqual(duplicateId, originalId);
    assert.equal(sql(target, "SELECT id, artist, album, notes FROM orders ORDER BY id"),
        `${originalId}|Artist|Album|Original pressing\n${duplicateId}|Artist|Album|Replacement pressing`);
});

test("rejects a PostgreSQL target with an unexpected unique index", () => {
    const file = source("wrong-target");
    createTarget("import_wrong_index");
    sql("import_wrong_index", `
        CREATE UNIQUE INDEX orders_artist_album_key ON orders ((coalesce(artist, '')), album);
    `);

    const result = importFile(file, "import_wrong_index");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /does not have the expected Presswerk schema/);
    assert.equal(sql("import_wrong_index", "SELECT count(*) FROM orders"), "0");
});

test("reports that a target initialized only in another schema needs public", () => {
    const file = source("custom-schema");
    createTarget("import_custom_schema", "music");

    const result = importFile(file, "import_custom_schema");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /must be initialized by Presswerk in the public schema/);
    assert.equal(sql("import_custom_schema", "SELECT count(*) FROM music.orders"), "0");
});

test("refuses to merge with an existing PostgreSQL installation", () => {
    const file = source("used-target");
    createTarget("import_used");
    sql("import_used", "UPDATE client_config SET value = 'de', version = 2 WHERE key = 'language'");

    const result = importFile(file, "import_used");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /requires an unused Presswerk PostgreSQL database/);
    assert.equal(sql("import_used", "SELECT value, version FROM client_config WHERE key = 'language'"), "de|2");
});

test("reports the order and field containing U+0000 before connecting", () => {
    const file = source("nul-order", db => db.exec("UPDATE orders SET notes = 'A' || char(0) || 'B' WHERE id = 9007199254740993"));

    const result = importFile(file, "postgres");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /^SQLite order 9007199254740993: notes contains U\+0000\./);
});

test("reports the setting and field containing U+0000 before connecting", () => {
    const file = source("nul-setting", db => db.exec("UPDATE client_config SET value = 'USD' || char(0) WHERE key = 'currency'"));

    const result = importFile(file, "postgres");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /^SQLite setting "currency": value contains U\+0000\./);
});

test("rolls back all rows when PostgreSQL rejects a setting", () => {
    const file = source("rollback", db => db.exec("UPDATE client_config SET version = 1.5 WHERE key = 'currency'"));
    createTarget("import_rollback");

    const result = importFile(file, "import_rollback");

    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /invalid input syntax for type bigint/);
    assert.equal(sql("import_rollback", "SELECT count(*) FROM orders"), "0");
    assert.equal(sql("import_rollback", "SELECT value, version FROM client_config WHERE key = 'currency'"), "EUR|1");
    assert.equal(sql("import_rollback", "SELECT last_value, is_called FROM orders_id_seq"), "1|f");
});
