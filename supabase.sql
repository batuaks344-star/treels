-- TReels kurulum. Supabase > SQL Editor'e yapistirip bir kez "Run" de.
create extension if not exists pgcrypto with schema extensions;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text not null unique check (username ~ '^[a-z0-9._]{3,24}$'),
  full_name text not null default '' check (length(full_name) <= 30),
  bio text not null default '' check (length(bio) <= 150),
  link text not null default '' check (length(link) <= 100),
  is_private boolean not null default false,
  created_at timestamptz not null default now()
);

alter table public.profiles enable row level security;

-- Gizli hesapta yalnizca kullanici adi ve ad gorunsun diye tablo herkese kapali;
-- herkes kendi satirini okur ve degistirir.
drop policy if exists own_read on public.profiles;
create policy own_read on public.profiles for select to authenticated using (auth.uid() = id);
drop policy if exists own_update on public.profiles;
create policy own_update on public.profiles for update to authenticated
  using (auth.uid() = id) with check (auth.uid() = id);

create or replace function public.new_user() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id, username, full_name)
  values (new.id,
          coalesce(new.raw_user_meta_data->>'username', 'u' || substr(replace(new.id::text, '-', ''), 1, 12)),
          coalesce(left(new.raw_user_meta_data->>'username', 30), ''));
  return new;
end $$;

drop trigger if exists on_new_user on auth.users;
create trigger on_new_user after insert on auth.users for each row execute function public.new_user();

create or replace function public.username_free(name text) returns boolean
language sql security definer set search_path = public as $$
  select not exists (select 1 from profiles where username = name)
$$;

-- Kullanici adiyla giris: e-posta yalnizca sifre dogruysa doner.
create table if not exists public.login_fails (username text not null, at timestamptz not null default now());
alter table public.login_fails enable row level security;

create or replace function public.login_email(name text, pass text) returns text
language plpgsql security definer set search_path = public, extensions as $$
declare found text;
begin
  delete from login_fails where at < now() - interval '15 minutes';
  if (select count(*) from login_fails f where f.username = name) >= 5 then
    return 'wait';
  end if;
  select u.email into found from auth.users u join profiles p on p.id = u.id
   where p.username = name and u.encrypted_password = crypt(pass, u.encrypted_password);
  if found is null then insert into login_fails (username) values (left(name, 24)); end if;
  return found;
end $$;

grant execute on function public.username_free(text), public.login_email(text, text) to anon, authenticated;
