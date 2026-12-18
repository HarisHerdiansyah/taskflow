alter table ticket_statuses
  add column color_hex varchar(7) not null default '#64748B';

update ticket_statuses
set color_hex = case upper(name)
  when 'TODO' then '#64748B'
  when 'IN PROGRESS' then '#2563EB'
  when 'DONE' then '#0D9488'
  else '#64748B'
end;

alter table ticket_statuses
  add constraint chk_ticket_status_color_hex
  check (color_hex ~ '^#[0-9A-Fa-f]{6}$');
