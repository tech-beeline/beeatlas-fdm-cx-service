
ALTER TABLE cx.cj_steps
    ALTER COLUMN id_bpmn TYPE TEXT;

ALTER TABLE cx.business_iteraction
    ALTER COLUMN id_bpmn TYPE TEXT;

ALTER TABLE cx.bi_steps
    ALTER COLUMN id_bpmn TYPE TEXT;

COMMENT ON COLUMN cx.cj_steps.id_bpmn IS 'id элемента внутри bpmn файла';
COMMENT ON COLUMN cx.business_iteraction.id_bpmn IS 'id элемента внутри bpmn файла';
COMMENT ON COLUMN cx.bi_steps.id_bpmn IS 'id элемента внутри bpmn файла';
