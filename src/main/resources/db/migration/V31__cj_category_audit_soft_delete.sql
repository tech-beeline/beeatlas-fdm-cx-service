ALTER TABLE cx.cj_category
    ADD COLUMN IF NOT EXISTS owner_id int4 NULL,
    ADD COLUMN IF NOT EXISTS created_date timestamp NULL,
    ADD COLUMN IF NOT EXISTS last_modified_date timestamp NULL,
    ADD COLUMN IF NOT EXISTS deleted_date timestamp NULL;

UPDATE cx.cj_category SET created_date = CURRENT_TIMESTAMP WHERE created_date IS NULL;
ALTER TABLE cx.cj_category ALTER COLUMN created_date SET NOT NULL;
ALTER TABLE cx.cj_category ALTER COLUMN created_date SET DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_cj_category_deleted_date ON cx.cj_category (deleted_date);

COMMENT ON COLUMN cx.cj_category.owner_id IS
    'Id пользователя, создавшего категорию; при PATCH заменяется на id изменившего';
COMMENT ON COLUMN cx.cj_category.created_date IS
    'Дата создания категории';
COMMENT ON COLUMN cx.cj_category.last_modified_date IS
    'Дата последнего изменения (PATCH)';
COMMENT ON COLUMN cx.cj_category.deleted_date IS
    'Soft-delete; NULL — категория активна';
