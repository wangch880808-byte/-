package com.ruoyi.education.group3.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider.ReleaseValidation;
import com.ruoyi.education.group3.mapper.Group3Mapper;
import com.ruoyi.education.group3.support.PreviewUrlSigner;

class Group3ClassroomResourceProviderTest
{
    private static final long BINDING_ID = 81L;
    private static final long RELEASE_ID = 61L;
    private static final long VERSION_ID = 71L;
    private static final long SESSION_ID = 91L;
    private static final int PAGE_NO = 2;

    private Group3Mapper mapper;
    private Group3FileStorageService storage;
    private PreviewUrlSigner signer;
    private Group3ClassroomResourceProvider provider;

    @BeforeEach
    void setUp()
    {
        mapper = mock(Group3Mapper.class);
        storage = mock(Group3FileStorageService.class);
        signer = mock(PreviewUrlSigner.class);
        provider = new Group3ClassroomResourceProvider(mapper, storage, signer, new ObjectMapper());
    }

    @Test
    void validateReleaseAcceptsValidReleaseAndPage()
    {
        when(mapper.selectReleaseCheck(BINDING_ID, RELEASE_ID, VERSION_ID))
                .thenReturn(Map.of("releaseId", RELEASE_ID, "state", "VALID"));
        when(mapper.selectResourcePages(VERSION_ID)).thenReturn(List.of(page(PAGE_NO)));

        ReleaseValidation result = provider.validateRelease(BINDING_ID, RELEASE_ID, VERSION_ID, PAGE_NO);
        assertTrue(result.valid());
        assertNull(result.reason());
    }

    @Test
    void validateReleaseReturnsBusinessReasons()
    {
        when(mapper.selectReleaseCheck(BINDING_ID, RELEASE_ID, VERSION_ID))
                .thenReturn(Map.of("state", "REVOKED"));
        assertEquals("REVOKED",
                provider.validateRelease(BINDING_ID, RELEASE_ID, VERSION_ID, PAGE_NO).reason());

        when(mapper.selectReleaseCheck(BINDING_ID, RELEASE_ID, VERSION_ID)).thenReturn(null);
        assertEquals("NOT_FOUND",
                provider.validateRelease(BINDING_ID, RELEASE_ID, VERSION_ID, PAGE_NO).reason());

        assertFalse(provider.validateRelease(null, RELEASE_ID, VERSION_ID, PAGE_NO).valid());
    }

    @Test
    void validateReleaseRejectsPageOutOfRange()
    {
        when(mapper.selectReleaseCheck(BINDING_ID, RELEASE_ID, VERSION_ID))
                .thenReturn(Map.of("state", "VALID"));
        when(mapper.selectResourcePages(VERSION_ID)).thenReturn(List.of(page(1)));

        ReleaseValidation result = provider.validateRelease(BINDING_ID, RELEASE_ID, VERSION_ID, 3);
        assertFalse(result.valid());
        assertEquals("PAGE_OUT_OF_RANGE", result.reason());
    }

    @Test
    void anonymousPreviewUrlEmbedsSignatureAndExpiration()
    {
        when(signer.nextExpiration()).thenReturn(1000L);
        when(signer.sign(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, 1000L)).thenReturn("abc123");

        String url = provider.anonymousPreviewUrl(BINDING_ID, RELEASE_ID, VERSION_ID, SESSION_ID, PAGE_NO);
        assertEquals("/education/group3/public/previews/61/2?bindingId=81&resourceVersionId=71"
                + "&sessionId=91&exp=1000&sig=abc123", url);
        assertNull(provider.anonymousPreviewUrl(BINDING_ID, RELEASE_ID, VERSION_ID, null, PAGE_NO));
    }

    @Test
    void countPagesDelegatesToMapper()
    {
        when(mapper.countResourcePages(VERSION_ID)).thenReturn(12);
        assertEquals(12, provider.countPages(VERSION_ID));
        assertEquals(0, provider.countPages(null));
    }

    @Test
    void questionSnapshotsHideAnswerForPublic()
    {
        when(mapper.selectQuestionSnapshotRow(VERSION_ID)).thenReturn(questionRow());

        Map<String, Object> publicSnapshot = provider.questionPublicSnapshot(VERSION_ID);
        assertEquals(List.of("A", "B"), publicSnapshot.get("options"));
        assertEquals("10.00", String.valueOf(publicSnapshot.get("maxScore")));
        assertFalse(publicSnapshot.containsKey("answer"));
        assertFalse(publicSnapshot.containsKey("explanation"));

        Map<String, Object> teacherSnapshot = provider.questionTeacherSnapshot(VERSION_ID);
        assertEquals("A", teacherSnapshot.get("answer"));
        assertEquals("单选解析", teacherSnapshot.get("explanation"));
    }

    @Test
    void anonymousPreviewPathRejectsBadSignature()
    {
        when(signer.verify(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), anyLong(), anyString()))
                .thenReturn(false);

        ServiceException error = assertThrows(ServiceException.class,
                () -> provider.anonymousPreviewPath(BINDING_ID, RELEASE_ID, VERSION_ID, SESSION_ID, PAGE_NO, 1000L, "bad"));
        assertEquals(401, error.getCode());
    }

    @Test
    void anonymousPreviewPathRejectsRevokedRelease()
    {
        when(signer.verify(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), anyLong(), anyString()))
                .thenReturn(true);
        when(mapper.selectReleaseCheck(BINDING_ID, RELEASE_ID, VERSION_ID))
                .thenReturn(Map.of("state", "REVOKED"));

        ServiceException error = assertThrows(ServiceException.class,
                () -> provider.anonymousPreviewPath(BINDING_ID, RELEASE_ID, VERSION_ID, SESSION_ID, PAGE_NO, 1000L, "sig"));
        assertEquals(410, error.getCode());
    }

    private Map<String, Object> page(int pageNo)
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("pageNo", pageNo);
        row.put("previewStorageKey", "resources/1/page-" + pageNo + ".png");
        return row;
    }

    private Map<String, Object> questionRow()
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("versionId", VERSION_ID);
        row.put("questionId", 51L);
        row.put("questionKind", "SINGLE");
        row.put("stem", "示例题干");
        row.put("optionsJson", "[\"A\",\"B\"]");
        row.put("answerJson", "\"A\"");
        row.put("explanation", "单选解析");
        row.put("maxScore", new java.math.BigDecimal("10.00"));
        return row;
    }
}
