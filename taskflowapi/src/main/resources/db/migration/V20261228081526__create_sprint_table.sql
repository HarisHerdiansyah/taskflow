create type sprint_status as enum ('planned', 'active', 'completed');

create table sprints (
    id uuid default gen_random_uuid() primary key,
    project_id uuid not null,
    title varchar(255) not null,
    description text not null default '',
    status sprint_status not null default 'active',
    start_date timestamptz not null,
    end_date timestamptz not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),

    constraint fk_project_sprint foreign key (project_id) references projects(id),
    constraint uq_sprint_project_title unique (project_id, title),
    constraint chk_sprint_dates check (end_date > start_date)
);

create index idx_sprints_project_id on sprints(project_id);

create unique index uq_sprints_one_active_per_project
    on sprints(project_id)
    where status = 'active';

alter table tickets
add column sprint_id uuid;

alter table tickets
add constraint fk_ticket_sprint
foreign key (sprint_id) references sprints(id) on delete set null;

create index idx_tickets_sprint_id on tickets(sprint_id);
