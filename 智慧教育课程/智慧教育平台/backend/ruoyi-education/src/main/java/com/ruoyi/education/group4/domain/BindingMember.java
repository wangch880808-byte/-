package com.ruoyi.education.group4.domain;

/**
 * 绑定下的在班学生成员（课堂活动目标快照用）。
 *
 * @param userId          学生账号 ID（sys_user.user_id）
 * @param teachingClassId 教学班 ID
 * @param enrollmentId    入班记录 ID（edu_class_student.id），即活动目标的 enrollment_id
 */
public record BindingMember(Long userId, Long teachingClassId, Long enrollmentId)
{
}
