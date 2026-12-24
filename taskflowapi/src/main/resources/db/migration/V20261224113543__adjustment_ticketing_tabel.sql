alter table tickets
  rename column reported_id to reporter_id;

alter table tickets
  alter column reporter_id drop not null,
  alter column assignee_id drop not null,
  alter column assigned_at drop not null,
  add column version integer not null default 0;

alter table tickets
  drop constraint fk_ticket_reporter,
  drop constraint fk_ticket_assignee;

alter table tickets
  add constraint fk_ticket_reporter
    foreign key (reporter_id) references project_members(id) on delete set null,
  add constraint fk_ticket_assignee
    foreign key (assignee_id) references project_members(id) on delete set null,
  add constraint ticket_code_unq unique (project_id, code);

-- Opsional jika hapus row di users harus otomatis hapus project_members -> set null di tickets:
alter table project_members
  drop constraint fk_user_id,
  add constraint fk_user_id
    foreign key (user_id) references users(id) on delete cascade;
