package com.ruoyi.education.group4.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Param;

/**
 * 课堂开课准备查询（默认发布、最近备课方案、默认随堂题模板）。
 *
 * <p>成员判定走第 2 组 {@code EduMembershipTimelineService}；资源校验与题目快照走
 * 第 3 组 {@code ClassroomResourceProvider}，本 Mapper 不再直读资源/题目表。</p>
 */
public interface Group4SupportMapper
{
    Map<String, Object> selectDefaultSlideRelease(@Param("bindingId") Long bindingId);

    Map<String, Object> selectLatestLessonPlan(@Param("bindingId") Long bindingId);

    Map<String, Object> selectDefaultQuizTemplate(@Param("bindingId") Long bindingId);
}
