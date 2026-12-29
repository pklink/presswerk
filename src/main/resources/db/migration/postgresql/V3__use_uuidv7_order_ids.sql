DO $$
BEGIN
    IF current_setting('server_version_num')::integer < 190000 THEN
        RAISE EXCEPTION 'Upgrade to PostgreSQL 19 before migrating order IDs to UUIDv7.';
    END IF;
END
$$;

ALTER TABLE orders ALTER COLUMN id DROP IDENTITY;
ALTER TABLE orders ALTER COLUMN id TYPE UUID USING uuidv7();
ALTER TABLE orders ALTER COLUMN id SET DEFAULT uuidv7();
