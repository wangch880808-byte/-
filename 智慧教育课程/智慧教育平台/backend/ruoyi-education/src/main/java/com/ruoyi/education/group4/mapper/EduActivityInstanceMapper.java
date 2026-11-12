package com.ruoyi.education.group4.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.education.group4.domain.activity.EduActivityInstance;

/**
 * 活动实例数据层。
 */
public interface EduActivityInstanceMapper
{
    EduActivityInstance selectById(@Param("activityId") Long activityId);

    List<EduActivityInstance> selectOpenByBindingId(@Param("bindingId") Long bindingId);

    /**
     * 快照用活动：进行中，或已关闭且已公布答案（投影/学生可看公开结果）。
     */
    List<EduActivityInstance> selectSnapshotByBindingId(@Param("bindingId") Long bindingId);

    List<EduActivityInstance> selectOpenBySessionId(@Param("sessionId") Long sessionId);

    int insert(EduActivityInstance instance);

    int updateStatus(@Param("activityId") Long activityId, @Param("status") String status);

    int updateAnswerOpensAt(@Param("activityId") Long activityId);
}
