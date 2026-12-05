create table users (
  id uuid default gen_random_uuid() primary key,
  email varchar(100) not null unique,
  username varchar(100) not null unique,
  password_hash text not null,
  first_name varchar(100) not null,
  last_name varchar(100) not null,
  is_verified boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);