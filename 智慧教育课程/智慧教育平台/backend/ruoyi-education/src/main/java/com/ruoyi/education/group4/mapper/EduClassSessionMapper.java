package com.ruoyi.education.group4.mapper;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.education.group4.domain.classroom.EduClassSession;
import com.ruoyi.education.group4.domain.overview.SessionStatusRow;

/**
 * 课堂会话数据层。
 */
public interface EduClassSessionMapper
{
    EduClassSession selectById(@Param("sessionId") Long sessionId);

    EduClassSession selectActiveByBindingId(@Param("bindingId") Long bindingId);

    /**
     * 按绑定 ID 批量查询与时间窗重叠的课堂会话。
     *
     * <p>重叠口径（与总览 {@code OverviewWindow} 的左闭右开一致）：
     * {@code started_at < endsAt} 且 {@code ended_at} 为空或 {@code ended_at > startsAt}。
     * 返回窗口内的原始状态（含 ENDED），供调用方自行统计当前活跃数；
     * 按 {@code binding_id, started_at, id} 排序。</p>
     *
     * <p>时间参数是 UTC 墙钟值（数据库 {@code DATETIME(3)} 的存储口径），
     * 调用方负责把 {@code Instant} 按 UTC 转成 {@code LocalDateTime}。</p>
     *
     * @param bindingIds 绑定 ID 集合，调用方保证非空
     * @param startsAt   窗口开始（含），UTC 墙钟时间
     * @param endsAt     窗口结束（不含），UTC 墙钟时间
     * @return 命中的会话行；没有命中返回空列表
     */
    List<SessionStatusRow> selectSessionsInWindow(@Param("bindingIds") Collection<Long> bindingIds,
            @Param("startsAt") LocalDateTime startsAt,
            @Param("endsAt") LocalDateTime endsAt);

    int insert(EduClassSession session);

    int updateStatus(@Param("sessionId") Long sessionId,
            @Param("status") String status,
            @Param("endedByUserId") Long endedByUserId);
}
