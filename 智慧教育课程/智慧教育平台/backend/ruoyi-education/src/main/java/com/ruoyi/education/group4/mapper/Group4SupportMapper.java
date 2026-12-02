package com.ruoyi.education.group4.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;

/**
 * 教学支撑查询（资源发布、题目快照）。
 *
 * <p>课程成员与绑定上下文已改为走第 2 组的 {@code EduMembershipTimelineService}，
 * 本 Mapper 不再持有教学班/成员相关 SQL。</p>
 */
public interface Group4SupportMapper
{
    int countValidRelease(@Param("bindingId") Long bindingId,
            @Param("releaseId") Long releaseId,
            @Param("resourceVersionId") Long resourceVersionId);

    int countResourcePage(@Param("resourceVersionId") Long resourceVersionId,
            @Param("pageNo") Integer pageNo);

    int countPagesByVersion(@Param("resourceVersionId") Long resourceVersionId);

    Map<String, Object> selectQuestionVersionRow(@Param("questionVersionId") Long questionVersionId);

    Map<String, Object> selectDefaultSlideRelease(@Param("bindingId") Long bindingId);

    Map<String, Object> selectLatestLessonPlan(@Param("bindingId") Long bindingId);

    Map<String, Object> selectDefaultQuizTemplate(@Param("bindingId") Long bindingId);

    /**
     * 课件某页的预览存储键（相对预览根目录）。
     */
    String selectPreviewStorageKey(@Param("resourceVersionId") Long resourceVersionId,
            @Param("pageNo") Integer pageNo);

    /**
     * 该用户能否查看这个资源版本：存在一条对本人所属教学班的有效发布。
     */
    int countPreviewAccess(@Param("userId") Long userId,
            @Param("resourceVersionId") Long resourceVersionId);
}
