-- Đồng bộ lại các sequence SERIAL với max(id) thực tế.
-- Dữ liệu được chèn tay / import dump khiến sequence thấp hơn max(id) -> insert mới bị "duplicate key ... _pkey".
DO $$
DECLARE
    r RECORD;
    next_val BIGINT;
BEGIN
    FOR r IN
        SELECT c.oid::regclass AS seq, t.relname AS tbl, a.attname AS col
        FROM pg_depend d
        JOIN pg_class c ON c.oid = d.objid AND c.relkind = 'S'
        JOIN pg_class t ON t.oid = d.refobjid
        JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = d.refobjsubid
        WHERE d.deptype = 'a' AND d.classid = 'pg_class'::regclass
    LOOP
        EXECUTE format('SELECT COALESCE(MAX(%I), 0) FROM %I', r.col, r.tbl) INTO next_val;
        IF next_val > 0 THEN
            PERFORM setval(r.seq, next_val, true);
        ELSE
            PERFORM setval(r.seq, 1, false);
        END IF;
    END LOOP;
END $$;
