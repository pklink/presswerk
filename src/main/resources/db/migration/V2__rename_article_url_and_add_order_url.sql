ALTER TABLE preorders RENAME COLUMN external_url TO article_url;
ALTER TABLE preorders ADD COLUMN order_url TEXT;
