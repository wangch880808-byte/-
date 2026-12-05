-- 环节思政融入点：stage_id 由业务对象 ID 迁移为 edu_preview_stage.id
-- 背景：思政点原先按 resourceId / assignmentId / topicId 绑定，与“环节”不是一一对应；
--       同一资料或作业重复发布到多个课次时会共享思政点。改为按环节主键绑定。
-- 可重复执行：已迁移的行（stage_id 已能在 edu_preview_stage 中匹配到）不会再次处理。
-- 无法映射到有效环节的旧记录保持原值，不再被接口读取，但不会被删除。

DROP TEMPORARY TABLE IF EXISTS tmp_stage_ideology_map;

CREATE TEMPORARY TABLE tmp_stage_ideology_map (
    id BIGINT NOT NULL PRIMARY KEY,
    new_stage_id BIGINT NOT NULL
);

INSERT INTO tmp_stage_ideology_map (id, new_stage_id)
SELECT x.id, x.new_stage_id
FROM (
    SELECT t.id,
           t.new_stage_id,
           ROW_NUMBER() OVER (
               PARTITION BY t.binding_id, t.stage_kind, t.category_id, t.new_stage_id
               ORDER BY t.id
           ) AS rn
    FROM (
        SELECT i.id,
               i.binding_id,
               i.stage_kind,
               i.category_id,
               MIN(s.id) AS new_stage_id
        FROM edu_stage_ideology i
        JOIN edu_preview_stage_publish p
          ON p.binding_id = i.binding_id
         AND p.state = 'ACTIVE'
        JOIN edu_preview_stage s
          ON s.id = p.stage_id
         AND s.binding_id = i.binding_id
         AND s.stage_kind = i.stage_kind
         AND s.stage_status <> 'ARCHIVED'
        LEFT JOIN edu_resource_class_release r
          ON r.id = p.release_id
        WHERE (
                (i.stage_kind = 'QUIZ' AND p.assignment_id = i.stage_id)
             OR (i.stage_kind = 'DISCUSSION' AND p.topic_id = i.stage_id)
             OR (i.stage_kind = 'RESOURCE' AND r.resource_id = i.stage_id)
              )
          AND NOT EXISTS (
              SELECT 1
              FROM edu_preview_stage s2
              WHERE s2.id = i.stage_id
                AND s2.binding_id = i.binding_id
                AND s2.stage_kind = i.stage_kind
              )
        GROUP BY i.id, i.binding_id, i.stage_kind, i.category_id
    ) t
) x
WHERE x.rn = 1;

-- 目标环节上已存在同分类记录时不迁移，避免唯一键冲突，保留原记录。
DELETE m
FROM tmp_stage_ideology_map m
JOIN edu_stage_ideology i ON i.id = m.id
JOIN edu_stage_ideology x
  ON x.binding_id = i.binding_id
 AND x.stage_kind = i.stage_kind
 AND x.stage_id = m.new_stage_id
 AND x.category_id = i.category_id
 AND x.id <> i.id;

-- 多条旧记录映射到同一目标环节的同一分类时，只保留最小 ID（已在 INSERT 时用窗口函数去重）。

UPDATE edu_stage_ideology i
JOIN tmp_stage_ideology_map m ON m.id = i.id
SET i.stage_id = m.new_stage_id;

DROP TEMPORARY TABLE IF EXISTS tmp_stage_ideology_map;

-- 核对：未迁移（stage_id 无法匹配环节）的记录
SELECT i.id, i.binding_id, i.stage_kind, i.stage_id, i.category_id
FROM edu_stage_ideology i
WHERE NOT EXISTS (
    SELECT 1
    FROM edu_preview_stage s
    WHERE s.id = i.stage_id
      AND s.binding_id = i.binding_id
      AND s.stage_kind = i.stage_kind
);
