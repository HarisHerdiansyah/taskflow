alter table comments
drop constraint fk_ticket_comment;

alter table comments
    add constraint fk_ticket_sender foreign key (sender_id)
    references project_members (id) on delete set null,
    add constraint fk_ticket_comment foreign key (ticket_id)
    references tickets (id) on delete cascade;
