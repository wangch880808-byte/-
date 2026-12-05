-- 第三组讨论区：话题「指定人」可见范围（已有数据库执行，可重复执行）
-- publish_scope 取值：PRIVATE（仅创建者）、CLASS / COURSE（全班或全课程）、CUSTOM（指定学生）
-- CUSTOM 时，本表记录可见学生；创建者本人与教师始终可见。

CREATE TABLE IF NOT EXISTS edu_discussion_topic_target (
    id BIGINT NOT NULL AUTO_INCREMENT,
    topic_id BIGINT NOT NULL,
    binding_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uq_edu_discussion_topic_target (topic_id, user_id),
    KEY idx_edu_discussion_topic_target_user (binding_id, user_id),
    CONSTRAINT fk_edu_discussion_topic_target_topic FOREIGN KEY (topic_id, binding_id)
        REFERENCES edu_discussion_topic (id, binding_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
