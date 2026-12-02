package com.ruoyi.education.group4.port;

import java.util.List;
import com.ruoyi.education.group4.domain.BindingContext;
import com.ruoyi.education.group4.domain.BindingMember;

/**
 * 课程成员与绑定访问端口。
 *
 * <p>实现由第 2 组 course 领域的成员时点契约
 * {@code com.ruoyi.education.course.api.EduMembershipTimelineService} 提供，
 * 课堂侧不再直读 {@code edu_course_class_binding} / {@code edu_class_teacher} /
 * {@code edu_class_student}。</p>
 */
public interface CourseAccessPort
{
    /**
     * 用户在绑定对应教学班当前是否为有效任课教师。
     *
     * @param userId    账号 ID
     * @param bindingId 课程—教学班绑定 ID
     * @return 绑定有效、班级开放且任课段覆盖当前时点时为 true
     */
    boolean isTeacherOfBinding(Long userId, Long bindingId);

    /**
     * 用户当前是否为该绑定下的有效在班学生。
     *
     * @param userId    账号 ID
     * @param bindingId 课程—教学班绑定 ID
     * @return 绑定有效、班级开放且在班区间覆盖当前时点时为 true
     */
    boolean isActiveStudentOfBinding(Long userId, Long bindingId);

    /**
     * 取绑定上下文（教学班、课程空间）。
     *
     * @param bindingId 绑定 ID
     * @return 绑定上下文
     * @throws com.ruoyi.common.exception.ServiceException 绑定不存在（code=404）或来源数据异常
     */
    BindingContext getBindingContext(Long bindingId);

    /**
     * 绑定下当前在班的学生成员，用于活动目标快照。
     *
     * @param bindingId 绑定 ID
     * @return 在班成员列表；无成员返回空列表
     */
    List<BindingMember> listActiveMembers(Long bindingId);
}
