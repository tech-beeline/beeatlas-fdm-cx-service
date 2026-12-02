CREATE TABLE IF NOT EXISTS cx.ref_cj_criteria
(
    id          serial       PRIMARY KEY,
    name        varchar(50)  NOT NULL,
    description varchar(150) NOT NULL,
    type        varchar(20)  NOT NULL,
    interval    int4         NULL,
    threshold   int4         NULL,
    revers      boolean      NOT NULL DEFAULT false,
    min_desc    varchar(150) NULL,
    max_desc    varchar(150) NULL,
    CONSTRAINT uq_ref_cj_criteria_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS cx.cj_criteria_values
(
    id           bigserial   PRIMARY KEY,
    id_cj        int8        NOT NULL,
    id_criteria int4         NOT NULL,
    value        numeric(5,2) NOT NULL,
    grade        int2        NOT NULL,
    details      jsonb       NULL,
    comment      text        NULL,
    evaluated_by int4        NULL,
    evaluated_at timestamptz NULL,
    CONSTRAINT uq_cj_criteria_values UNIQUE (id_cj, id_criteria)
);
CREATE INDEX IF NOT EXISTS idx_cj_criteria_values_criteria ON cx.cj_criteria_values (id_criteria);

INSERT INTO cx.ref_cj_criteria (name, description, type, interval, threshold, revers, min_desc, max_desc) VALUES
    ('criticality', 'Критичность', 'evaluative', 4, NULL, false, 'Стандартный', 'Критичный');
