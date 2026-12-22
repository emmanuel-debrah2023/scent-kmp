-- Supabase serves the public schema through its Data API, so a table without row level security
-- can be read and written with the project's public key, bypassing the Ktor server.
--
-- There are deliberately no policies: with none, every role is denied except the table owner and
-- roles with BYPASSRLS. Ktor connects as the owner, so its queries are unaffected. Do not use
-- FORCE ROW LEVEL SECURITY, which would apply the denial to the owner too.

ALTER TABLE public.ask_quota_usage ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.decants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fragrance_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fragrance_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fragrances ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listing_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.media_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.media_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_fragrances ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_hashtags ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_listings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reviews ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_fragrance_collection ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;

-- flyway_schema_history is handled in afterMigrate__Protect_flyway_history.sql. Altering it here
-- hangs startup: Flyway holds a lock on it from another connection while a migration runs.
