create table comments (
    id uuid default gen_random_uuid() primary key,
    ticket_id uuid not null,
    sender_id uuid,
    content text not null,
    is_edited boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),

    constraint fk_ticket_comment foreign key (ticket_id)
        references tickets (id),
    constraint chk_content_comment
        check (char_length(content) > 0)
)
