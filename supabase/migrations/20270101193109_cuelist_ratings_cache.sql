-- What the critics made of a title, kept so the catalogue behind it is asked once
-- for everybody rather than once per person.
--
-- The budget is a thousand OMDb requests a day shared by every install of the app,
-- and what people search for is overwhelmingly the same few thousand popular films.
-- Caching by the TMDB id means the second person to search for a title, and the
-- thousandth, cost nothing at all.
create table if not exists public.cuelist_ratings (
  -- "movie/27205" or "tv/1396": the id the app already holds, so nothing has to be
  -- resolved twice on the way in.
  source_id   text primary key,

  -- The IMDb id we resolved it to, kept so a later miss does not pay to find it again.
  imdb_id     text,

  -- Out of a hundred, both of them. Zero means asked and nobody had scored it, which
  -- is a real answer and worth keeping: it stops an obscure film being asked about
  -- every time somebody scrolls past it.
  tomato      smallint not null default 0,
  metacritic  smallint not null default 0,

  checked_at  timestamptz not null default now(),

  constraint cuelist_ratings_tomato_range check (tomato between 0 and 100),
  constraint cuelist_ratings_meta_range   check (metacritic between 0 and 100)
);

-- Refreshing the oldest entries first, if that is ever wanted.
create index if not exists cuelist_ratings_checked_at_idx
  on public.cuelist_ratings (checked_at);

-- Nobody reaches this table with a publishable key. The edge function holds the
-- service role and is the only thing that reads or writes it; the app only ever
-- sees the two numbers the function chooses to return.
alter table public.cuelist_ratings enable row level security;

revoke all on public.cuelist_ratings from anon, authenticated;
