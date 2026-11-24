ALTER TABLE cx.bi_steps
    ADD COLUMN reference_process_type text NULL,
    ADD COLUMN reference_process_code text NULL;

COMMENT ON COLUMN cx.bi_steps.reference_process_type IS
    'Вид эталонного процесса шага: e2e или use-case. NULL — эталон не выбран';
COMMENT ON COLUMN cx.bi_steps.reference_process_code IS
    'Код эталонного процесса. Для e2e это product.e2e.code, для use-case — projects.use_case.code. NULL — эталон не выбран';

CREATE UNIQUE INDEX uq_bi_steps_unique_ident
    ON cx.bi_steps (lower(btrim(unique_ident)));
