create type project_role as enum ('admin', 'maintainer', 'member');
create type project_status as enum ('on_hold', 'on_going', 'teminated', 'done');

create table projects (
  id uuid default gen_random_uuid() primary key,
  name varchar(255) not null,
  description text not null,
  code_prefix varchar(20) not null,
  ticket_counter int not null default 0,
  status project_status not null default 'on_going',
  creator_id uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),

  constraint fk_user_creator foreign key(creator_id) references users(id)
);

create table project_members (
  id uuid default gen_random_uuid() primary key,
  project_id uuid not null,
  user_id uuid not null,
  role project_role not null default 'member',
  joined_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),

  constraint fk_proj_id foreign key(project_id) references projects(id),
  constraint fk_user_id foreign key(user_id) references users(id)
);