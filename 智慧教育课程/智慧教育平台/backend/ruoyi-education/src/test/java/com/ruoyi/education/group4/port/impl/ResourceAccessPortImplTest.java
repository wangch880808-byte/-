package com.ruoyi.education.group4.port.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider.ReleaseValidation;

/**
 * 课堂资源端口迁移到第 3 组 {@link ClassroomResourceProvider} 后的回归。
 *
 * <p>重点：校验失败要转成 422 且带可读原因；匿名地址必须带 sessionId 透传；
 * 题目快照区分公开/教师两版；上游异常不吞。</p>
 */
class ResourceAccessPortImplTest
{
    private ClassroomResourceProvider provider;

    private ResourceAccessPortImpl port;

    @BeforeEach
    void setUp()
    {
        provider = mock(ClassroomResourceProvider.class);
        port = new ResourceAccessPortImpl(provider);
    }

    @Test
    void validReleasePasses()
    {
        when(provider.validateRelease(1L, 2L, 3L, 1)).thenReturn(ReleaseValidation.ok());

        assertDoesNotThrow(() -> port.validateRelease(1L, 2L, 3L, 1));
        verify(provider).validateRelease(1L, 2L, 3L, 1);
    }

    @Test
    void invalidReasonsBecomeUnprocessableWithReadableMessage()
    {
        List<String[]> cases = List.of(
                new String[] {"NOT_FOUND", "资源发布记录不存在"},
                new String[] {"NOT_BOUND", "资源版本与当前教学班不匹配"},
                new String[] {"WINDOW_CLOSED", "资源发布不在开放时间内"},
                new String[] {"REVOKED", "资源已撤回，无法开课"},
                new String[] {"PAGE_OUT_OF_RANGE", "页码超出资源范围"});

        for (String[] item : cases)
        {
            when(provider.validateRelease(any(), any(), any(), any()))
                    .thenReturn(ReleaseValidation.fail(item[0]));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> port.validateRelease(1L, 2L, 3L, 1));
            assertEquals(422, ex.getCode());
            assertTrue(ex.getMessage().contains(item[1]), "reason=" + item[0] + " msg=" + ex.getMessage());
        }
    }

    @Test
    void unknownOrNullReasonFallsBackToGenericMessage()
    {
        when(provider.validateRelease(any(), any(), any(), any()))
                .thenReturn(ReleaseValidation.fail("SOMETHING_NEW"));
        assertTrue(assertThrows(ServiceException.class, () -> port.validateRelease(1L, 2L, 3L, 1))
                .getMessage().contains("资源未发布或版本无效"));

        when(provider.validateRelease(any(), any(), any(), any())).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> port.validateRelease(1L, 2L, 3L, 1))
                .getMessage().contains("资源未发布或版本无效"));
    }

    @Test
    void anonymousPreviewUrlPassesSessionIdThrough()
    {
        when(provider.anonymousPreviewUrl(1L, 2L, 3L, 4L, 5))
                .thenReturn("/education/group3/public/previews/2/5?exp=1&sig=abc");

        String url = port.anonymousPreviewUrl(1L, 2L, 3L, 4L, 5);

        assertTrue(url.contains("sig=abc"));
        verify(provider).anonymousPreviewUrl(1L, 2L, 3L, 4L, 5);
    }

    @Test
    void anonymousPreviewUrlKeepsNullWhenProviderRejects()
    {
        when(provider.anonymousPreviewUrl(any(), any(), any(), any(), any())).thenReturn(null);
        assertNull(port.anonymousPreviewUrl(1L, 2L, null, 4L, 5));
    }

    @Test
    void countPagesAndSnapshotsDelegate()
    {
        when(provider.countPages(3L)).thenReturn(12);
        when(provider.questionPublicSnapshot(9L)).thenReturn(Map.of("stem", "公开题干", "maxScore", 10));
        when(provider.questionTeacherSnapshot(9L)).thenReturn(Map.of("stem", "公开题干", "answer", "[1]"));

        assertEquals(12, port.countPages(3L));
        assertEquals("公开题干", port.getQuestionPublicSnapshot(9L).get("stem"));
        assertEquals("[1]", port.getQuestionTeacherSnapshot(9L).get("answer"));
    }

    @Test
    void providerFailurePropagates()
    {
        when(provider.questionTeacherSnapshot(9L)).thenThrow(new ServiceException("题目版本不存在", 404));
        assertThrows(ServiceException.class, () -> port.getQuestionTeacherSnapshot(9L));
    }
}
