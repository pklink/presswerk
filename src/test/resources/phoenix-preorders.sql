CREATE TABLE "schema_migrations" ("version" INTEGER PRIMARY KEY, "inserted_at" TEXT);
INSERT INTO "schema_migrations" VALUES (20261002151956, '2026-10-02T15:19:56Z'), (20261003000000, '2026-10-03T00:00:00Z'), (20261003160000, '2026-10-03T16:00:00Z'), (20261010104721, '2026-10-10T10:47:21Z');
CREATE TABLE "preorders" ("id" INTEGER PRIMARY KEY AUTOINCREMENT, "artist" TEXT NULL, "album" TEXT NOT NULL, "shop" TEXT, "ordered_at" TEXT, "release_date" TEXT, "status" TEXT DEFAULT 'preordered' NOT NULL, "cover_url" TEXT, "article_url" TEXT, "order_url" TEXT, "notes" TEXT, "inserted_at" TEXT NOT NULL, "updated_at" TEXT NOT NULL, "price" DECIMAL(10,2));
CREATE UNIQUE INDEX "preorders_artist_album_index" ON "preorders" ((coalesce(artist, '')), "album");
CREATE INDEX "preorders_status_index" ON "preorders" ("status");
INSERT INTO "preorders" VALUES (41, NULL, 'Existing album', NULL, '2026-10-02', NULL, 'shipped', NULL, NULL, NULL, 'First pressing', '2026-10-02T13:14:15Z', '2026-10-03 14:15:16', 12.30);
