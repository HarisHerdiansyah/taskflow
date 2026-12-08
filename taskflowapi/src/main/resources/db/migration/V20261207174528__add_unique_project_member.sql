alter table project_members
  add constraint uq_project_member unique (project_id, user_id);

