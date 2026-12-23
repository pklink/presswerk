CREATE TABLE "preorders" (
  "id" INTEGER PRIMARY KEY AUTOINCREMENT,
  "artist" TEXT NULL,
  "album" TEXT NOT NULL,
  "shop" TEXT,
  "ordered_at" TEXT,
  "release_date" TEXT,
  "status" TEXT DEFAULT 'preordered' NOT NULL,
  "cover_url" TEXT,
  "article_url" TEXT,
  "order_url" TEXT,
  "notes" TEXT,
  "inserted_at" TEXT NOT NULL,
  "updated_at" TEXT NOT NULL,
  "price" DECIMAL(10,2)
);

CREATE UNIQUE INDEX "preorders_artist_album_index" ON "preorders" ((coalesce(artist, '')), "album");
CREATE INDEX "preorders_status_index" ON "preorders" ("status");
