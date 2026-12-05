-- 环节同步修复：发布记录与业务表对齐
-- 目标：以 edu_preview_stage_publish 作为课次与时间窗的唯一权威，业务表跟随。
-- 幂等：可重复执行。

-- 1) 资料类发布补齐 release_id（历史 bindTask 写入 null，导致撤回无法撤销资料）
UPDATE edu_preview_stage_publish p
JOIN edu_preview_stage s ON s.id = p.stage_id AND s.binding_id = p.binding_id
JOIN edu_resource_class_release rel
  ON rel.binding_id = p.binding_id
 AND rel.resource_version_id = s.ref_id
 AND rel.ended_at IS NULL
SET p.release_id = rel.id
WHERE s.stage_kind = 'RESOURCE'
  AND p.release_id IS NULL
  AND p.state = 'ACTIVE';

-- 2) 以发布记录为准回写环节课次
UPDATE edu_preview_stage s
JOIN edu_preview_stage_publish p
  ON p.stage_id = s.id
 AND p.binding_id = s.binding_id
 AND p.state = 'ACTIVE'
SET s.lesson_id = p.lesson_id
WHERE s.lesson_id IS NULL OR s.lesson_id <> p.lesson_id;

-- 3) 预习任务跟随发布记录：课次与开放窗口
UPDATE edu_assignment a
JOIN edu_preview_stage_publish p
  ON p.binding_id = a.binding_id
 AND p.assignment_id = a.id
 AND p.state = 'ACTIVE'
SET a.lesson_id = p.lesson_id,
    a.opens_at = p.opens_at,
    a.closes_at = p.closes_at
WHERE a.status <> 'ARCHIVED';

-- 4) 讨论话题跟随发布记录：课次与开放窗口
UPDATE edu_discussion_topic t
JOIN edu_preview_stage_publish p
  ON p.binding_id = t.binding_id
 AND p.topic_id = t.id
 AND p.state = 'ACTIVE'
SET t.lesson_id = p.lesson_id,
    t.opens_at = p.opens_at,
    t.closes_at = p.closes_at
WHERE t.status <> 'ARCHIVED'
  AND t.deleted_at IS NULL;

-- 5) 资料发布跟随发布记录：开放窗口
UPDATE edu_resource_class_release rel
JOIN edu_preview_stage_publish p
  ON p.binding_id = rel.binding_id
 AND p.release_id = rel.id
 AND p.state = 'ACTIVE'
SET rel.opens_at = p.opens_at,
    rel.closes_at = p.closes_at
WHERE rel.ended_at IS NULL;

-- 6) 幂等索引：按业务引用反查发布记录
SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE()
               AND table_name = 'edu_preview_stage_publish'
               AND index_name = 'idx_preview_publish_assignment');
SET @sql := IF(@idx = 0,
    'ALTER TABLE edu_preview_stage_publish ADD KEY idx_preview_publish_assignment (binding_id, assignment_id, state)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE()
               AND table_name = 'edu_preview_stage_publish'
               AND index_name = 'idx_preview_publish_release');
SET @sql := IF(@idx = 0,
    'ALTER TABLE edu_preview_stage_publish ADD KEY idx_preview_publish_release (binding_id, release_id, state)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE()
               AND table_name = 'edu_preview_stage_publish'
               AND index_name = 'idx_preview_publish_topic');
SET @sql := IF(@idx = 0,
    'ALTER TABLE edu_preview_stage_publish ADD KEY idx_preview_publish_topic (binding_id, topic_id, state)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE()
               AND table_name = 'edu_resource_class_release'
               AND index_name = 'idx_release_binding_version');
SET @sql := IF(@idx = 0,
    'ALTER TABLE edu_resource_class_release ADD KEY idx_release_binding_version (binding_id, resource_version_id, ended_at)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
