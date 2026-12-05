package com.ruoyi.education.group3.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.mapper.Group3Mapper;
import com.ruoyi.education.group3.support.Group3Requests;

class Group3PrestudyStageServiceTest
{
    private static final Long BINDING_ID = 40001L;
    private static final Long COURSE_SPACE_ID = 5001L;
    private static final Long LESSON_ID = 60001L;
    private static final Long UNIT_ID = 70001L;
    private static final Long STAGE_ID = 80001L;
    private static final Long PUBLISH_ID = 90001L;
    private static final Long TOPIC_ID = 10001L;
    private static final Long QUIZ_ID = 11001L;

    private Group3Mapper mapper;
    private Group3AccessService accessService;
    private Group3PrestudyStageService service;

    @BeforeEach
    void setUp()
    {
        mapper = mock(Group3Mapper.class);
        accessService = mock(Group3AccessService.class);
        service = new Group3PrestudyStageService(mapper, accessService,
                mock(Group3DiscussionService.class), mock(Group3PrepareService.class));
    }

    @Test
    void emptyStageUpdateIsRejected()
    {
        when(accessService.requireTeacherBinding(BINDING_ID)).thenReturn(Map.of("canPublish", true));
        when(mapper.selectPreviewStage(BINDING_ID, STAGE_ID)).thenReturn(Map.of("stageId", STAGE_ID));

        ServiceException error = assertThrows(ServiceException.class, () -> service.updateStage(
                STAGE_ID, new Group3Requests.PrestudyStageUpdate(BINDING_ID, null, null)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getCode());
        verify(mapper, never()).updatePreviewStage(org.mockito.ArgumentMatchers.anyMap());
    }

    @Test
    void bindTaskRejectsCloseTimeBeforeNow()
    {
        when(accessService.requireTeacherBinding(BINDING_ID))
                .thenReturn(Map.of("canPublish", true, "courseSpaceId", COURSE_SPACE_ID));
        when(mapper.selectLesson(BINDING_ID, LESSON_ID)).thenReturn(Map.of("lessonId", LESSON_ID));
        when(mapper.selectCourseOutline(COURSE_SPACE_ID)).thenReturn(List.of(
                Map.of("unitId", UNIT_ID, "unitKind", "SECTION")));
        when(mapper.selectAssignmentStage(BINDING_ID, QUIZ_ID))
                .thenReturn(Map.of("assignmentId", QUIZ_ID, "title", "测验一"));

        String opensAt = Instant.now().minus(2, ChronoUnit.HOURS).toString();
        String closesAt = Instant.now().minus(1, ChronoUnit.HOURS).toString();
        ServiceException error = assertThrows(ServiceException.class, () -> service.bindTask(
                new Group3Requests.PrestudyTaskBind(BINDING_ID, LESSON_ID, UNIT_ID, "QUIZ",
                        QUIZ_ID, null, opensAt, closesAt)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getCode());
        verify(mapper, never()).selectMaxPreviewStageSort(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void restoreDiscussionStageReactivatesLatestPublish()
    {
        Map<String, Object> publish = new LinkedHashMap<>();
        publish.put("publishId", PUBLISH_ID);
        publish.put("stageId", STAGE_ID);
        publish.put("state", "WITHDRAWN");
        when(mapper.selectLatestStagePublishByTopic(BINDING_ID, TOPIC_ID)).thenReturn(publish);
        when(mapper.selectActiveStagePublish(BINDING_ID, STAGE_ID)).thenReturn(null);

        service.restoreStageByBusiness(BINDING_ID, "DISCUSSION", TOPIC_ID);

        verify(mapper).restorePreviewStage(BINDING_ID, STAGE_ID);
        verify(mapper).restorePreviewStagePublish(PUBLISH_ID, BINDING_ID);
    }

    @Test
    void restoreDiscussionStageWithdrawsConflictingActivePublish()
    {
        Map<String, Object> latest = new LinkedHashMap<>();
        latest.put("publishId", PUBLISH_ID);
        latest.put("stageId", STAGE_ID);
        when(mapper.selectLatestStagePublishByTopic(BINDING_ID, TOPIC_ID)).thenReturn(latest);
        when(mapper.selectActiveStagePublish(BINDING_ID, STAGE_ID))
                .thenReturn(Map.of("publishId", 91001L));

        service.restoreStageByBusiness(BINDING_ID, "DISCUSSION", TOPIC_ID);

        verify(mapper).withdrawPreviewStagePublish(91001L, BINDING_ID);
        verify(mapper).restorePreviewStage(BINDING_ID, STAGE_ID);
        verify(mapper).restorePreviewStagePublish(PUBLISH_ID, BINDING_ID);
    }
}
