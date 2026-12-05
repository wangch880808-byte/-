-- P0 课前预习改造：按课程大纲（章 -> 节）组织预习环节，按课次发布。
-- 幂等：重复执行不会报错。

CREATE TABLE IF NOT EXISTS edu_preview_stage (
    id BIGINT NOT NULL AUTO_INCREMENT,
    binding_id BIGINT NOT NULL,
    course_space_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    stage_kind VARCHAR(16) NOT NULL,
    ref_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    stage_status VARCHAR(16) NOT NULL DEFAULT 'READY',
    lesson_id BIGINT NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uq_edu_preview_stage_id_binding (id, binding_id),
    KEY idx_edu_preview_stage_unit (binding_id, unit_id, sort_order),
    KEY idx_edu_preview_stage_lesson (binding_id, lesson_id),
    CONSTRAINT fk_edu_preview_stage_binding FOREIGN KEY (binding_id, course_space_id)
        REFERENCES edu_course_class_binding (id, course_space_id),
    CONSTRAINT fk_edu_preview_stage_unit FOREIGN KEY (unit_id, course_space_id)
        REFERENCES edu_course_unit (id, course_space_id),
    CONSTRAINT fk_edu_preview_stage_lesson FOREIGN KEY (lesson_id, binding_id)
        REFERENCES edu_lesson (id, binding_id),
    CONSTRAINT chk_edu_preview_stage_kind CHECK (stage_kind IN ('RESOURCE', 'QUIZ', 'DISCUSSION')),
    CONSTRAINT chk_edu_preview_stage_status CHECK (stage_status IN ('DRAFT', 'READY', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS edu_preview_stage_publish (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stage_id BIGINT NOT NULL,
    binding_id BIGINT NOT NULL,
    lesson_id BIGINT NOT NULL,
    assignment_id BIGINT NULL,
    release_id BIGINT NULL,
    topic_id BIGINT NULL,
    opens_at DATETIME(3) NOT NULL,
    closes_at DATETIME(3) NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    published_by_user_id BIGINT NOT NULL,
    published_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    withdrawn_at DATETIME(3) NULL,
    active_stage_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN state = 'ACTIVE' THEN stage_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_edu_preview_publish_id_binding (id, binding_id),
    UNIQUE KEY uq_edu_preview_publish_active (binding_id, active_stage_id),
    KEY idx_edu_preview_publish_lesson (binding_id, lesson_id, state),
    CONSTRAINT fk_edu_preview_publish_stage FOREIGN KEY (stage_id, binding_id)
        REFERENCES edu_preview_stage (id, binding_id),
    CONSTRAINT fk_edu_preview_publish_lesson FOREIGN KEY (lesson_id, binding_id)
        REFERENCES edu_lesson (id, binding_id),
    CONSTRAINT chk_edu_preview_publish_state CHECK (state IN ('ACTIVE', 'WITHDRAWN')),
    CONSTRAINT chk_edu_preview_publish_window CHECK (closes_at > opens_at),
    CONSTRAINT chk_edu_preview_publish_withdrawn CHECK
        ((state = 'ACTIVE' AND withdrawn_at IS NULL) OR
         (state = 'WITHDRAWN' AND withdrawn_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
