package com.ruoyi.education.group3.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider;
import com.ruoyi.education.group3.mapper.Group3Mapper;
import com.ruoyi.education.group3.support.PreviewUrlSigner;

/**
 * 课堂资源与题目快照实现：发布校验、匿名签名预览地址、题目公开/教师快照。
 */
@Service
public class Group3ClassroomResourceProvider implements ClassroomResourceProvider
{
    public static final String REASON_NOT_FOUND = "NOT_FOUND";
    public static final String REASON_NOT_BOUND = "NOT_BOUND";
    public static final String REASON_WINDOW_CLOSED = "WINDOW_CLOSED";
    public static final String REASON_REVOKED = "REVOKED";
    public static final String REASON_PAGE_OUT_OF_RANGE = "PAGE_OUT_OF_RANGE";

    private static final int STATUS_UNAUTHORIZED = 401;
    private static final int STATUS_NOT_FOUND = 404;
    private static final int STATUS_GONE = 410;

    private final Group3Mapper mapper;
    private final Group3FileStorageService storage;
    private final PreviewUrlSigner signer;
    private final ObjectMapper objectMapper;

    public Group3ClassroomResourceProvider(
            Group3Mapper mapper,
            Group3FileStorageService storage,
            PreviewUrlSigner signer,
            ObjectMapper objectMapper)
    {
        this.mapper = mapper;
        this.storage = storage;
        this.signer = signer;
        this.objectMapper = objectMapper;
    }

    @Override
    public ReleaseValidation validateRelease(Long bindingId, Long releaseId, Long resourceVersionId, Integer pageNo)
    {
        if (bindingId == null || releaseId == null || resourceVersionId == null)
        {
            return ReleaseValidation.fail(REASON_NOT_FOUND);
        }
        Map<String, Object> row = mapper.selectReleaseCheck(bindingId, releaseId, resourceVersionId);
        if (row == null || row.isEmpty())
        {
            return ReleaseValidation.fail(REASON_NOT_FOUND);
        }
        String state = text(row.get("state"));
        if (!"VALID".equals(state))
        {
            return ReleaseValidation.fail(state == null || state.isBlank() ? REASON_NOT_FOUND : state);
        }
        if (pageNo != null && findPage(resourceVersionId, pageNo) == null)
        {
            return ReleaseValidation.fail(REASON_PAGE_OUT_OF_RANGE);
        }
        return ReleaseValidation.ok();
    }

    @Override
    public String anonymousPreviewUrl(
            Long bindingId, Long releaseId, Long resourceVersionId, Long sessionId, Integer pageNo)
    {
        if (bindingId == null || releaseId == null || resourceVersionId == null
                || sessionId == null || pageNo == null || pageNo < 1)
        {
            return null;
        }
        long exp = signer.nextExpiration();
        String sig = signer.sign(releaseId, resourceVersionId, bindingId, sessionId, pageNo, exp);
        return "/education/group3/public/previews/" + releaseId + "/" + pageNo
                + "?bindingId=" + bindingId
                + "&resourceVersionId=" + resourceVersionId
                + "&sessionId=" + sessionId
                + "&exp=" + exp
                + "&sig=" + sig;
    }

    @Override
    public int countPages(Long resourceVersionId)
    {
        if (resourceVersionId == null)
        {
            return 0;
        }
        return mapper.countResourcePages(resourceVersionId);
    }

    @Override
    public Map<String, Object> questionPublicSnapshot(Long questionVersionId)
    {
        return questionSnapshot(questionVersionId, false);
    }

    @Override
    public Map<String, Object> questionTeacherSnapshot(Long questionVersionId)
    {
        return questionSnapshot(questionVersionId, true);
    }

    private Map<String, Object> questionSnapshot(Long questionVersionId, boolean teacher)
    {
        Map<String, Object> row = requireQuestionRow(questionVersionId);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("questionId", row.get("questionId"));
        snapshot.put("questionVersionId", row.get("versionId"));
        snapshot.put("questionKind", row.get("questionKind"));
        snapshot.put("stem", row.get("stem"));
        snapshot.put("options", parseOptions(row.get("optionsJson")));
        snapshot.put("maxScore", row.get("maxScore"));
        if (teacher)
        {
            snapshot.put("answer", parseAnswer(row.get("answerJson")));
            snapshot.put("explanation", row.get("explanation"));
        }
        return snapshot;
    }

    /**
     * 匿名投影取页：先验签，再校验发布状态与页码，最后返回本地预览图路径。
     */
    public Path anonymousPreviewPath(
            long bindingId, long releaseId, long resourceVersionId, long sessionId,
            int pageNo, long exp, String sig)
    {
        if (!signer.verify(releaseId, resourceVersionId, bindingId, sessionId, pageNo, exp, sig))
        {
            throw new ServiceException("预览链接无效或已过期", STATUS_UNAUTHORIZED);
        }
        ReleaseValidation validation = validateRelease(bindingId, releaseId, resourceVersionId, pageNo);
        if (!validation.valid())
        {
            int status = REASON_PAGE_OUT_OF_RANGE.equals(validation.reason()) ? STATUS_NOT_FOUND : STATUS_GONE;
            throw new ServiceException(reasonMessage(validation.reason()), status);
        }
        Map<String, Object> page = findPage(resourceVersionId, pageNo);
        if (page == null)
        {
            throw new ServiceException("预览页不存在", STATUS_NOT_FOUND);
        }
        Path path = storage.path(text(page.get("previewStorageKey")));
        if (!Files.isRegularFile(path))
        {
            throw new ServiceException("预览页文件不存在", STATUS_NOT_FOUND);
        }
        return path;
    }

    private Map<String, Object> requireQuestionRow(Long questionVersionId)
    {
        if (questionVersionId == null)
        {
            throw new ServiceException("题目版本不存在", STATUS_NOT_FOUND);
        }
        Map<String, Object> row = mapper.selectQuestionSnapshotRow(questionVersionId);
        if (row == null || row.isEmpty())
        {
            throw new ServiceException("题目版本不存在", STATUS_NOT_FOUND);
        }
        return row;
    }

    private Map<String, Object> findPage(Long resourceVersionId, int pageNo)
    {
        return mapper.selectResourcePages(resourceVersionId).stream()
                .filter(page -> Integer.parseInt(String.valueOf(page.get("pageNo"))) == pageNo)
                .findFirst()
                .orElse(null);
    }

    private List<Object> parseOptions(Object json)
    {
        String raw = text(json);
        if (raw == null || raw.isBlank())
        {
            return List.of();
        }
        try
        {
            return objectMapper.readValue(raw, new TypeReference<List<Object>>()
            {
            });
        }
        catch (IOException error)
        {
            return List.of();
        }
    }

    private Object parseAnswer(Object json)
    {
        String raw = text(json);
        if (raw == null || raw.isBlank())
        {
            return null;
        }
        try
        {
            return objectMapper.readValue(raw, Object.class);
        }
        catch (IOException error)
        {
            return raw;
        }
    }

    private String reasonMessage(String reason)
    {
        if (REASON_NOT_BOUND.equals(reason))
        {
            return "发布记录与班级或资源版本不匹配";
        }
        if (REASON_WINDOW_CLOSED.equals(reason))
        {
            return "发布已结束或尚未开始";
        }
        if (REASON_REVOKED.equals(reason))
        {
            return "发布已撤回";
        }
        if (REASON_PAGE_OUT_OF_RANGE.equals(reason))
        {
            return "请求页码超出范围";
        }
        return "发布记录不存在";
    }

    private String text(Object value)
    {
        return value == null ? null : String.valueOf(value);
    }
}
