CREATE TABLE "schema_migrations" ("version" INTEGER PRIMARY KEY, "inserted_at" TEXT);
INSERT INTO "schema_migrations" VALUES (20261002151956, '2026-10-02T15:19:56Z'), (20261003000000, '2026-10-03T00:00:00Z'), (20261003160000, '2026-10-03T16:00:00Z');
CREATE TABLE "preorders" ("id" INTEGER PRIMARY KEY AUTOINCREMENT, "artist" TEXT NULL, "album" TEXT NOT NULL, "shop" TEXT, "ordered_at" TEXT, "release_date" TEXT, "status" TEXT DEFAULT 'preordered' NOT NULL, "cover_url" TEXT, "article_url" TEXT, "order_url" TEXT, "notes" TEXT, "inserted_at" TEXT NOT NULL, "updated_at" TEXT NOT NULL);
CREATE UNIQUE INDEX "preorders_artist_album_index" ON "preorders" ((coalesce(artist, '')), "album");
CREATE INDEX "preorders_status_index" ON "preorders" ("status");
INSERT INTO "preorders" VALUES (41, NULL, 'Existing album', 'Shop', '2026-10-02', '2026-11-12', 'shipped', 'https://example.org/cover.png', 'https://example.org/article', 'https://example.org/order', 'First pressing', '2026-10-02T13:14:15Z', '2026-10-03 14:15:16');
UPDATE "sqlite_sequence" SET seq = 123 WHERE name = 'preorders';
