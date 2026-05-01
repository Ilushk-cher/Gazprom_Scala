create table if not exists password_entries (
  id uuid primary key,
  name text not null,
  password text not null,
  comment text,
  created timestamptz not null,
  updated timestamptz not null,
  deleted timestamptz
);

create index if not exists password_entries_name_idx
  on password_entries (lower(name));

create table if not exists password_history (
  id uuid primary key,
  entry_id uuid not null references password_entries(id),
  name text not null,
  password text not null,
  comment text,
  changed_at timestamptz not null,
  operation text not null
);

create table if not exists waste_plastic (
  id uuid primary key,
  data jsonb not null,
  wasted timestamptz not null,
  weight real not null
);

create table if not exists waste_glass (
  id uuid primary key,
  data jsonb not null,
  wasted timestamptz not null,
  weight real not null
);

create table if not exists waste_paper (
  id uuid primary key,
  data jsonb not null,
  wasted timestamptz not null,
  weight real not null
);

create table if not exists waste_other (
  id uuid primary key,
  data jsonb not null,
  wasted timestamptz not null,
  weight real not null
);

create table if not exists waste_stats (
  id uuid primary key,
  waste_type text not null,
  total_weight real not null,
  created_at timestamptz not null
);
