WITH duplicates AS (
    SELECT id,
           name,
           MIN(id) OVER (PARTITION BY name) AS keep_id
    FROM cx.cj_tags
)
UPDATE cx.cj_tags_relations r
SET id_tag = d.keep_id
FROM duplicates d
WHERE r.id_tag = d.id
  AND d.id <> d.keep_id;

DELETE FROM cx.cj_tags_relations a
USING cx.cj_tags_relations b
WHERE a.id > b.id
  AND a.id_cj = b.id_cj
  AND a.id_tag = b.id_tag;

DELETE FROM cx.cj_tags t
USING (
    SELECT name, MIN(id) AS keep_id
    FROM cx.cj_tags
    GROUP BY name
) k
WHERE t.name = k.name
  AND t.id <> k.keep_id;

CREATE UNIQUE INDEX IF NOT EXISTS ux_cj_tags_name
    ON cx.cj_tags (name);
CREATE UNIQUE INDEX IF NOT EXISTS ux_cj_tags_relations_pair
    ON cx.cj_tags_relations (id_cj, id_tag);
