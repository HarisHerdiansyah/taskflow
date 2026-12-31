create type attachment_scope as enum ('project', 'sprint', 'ticket');

create type attachment_category as enum (
    'link',
    'image',
    'video',
    'document',
    'audio'
);

create table attachments (
    id uuid default gen_random_uuid() primary key,
    project_id uuid not null,
    sprint_id uuid,
    ticket_id uuid,
    uploaded_by uuid,
    scope attachment_scope not null,
    category attachment_category not null,
    title varchar(255) not null,
    object_key text,
    external_url text,
    mime_type varchar(150),
    size_bytes bigint,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),

    constraint fk_attachment_project foreign key (project_id)
        references projects (id) on delete cascade,
    constraint fk_attachment_sprint foreign key (sprint_id)
        references sprints (id) on delete cascade,
    constraint fk_attachment_ticket foreign key (ticket_id)
        references tickets (id) on delete cascade,
    constraint fk_attachment_uploader foreign key (uploaded_by)
        references users (id) on delete set null,
    constraint uq_attachment_object_key unique (object_key),
    constraint chk_attachment_scope check (
        (scope = 'project' and sprint_id is null and ticket_id is null)
        or (scope = 'sprint' and sprint_id is not null and ticket_id is null)
        or (scope = 'ticket' and sprint_id is null and ticket_id is not null)
    ),
    constraint chk_attachment_payload check (
        (
            category = 'link'
            and external_url is not null
            and external_url ~ '^https?://'
            and object_key is null
            and mime_type is null
            and size_bytes is null
        )
        or (
            category <> 'link'
            and object_key is not null
            and external_url is null
            and mime_type is not null
            and size_bytes is not null
            and size_bytes > 0
        )
    )
);

create index idx_attachments_project_id on attachments(project_id);
create index idx_attachments_sprint_id on attachments(sprint_id);
create index idx_attachments_ticket_id on attachments(ticket_id);
create index idx_attachments_uploaded_by on attachments(uploaded_by);