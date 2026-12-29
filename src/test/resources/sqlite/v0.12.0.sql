CREATE TABLE orders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    artist TEXT NULL,
    album TEXT NOT NULL,
    shop TEXT,
    ordered_at TEXT,
    release_date TEXT,
    status TEXT DEFAULT 'ordered' NOT NULL,
    cover_url TEXT,
    article_url TEXT,
    order_url TEXT,
    notes TEXT,
    inserted_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    price DECIMAL(10,2),
    version INTEGER NOT NULL DEFAULT 1,
    preorder INTEGER NOT NULL DEFAULT 0 CHECK (preorder IN (0, 1))
);

CREATE UNIQUE INDEX orders_artist_album_index ON orders ((coalesce(artist, '')), album);
CREATE INDEX orders_status_index ON orders (status);

CREATE TABLE client_config (
    key TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL,
    version INTEGER NOT NULL CHECK (version > 0)
);

INSERT INTO client_config (key, value, version) VALUES ('language', 'en', 1), ('currency', 'EUR', 1);

CREATE TABLE flyway_schema_history (
    installed_rank INTEGER,
    version TEXT,
    type TEXT,
    checksum INTEGER,
    success INTEGER
);

INSERT INTO flyway_schema_history VALUES
    (1, '1', 'SQL', 1195265508, 1),
    (2, '2', 'SQL', 1942399770, 1),
    (3, '3', 'SQL', -995263325, 1),
    (4, '4', 'SQL', 1273382187, 1),
    (5, '5', 'SQL', -1356821458, 1),
    (6, '6', 'SQL', 355574682, 1),
    (7, '7', 'SQL', 1690461753, 1);
