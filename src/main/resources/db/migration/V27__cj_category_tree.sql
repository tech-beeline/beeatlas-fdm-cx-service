CREATE TABLE IF NOT EXISTS cx.cj_category
(
    id        serial PRIMARY KEY,
    name      text NOT NULL,
    parent_id int4   NULL,
    CONSTRAINT fk_cj_category_parent FOREIGN KEY (parent_id)
        REFERENCES cx.cj_category (id)
);

CREATE INDEX IF NOT EXISTS idx_cj_category_parent
    ON cx.cj_category (parent_id);

CREATE TABLE IF NOT EXISTS cx.cj_category_relations
(
    id          serial PRIMARY KEY,
    id_cj       int4 NOT NULL,
    id_category int4 NOT NULL,
    CONSTRAINT fk_cj_category_relations FOREIGN KEY (id_cj)
        REFERENCES cx.cj (id),
    CONSTRAINT fk_cj_category FOREIGN KEY (id_category)
        REFERENCES cx.cj_category (id),
    CONSTRAINT uq_cj_category_pair UNIQUE (id_cj, id_category)
);

CREATE INDEX IF NOT EXISTS idx_cj_category_relations
    ON cx.cj_category_relations (id_category);

COMMENT ON TABLE cx.cj_category IS
    'SCX-411: дерево категорий CJ';
COMMENT ON COLUMN cx.cj_category.parent_id IS
    'SCX-411: родительская категория; NULL — корневая';
COMMENT ON TABLE cx.cj_category_relations IS
    'SCX-411: связь CJ с категориями';
COMMENT ON CONSTRAINT uq_cj_category_pair ON cx.cj_category_relations IS
    'SCX-411: повторная привязка CJ к категории исключена';
