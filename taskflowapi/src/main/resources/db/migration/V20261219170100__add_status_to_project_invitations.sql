create type invitation_status as enum ('pending', 'declined');

alter table project_invitations
  add column status invitation_status not null default 'pending';
