CREATE TABLE client_config (
    key TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL,
    version INTEGER NOT NULL CHECK (version > 0)
);

INSERT INTO client_config (key, value, version)
VALUES ('language', 'en', 1), ('currency', 'EUR', 1);
