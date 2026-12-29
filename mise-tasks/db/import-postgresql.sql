DO $$
BEGIN
    IF to_regclass('public.orders') IS NULL OR to_regclass('public.client_config') IS NULL
        OR to_regclass('public.flyway_schema_history') IS NULL OR to_regclass('public.orders_id_seq') IS NULL THEN
        RAISE EXCEPTION 'The PostgreSQL target must be initialized by Presswerk in the public schema.';
    END IF;
END
$$;

LOCK TABLE public.orders, public.client_config, public.flyway_schema_history IN ACCESS EXCLUSIVE MODE;

-- Compare the target to temporary tables built from the same migrations the backend uses.
CREATE TEMP VIEW import_schema AS
SELECT t.oid AS table_id, jsonb_build_array(
    t.relkind, t.relrowsecurity, t.relhasrules, t.relhastriggers,
    (SELECT jsonb_agg(jsonb_build_array(a.attname, a.atttypid, a.atttypmod, a.attcollation,
                                      a.attnotnull, a.attidentity, a.attgenerated,
                                      pg_get_expr(d.adbin, d.adrelid)) ORDER BY a.attnum)
     FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
     WHERE a.attrelid = t.oid AND a.attnum > 0 AND NOT a.attisdropped),
    (SELECT jsonb_agg(pg_get_constraintdef(c.oid) ORDER BY c.conname)
     FROM pg_constraint c WHERE c.conrelid = t.oid),
    (SELECT jsonb_agg(jsonb_build_array(i.relname, i.relam, x.indisunique, x.indisvalid, x.indisready,
                                      x.indcollation, x.indclass, x.indoption, x.indnullsnotdistinct,
                                      x.indnkeyatts, pg_get_expr(x.indpred, t.oid),
                                      ARRAY(SELECT pg_get_indexdef(i.oid, n, false)
                                            FROM generate_series(1, x.indnatts) n)) ORDER BY i.relname)
     FROM pg_index x JOIN pg_class i ON i.oid = x.indexrelid WHERE x.indrelid = t.oid)
) AS definition
FROM pg_class t;

DO $$
BEGIN
    IF EXISTS (
            WITH expected(version, script, checksum) AS (VALUES EXPECTED_MIGRATIONS),
                 applied AS (
                     SELECT version, script, checksum FROM public.flyway_schema_history WHERE version IS NOT NULL
                 )
            (SELECT * FROM expected EXCEPT ALL SELECT * FROM applied)
            UNION ALL
            (SELECT * FROM applied EXCEPT ALL SELECT * FROM expected)
        )
        OR EXISTS (SELECT 1 FROM public.flyway_schema_history WHERE version IS NOT NULL AND type IS DISTINCT FROM 'SQL')
        OR EXISTS (SELECT 1 FROM public.flyway_schema_history WHERE success IS NOT TRUE)
        OR EXISTS (
            SELECT 1 FROM (VALUES ('public.orders'::regclass, 'pg_temp.orders'::regclass),
                                  ('public.client_config'::regclass, 'pg_temp.client_config'::regclass)) pair(actual, expected)
            JOIN pg_temp.import_schema a ON a.table_id = pair.actual
            JOIN pg_temp.import_schema e ON e.table_id = pair.expected
            WHERE a.definition IS DISTINCT FROM e.definition
        )
        OR EXISTS (
            SELECT 1 FROM pg_inherits WHERE inhrelid IN ('public.orders'::regclass, 'public.client_config'::regclass)
                                        OR inhparent IN ('public.orders'::regclass, 'public.client_config'::regclass)
        )
        OR pg_get_serial_sequence('public.orders', 'id') IS DISTINCT FROM 'public.orders_id_seq'
        OR (SELECT to_jsonb(s) - 'seqrelid' FROM pg_sequence s WHERE seqrelid = 'public.orders_id_seq'::regclass)
           IS DISTINCT FROM
           (SELECT to_jsonb(s) - 'seqrelid' FROM pg_sequence s WHERE seqrelid = 'pg_temp.orders_id_seq'::regclass) THEN
        RAISE EXCEPTION 'The PostgreSQL target does not have the expected Presswerk schema in public.';
    END IF;

    IF EXISTS (SELECT 1 FROM public.orders)
        OR NOT (SELECT last_value = 1 AND NOT is_called FROM public.orders_id_seq)
        OR EXISTS ((SELECT * FROM public.client_config EXCEPT SELECT * FROM pg_temp.client_config)
                   UNION ALL (SELECT * FROM pg_temp.client_config EXCEPT SELECT * FROM public.client_config)) THEN
        RAISE EXCEPTION 'Import requires an unused Presswerk PostgreSQL database.';
    END IF;
END
$$;
