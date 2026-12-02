package com.ruoyi.education.group4.port.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.course.api.EduMembershipTimelineService;
import com.ruoyi.education.course.api.EduStudentBindingAccess;
import com.ruoyi.education.course.api.EduStudentMemberSegment;
import com.ruoyi.education.course.api.EduTeacherBindingAccess;
import com.ruoyi.education.group4.domain.BindingContext;
import com.ruoyi.education.group4.domain.BindingMember;

/**
 * 课堂侧成员判定迁移到第 2 组时点契约后的回归。
 *
 * <p>锁定三件事：教师必须 {@code bindingActive && currentTeacher}（且班级开放）；
 * 学生用 {@code active} 快照；上游 {@code ServiceException} 不能被吞成 false。
 * 另外校验每次调用只取一次服务端时点。</p>
 */
class CourseAccessPortImplTest
{
    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private EduMembershipTimelineService timeline;

    private CountingClock clock;

    private CourseAccessPortImpl port;

    @BeforeEach
    void setUp()
    {
        timeline = mock(EduMembershipTimelineService.class);
        clock = new CountingClock(NOW);
        port = new CourseAccessPortImpl(timeline, clock);
    }

    @Test
    void teacherRequiresActiveBindingCurrentTeacherAndOpenClass()
    {
        when(timeline.teacherInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(teacher(true, true, true));
        assertTrue(port.isTeacherOfBinding(40L, 10L));

        when(timeline.teacherInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(teacher(false, true, true));
        assertFalse(port.isTeacherOfBinding(40L, 10L));

        when(timeline.teacherInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(teacher(true, true, false));
        assertFalse(port.isTeacherOfBinding(40L, 10L));

        when(timeline.teacherInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(teacher(true, false, true));
        assertFalse(port.isTeacherOfBinding(40L, 10L));
    }

    @Test
    void studentRequiresActiveAndOpenClass()
    {
        when(timeline.studentInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(student(true, true, true));
        assertTrue(port.isActiveStudentOfBinding(40L, 10L));

        when(timeline.studentInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(student(true, true, false));
        assertFalse(port.isActiveStudentOfBinding(40L, 10L));

        when(timeline.studentInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenReturn(student(true, false, true));
        assertFalse(port.isActiveStudentOfBinding(40L, 10L));
    }

    @Test
    void bindingContextMapsIdsWithoutRequiringUser()
    {
        when(timeline.studentInBinding(eq(10L), isNull(), eq(NOW))).thenReturn(student(true, true, false));

        BindingContext context = port.getBindingContext(10L);

        assertEquals(10L, context.getBindingId());
        assertEquals(20L, context.getTeachingClassId());
        assertEquals(30L, context.getCourseSpaceId());
        verify(timeline).studentInBinding(10L, null, NOW);
    }

    @Test
    void listActiveMembersMapsEnrollmentId()
    {
        when(timeline.studentsInBinding(eq(10L), eq(NOW))).thenReturn(List.of(
                new EduStudentMemberSegment(501L, 20L, 41L, "student", "学生一", NOW.minusSeconds(60), null),
                new EduStudentMemberSegment(502L, 20L, 42L, "student2", "学生二", NOW.minusSeconds(30), null)));

        List<BindingMember> members = port.listActiveMembers(10L);

        assertEquals(2, members.size());
        assertEquals(41L, members.get(0).userId());
        assertEquals(20L, members.get(0).teachingClassId());
        assertEquals(501L, members.get(0).enrollmentId());
        assertEquals(502L, members.get(1).enrollmentId());
    }

    @Test
    void emptyMembersReturnEmptyList()
    {
        when(timeline.studentsInBinding(eq(10L), eq(NOW))).thenReturn(List.of());
        assertTrue(port.listActiveMembers(10L).isEmpty());
    }

    @Test
    void overlappingSegmentsFailureIsNotSwallowed()
    {
        when(timeline.teacherInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenThrow(new ServiceException("教师在课程绑定下存在多条重叠任课记录"));
        when(timeline.studentInBinding(eq(10L), eq(40L), eq(NOW)))
                .thenThrow(new ServiceException("学生在课程绑定下存在多条重叠入班记录"));

        assertThrows(ServiceException.class, () -> port.isTeacherOfBinding(40L, 10L));
        assertThrows(ServiceException.class, () -> port.isActiveStudentOfBinding(40L, 10L));
    }

    @Test
    void missingBindingIsNormalizedTo404()
    {
        // 契约过渡期：消息与 code 两种形态都要识别成 404。
        when(timeline.studentInBinding(eq(99L), any(), any()))
                .thenThrow(new ServiceException("课程绑定不存在"));
        ServiceException byMessage = assertThrows(ServiceException.class, () -> port.getBindingContext(99L));
        assertEquals(404, byMessage.getCode());

        when(timeline.studentInBinding(eq(98L), any(), any()))
                .thenThrow(new ServiceException("课程绑定不存在", 404));
        ServiceException byCode = assertThrows(ServiceException.class, () -> port.getBindingContext(98L));
        assertEquals(404, byCode.getCode());

        // 教师/学生校验同样把「绑定不存在」转 404，而不是当成 false。
        when(timeline.teacherInBinding(eq(96L), any(), any()))
                .thenThrow(new ServiceException("课程绑定不存在"));
        ServiceException teacherCheck = assertThrows(ServiceException.class, () -> port.isTeacherOfBinding(40L, 96L));
        assertEquals(404, teacherCheck.getCode());

        when(timeline.studentInBinding(eq(95L), any(), any()))
                .thenThrow(new ServiceException("课程绑定不存在"));
        ServiceException studentCheck = assertThrows(ServiceException.class,
                () -> port.isActiveStudentOfBinding(40L, 95L));
        assertEquals(404, studentCheck.getCode());
    }

    @Test
    void otherDataExceptionStillPropagates()
    {
        when(timeline.studentInBinding(eq(97L), any(), any()))
                .thenThrow(new ServiceException("时点列返回无法识别的非空值", 500));
        assertThrows(ServiceException.class, () -> port.getBindingContext(97L));
    }

    @Test
    void eachCallUsesASingleServerInstant()
    {
        when(timeline.teacherInBinding(eq(10L), eq(40L), any())).thenReturn(teacher(true, true, true));
        when(timeline.studentInBinding(eq(10L), eq(40L), any())).thenReturn(student(true, true, true));
        when(timeline.studentInBinding(eq(10L), isNull(), any())).thenReturn(student(true, true, false));

        port.isTeacherOfBinding(40L, 10L);
        assertEquals(1, clock.calls);

        port.isActiveStudentOfBinding(40L, 10L);
        assertEquals(2, clock.calls);

        port.getBindingContext(10L);
        assertEquals(3, clock.calls);
    }

    @Test
    void nullSnapshotIsTreatedAsNoAccess()
    {
        when(timeline.teacherInBinding(eq(10L), eq(40L), any())).thenReturn(null);
        when(timeline.studentInBinding(eq(10L), eq(40L), any())).thenReturn(null);

        assertFalse(port.isTeacherOfBinding(40L, 10L));
        assertFalse(port.isActiveStudentOfBinding(40L, 10L));
        assertNull(port.getBindingContext(10L));
    }

    private static EduStudentBindingAccess student(boolean bindingActive, boolean classOpen, boolean active)
    {
        return new EduStudentBindingAccess(10L, 20L, 30L, 40L, bindingActive, classOpen, active, null, null);
    }

    private static EduTeacherBindingAccess teacher(boolean bindingActive, boolean classOpen, boolean currentTeacher)
    {
        return new EduTeacherBindingAccess(10L, 20L, "演示教学班 A", "TC-A", 30L,
                NOW.minusSeconds(3600), null, 40L, "teacher", "演示教师",
                bindingActive, classOpen, currentTeacher,
                currentTeacher ? "LEAD" : null, currentTeacher ? Boolean.TRUE : null);
    }

    private static final class CountingClock extends Clock
    {
        private final Instant fixed;

        private int calls;

        private CountingClock(Instant fixed)
        {
            this.fixed = fixed;
        }

        @Override
        public Instant instant()
        {
            calls++;
            return fixed;
        }

        @Override
        public ZoneId getZone()
        {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone)
        {
            return this;
        }
    }
}
