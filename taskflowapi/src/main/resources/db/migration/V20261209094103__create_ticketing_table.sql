create type ticket_priority as enum ('low', 'medium', 'high', 'critical');

create table ticket_statuses (
  id uuid default gen_random_uuid() primary key,
  project_id uuid not null,
  name varchar(50) not null,
  sort_order int not null,
  is_done boolean not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),

  constraint fk_project_ticket_status foreign key (project_id)
    references projects(id)
);

create table tickets (
  id uuid default gen_random_uuid() primary key,
  project_id uuid not null,
  ticket_status_id uuid not null,
  reported_id uuid not null,
  assignee_id uuid not null,
  code varchar(50) not null,
  title varchar(255) not null,
  description text not null default '',
  priority ticket_priority not null,
  assigned_at timestamptz not null,
  due_date timestamptz not null,
  is_visible_to_member boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),

  constraint fk_ticket_project foreign key (project_id)
    references projects(id),
  constraint fk_ticket_status foreign key (ticket_status_id)
    references ticket_statuses(id),
  constraint fk_ticket_reporter foreign key (reported_id)
    references users(id),
  constraint fk_ticket_assignee foreign key (assignee_id)
    references users(id)
)