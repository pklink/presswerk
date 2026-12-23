CREATE TABLE preorders (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  artist TEXT NOT NULL,
  album TEXT NOT NULL,
  shop TEXT,
  ordered_at TEXT,
  release_date TEXT,
  status TEXT DEFAULT 'preordered' NOT NULL,
  cover_url TEXT,
  external_url TEXT,
  notes TEXT,
  inserted_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE UNIQUE INDEX preorders_artist_album_index ON preorders (artist, album);
CREATE INDEX preorders_status_index ON preorders (status);
