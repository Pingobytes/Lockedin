-- LockedIn shared home: one shopping list and one chore list for the people you live with.
-- Run after lockedin.sql. Free, no Pro needed. The app reads it only through the li_home* functions.
-- Leaving, or deleting your data (li_delete), takes you out. The home goes away with its last person.

create table if not exists lockedin.homes (
  id         bigint generated always as identity primary key,
  name       text not null check (char_length(name) between 1 and 24),
  code       text not null unique,
  created_at timestamptz not null default now()
);

create table if not exists lockedin.home_members (
  user_id   uuid primary key references lockedin.users(id) on delete cascade,
  home_id   bigint not null references lockedin.homes(id) on delete cascade,
  joined_at timestamptz not null default now()
);
create index if not exists home_members_home on lockedin.home_members (home_id);

create table if not exists lockedin.home_items (
  id         bigint generated always as identity primary key,
  home_id    bigint not null references lockedin.homes(id) on delete cascade,
  kind       text not null check (kind in ('shop', 'chore')),
  name       text not null check (char_length(name) between 1 and 60),
  every      int not null default 7 check (every between 1 and 365),
  -- Shopping: ticked. Chores: the day it was done, and the day before that for an undo.
  done       boolean not null default false,
  day        date,
  before     date,
  by_id      uuid references lockedin.users(id) on delete set null,
  created_at timestamptz not null default now()
);
create unique index if not exists home_items_one on lockedin.home_items (home_id, kind, lower(name));
create index if not exists home_items_by on lockedin.home_items (by_id);

alter table lockedin.homes enable row level security;
alter table lockedin.home_members enable row level security;
alter table lockedin.home_items enable row level security;

create or replace function lockedin.on_home_left() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  delete from lockedin.homes h where h.id = old.home_id
    and not exists (select 1 from lockedin.home_members m where m.home_id = old.home_id);
  return null;
end $$;
create or replace trigger li_home_left after delete on lockedin.home_members for each row execute function lockedin.on_home_left();

create or replace function lockedin.home_view(p_me uuid) returns jsonb
language sql stable set search_path = '' as $$
  select jsonb_build_object('id', h.id, 'name', h.name, 'code', h.code,
    'members', (select jsonb_agg(jsonb_build_object('name', u.name, 'emoji', u.emoji, 'me', u.id = p_me) order by m.joined_at, u.id)
                  from lockedin.home_members m join lockedin.users u on u.id = m.user_id where m.home_id = h.id),
    'items', coalesce((select jsonb_agg(jsonb_build_object('kind', i.kind, 'name', i.name, 'every', i.every, 'done', i.done, 'day', i.day,
                         'by', b.name, 'by_emoji', b.emoji, 'by_me', coalesce(b.id = p_me, false)) order by i.id)
                  from lockedin.home_items i left join lockedin.users b on b.id = i.by_id where i.home_id = h.id), '[]'::jsonb))
  from lockedin.home_members me join lockedin.homes h on h.id = me.home_id where me.user_id = p_me
$$;

-- My home with its lists, or null.
create or replace function public.li_home(p_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret);
begin return lockedin.home_view(v); end $$;

-- With a code: join that home. Without: make a new one.
create or replace function public.li_home_open(p_secret text, p_name text, p_code text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret); h bigint; c text; i int := 0;
begin
  perform 1 from lockedin.users where id = v for update;
  if exists (select 1 from lockedin.home_members where user_id = v) then raise exception 'You are in a home already'; end if;
  if coalesce(trim(p_code), '') <> '' then
    select id into h from lockedin.homes where code = upper(trim(p_code)) for update;
    if h is null then raise exception 'No home has that code'; end if;
    if (select count(*) from lockedin.home_members where home_id = h) >= 10 then raise exception 'That home is full'; end if;
  else
    loop
      c := upper(substr(translate(encode(extensions.gen_random_bytes(12), 'base64'), '+/=0O1Il', ''), 1, 8));
      exit when char_length(c) = 8 and not exists (select 1 from lockedin.homes where code = c);
      i := i + 1; if i > 20 then raise exception 'code'; end if;
    end loop;
    insert into lockedin.homes (name, code) values (left(coalesce(nullif(trim(p_name), ''), 'Our home'), 24), c) returning id into h;
  end if;
  insert into lockedin.home_members (user_id, home_id) values (v, h);
  return lockedin.home_view(v);
end $$;

create or replace function public.li_home_leave(p_secret text) returns void
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret);
begin delete from lockedin.home_members where user_id = v; end $$;

-- Changes from one phone, in order. A phone can keep them while it has no internet, so each one names its item
-- by kind and name, and the same change two times does nothing the second time.
-- [{"op":"add","kind":"shop","name":"Milk"}, {"op":"tick","kind":"chore","name":"Dishes","done":true,"day":"2026-12-22"},
--  {"op":"remove","kind":"shop","name":"Milk"}, {"op":"clear"}, {"op":"name","name":"Home"}]
create or replace function public.li_home_put(p_secret text, p_ops jsonb) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret); h bigint; o jsonb; k text; n text; d date; yes boolean;
begin
  select home_id into h from lockedin.home_members where user_id = v;
  if h is null then raise exception 'You are not in a home'; end if;
  if jsonb_typeof(p_ops) is distinct from 'array' or jsonb_array_length(p_ops) > 200 then raise exception 'Too many changes at once'; end if;
  perform 1 from lockedin.homes where id = h for update;
  for o in select value from jsonb_array_elements(p_ops) loop
    k := o->>'kind';
    n := left(trim(regexp_replace(coalesce(o->>'name', ''), '\s+', ' ', 'g')), 60);
    yes := coalesce(o->>'done', '') = 'true';
    case o->>'op'
      when 'add' then
        if n <> '' and k in ('shop', 'chore') then
          update lockedin.home_items set done = false, by_id = v where home_id = h and kind = k and k = 'shop' and lower(name) = lower(n) and done;
          if (select count(*) from lockedin.home_items where home_id = h and kind = k) < 150 then
            insert into lockedin.home_items (home_id, kind, name, every, by_id)
            values (h, k, n, least(greatest(case when o->>'every' ~ '^\d{1,3}$' then (o->>'every')::int else 7 end, 1), 365), v) on conflict do nothing;
          end if;
        end if;
      when 'tick' then
        if k = 'shop' then
          update lockedin.home_items set done = yes, by_id = v where home_id = h and kind = 'shop' and lower(name) = lower(n) and done <> yes;
        elsif k = 'chore' and o->>'day' ~ '^\d{4}-\d{2}-\d{2}$' then
          -- The day comes from the phone. It can be one day away from the day of the server, and older when the phone was offline.
          d := least((o->>'day')::date, (now() at time zone 'utc')::date + 1);
          if yes then
            update lockedin.home_items set before = day, day = d, by_id = v where home_id = h and kind = 'chore' and lower(name) = lower(n) and (day is null or day < d);
          else
            update lockedin.home_items set day = before, before = null, by_id = null where home_id = h and kind = 'chore' and lower(name) = lower(n) and day = d;
          end if;
        end if;
      when 'remove' then delete from lockedin.home_items where home_id = h and kind = k and lower(name) = lower(n);
      when 'clear' then delete from lockedin.home_items where home_id = h and kind = 'shop' and done;
      when 'name' then if n <> '' then update lockedin.homes set name = left(n, 24) where id = h; end if;
      else null;
    end case;
  end loop;
  return lockedin.home_view(v);
end $$;

revoke all on function lockedin.on_home_left(), lockedin.home_view(uuid) from public, anon, authenticated;
revoke all on function public.li_home(text), public.li_home_open(text, text, text), public.li_home_leave(text), public.li_home_put(text, jsonb)
  from public, anon, authenticated;
grant execute on function public.li_home(text), public.li_home_open(text, text, text), public.li_home_leave(text), public.li_home_put(text, jsonb) to anon;
