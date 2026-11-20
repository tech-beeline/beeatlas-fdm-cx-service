CREATE TABLE IF NOT EXISTS cx.cj_type_enum
(
    id   serial       PRIMARY KEY,
    code varchar(50)  NOT NULL,
    name varchar(100) NOT NULL,
    CONSTRAINT uq_cj_type_enum_code UNIQUE (code)
);

INSERT INTO cx.cj_type_enum (code, name)
VALUES ('informational', 'Информационный'),
       ('transactional', 'Транзакционный'),
       ('operational',   'Операционный'),
       ('scenario',      'Сценарный')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS cx.cj_status_enum
(
    id   serial       PRIMARY KEY,
    code varchar(50)  NOT NULL,
    name varchar(100) NOT NULL,
    CONSTRAINT uq_cj_status_enum_code UNIQUE (code)
);

INSERT INTO cx.cj_status_enum (code, name)
VALUES ('as_is',          'Фактический (as is)'),
       ('dream',          'Целевой (dream)'),
       ('decommissioned', 'Выведен из эксплуатации')
ON CONFLICT (code) DO NOTHING;

ALTER TABLE cx.cj
    ADD COLUMN IF NOT EXISTS id_cj_type      int4 NULL,
    ADD COLUMN IF NOT EXISTS id_cj_status    int4 NULL,
    ADD COLUMN IF NOT EXISTS date_start_plan date NULL,
    ADD COLUMN IF NOT EXISTS date_end_plan   date NULL,
    ADD COLUMN IF NOT EXISTS user_story      text NULL;

CREATE INDEX IF NOT EXISTS idx_cj_id_cj_type
    ON cx.cj (id_cj_type);
CREATE INDEX IF NOT EXISTS idx_cj_id_cj_status
    ON cx.cj (id_cj_status);

COMMENT ON TABLE cx.cj_type_enum IS 'SCX-406: справочник типа CJ (закрытый перечень, ведёт администратор СХ)';
COMMENT ON TABLE cx.cj_status_enum IS 'SCX-406: справочник статуса жизненного цикла CJ';
COMMENT ON COLUMN cx.cj.date_start_plan IS 'SCX-406: плановая дата ввода в эксплуатацию';
COMMENT ON COLUMN cx.cj.date_end_plan IS 'SCX-406: плановая дата вывода из эксплуатации';
COMMENT ON COLUMN cx.cj.user_story IS 'SCX-406: user story / job story карты';
