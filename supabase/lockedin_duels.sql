-- LockedIn build 99: card duel. A player plays 5 to 10 of their cards, then a friend plays the same cards.
-- Same rules as lockedin.sql: private tables, and the app only calls public li_* functions.
-- Run it after lockedin.sql, lockedin_study.sql (lockedin.who) and lockedin_push.sql (lockedin.push). Safe to run again.
-- The server keeps the card text for 30 days at most. It deletes old duels on each duel call.
-- For the notices, deploy functions/li-push again: it must know the kind "duel".

create table if not exists lockedin.duels (
  id         bigint generated always as identity primary key,
  a          uuid not null references lockedin.users(id) on delete cascade,  -- who made it and played first
  b          uuid not null references lockedin.users(id) on delete cascade,
  key        uuid not null,                                                  -- from the phone: a second send makes no second duel
  cards      jsonb not null check (octet_length(cards::text) <= 24000),
  n          int  not null check (n between 5 and 10),
  a_score    int  not null,
  a_ms       int  not null check (a_ms between 1 and 3600000),
  b_score    int,                                                            -- null = the friend did not play yet
  b_ms       int  check (b_ms between 1 and 3600000),
  created_at timestamptz not null default now(),
  played_at  timestamptz,
  check (a <> b),
  check (a_score between 0 and n),
  check (b_score between 0 and n),
  check ((b_score is null) = (b_ms is null))
);
create unique index if not exists duels_key on lockedin.duels (a, key);
create index if not exists duels_b on lockedin.duels (b);
create index if not exists duels_created on lockedin.duels (created_at);
alter table lockedin.duels enable row level security;

-- One duel, as [p_me] sees it, without the cards. The other score shows only after the friend (b) played.
create or replace function lockedin.duel_view(d lockedin.duels, p_me uuid) returns jsonb
language sql stable set search_path = '' as $$
  select jsonb_build_object(
    'id', d.id, 'mine', d.a = p_me, 'friend_id', f.id, 'name', f.name, 'emoji', f.emoji, 'n', d.n,
    'ago', extract(epoch from now() - d.created_at)::int,
    'my_score', case when d.a = p_me then d.a_score else d.b_score end,
    'my_ms', case when d.a = p_me then d.a_ms else d.b_ms end,
    'their_score', case when d.b_score is null then null when d.a = p_me then d.b_score else d.a_score end,
    'their_ms', case when d.b_score is null then null when d.a = p_me then d.b_ms else d.a_ms end)
  from lockedin.users f where f.id = case when d.a = p_me then d.b else d.a end
$$;

-- Checks each card and keeps only the known parts: q, a, and for multiple choice o (choices) and c (the right one).
create or replace function lockedin.duel_cards(p_cards jsonb) returns jsonb
language plpgsql immutable set search_path = '' as $$
declare x jsonb; o jsonb; r jsonb := '[]'::jsonb; item jsonb; c int;
begin
  if p_cards is null or jsonb_typeof(p_cards) <> 'array' then raise exception 'bad cards'; end if;
  if octet_length(p_cards::text) > 24000 then raise exception 'These cards are too long'; end if;
  if jsonb_array_length(p_cards) not between 5 and 10 then raise exception 'A duel needs 5 to 10 cards'; end if;
  for x in select value from jsonb_array_elements(p_cards) loop
    if jsonb_typeof(x) <> 'object' or jsonb_typeof(x->'q') is distinct from 'string' or jsonb_typeof(x->'a') is distinct from 'string'
       or char_length(x->>'q') not between 1 and 500 or char_length(x->>'a') not between 1 and 500 then
      raise exception 'bad cards';
    end if;
    item := jsonb_build_object('q', x->>'q', 'a', x->>'a');
    o := x->'o';
    if o is not null and jsonb_typeof(o) <> 'null' then
      if jsonb_typeof(o) <> 'array' then raise exception 'bad cards'; end if;
      if jsonb_array_length(o) > 0 then
        if jsonb_array_length(o) not between 2 and 6
           or exists (select 1 from jsonb_array_elements(o) e where jsonb_typeof(e) <> 'string' or char_length(e #>> '{}') not between 1 and 200) then
          raise exception 'bad cards';
        end if;
        if jsonb_typeof(x->'c') is distinct from 'number' or (x->>'c') !~ '^[0-5]$' then raise exception 'bad cards'; end if;
        c := (x->>'c')::int;
        if c >= jsonb_array_length(o) then raise exception 'bad cards'; end if;
        item := item || jsonb_build_object('o', o, 'c', c);
      end if;
    end if;
    r := r || jsonb_build_array(item);
  end loop;
  return r;
end $$;

-- ---------------------------------------------------------------- public API

-- Send my cards and my result to a friend. Returns the duel id.
create or replace function public.li_duel_send(p_secret text, p_to uuid, p_key uuid, p_cards jsonb, p_score int, p_ms int) returns bigint
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret); r bigint; k jsonb;
begin
  delete from lockedin.duels where created_at < now() - interval '30 days';
  if p_key is null then raise exception 'bad key'; end if;
  perform pg_advisory_xact_lock(hashtext('lockedin.duel:' || v));
  select id into r from lockedin.duels where a = v and key = p_key;
  if r is not null then return r; end if;
  if not exists (select 1 from lockedin.friends where a = v and b = p_to) then raise exception 'Not your friend'; end if;
  k := lockedin.duel_cards(p_cards);
  if p_score is null or p_score < 0 or p_score > jsonb_array_length(k) or p_ms is null or p_ms not between 1 and 3600000 then
    raise exception 'bad result';
  end if;
  perform pg_advisory_xact_lock(hashtext('lockedin.duel:' || least(v, p_to) || greatest(v, p_to)));
  if (select count(*) from lockedin.duels where least(a, b) = least(v, p_to) and greatest(a, b) = greatest(v, p_to) and b_score is null) >= 3 then
    raise exception 'You two have 3 open duels. Finish one first.';
  end if;
  if (select count(*) from lockedin.duels where a = v and created_at > now() - interval '1 day') >= 20 then
    raise exception 'You sent 20 duels today. Try again tomorrow.';
  end if;
  insert into lockedin.duels (a, b, key, cards, n, a_score, a_ms)
  values (v, p_to, p_key, k, jsonb_array_length(k), p_score, p_ms) returning id into r;
  return r;
end $$;

-- My duels of the last 30 days, without card text.
create or replace function public.li_duel_list(p_secret text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.who(p_secret); r jsonb;
begin
  delete from lockedin.duels where created_at < now() - interval '30 days';
  select coalesce(jsonb_agg(lockedin.duel_view(d, v) order by d.id desc), '[]'::jsonb) into r
    from lockedin.duels d
   where v in (d.a, d.b) and exists (select 1 from lockedin.friends f where f.a = d.a and f.b = d.b);
  return r;
end $$;

-- The cards of one duel. Only its two players can read them.
create or replace function public.li_duel_cards(p_secret text, p_id bigint) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.who(p_secret); r jsonb;
begin
  delete from lockedin.duels where created_at < now() - interval '30 days';
  select d.cards into r from lockedin.duels d
   where d.id = p_id and v in (d.a, d.b) and exists (select 1 from lockedin.friends f where f.a = d.a and f.b = d.b);
  if r is null then raise exception 'This duel is over.'; end if;
  return r;
end $$;

-- The friend's result. One time only. The same result again is fine: the phone did not get the first answer.
create or replace function public.li_duel_submit(p_secret text, p_id bigint, p_score int, p_ms int) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v uuid := lockedin.me(p_secret); d lockedin.duels;
begin
  delete from lockedin.duels where created_at < now() - interval '30 days';
  select * into d from lockedin.duels where id = p_id and b = v for update;
  if d.id is null or not exists (select 1 from lockedin.friends f where f.a = d.a and f.b = d.b) then
    raise exception 'This duel is over.';
  end if;
  if p_score is null or p_score < 0 or p_score > d.n or p_ms is null or p_ms not between 1 and 3600000 then raise exception 'bad result'; end if;
  if d.b_score is not null then
    if d.b_score <> p_score or d.b_ms <> p_ms then raise exception 'You played this duel already.'; end if;
  else
    update lockedin.duels set b_score = p_score, b_ms = p_ms, played_at = now() where id = d.id returning * into d;
  end if;
  return lockedin.duel_view(d, v);
end $$;

-- ---------------------------------------------------------------- friends that part

-- Removing a friend deletes their duels too. A trigger, so that every version of li_remove_friend does it.
create or replace function lockedin.on_unfriend() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  delete from lockedin.duels where (a = old.a and b = old.b) or (a = old.b and b = old.a);
  return null;
end $$;
create or replace trigger li_duels_unfriend after delete on lockedin.friends for each row execute function lockedin.on_unfriend();

-- ---------------------------------------------------------------- notices (see lockedin_push.sql)

create or replace function lockedin.on_duel() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  perform lockedin.push(array[case when tg_op = 'INSERT' then new.b else new.a end], 'duel', true);
  return null;
end $$;
create or replace trigger li_push_new after insert on lockedin.duels for each row execute function lockedin.on_duel();
create or replace trigger li_push_answer after update of b_score on lockedin.duels for each row
  when (old.b_score is null and new.b_score is not null) execute function lockedin.on_duel();

revoke all on function lockedin.duel_view(lockedin.duels, uuid), lockedin.duel_cards(jsonb), lockedin.on_unfriend(), lockedin.on_duel()
  from public, anon, authenticated;
revoke all on function public.li_duel_send(text, uuid, uuid, jsonb, int, int), public.li_duel_list(text),
  public.li_duel_cards(text, bigint), public.li_duel_submit(text, bigint, int, int) from public, anon, authenticated;
grant execute on function public.li_duel_send(text, uuid, uuid, jsonb, int, int), public.li_duel_list(text),
  public.li_duel_cards(text, bigint), public.li_duel_submit(text, bigint, int, int) to anon;
