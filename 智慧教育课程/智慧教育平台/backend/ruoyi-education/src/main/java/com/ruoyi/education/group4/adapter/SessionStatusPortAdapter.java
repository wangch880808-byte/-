package com.ruoyi.education.group4.adapter;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.education.group4.domain.overview.SessionStatusRow;
import com.ruoyi.education.group4.mapper.EduClassSessionMapper;
import com.ruoyi.education.overview.domain.SessionStatus;
import com.ruoyi.education.overview.dto.OverviewWindow;
import com.ruoyi.education.overview.exception.OverviewValidationException;
import com.ruoyi.education.overview.port.SessionStatusPort;

/**
 * 课堂会话状态的生产适配：实现 6-01 的 {@link SessionStatusPort}。
 *
 * <p>一次批量 SQL 完成“多个绑定 + 时间窗”查询，不新增 HTTP 接口，6-01 不需要
 * 再写重复适配层。</p>
 *
 * <p><b>时间窗口径</b>：会话区间与窗口重叠，即
 * {@code started_at < endsAt} 且（{@code ended_at} 为空 或 {@code ended_at > startsAt}），
 * 与 {@link OverviewWindow} 的左闭右开 {@code [startsAt, endsAt)} 一致。
 * 课堂表用 {@code DATETIME(3)} 存 UTC 墙钟时间（写入走 {@code utc_timestamp(3)} 与
 * {@code serverTimezone=UTC}），因此这里把窗口的 {@link Instant} 按 UTC 转成
 * {@link LocalDateTime} 后比较，避免经过 JVM 默认时区二次换算。</p>
 *
 * <p><b>状态</b>：原样返回 {@code PLANNED / RUNNING / PAUSED / ENDED}，由总览统计
 * 当前 RUNNING、PAUSED。已结束（ENDED）会话也在结果中，避免把“有会话但活跃数为 0”
 * 误判成“没有数据”。使用会话的当前状态，不回放历史时刻的状态。</p>
 *
 * <p><b>未来窗口</b>：完全晚于查询时点的窗口直接返回空列表，不查库。未结束会话的
 * {@code ended_at} 为空，若参与重叠判定会被外推到任意未来窗口，因此必须短路。</p>
 *
 * <p><b>空结果与失败</b>：返回的 Map 一定包含请求集合中的每个 bindingId（无命中为空列表）；
 * 缺 key 视为契约违约。查询异常不吞掉，继续抛给 {@code OverviewSourceGuard} 映射为
 * UNAVAILABLE，不用空列表冒充“没有课堂”。Mapper 返回 {@code null} 也按失败处理
 * （抛 {@link IllegalStateException}），只有空列表才表示“窗口内没有数据”。</p>
 */
@Service
public class SessionStatusPortAdapter implements SessionStatusPort
{
    private final EduClassSessionMapper classSessionMapper;

    private final Clock clock;

    /**
     * 创建课堂状态端口适配器。
     *
     * @param classSessionMapper 课堂会话数据层
     */
    @Autowired
    public SessionStatusPortAdapter(EduClassSessionMapper classSessionMapper)
    {
        this(classSessionMapper, Clock.systemUTC());
    }

    /**
     * 测试用构造，允许注入固定时钟。
     *
     * @param classSessionMapper 课堂会话数据层
     * @param clock              服务端时钟
     */
    SessionStatusPortAdapter(EduClassSessionMapper classSessionMapper, Clock clock)
    {
        this.classSessionMapper = Objects.requireNonNull(classSessionMapper, "classSessionMapper");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * 批量查询时间窗内的课堂会话。
     *
     * @param bindingIds 绑定 ID 集合，不能为空
     * @param window     时间窗，不能为空
     * @return 以绑定 ID 为 key 的会话列表；每个请求 key 都有条目，无命中为空列表
     */
    @Override
    public Map<Long, List<SessionStatus>> findSessions(Collection<Long> bindingIds, OverviewWindow window)
    {
        if (bindingIds == null || bindingIds.isEmpty())
        {
            throw new OverviewValidationException("课堂查询的 bindingIds 不能为空");
        }
        if (window == null)
        {
            throw new OverviewValidationException("课堂查询的时间窗不能为空");
        }

        Map<Long, List<SessionStatus>> result = new LinkedHashMap<>();
        for (Long bindingId : bindingIds)
        {
            if (bindingId == null)
            {
                throw new OverviewValidationException("bindingId 不能为空");
            }
            result.put(bindingId, new ArrayList<>());
        }

        // 完全晚于查询时点的窗口不查库：未结束会话 ended_at 为空，不能外推到未来。
        if (window.startsAt().isAfter(clock.instant()))
        {
            return result;
        }

        List<SessionStatusRow> rows = classSessionMapper.selectSessionsInWindow(
                new ArrayList<>(result.keySet()),
                LocalDateTime.ofInstant(window.startsAt(), ZoneOffset.UTC),
                LocalDateTime.ofInstant(window.endsAt(), ZoneOffset.UTC));
        if (rows == null)
        {
            // 空列表才是「窗口内没有课堂」；null 说明查询层没有正常返回，按来源不可用处理。
            throw new IllegalStateException("课堂查询返回 null，无法判定是否有数据");
        }
        if (rows.isEmpty())
        {
            return result;
        }

        for (SessionStatusRow row : rows)
        {
            List<SessionStatus> sessions = result.get(row.getBindingId());
            if (sessions == null)
            {
                // SQL 已限定在请求集合内；出现其它绑定说明数据或参数异常，交由聚合层记 UNAVAILABLE。
                throw new IllegalStateException("课堂查询返回了未请求的绑定: " + row.getBindingId());
            }
            sessions.add(new SessionStatus(
                    row.getBindingId(),
                    row.getSessionId(),
                    row.getLessonId(),
                    row.getStatus(),
                    toInstant(row.getStartedAt()),
                    row.getLessonTitle()));
        }
        return result;
    }

    private static Instant toInstant(LocalDateTime dateTime)
    {
        return dateTime == null ? null : dateTime.toInstant(ZoneOffset.UTC);
    }
}
