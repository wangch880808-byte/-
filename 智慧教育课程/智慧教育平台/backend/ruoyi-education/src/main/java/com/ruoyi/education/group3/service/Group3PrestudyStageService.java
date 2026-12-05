package com.ruoyi.education.group3.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.mapper.Group3Mapper;
import com.ruoyi.education.group3.support.Group3Constants;
import com.ruoyi.education.group3.support.Group3Requests;
import com.ruoyi.education.group3.support.Group3Security;
import com.ruoyi.education.group3.support.Group3Time;

/**
 * P0 课前预习改造：以课程大纲（章 -> 节）组织预习环节，并按课次发布。
 *
 * <p>一个环节在大纲小节下只保存一份定义；发布记录 {@code edu_preview_stage_publish}
 * 记录该环节当前挂在哪个课次、使用什么时间窗，以及底层题目/资料/讨论的引用。
 * 学生端只在大纲中展示环节名称，未发布或不在开放窗口内的环节统一返回 423。</p>
 */
@Service
public class Group3PrestudyStageService
{
    private static final int HTTP_LOCKED = 423;

    private final Group3Mapper mapper;
    private final Group3AccessService accessService;
    private final Group3DiscussionService discussionService;
    private final Group3PrepareService prepareService;

    public Group3PrestudyStageService(
            Group3Mapper mapper,
            Group3AccessService accessService,
            Group3DiscussionService discussionService,
            Group3PrepareService prepareService)
    {
        this.mapper = mapper;
        this.accessService = accessService;
        this.discussionService = discussionService;
        this.prepareService = prepareService;
    }

    /* ==================== 教师端 ==================== */

    /** 教师大纲：章节树 + 小节下的环节及当前发布状态。 */
    public Map<String, Object> teacherOutline(Long bindingId)
    {
        Map<String, Object> binding = accessService.requireTeacherBinding(bindingId);
        Long courseSpaceId = Group3AccessService.asLong(binding.get("courseSpaceId"));
        List<Map<String, Object>> units = mapper.selectCourseOutline(courseSpaceId);
        List<Map<String, Object>> stages = mapper.selectPreviewStages(bindingId);
        for (Map<String, Object> stage : stages)
        {
            stage.put("state", stage.get("publishId") != null ? "PUBLISHED" : "UNPUBLISHED");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bindingId", bindingId);
        result.put("units", units);
        result.put("stages", stages);
        return Group3Time.withServerTime(result);
    }

    @Transactional
    public Map<String, Object> createStage(Group3Requests.PrestudyStage request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> binding = accessService.requireTeacherBinding(request.bindingId());
        if (!Boolean.TRUE.equals(binding.get("canPublish")))
        {
            throw new ServiceException("当前教师账号无发布权限", HttpStatus.FORBIDDEN);
        }
        Long courseSpaceId = Group3AccessService.asLong(binding.get("courseSpaceId"));
        if (request.unitId() == null)
        {
            throw new ServiceException("请选择所属小节", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> unit = findUnit(courseSpaceId, request.unitId());
        if (unit == null)
        {
            throw new ServiceException("小节不存在或不属于当前课程", HttpStatus.BAD_REQUEST);
        }
        if (!"SECTION".equals(String.valueOf(unit.get("unitKind"))))
        {
            throw new ServiceException("预习环节只能安排在小节下", HttpStatus.BAD_REQUEST);
        }
        String kind = normalizeKind(request.stageKind());
        String title = trimToNull(request.title());
        Long refId = request.refId();
        Long userId = Group3Security.currentUserId();

        if ("QUIZ".equals(kind))
        {
            if (refId == null)
            {
                throw new ServiceException("请选择题目", HttpStatus.BAD_REQUEST);
            }
            Map<String, Object> version = mapper.selectQuestionVersion(request.bindingId(), refId, userId);
            if (version == null)
            {
                throw new ServiceException("题目不属于当前课程", HttpStatus.BAD_REQUEST);
            }
            if (title == null)
            {
                title = trimToNull(version.get("stem"));
            }
        }
        else if ("RESOURCE".equals(kind))
        {
            if (refId == null)
            {
                throw new ServiceException("请选择资料版本", HttpStatus.BAD_REQUEST);
            }
            Map<String, Object> version = accessService.teacherVersion(request.bindingId(), refId);
            if (title == null)
            {
                title = trimToNull(version.get("title"));
            }
        }
        else
        {
            String content = trimToNull(request.content());
            if (content == null)
            {
                throw new ServiceException("讨论环节正文不能为空", HttpStatus.BAD_REQUEST);
            }
            if (title == null)
            {
                throw new ServiceException("讨论环节标题不能为空", HttpStatus.BAD_REQUEST);
            }
            refId = discussionService.createTopic(new Group3Requests.DiscussionTopic(
                    request.bindingId(), null, null, title, content, null, null, "CLASS", null,
                    null, null, false, false, true, false, false, null, false, false));
        }
        if (title == null)
        {
            throw new ServiceException("环节标题不能为空", HttpStatus.BAD_REQUEST);
        }
        if (title.length() > 200)
        {
            throw new ServiceException("环节标题不能超过 200 个字符", HttpStatus.BAD_REQUEST);
        }
        Integer sortOrder = request.sortOrder();
        if (sortOrder == null || sortOrder < 0)
        {
            sortOrder = mapper.selectMaxPreviewStageSort(request.bindingId(), request.unitId()) + 1;
        }

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("bindingId", request.bindingId());
        row.put("courseSpaceId", courseSpaceId);
        row.put("unitId", request.unitId());
        row.put("stageKind", kind);
        row.put("refId", refId);
        row.put("title", title);
        row.put("sortOrder", sortOrder);
        row.put("stageStatus", "READY");
        row.put("lessonId", null);
        row.put("userId", userId);
        mapper.insertPreviewStage(row);
        return mapper.selectPreviewStage(request.bindingId(),
                Group3AccessService.asLong(row.get("id")));
    }

    @Transactional
    public Map<String, Object> updateStage(Long stageId, Group3Requests.PrestudyStageUpdate request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        accessService.requireTeacherBinding(request.bindingId());
        Map<String, Object> stage = mapper.selectPreviewStage(request.bindingId(), stageId);
        if (stage == null)
        {
            throw new ServiceException("预习环节不存在或不属于当前教学班", HttpStatus.NOT_FOUND);
        }
        String title = trimToNull(request.title());
        if (title != null && title.length() > 200)
        {
            throw new ServiceException("环节标题不能超过 200 个字符", HttpStatus.BAD_REQUEST);
        }
        if (title == null && request.sortOrder() == null)
        {
            throw new ServiceException("没有可更新的预习环节内容", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("stageId", stageId);
        row.put("bindingId", request.bindingId());
        row.put("title", title);
        row.put("sortOrder", request.sortOrder());
        mapper.updatePreviewStage(row);
        return mapper.selectPreviewStage(request.bindingId(), stageId);
    }

    @Transactional
    public Map<String, Object> deleteStage(Long bindingId, Long stageId)
    {
        accessService.requireTeacherBinding(bindingId);
        Map<String, Object> stage = mapper.selectPreviewStage(bindingId, stageId);
        if (stage == null)
        {
            throw new ServiceException("预习环节不存在或不属于当前教学班", HttpStatus.NOT_FOUND);
        }
        if (stage.get("publishId") != null)
        {
            // 删除已发布环节时先双向撤回，避免学生端残留。
            Map<String, Object> publish = mapper.selectActiveStagePublish(bindingId, stageId);
            if (publish != null)
            {
                withdrawOne(bindingId, publish, Group3Security.currentUserId(), true);
            }
        }
        if ("DISCUSSION".equals(String.valueOf(stage.get("stageKind"))) && stage.get("refId") != null)
        {
            mapper.updateDiscussionTopicStatus(bindingId,
                    Group3AccessService.asLong(stage.get("refId")), "ARCHIVED");
        }
        mapper.archivePreviewStage(bindingId, stageId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stageId", stageId);
        result.put("deleted", true);
        return result;
    }

    /**
     * 时间轴按业务对象删除环节时，同步撤回发布并归档预习环节，避免学生端残留。
     * <p>业务表本身的归档由调用方完成，这里只负责预习环节一侧。</p>
     */
    @Transactional
    public void archiveStageByBusiness(Long bindingId, String kind, Long targetId)
    {
        Map<String, Object> publish = findStagePublishByBusiness(bindingId, kind, targetId);
        if (publish == null)
        {
            return;
        }
        Long publishId = Group3AccessService.asLong(publish.get("publishId"));
        if (publishId != null)
        {
            mapper.withdrawPreviewStagePublish(publishId, bindingId);
        }
        mapper.archivePreviewStage(bindingId, Group3AccessService.asLong(publish.get("stageId")));
    }

    /**
     * 时间轴恢复业务对象时同步恢复预习阶段：阶段重新变为 READY，
     * 最近一次发布记录重新置为 ACTIVE，学生端沿用原时间窗重新可见。
     */
    @Transactional
    public void restoreStageByBusiness(Long bindingId, String kind, Long targetId)
    {
        Map<String, Object> publish = findStagePublishByBusiness(bindingId, kind, targetId);
        if (publish == null)
        {
            return;
        }
        Long stageId = Group3AccessService.asLong(publish.get("stageId"));
        Long publishId = Group3AccessService.asLong(publish.get("publishId"));
        if (stageId == null || publishId == null)
        {
            return;
        }
        Map<String, Object> active = mapper.selectActiveStagePublish(bindingId, stageId);
        if (active != null)
        {
            Long activePublishId = Group3AccessService.asLong(active.get("publishId"));
            if (activePublishId != null && !activePublishId.equals(publishId))
            {
                mapper.withdrawPreviewStagePublish(activePublishId, bindingId);
            }
        }
        mapper.restorePreviewStage(bindingId, stageId);
        mapper.restorePreviewStagePublish(publishId, bindingId);
    }

    private Map<String, Object> findStagePublishByBusiness(
            Long bindingId, String kind, Long targetId)
    {
        if (bindingId == null || targetId == null)
        {
            return null;
        }
        String type = kind == null ? "" : kind.trim().toUpperCase();
        if ("QUIZ".equals(type))
        {
            return mapper.selectLatestStagePublishByAssignment(bindingId, targetId);
        }
        if ("DISCUSSION".equals(type))
        {
            return mapper.selectLatestStagePublishByTopic(bindingId, targetId);
        }
        if ("MATERIAL".equals(type) || "DRAFT".equals(type))
        {
            Long releaseId = mapper.selectActiveReleaseIdByResource(bindingId, targetId);
            if (releaseId == null)
            {
                releaseId = mapper.selectLatestReleaseIdByResource(bindingId, targetId);
            }
            return releaseId == null ? null
                    : mapper.selectLatestStagePublishByRelease(bindingId, releaseId);
        }
        return null;
    }

    /** 按课次发布环节：题目生成预习任务、资料生成发布记录、讨论打开话题窗口。 */
    @Transactional
    public Map<String, Object> publish(Long lessonId, Group3Requests.PrestudyPublish request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> binding = accessService.requireTeacherBinding(request.bindingId());
        if (!Boolean.TRUE.equals(binding.get("canPublish")))
        {
            throw new ServiceException("当前教师账号无发布权限", HttpStatus.FORBIDDEN);
        }
        Long bindingId = request.bindingId();
        if (mapper.selectLesson(bindingId, lessonId) == null)
        {
            throw new ServiceException("课次不属于当前教学班", HttpStatus.BAD_REQUEST);
        }
        Long courseSpaceId = Group3AccessService.asLong(binding.get("courseSpaceId"));
        Long teachingClassId = Group3AccessService.asLong(binding.get("teachingClassId"));
        Long userId = Group3Security.currentUserId();

        LocalDateTime opensAt = Group3Time.parseUtc(request.opensAt(), "开放时间");
        LocalDateTime closesAt = Group3Time.parseUtc(request.closesAt(), "截止时间");
        if (opensAt == null)
        {
            opensAt = Group3Time.nowUtc();
        }
        if (closesAt == null || !closesAt.isAfter(opensAt))
        {
            throw new ServiceException("截止时间必须晚于开放时间", HttpStatus.BAD_REQUEST);
        }
        if (!closesAt.isAfter(Group3Time.nowUtc()))
        {
            throw new ServiceException("截止时间必须晚于当前时间", HttpStatus.BAD_REQUEST);
        }
        List<Long> stageIds = distinct(request.stageIds());
        if (stageIds.isEmpty())
        {
            throw new ServiceException("请选择要发布的预习环节", HttpStatus.BAD_REQUEST);
        }
        if (stageIds.size() > 100)
        {
            throw new ServiceException("单次最多发布 100 个环节", HttpStatus.BAD_REQUEST);
        }

        List<Map<String, Object>> published = new ArrayList<>();
        for (Long stageId : stageIds)
        {
            Map<String, Object> stage = mapper.selectPreviewStage(bindingId, stageId);
            if (stage == null)
            {
                throw new ServiceException("预习环节不存在或不属于当前教学班", HttpStatus.NOT_FOUND);
            }
            if (!"READY".equals(String.valueOf(stage.get("stageStatus"))))
            {
                throw new ServiceException("环节「" + stage.get("title") + "」当前不可发布", HttpStatus.CONFLICT);
            }
            String kind = String.valueOf(stage.get("stageKind"));
            Long refId = Group3AccessService.asLong(stage.get("refId"));
            Map<String, Object> existing = mapper.selectActiveStagePublish(bindingId, stageId);
            if (existing != null)
            {
                // 幂等：同一环节重复发布时只更新课次与开放窗口，不重复生成业务数据。
                Long assignmentId = Group3AccessService.asLong(existing.get("assignmentId"));
                Long releaseId = Group3AccessService.asLong(existing.get("releaseId"));
                Long topicId = Group3AccessService.asLong(existing.get("topicId"));
                if ("QUIZ".equals(kind))
                {
                    syncAssignmentStage(assignmentId, bindingId, lessonId, opensAt, closesAt, null);
                }
                else if ("RESOURCE".equals(kind))
                {
                    Long activeReleaseId = mapper.selectActiveReleaseIdByVersion(bindingId, refId);
                    if (activeReleaseId == null)
                    {
                        releaseId = publishResourceStage(refId, bindingId, courseSpaceId,
                                opensAt, closesAt, userId);
                    }
                    else
                    {
                        releaseId = activeReleaseId;
                        updateReleaseWindow(releaseId, bindingId, opensAt, closesAt);
                    }
                }
                else if ("DISCUSSION".equals(kind))
                {
                    publishDiscussionTopic(bindingId, topicId, lessonId, opensAt, closesAt);
                }
                else
                {
                    throw new ServiceException("不支持的环节类型", HttpStatus.BAD_REQUEST);
                }
                mapper.updatePreviewStagePublish(publishWindowRow(
                        Group3AccessService.asLong(existing.get("publishId")), bindingId,
                        lessonId, releaseId, opensAt, closesAt));
                Map<String, Object> stageUpdate = new LinkedHashMap<>();
                stageUpdate.put("stageId", stageId);
                stageUpdate.put("bindingId", bindingId);
                stageUpdate.put("lessonId", lessonId);
                mapper.updatePreviewStage(stageUpdate);
                published.add(publishItem(stageId, kind, stage.get("title"),
                        assignmentId, releaseId, topicId));
                continue;
            }
            Long assignmentId = null;
            Long releaseId = null;
            Long topicId = null;
            if ("QUIZ".equals(kind))
            {
                assignmentId = publishQuizStage(stage, bindingId, courseSpaceId, teachingClassId,
                        lessonId, opensAt, closesAt, userId);
            }
            else if ("RESOURCE".equals(kind))
            {
                releaseId = publishResourceStage(refId, bindingId, courseSpaceId, opensAt, closesAt, userId);
            }
            else if ("DISCUSSION".equals(kind))
            {
                topicId = refId;
                Map<String, Object> topicRow = new LinkedHashMap<>();
                topicRow.put("bindingId", bindingId);
                topicRow.put("topicId", topicId);
                topicRow.put("lessonId", lessonId);
                topicRow.put("opensAt", opensAt);
                topicRow.put("closesAt", closesAt);
                if (mapper.publishDiscussionTopicForStage(topicRow) == 0)
                {
                    throw new ServiceException("讨论话题不存在或已被删除", HttpStatus.NOT_FOUND);
                }
            }
            else
            {
                throw new ServiceException("不支持的环节类型", HttpStatus.BAD_REQUEST);
            }

            Map<String, Object> publish = new LinkedHashMap<>();
            publish.put("stageId", stageId);
            publish.put("bindingId", bindingId);
            publish.put("lessonId", lessonId);
            publish.put("assignmentId", assignmentId);
            publish.put("releaseId", releaseId);
            publish.put("topicId", topicId);
            publish.put("opensAt", opensAt);
            publish.put("closesAt", closesAt);
            publish.put("userId", userId);
            mapper.insertPreviewStagePublish(publish);

            Map<String, Object> stageUpdate = new LinkedHashMap<>();
            stageUpdate.put("stageId", stageId);
            stageUpdate.put("bindingId", bindingId);
            stageUpdate.put("lessonId", lessonId);
            mapper.updatePreviewStage(stageUpdate);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("stageId", stageId);
            item.put("stageKind", kind);
            item.put("title", stage.get("title"));
            item.put("assignmentId", assignmentId);
            item.put("releaseId", releaseId);
            item.put("topicId", topicId);
            published.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("lessonId", lessonId);
        result.put("published", published.size());
        result.put("stages", published);
        result.put("opensAt", toIso(opensAt));
        result.put("closesAt", toIso(closesAt));
        return Group3Time.withServerTime(result);
    }

    /**
     * 创建任务时“向学生公布”：把已创建的任务绑定到课次并生成发布记录。
     * <p>不会重复创建底层任务（预习任务/资料发布/讨论话题），仅补充学生端预习环节。</p>
     */
    @Transactional
    public Map<String, Object> bindTask(Group3Requests.PrestudyTaskBind request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> binding = accessService.requireTeacherBinding(request.bindingId());
        if (!Boolean.TRUE.equals(binding.get("canPublish")))
        {
            throw new ServiceException("当前教师账号无发布权限", HttpStatus.FORBIDDEN);
        }
        Long bindingId = request.bindingId();
        if (request.lessonId() == null)
        {
            throw new ServiceException("请选择关联课次", HttpStatus.BAD_REQUEST);
        }
        if (mapper.selectLesson(bindingId, request.lessonId()) == null)
        {
            throw new ServiceException("课次不属于当前教学班", HttpStatus.BAD_REQUEST);
        }
        Long courseSpaceId = Group3AccessService.asLong(binding.get("courseSpaceId"));
        if (request.unitId() == null)
        {
            throw new ServiceException("请选择所属小节", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> unit = findUnit(courseSpaceId, request.unitId());
        if (unit == null || !"SECTION".equals(String.valueOf(unit.get("unitKind"))))
        {
            throw new ServiceException("预习环节只能安排在小节下", HttpStatus.BAD_REQUEST);
        }
        String kind = normalizeKind(request.stageKind());
        Long refId = request.refId();
        if (refId == null)
        {
            throw new ServiceException("任务信息不完整", HttpStatus.BAD_REQUEST);
        }
        String title = trimToNull(request.title());
        if ("QUIZ".equals(kind))
        {
            Map<String, Object> assignment = mapper.selectAssignmentStage(bindingId, refId);
            if (assignment == null)
            {
                throw new ServiceException("预习任务不存在或不属于当前教学班", HttpStatus.NOT_FOUND);
            }
            if (title == null)
            {
                title = trimToNull(assignment.get("title"));
            }
        }
        else if ("RESOURCE".equals(kind))
        {
            Map<String, Object> version = accessService.teacherVersion(bindingId, refId);
            if (title == null)
            {
                title = trimToNull(version.get("title"));
            }
        }
        else if ("DISCUSSION".equals(kind))
        {
            Map<String, Object> topic = mapper.selectDiscussionTopic(
                    bindingId, refId, Group3Security.currentUserId());
            if (topic == null)
            {
                throw new ServiceException("讨论话题不存在或已被删除", HttpStatus.NOT_FOUND);
            }
            if (title == null)
            {
                title = trimToNull(topic.get("title"));
            }
        }
        else
        {
            throw new ServiceException("不支持的环节类型", HttpStatus.BAD_REQUEST);
        }
        if (title == null)
        {
            title = "课前准备任务";
        }
        if (title.length() > 200)
        {
            title = title.substring(0, 200);
        }

        LocalDateTime opensAt = Group3Time.parseUtc(request.opensAt(), "开放时间");
        LocalDateTime closesAt = Group3Time.parseUtc(request.closesAt(), "截止时间");
        LocalDateTime now = Group3Time.nowUtc();
        if (opensAt == null)
        {
            opensAt = now;
        }
        if (closesAt != null && (!closesAt.isAfter(opensAt) || !closesAt.isAfter(now)))
        {
            throw new ServiceException("截止时间必须晚于开放时间且晚于当前时间",
                    HttpStatus.BAD_REQUEST);
        }
        if (closesAt == null)
        {
            closesAt = opensAt.plusDays(7);
        }
        Long userId = Group3Security.currentUserId();
        Integer sortOrder = mapper.selectMaxPreviewStageSort(bindingId, request.unitId()) + 1;

        Long assignmentId = "QUIZ".equals(kind) ? refId : null;
        Long releaseId = "RESOURCE".equals(kind)
                ? mapper.selectActiveReleaseIdByVersion(bindingId, refId) : null;
        Long topicId = "DISCUSSION".equals(kind) ? refId : null;

        // 幂等：同一业务对象（任务/资料/话题）只保留一个生效的预习环节。
        Map<String, Object> existing = findActivePublish(bindingId, kind, refId,
                assignmentId, releaseId, topicId);
        if (existing != null)
        {
            Long stageId = Group3AccessService.asLong(existing.get("stageId"));
            if ("QUIZ".equals(kind))
            {
                syncAssignmentStage(assignmentId, bindingId, request.lessonId(), opensAt, closesAt, title);
            }
            else if ("RESOURCE".equals(kind))
            {
                Long activeReleaseId = mapper.selectActiveReleaseIdByVersion(bindingId, refId);
                if (activeReleaseId == null)
                {
                    releaseId = publishResourceStage(refId, bindingId, courseSpaceId,
                            opensAt, closesAt, userId);
                }
                else
                {
                    releaseId = activeReleaseId;
                    updateReleaseWindow(releaseId, bindingId, opensAt, closesAt);
                }
            }
            else
            {
                publishDiscussionTopic(bindingId, topicId, request.lessonId(), opensAt, closesAt);
            }
            mapper.updatePreviewStagePublish(publishWindowRow(
                    Group3AccessService.asLong(existing.get("publishId")), bindingId,
                    request.lessonId(), releaseId, opensAt, closesAt));
            Map<String, Object> stageUpdate = new LinkedHashMap<>();
            stageUpdate.put("stageId", stageId);
            stageUpdate.put("bindingId", bindingId);
            stageUpdate.put("lessonId", request.lessonId());
            mapper.updatePreviewStage(stageUpdate);
            return bindResult(stageId, kind, title, request.lessonId(),
                    assignmentId, releaseId, topicId, opensAt, closesAt);
        }

        Map<String, Object> stageRow = new LinkedHashMap<>();
        stageRow.put("bindingId", bindingId);
        stageRow.put("courseSpaceId", courseSpaceId);
        stageRow.put("unitId", request.unitId());
        stageRow.put("stageKind", kind);
        stageRow.put("refId", refId);
        stageRow.put("title", title);
        stageRow.put("sortOrder", sortOrder);
        stageRow.put("stageStatus", "READY");
        stageRow.put("lessonId", request.lessonId());
        stageRow.put("userId", userId);
        mapper.insertPreviewStage(stageRow);
        Long stageId = Group3AccessService.asLong(stageRow.get("id"));

        if ("QUIZ".equals(kind))
        {
            syncAssignmentStage(assignmentId, bindingId, request.lessonId(), opensAt, closesAt, title);
        }
        else if ("RESOURCE".equals(kind))
        {
            if (releaseId == null)
            {
                releaseId = publishResourceStage(refId, bindingId, courseSpaceId,
                        opensAt, closesAt, userId);
            }
            else
            {
                updateReleaseWindow(releaseId, bindingId, opensAt, closesAt);
            }
        }
        else if (topicId != null)
        {
            publishDiscussionTopic(bindingId, topicId, request.lessonId(), opensAt, closesAt);
        }

        Map<String, Object> publish = new LinkedHashMap<>();
        publish.put("stageId", stageId);
        publish.put("bindingId", bindingId);
        publish.put("lessonId", request.lessonId());
        publish.put("assignmentId", assignmentId);
        publish.put("releaseId", releaseId);
        publish.put("topicId", topicId);
        publish.put("opensAt", opensAt);
        publish.put("closesAt", closesAt);
        publish.put("userId", userId);
        mapper.insertPreviewStagePublish(publish);

        return bindResult(stageId, kind, title, request.lessonId(),
                assignmentId, releaseId, topicId, opensAt, closesAt);
    }

    /** 按课次撤回：未指定 stageIds 时撤回该课次全部已发布环节。 */
    @Transactional
    public Map<String, Object> withdraw(Long lessonId, Group3Requests.PrestudyWithdraw request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> binding = accessService.requireTeacherBinding(request.bindingId());
        Long bindingId = request.bindingId();
        if (mapper.selectLesson(bindingId, lessonId) == null)
        {
            throw new ServiceException("课次不属于当前教学班", HttpStatus.BAD_REQUEST);
        }
        Long userId = Group3Security.currentUserId();
        List<Map<String, Object>> publishes = new ArrayList<>();
        List<Long> stageIds = distinct(request.stageIds());
        if (stageIds.isEmpty())
        {
            publishes.addAll(mapper.selectActiveStagePublishesByLesson(bindingId, lessonId));
        }
        else
        {
            for (Long stageId : stageIds)
            {
                Map<String, Object> publish = mapper.selectActiveStagePublish(bindingId, stageId);
                if (publish == null)
                {
                    continue;
                }
                if (!lessonId.equals(Group3AccessService.asLong(publish.get("lessonId"))))
                {
                    throw new ServiceException("环节不属于该课次", HttpStatus.BAD_REQUEST);
                }
                publishes.add(publish);
            }
        }
        int withdrawn = 0;
        for (Map<String, Object> publish : publishes)
        {
            withdrawn += withdrawOne(bindingId, publish, userId, true);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("lessonId", lessonId);
        result.put("withdrawn", withdrawn);
        return result;
    }

    /** 撤回单个环节，不依赖课次（用于未排课环节）。 */
    @Transactional
    public Map<String, Object> withdrawStage(Long stageId, Group3Requests.PrestudyWithdraw request)
    {
        if (request == null || request.bindingId() == null)
        {
            throw new ServiceException("教学班不能为空", HttpStatus.BAD_REQUEST);
        }
        accessService.requireTeacherBinding(request.bindingId());
        Long bindingId = request.bindingId();
        Map<String, Object> publish = mapper.selectActiveStagePublish(bindingId, stageId);
        if (publish == null)
        {
            throw new ServiceException("该环节未发布或已撤回", HttpStatus.NOT_FOUND);
        }
        int withdrawn = withdrawOne(bindingId, publish, Group3Security.currentUserId(), true);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stageId", stageId);
        result.put("withdrawn", withdrawn);
        return result;
    }

    /* ==================== 学生端 ==================== */

    /** 学生大纲：只给章节与小节下环节的状态，不返回题目/资料内容。 */
    public Map<String, Object> studentOutline(Long bindingId)
    {
        Map<String, Object> binding = accessService.requireStudentBinding(bindingId);
        Long courseSpaceId = Group3AccessService.asLong(binding.get("courseSpaceId"));
        Long userId = Group3Security.currentUserId();
        List<Map<String, Object>> units = mapper.selectCourseOutline(courseSpaceId);
        List<Map<String, Object>> stages = mapper.selectPreviewStages(bindingId);
        Map<Long, Boolean> submittedByStage = new LinkedHashMap<>();
        for (Map<String, Object> row : mapper.selectStudentPrestudySubmitted(bindingId, userId))
        {
            submittedByStage.put(Group3AccessService.asLong(row.get("stageId")),
                    ((Number) row.get("submitted")).intValue() > 0);
        }
        LocalDateTime now = Group3Time.nowUtc();
        List<Map<String, Object>> visible = new ArrayList<>();
        for (Map<String, Object> stage : stages)
        {
            // 未向学生公布（无发布记录）的环节不进入学生端；已公布的未排课环节也要展示。
            if (stage.get("publishId") == null)
            {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("stageId", stage.get("stageId"));
            item.put("unitId", stage.get("unitId"));
            item.put("stageKind", stage.get("stageKind"));
            item.put("title", stage.get("title"));
            item.put("sortOrder", stage.get("sortOrder"));
            item.put("lessonId", stage.get("publishedLessonId"));
            item.put("opensAt", stage.get("opensAt"));
            item.put("closesAt", stage.get("closesAt"));
            item.put("assignmentId", stage.get("assignmentId"));
            item.put("state", studentState(stage, now));
            if ("QUIZ".equals(String.valueOf(stage.get("stageKind"))))
            {
                item.put("submitted", Boolean.TRUE.equals(
                        submittedByStage.get(Group3AccessService.asLong(stage.get("stageId")))));
            }
            visible.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bindingId", bindingId);
        result.put("units", units);
        result.put("lessons", mapper.selectLessons(bindingId));
        result.put("stages", visible);
        return Group3Time.withServerTime(result);
    }

    /** 学生环节详情：未发布或不在窗口内直接 423，不泄露内容。 */
    public Map<String, Object> studentStageDetail(Long bindingId, Long stageId)
    {
        accessService.requireStudentBinding(bindingId);
        Map<String, Object> stage = mapper.selectPreviewStage(bindingId, stageId);
        if (stage == null)
        {
            throw new ServiceException("预习环节不存在或已被删除", HttpStatus.NOT_FOUND);
        }
        if (stage.get("publishId") == null)
        {
            throw new ServiceException("该环节未开放", HTTP_LOCKED);
        }
        String accessState = String.valueOf(stage.get("accessState"));
        if ("NOT_OPEN".equals(accessState))
        {
            throw new ServiceException("该环节未开放", HTTP_LOCKED);
        }
        if ("CLOSED".equals(accessState))
        {
            throw new ServiceException("该环节已截止", HTTP_LOCKED);
        }
        String kind = String.valueOf(stage.get("stageKind"));
        if ("QUIZ".equals(kind))
        {
            return prepareService.studentPreviewDetail(bindingId,
                    Group3AccessService.asLong(stage.get("assignmentId")));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stageId", stageId);
        result.put("stageKind", kind);
        result.put("title", stage.get("title"));
        result.put("state", "OPEN");
        result.put("opensAt", stage.get("opensAt"));
        result.put("closesAt", stage.get("closesAt"));
        if ("RESOURCE".equals(kind))
        {
            result.put("resourceVersionId", Group3AccessService.asLong(stage.get("refId")));
        }
        else
        {
            result.put("topicId", Group3AccessService.asLong(stage.get("refId")));
        }
        return Group3Time.withServerTime(result);
    }

    /* ==================== 内部方法 ==================== */

    private Map<String, Object> findActivePublish(
            Long bindingId, String kind, Long refId, Long assignmentId, Long releaseId, Long topicId)
    {
        if ("QUIZ".equals(kind))
        {
            return assignmentId == null ? null
                    : mapper.selectActiveStagePublishByAssignment(bindingId, assignmentId);
        }
        if ("RESOURCE".equals(kind))
        {
            return refId == null ? null
                    : mapper.selectActiveStagePublishByResourceVersion(bindingId, refId);
        }
        if ("DISCUSSION".equals(kind))
        {
            return topicId == null ? null
                    : mapper.selectActiveStagePublishByTopic(bindingId, topicId);
        }
        return null;
    }

    /** 发布为准：把课次与开放窗口回写到预习任务。 */
    private void syncAssignmentStage(Long assignmentId, Long bindingId, Long lessonId,
            LocalDateTime opensAt, LocalDateTime closesAt, String title)
    {
        if (assignmentId == null)
        {
            return;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("assignmentId", assignmentId);
        row.put("bindingId", bindingId);
        row.put("lessonId", lessonId);
        row.put("opensAt", opensAt);
        row.put("closesAt", closesAt);
        row.put("title", title);
        mapper.updateAssignmentStage(row);
    }

    private void updateReleaseWindow(Long releaseId, Long bindingId,
            LocalDateTime opensAt, LocalDateTime closesAt)
    {
        if (releaseId == null)
        {
            return;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("releaseId", releaseId);
        row.put("bindingId", bindingId);
        row.put("opensAt", opensAt);
        row.put("closesAt", closesAt);
        mapper.updateReleaseWindow(row);
    }

    private void publishDiscussionTopic(Long bindingId, Long topicId, Long lessonId,
            LocalDateTime opensAt, LocalDateTime closesAt)
    {
        if (topicId == null)
        {
            return;
        }
        Map<String, Object> topicRow = new LinkedHashMap<>();
        topicRow.put("bindingId", bindingId);
        topicRow.put("topicId", topicId);
        topicRow.put("lessonId", lessonId);
        topicRow.put("opensAt", opensAt);
        topicRow.put("closesAt", closesAt);
        if (mapper.publishDiscussionTopicForStage(topicRow) == 0)
        {
            throw new ServiceException("讨论话题不存在或已被删除", HttpStatus.NOT_FOUND);
        }
    }

    private Map<String, Object> publishWindowRow(Long publishId, Long bindingId, Long lessonId,
            Long releaseId, LocalDateTime opensAt, LocalDateTime closesAt)
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("publishId", publishId);
        row.put("bindingId", bindingId);
        row.put("lessonId", lessonId);
        row.put("releaseId", releaseId);
        row.put("opensAt", opensAt);
        row.put("closesAt", closesAt);
        return row;
    }

    private Map<String, Object> publishItem(Long stageId, String kind, Object title,
            Long assignmentId, Long releaseId, Long topicId)
    {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stageId", stageId);
        item.put("stageKind", kind);
        item.put("title", title);
        item.put("assignmentId", assignmentId);
        item.put("releaseId", releaseId);
        item.put("topicId", topicId);
        return item;
    }

    private Map<String, Object> bindResult(Long stageId, String kind, String title, Long lessonId,
            Long assignmentId, Long releaseId, Long topicId,
            LocalDateTime opensAt, LocalDateTime closesAt)
    {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stageId", stageId);
        result.put("stageKind", kind);
        result.put("title", title);
        result.put("lessonId", lessonId);
        result.put("assignmentId", assignmentId);
        result.put("releaseId", releaseId);
        result.put("topicId", topicId);
        result.put("opensAt", toIso(opensAt));
        result.put("closesAt", toIso(closesAt));
        return Group3Time.withServerTime(result);
    }

    /** 撤回单个环节：业务数据与发布记录同时处理；返回命中的发布记录数。 */
    private int withdrawOne(Long bindingId, Map<String, Object> publish, Long userId,
            boolean archiveBusiness)
    {
        String kind = String.valueOf(publish.get("stageKind"));
        Long assignmentId = Group3AccessService.asLong(publish.get("assignmentId"));
        Long releaseId = Group3AccessService.asLong(publish.get("releaseId"));
        Long topicId = Group3AccessService.asLong(publish.get("topicId"));
        if ("RESOURCE".equals(kind) && releaseId == null)
        {
            Long versionId = Group3AccessService.asLong(publish.get("refId"));
            if (versionId != null)
            {
                releaseId = mapper.selectActiveReleaseIdByVersion(bindingId, versionId);
            }
        }
        if (archiveBusiness)
        {
            if ("QUIZ".equals(kind) && assignmentId != null)
            {
                Map<String, Object> assignment = new LinkedHashMap<>();
                assignment.put("assignmentId", assignmentId);
                assignment.put("bindingId", bindingId);
                assignment.put("status", "ARCHIVED");
                mapper.updateAssignmentStatus(assignment);
            }
            else if ("RESOURCE".equals(kind) && releaseId != null)
            {
                Map<String, Object> revoke = new LinkedHashMap<>();
                revoke.put("releaseId", releaseId);
                revoke.put("bindingId", bindingId);
                revoke.put("userId", userId);
                revoke.put("reason", "预习环节撤回");
                mapper.revokeRelease(revoke);
            }
            else if ("DISCUSSION".equals(kind) && topicId != null)
            {
                mapper.withdrawDiscussionTopicForStage(bindingId, topicId);
            }
        }
        return mapper.withdrawPreviewStagePublish(
                Group3AccessService.asLong(publish.get("publishId")), bindingId);
    }

    private Long publishQuizStage(
            Map<String, Object> stage,
            Long bindingId,
            Long courseSpaceId,
            Long teachingClassId,
            Long lessonId,
            LocalDateTime opensAt,
            LocalDateTime closesAt,
            Long userId)
    {
        Long versionId = Group3AccessService.asLong(stage.get("refId"));
        Map<String, Object> version = mapper.selectQuestionVersion(bindingId, versionId, userId);
        if (version == null)
        {
            throw new ServiceException("题目版本不存在或不属于当前课程", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> assignment = new LinkedHashMap<>();
        assignment.put("bindingId", bindingId);
        assignment.put("teachingClassId", teachingClassId);
        assignment.put("courseSpaceId", courseSpaceId);
        assignment.put("lessonId", lessonId);
        assignment.put("title", stage.get("title"));
        assignment.put("instructions", "");
        assignment.put("opensAt", opensAt);
        assignment.put("closesAt", closesAt);
        assignment.put("answerOpensAt", null);
        assignment.put("userId", userId);
        mapper.insertAssignment(assignment);
        Long assignmentId = Group3AccessService.asLong(assignment.get("id"));

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("assignmentId", assignmentId);
        item.put("courseSpaceId", courseSpaceId);
        item.put("sortOrder", 1);
        item.put("itemKind", "QUESTION");
        item.put("prompt", version.get("stem"));
        item.put("questionId", version.get("questionId"));
        item.put("questionVersionId", version.get("versionId"));
        item.put("maxScore", version.get("maxScore"));
        mapper.insertAssignmentItem(item);

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("assignmentId", assignmentId);
        target.put("teachingClassId", teachingClassId);
        mapper.insertAssignmentTargets(target);
        return assignmentId;
    }

    private Long publishResourceStage(
            Long versionId,
            Long bindingId,
            Long courseSpaceId,
            LocalDateTime opensAt,
            LocalDateTime closesAt,
            Long userId)
    {
        if (versionId == null)
        {
            throw new ServiceException("资料环节缺少资料版本", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> version = accessService.teacherVersion(bindingId, versionId);
        Long resourceId = Group3AccessService.asLong(version.get("resourceId"));
        mapper.lockBinding(bindingId);
        Map<String, Object> ended = new LinkedHashMap<>();
        ended.put("bindingId", bindingId);
        ended.put("resourceId", resourceId);
        ended.put("source", Group3Constants.RELEASE_PREPARE);
        ended.put("endKind", "REPLACED");
        ended.put("userId", userId);
        ended.put("reason", "预习环节重新发布");
        mapper.endReleasesBySource(ended);

        Map<String, Object> release = new LinkedHashMap<>();
        release.put("bindingId", bindingId);
        release.put("courseSpaceId", courseSpaceId);
        release.put("resourceId", resourceId);
        release.put("resourceVersionId", versionId);
        release.put("releaseSource", Group3Constants.RELEASE_PREPARE);
        release.put("userId", userId);
        release.put("opensAt", opensAt);
        release.put("closesAt", closesAt);
        mapper.insertRelease(release);
        return Group3AccessService.asLong(release.get("id"));
    }

    private String studentState(Map<String, Object> stage, LocalDateTime now)
    {
        Object accessState = stage.get("accessState");
        if (accessState != null)
        {
            return String.valueOf(accessState);
        }
        return stage.get("publishId") == null ? "NOT_OPEN" : "OPEN";
    }

    private Map<String, Object> findUnit(Long courseSpaceId, Long unitId)
    {
        for (Map<String, Object> unit : mapper.selectCourseOutline(courseSpaceId))
        {
            if (unitId.equals(Group3AccessService.asLong(unit.get("unitId"))))
            {
                return unit;
            }
        }
        return null;
    }

    private String normalizeKind(String stageKind)
    {
        String kind = stageKind == null ? "" : stageKind.trim().toUpperCase();
        if (!"QUIZ".equals(kind) && !"RESOURCE".equals(kind) && !"DISCUSSION".equals(kind))
        {
            throw new ServiceException("环节类型必须是 QUIZ / RESOURCE / DISCUSSION",
                    HttpStatus.BAD_REQUEST);
        }
        return kind;
    }

    private String trimToNull(Object value)
    {
        if (value == null)
        {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private String toIso(LocalDateTime time)
    {
        return time.atZone(ZoneOffset.UTC).toInstant().toString();
    }

    private List<Long> distinct(List<Long> values)
    {
        if (values == null)
        {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long value : values)
        {
            if (value != null)
            {
                unique.add(value);
            }
        }
        return new ArrayList<>(unique);
    }
}
