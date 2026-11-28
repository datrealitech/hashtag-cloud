-- Hash Cloud backend schema, as applied to the Supabase project (migrations
-- "hashcloud_schema" and "profile_name_and_usage_rpcs", consolidated).

create extension if not exists pgcrypto with schema extensions;

create table public.profiles (
  id uuid primary key references auth.users on delete cascade,
  name text not null check (char_length(name) between 1 and 40),
  plus boolean not null default false,
  created_at timestamptz not null default now()
);

create table public.hashtags (
  id uuid primary key default gen_random_uuid(),
  name text check (name ~ '^[[:alnum:]_]{2,30}$' and name = lower(name)),
  owner uuid not null default auth.uid() references public.profiles on delete cascade,
  personal boolean not null default false,
  has_password boolean not null default false,
  created_at timestamptz not null default now(),
  check (personal = (name is null))
);
create unique index hashtags_name_key on public.hashtags (name);
create unique index hashtags_personal_owner_key on public.hashtags (owner) where personal;
create index hashtags_owner_idx on public.hashtags (owner);

-- Password hashes live apart from hashtags so no client query can ever select them.
create table public.hashtag_secrets (
  hashtag_id uuid primary key references public.hashtags on delete cascade,
  password_hash text not null
);

create table public.hashtag_members (
  hashtag_id uuid not null references public.hashtags on delete cascade,
  user_id uuid not null references public.profiles on delete cascade,
  joined_at timestamptz not null default now(),
  primary key (hashtag_id, user_id)
);
create index hashtag_members_user_idx on public.hashtag_members (user_id);

create table public.files (
  id uuid primary key default gen_random_uuid(),
  hashtag_id uuid not null references public.hashtags on delete cascade,
  name text not null check (char_length(name) between 1 and 255),
  mime text not null default 'application/octet-stream',
  size bigint not null default 0,
  uploader uuid not null default auth.uid() references public.profiles on delete cascade,
  uploader_name text not null default '',
  path text not null unique,
  created_at timestamptz not null default now()
);
create index files_hashtag_idx on public.files (hashtag_id);
create index files_uploader_idx on public.files (uploader);

alter table public.profiles enable row level security;
alter table public.hashtags enable row level security;
alter table public.hashtag_secrets enable row level security;
alter table public.hashtag_members enable row level security;
alter table public.files enable row level security;

-- ---------------------------------------------------------------- helpers

create function public.is_member(p_hashtag uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (
    select 1 from public.hashtag_members
    where hashtag_id = p_hashtag and user_id = (select auth.uid())
  );
$$;

create function public.is_owner(p_hashtag uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (
    select 1 from public.hashtags where id = p_hashtag and owner = (select auth.uid())
  );
$$;

-- Hashtag a storage object belongs to: objects are stored as "<hashtag id>/<file id>".
create function public.path_hashtag(p_path text) returns uuid
language plpgsql immutable set search_path = '' as $$
begin
  return split_part(p_path, '/', 1)::uuid;
exception when others then
  return null;
end;
$$;

create function public.storage_quota() returns bigint
language sql stable security definer set search_path = '' as $$
  select case when coalesce((select plus from public.profiles where id = (select auth.uid())), false)
    then 1000::bigint * 1024 * 1024 * 1024
    else 1024::bigint * 1024 * 1024 end;
$$;

create function public.storage_used() returns bigint
language sql stable security definer set search_path = '' as $$
  select coalesce(sum((metadata->>'size')::bigint), 0)::bigint
  from storage.objects
  where bucket_id = 'files' and owner_id = (select auth.uid())::text;
$$;

create function public.storage_usage() returns json
language sql stable security definer set search_path = '' as $$
  select json_build_object('used', public.storage_used(), 'quota', public.storage_quota());
$$;

-- ---------------------------------------------------------------- triggers

create function public.hashtags_add_owner() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.hashtag_members (hashtag_id, user_id) values (new.id, new.owner);
  return new;
end;
$$;
create trigger hashtags_add_owner after insert on public.hashtags
  for each row execute function public.hashtags_add_owner();

-- Size, type and uploader come from the stored object, never from the client.
create function public.files_fill() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  obj record;
begin
  if public.path_hashtag(new.path) is distinct from new.hashtag_id then
    raise exception 'path_mismatch';
  end if;
  select metadata into obj from storage.objects
    where bucket_id = 'files' and name = new.path and owner_id = (select auth.uid())::text;
  if not found then
    raise exception 'object_not_found';
  end if;
  new.uploader := (select auth.uid());
  new.size := coalesce((obj.metadata->>'size')::bigint, 0);
  new.mime := coalesce(nullif(obj.metadata->>'mimetype', ''), 'application/octet-stream');
  new.uploader_name := (select name from public.profiles where id = new.uploader);
  new.created_at := now();
  return new;
end;
$$;
create trigger files_fill before insert on public.files
  for each row execute function public.files_fill();

-- ---------------------------------------------------------------- RPCs

create function public.ensure_profile(p_name text) returns public.profiles
language plpgsql security definer set search_path = '' as $$
declare
  me uuid := (select auth.uid());
  result public.profiles;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  insert into public.profiles (id, name)
    values (me, coalesce(nullif(left(btrim(p_name), 40), ''), 'User'))
    on conflict (id) do nothing;
  insert into public.hashtags (owner, personal) values (me, true)
    on conflict (owner) where personal do nothing;
  select * into result from public.profiles where id = me;
  return result;
end;
$$;

create function public.set_profile_name(p_name text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if nullif(btrim(p_name), '') is null then raise exception 'invalid_name'; end if;
  update public.profiles set name = left(btrim(p_name), 40) where id = (select auth.uid());
end;
$$;

create function public.set_hashtag_password(p_hashtag uuid, p_password text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if not exists (select 1 from public.hashtags
                 where id = p_hashtag and owner = (select auth.uid()) and not personal) then
    raise exception 'not_owner';
  end if;
  if coalesce(p_password, '') = '' then
    delete from public.hashtag_secrets where hashtag_id = p_hashtag;
    update public.hashtags set has_password = false where id = p_hashtag;
  else
    insert into public.hashtag_secrets (hashtag_id, password_hash)
      values (p_hashtag, extensions.crypt(p_password, extensions.gen_salt('bf', 10)))
      on conflict (hashtag_id) do update set password_hash = excluded.password_hash;
    update public.hashtags set has_password = true where id = p_hashtag;
  end if;
end;
$$;

create function public.join_hashtag(p_name text, p_password text default null) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  me uuid := (select auth.uid());
  target uuid;
  hash text;
begin
  if me is null or not exists (select 1 from public.profiles where id = me) then
    raise exception 'not_authenticated';
  end if;
  select id into target from public.hashtags
    where name = lower(ltrim(btrim(p_name), '#')) and not personal;
  if target is null then raise exception 'hashtag_not_found'; end if;
  if exists (select 1 from public.hashtag_members where hashtag_id = target and user_id = me) then
    return target;
  end if;
  select password_hash into hash from public.hashtag_secrets where hashtag_id = target;
  if hash is not null then
    if coalesce(p_password, '') = '' then raise exception 'password_required'; end if;
    if extensions.crypt(p_password, hash) <> hash then raise exception 'wrong_password'; end if;
  end if;
  insert into public.hashtag_members (hashtag_id, user_id) values (target, me);
  return target;
end;
$$;

create function public.delete_account() returns void
language plpgsql security definer set search_path = '' as $$
begin
  if (select auth.uid()) is null then raise exception 'not_authenticated'; end if;
  delete from auth.users where id = (select auth.uid());
end;
$$;

revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
revoke execute on function public.hashtags_add_owner(), public.files_fill() from authenticated;

-- ---------------------------------------------------------------- table access

revoke all on public.profiles, public.hashtags, public.hashtag_secrets,
  public.hashtag_members, public.files from anon, authenticated;
grant select on public.profiles, public.hashtags, public.hashtag_members, public.files to authenticated;
grant insert (id, name) on public.hashtags to authenticated;
grant delete on public.hashtags, public.hashtag_members, public.files to authenticated;
grant insert (id, hashtag_id, name, path) on public.files to authenticated;

-- Profiles change only through RPCs, so "plus" can never be set from the app.
create policy "read own profile" on public.profiles for select to authenticated
  using (id = (select auth.uid()));

create policy "read joined hashtags" on public.hashtags for select to authenticated
  using (owner = (select auth.uid()) or public.is_member(id));
create policy "create hashtags" on public.hashtags for insert to authenticated
  with check (owner = (select auth.uid()) and not personal and not has_password);
create policy "owner deletes hashtag" on public.hashtags for delete to authenticated
  using (owner = (select auth.uid()) and not personal);

create policy "read memberships of joined hashtags" on public.hashtag_members for select to authenticated
  using (public.is_member(hashtag_id));
create policy "leave hashtag" on public.hashtag_members for delete to authenticated
  using (user_id = (select auth.uid()) and not public.is_owner(hashtag_id));

create policy "read files of joined hashtags" on public.files for select to authenticated
  using (public.is_member(hashtag_id));
create policy "add files to joined hashtags" on public.files for insert to authenticated
  with check (public.is_member(hashtag_id));
create policy "uploader or owner deletes file" on public.files for delete to authenticated
  using (uploader = (select auth.uid()) or public.is_owner(hashtag_id));

-- ---------------------------------------------------------------- storage

insert into storage.buckets (id, name, public, file_size_limit)
  values ('files', 'files', false, 50 * 1024 * 1024);

create policy "hashcloud read" on storage.objects for select to authenticated
  using (bucket_id = 'files' and public.is_member(public.path_hashtag(name)));
create policy "hashcloud upload" on storage.objects for insert to authenticated
  with check (
    bucket_id = 'files'
    and public.is_member(public.path_hashtag(name))
    and public.storage_used() < public.storage_quota()
  );
create policy "hashcloud delete" on storage.objects for delete to authenticated
  using (
    bucket_id = 'files'
    and (owner_id = (select auth.uid())::text or public.is_owner(public.path_hashtag(name)))
  );
