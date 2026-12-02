package com.ruoyi.education.group4.port.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.course.api.EduMembershipTimelineService;
import com.ruoyi.education.course.api.EduStudentBindingAccess;
import com.ruoyi.education.course.api.EduStudentMemberSegment;
import com.ruoyi.education.course.api.EduTeacherBindingAccess;
import com.ruoyi.education.group4.domain.BindingContext;
import com.ruoyi.education.group4.domain.BindingMember;
import com.ruoyi.education.group4.port.CourseAccessPort;

/**
 * 课程访问端口：改用第 2 组 course 领域的成员时点契约
 * {@link EduMembershipTimelineService}，不再直读教学班/成员表。
 *
 * <p>判定口径（与第 2 组 2026-12-02 答复一致）：</p>
 * <ul>
 *   <li>学生：{@code studentInBinding(...).active()}，已同时包含绑定有效期与在班区间；</li>
 *   <li>教师：{@code bindingActive() && currentTeacher()}，两者相互独立必须自己 AND；
 *       含课程团队 fallback（CO_TEACHER，canPublish=false）；</li>
 *   <li>课堂保留原有“教学班必须 ACTIVE”的前置条件，额外要求 {@code classOpen()}；</li>
 *   <li>每次调用现查库、不缓存；单次调用只取一次 {@link Instant#now()}，多项校验共用同一时点；</li>
 *   <li>跨行重叠成员段等情况由上游抛 {@code ServiceException}，此处不吞成 false。</li>
 * </ul>
 */
@Service
public class CourseAccessPortImpl implements CourseAccessPort
{
    private final EduMembershipTimelineService timeline;

    private final Clock clock;

    /**
     * 创建课程访问端口。
     *
     * @param timeline 第 2 组成员时点契约
     */
    @Autowired
    public CourseAccessPortImpl(EduMembershipTimelineService timeline)
    {
        this(timeline, Clock.systemUTC());
    }

    /**
     * 测试用构造：注入固定时钟。
     *
     * @param timeline 第 2 组成员时点契约
     * @param clock    服务端时钟
     */
    CourseAccessPortImpl(EduMembershipTimelineService timeline, Clock clock)
    {
        this.timeline = Objects.requireNonNull(timeline, "timeline");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public boolean isTeacherOfBinding(Long userId, Long bindingId)
    {
        Instant now = clock.instant();
        EduTeacherBindingAccess access;
        try
        {
            access = timeline.teacherInBinding(bindingId, userId, now);
        }
        catch (ServiceException ex)
        {
            throw normalizeMissingBinding(ex);
        }
        return access != null && access.bindingActive() && access.currentTeacher() && access.classOpen();
    }

    @Override
    public boolean isActiveStudentOfBinding(Long userId, Long bindingId)
    {
        Instant now = clock.instant();
        EduStudentBindingAccess access;
        try
        {
            access = timeline.studentInBinding(bindingId, userId, now);
        }
        catch (ServiceException ex)
        {
            throw normalizeMissingBinding(ex);
        }
        return access != null && access.bindingActive() && access.active() && access.classOpen();
    }

    @Override
    public BindingContext getBindingContext(Long bindingId)
    {
        // 只取上下文：userId 传 null，契约仍返回 bindingId / teachingClassId / courseSpaceId。
        EduStudentBindingAccess access;
        try
        {
            access = timeline.studentInBinding(bindingId, null, clock.instant());
        }
        catch (ServiceException ex)
        {
            // 绑定不存在统一转 404；其余数据异常继续按「来源不可用」抛出。
            throw normalizeMissingBinding(ex);
        }
        if (access == null)
        {
            return null;
        }
        BindingContext context = new BindingContext();
        context.setBindingId(access.bindingId());
        context.setTeachingClassId(access.teachingClassId());
        context.setCourseSpaceId(access.courseSpaceId());
        return context;
    }

    @Override
    public List<BindingMember> listActiveMembers(Long bindingId)
    {
        List<EduStudentMemberSegment> segments = timeline.studentsInBinding(bindingId, clock.instant());
        if (segments == null || segments.isEmpty())
        {
            return List.of();
        }
        List<BindingMember> members = new ArrayList<>(segments.size());
        for (EduStudentMemberSegment segment : segments)
        {
            members.add(new BindingMember(segment.userId(), segment.teachingClassId(), segment.memberId()));
        }
        return members;
    }

    /**
     * 区分「绑定不存在」与其它数据异常。
     *
     * <p>第 2 组会在契约里把绑定不存在定为 code=404；上线前先用消息兜底，
     * code 生效后消息判断可以删掉。</p>
     *
     * @param ex 上游抛出的业务异常
     * @return 是否属于绑定不存在
     */
    private static boolean isBindingMissing(ServiceException ex)
    {
        if (Integer.valueOf(404).equals(ex.getCode()))
        {
            return true;
        }
        return "课程绑定不存在".equals(ex.getMessage());
    }

    /**
     * 把「绑定不存在」统一成 404，其它异常原样返回。
     *
     * @param ex 上游异常
     * @return 需要继续抛出的异常
     */
    private static ServiceException normalizeMissingBinding(ServiceException ex)
    {
        return isBindingMissing(ex) ? new ServiceException("课程绑定不存在", HttpStatus.NOT_FOUND) : ex;
    }
}
