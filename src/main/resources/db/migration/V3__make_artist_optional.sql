CREATE TABLE preorders_copy (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  artist TEXT NULL,
  album TEXT NOT NULL,
  shop TEXT,
  ordered_at TEXT,
  release_date TEXT,
  status TEXT DEFAULT 'preordered' NOT NULL,
  cover_url TEXT,
  article_url TEXT,
  order_url TEXT,
  notes TEXT,
  inserted_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

INSERT INTO preorders_copy
  (id, artist, album, shop, ordered_at, release_date, status, cover_url,
   article_url, order_url, notes, inserted_at, updated_at)
SELECT id, NULLIF(artist, ''), album, shop, ordered_at, release_date, status, cover_url,
       article_url, order_url, notes, inserted_at, updated_at
FROM preorders;

-- A removed preorder must not make its ID available again, even if the table is now empty.
UPDATE sqlite_sequence
SET seq = max(seq, coalesce((SELECT seq FROM sqlite_sequence WHERE name = 'preorders'), seq))
WHERE name = 'preorders_copy';

INSERT INTO sqlite_sequence (name, seq)
SELECT 'preorders_copy', seq FROM sqlite_sequence
WHERE name = 'preorders'
  AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'preorders_copy');

DROP TABLE preorders;
ALTER TABLE preorders_copy RENAME TO preorders;

CREATE UNIQUE INDEX preorders_artist_album_index ON preorders ((coalesce(artist, '')), album);
CREATE INDEX preorders_status_index ON preorders (status);
