package com.ruoyi.education.group3.support;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;

public final class Group3Requests
{
    private Group3Requests()
    {
    }

    /**
     * 资料发布请求。
     * <p>
     * source 区分发布入口：{@code PREPARE} 表示课前准备，缺省或其他值按课程建设（{@code STUDIO}）处理。
     * </p>
     */
    public record ReleaseResource(
            Long bindingId,
            Long resourceVersionId,
            String opensAt,
            String closesAt,
            String source)
    {
        public ReleaseResource(Long bindingId, Long resourceVersionId, String opensAt, String closesAt)
        {
            this(bindingId, resourceVersionId, opensAt, closesAt, "STUDIO");
        }
    }

    public record Question(
            Long bindingId,
            Long folderId,
            String title,
            String questionKind,
            String stem,
            List<String> options,
            JsonNode answer,
            String explanation,
            String scoringRubric,
            BigDecimal maxScore,
            List<Long> knowledgePointIds,
            String difficulty,
            String tags)
    {
    }

    public record QuestionVersion(
            Long bindingId,
            String questionKind,
            String stem,
            List<String> options,
            JsonNode answer,
            String explanation,
            String scoringRubric,
            BigDecimal maxScore,
            List<Long> knowledgePointIds,
            String difficulty,
            String tags)
    {
    }

    /** 题目资源库：把本课程题目发布到资源库。 */
    public record ShareQuestions(Long bindingId, List<Long> questionIds)
    {
    }

    /** 题目资源库：撤回共享。 */
    public record WithdrawShares(Long bindingId, List<Long> shareIds)
    {
    }

    /** 题目资源库：把共享题目引入当前课程题库。 */
    public record ImportSharedQuestions(Long bindingId, Long folderId, List<Long> shareIds)
    {
    }

    /** 组卷请求：按题型/难度/知识点/标签筛选，随机或顺序取指定数量。 */
    public record ComposePaper(
            Long bindingId,
            String questionKind,
            String difficulty,
            String knowledgePoint,
            String tag,
            Integer count,
            String mode)
    {
    }

    /** 资料增强设置：下载开关、预览水印、视频任务点配置。 */
    public record ResourceEnhance(
            Long bindingId,
            Boolean downloadEnabled,
            String watermarkText,
            Boolean taskEnabled,
            Integer taskRequiredSeconds)
    {
    }

    /** 学生视频观看进度上报。 */
    public record WatchProgress(
            Long bindingId,
            Integer watchedSeconds)
    {
    }

    public record Status(String status)
    {
    }

    public record LessonPlan(
            Long bindingId,
            Long lessonId,
            String title,
            String privateNotes,
            List<Long> materialVersionIds,
            Long quizQuestionVersionId,
            String quizTitle,
            Integer durationSeconds,
            Boolean markReady)
    {
    }

    public record PreviewTask(
            Long bindingId,
            Long lessonId,
            String title,
            String instructions,
            String opensAt,
            String closesAt,
            String answerOpensAt,
            Long questionVersionId,
            List<Long> questionVersionIds,
            List<Long> resourceVersionIds)
    {
    }

    public record PreviewSubmission(Map<String, JsonNode> answers)
    {
    }

    /** P0 预习环节：在大纲小节下创建环节，refId 由类型决定。 */
    public record PrestudyStage(
            Long bindingId,
            Long unitId,
            String stageKind,
            Long refId,
            String title,
            String content,
            Integer sortOrder)
    {
    }

    /** P0 预习环节更新：目前只允许改标题与排序。 */
    public record PrestudyStageUpdate(
            Long bindingId,
            String title,
            Integer sortOrder)
    {
    }

    /** 按课次发布预习环节。 */
    public record PrestudyPublish(
            Long bindingId,
            List<Long> stageIds,
            String opensAt,
            String closesAt)
    {
    }

    /** 按课次撤回预习环节；stageIds 为空表示撤回该课次全部已发布环节。 */
    public record PrestudyWithdraw(
            Long bindingId,
            List<Long> stageIds)
    {
    }

    /** 创建任务时选择“向学生公布”：把已有任务绑定为已发布的预习环节。 */
    public record PrestudyTaskBind(
            Long bindingId,
            Long lessonId,
            Long unitId,
            String stageKind,
            Long refId,
            String title,
            String opensAt,
            String closesAt)
    {
    }

    /** 讨论话题（DISCUSSION 环节）创建请求。 */
    public record DiscussionTopic(
            Long bindingId,
            Long lessonId,
            Long folderId,
            String title,
            String content,
            String category,
            String knowledgePoint,
            String publishScope,
            List<Long> publishUserIds,
            String opensAt,
            String closesAt,
            Boolean allowAnonymous,
            Boolean allowAttachment,
            Boolean allowReply,
            Boolean allowStudentTopic,
            Boolean scoreEnabled,
            BigDecimal scoreMax,
            Boolean pinned,
            Boolean featured)
    {
    }

    /** 讨论回复请求；parentPostId 为空表示顶层发言，非空表示楼中楼回复。 */
    public record DiscussionPost(
            Long bindingId,
            Long topicId,
            Long parentPostId,
            String content,
            Boolean anonymous,
            String attachmentName,
            String attachmentUrl)
    {
    }

    /** 讨论操作请求；value 用于承载文件夹 ID、评分值或 settings 字段。 */
    public record DiscussionAction(
            Long bindingId,
            Long topicId,
            Long postId,
            String action,
            Object value)
    {
    }

    /** 讨论文件夹创建请求。 */
    public record DiscussionFolder(
            Long bindingId,
            String name)
    {
    }

    /** 时间轴环节更新请求；DISCUSSION 用于更新话题设置，其他 kind 更新对应业务对象。 */
    public record UpdateStage(
            Long bindingId,
            String kind,
            Long id,
            String title,
            String instructions,
            String privateNotes,
            String opensAt,
            String closesAt,
            String answerOpensAt,
            Integer durationSeconds)
    {
    }

    /** 时间轴环节删除（软归档）请求。 */
    public record RemoveStage(
            Long bindingId,
            String kind,
            Long id)
    {
    }

    /**
     * 创建外链资料请求。
     * <p>
     * linkKind: URL 表示普通外部链接，BOOK 表示在线图书链接。
     * releaseSource: NONE 表示仅保存草稿，STUDIO/PREPARE 表示同时发布。
     * </p>
     */
    public record CreateLinkResource(
            Long bindingId,
            String title,
            Long unitId,
            Long folderId,
            String externalUri,
            String linkKind,
            String releaseSource,
            String origin)
    {
        public CreateLinkResource
        {
            if (releaseSource == null || releaseSource.isBlank())
            {
                releaseSource = "NONE";
            }
            if (origin == null || origin.isBlank())
            {
                origin = "STUDIO";
            }
        }
    }

    /** 学生个人笔记保存请求。 */
    public record StudentNote(
            Long bindingId,
            String content)
    {
    }
}
