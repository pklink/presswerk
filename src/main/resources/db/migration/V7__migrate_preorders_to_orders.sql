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

INSERT INTO orders (id, artist, album, shop, ordered_at, release_date, status, cover_url, article_url,
                    order_url, notes, inserted_at, updated_at, price, version, preorder)
SELECT id, artist, album, shop, ordered_at, release_date,
       CASE lower(status) WHEN 'preordered' THEN 'ordered' ELSE status END,
       cover_url, article_url, order_url, notes, inserted_at, updated_at, price, version, 1
FROM preorders;

-- Preserve the highest issued ID even if the corresponding order was deleted.
UPDATE sqlite_sequence
SET seq = max(seq, coalesce((SELECT seq FROM sqlite_sequence WHERE name = 'preorders'), seq))
WHERE name = 'orders';

INSERT INTO sqlite_sequence (name, seq)
SELECT 'orders', seq FROM sqlite_sequence
WHERE name = 'preorders'
  AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'orders');

DROP TABLE preorders;
CREATE UNIQUE INDEX orders_artist_album_index ON orders ((coalesce(artist, '')), album);
CREATE INDEX orders_status_index ON orders (status);
