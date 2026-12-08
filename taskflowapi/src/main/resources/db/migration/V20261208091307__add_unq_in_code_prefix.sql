alter table projects
  add constraint uq_code_prefix unique (code_prefix);

