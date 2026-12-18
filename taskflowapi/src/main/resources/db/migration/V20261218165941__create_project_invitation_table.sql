create table project_invitations (
  id uuid default gen_random_uuid() primary key,
  project_id uuid not null,
  email varchar(100) not null,
  invitation_token varchar(64) not null unique,
  invited_by uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  expires_at timestamptz not null default now(),

  constraint fk_invite_to_project foreign key (project_id)
    references projects(id),
  constraint fk_invited_by foreign key (invited_by)
    references users(id)
);