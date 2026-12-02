package com.ruoyi.education.group4.domain.overview;

import java.time.LocalDateTime;

/**
 * 课堂会话时间窗查询行（供总览聚合端口适配使用）。
 *
 * <p>只承载 {@code edu_class_session} 与 {@code edu_lesson} 的最小只读字段，
 * 不暴露课堂领域实体，避免总览模块反向依赖课堂内部结构。</p>
 *
 * <p>时间是数据库 {@code DATETIME(3)} 的 UTC 墙钟值，转 {@code Instant} 时按 UTC 解释，
 * 不经过 JVM 默认时区。</p>
 */
public class SessionStatusRow
{
    /** 课程空间与教学班绑定 ID */
    private Long bindingId;

    /** 课堂会话 ID */
    private Long sessionId;

    /** 课次 ID，可为空 */
    private Long lessonId;

    /** 会话状态：PLANNED / RUNNING / PAUSED / ENDED */
    private String status;

    /** 开课时间（UTC 墙钟） */
    private LocalDateTime startedAt;

    /** 课次标题，可为空 */
    private String lessonTitle;

    public Long getBindingId()
    {
        return bindingId;
    }

    public void setBindingId(Long bindingId)
    {
        this.bindingId = bindingId;
    }

    public Long getSessionId()
    {
        return sessionId;
    }

    public void setSessionId(Long sessionId)
    {
        this.sessionId = sessionId;
    }

    public Long getLessonId()
    {
        return lessonId;
    }

    public void setLessonId(Long lessonId)
    {
        this.lessonId = lessonId;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public LocalDateTime getStartedAt()
    {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt)
    {
        this.startedAt = startedAt;
    }

    public String getLessonTitle()
    {
        return lessonTitle;
    }

    public void setLessonTitle(String lessonTitle)
    {
        this.lessonTitle = lessonTitle;
    }
}
