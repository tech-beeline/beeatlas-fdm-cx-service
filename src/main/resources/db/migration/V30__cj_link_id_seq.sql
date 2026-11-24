CREATE SEQUENCE IF NOT EXISTS cx.cj_link_id_seq;
ALTER TABLE cx.cj_link ALTER COLUMN id SET DEFAULT nextval('cx.cj_link_id_seq');
