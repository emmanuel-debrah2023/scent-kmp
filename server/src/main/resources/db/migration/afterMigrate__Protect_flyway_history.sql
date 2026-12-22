-- Flyway callback: runs at the end of every startup migration, once Flyway has released its lock on
-- flyway_schema_history. It cannot be a versioned migration (see V4__Enable_row_level_security.sql).
--
-- The check avoids taking an exclusive lock on every startup when there is nothing to change.
DO $$
BEGIN
    IF NOT (SELECT relrowsecurity FROM pg_class WHERE oid = 'public.flyway_schema_history'::regclass) THEN
        ALTER TABLE public.flyway_schema_history ENABLE ROW LEVEL SECURITY;
    END IF;
END
$$;
