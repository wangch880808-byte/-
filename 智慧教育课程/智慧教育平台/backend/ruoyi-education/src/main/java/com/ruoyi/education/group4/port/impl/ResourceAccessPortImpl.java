package com.ruoyi.education.group4.port.impl;

import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider;
import com.ruoyi.education.group3.contract.ClassroomResourceProvider.ReleaseValidation;
import com.ruoyi.education.group4.constant.EducationHttpStatus;
import com.ruoyi.education.group4.port.ResourceAccessPort;

/**
 * 资源访问端口：发布校验、匿名投影地址与题目快照都委托第 3 组的
 * {@link ClassroomResourceProvider}，课堂侧不再直查资源/题目表。
 */
@Service
public class ResourceAccessPortImpl implements ResourceAccessPort
{
    private static final String REASON_NOT_FOUND = "NOT_FOUND";

    private static final String REASON_NOT_BOUND = "NOT_BOUND";

    private static final String REASON_WINDOW_CLOSED = "WINDOW_CLOSED";

    private static final String REASON_REVOKED = "REVOKED";

    private static final String REASON_PAGE_OUT_OF_RANGE = "PAGE_OUT_OF_RANGE";

    private final ClassroomResourceProvider provider;

    public ResourceAccessPortImpl(ClassroomResourceProvider provider)
    {
        this.provider = Objects.requireNonNull(provider, "provider");
    }

    @Override
    public void validateRelease(Long bindingId, Long releaseId, Long resourceVersionId, Integer pageNo)
    {
        ReleaseValidation validation = provider.validateRelease(bindingId, releaseId, resourceVersionId, pageNo);
        if (validation != null && validation.valid())
        {
            return;
        }
        String reason = validation == null ? null : validation.reason();
        throw new ServiceException(message(reason), EducationHttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Override
    public String anonymousPreviewUrl(Long bindingId, Long releaseId, Long resourceVersionId,
            Long sessionId, Integer pageNo)
    {
        return provider.anonymousPreviewUrl(bindingId, releaseId, resourceVersionId, sessionId, pageNo);
    }

    @Override
    public int countPages(Long resourceVersionId)
    {
        return provider.countPages(resourceVersionId);
    }

    @Override
    public Map<String, Object> getQuestionPublicSnapshot(Long questionVersionId)
    {
        return provider.questionPublicSnapshot(questionVersionId);
    }

    @Override
    public Map<String, Object> getQuestionTeacherSnapshot(Long questionVersionId)
    {
        return provider.questionTeacherSnapshot(questionVersionId);
    }

    /**
     * 把第 3 组的校验原因翻成课堂页可直接展示的提示。
     *
     * @param reason 契约原因码
     * @return 中文提示
     */
    private static String message(String reason)
    {
        if (REASON_NOT_FOUND.equals(reason))
        {
            return "资源发布记录不存在";
        }
        if (REASON_NOT_BOUND.equals(reason))
        {
            return "资源版本与当前教学班不匹配";
        }
        if (REASON_WINDOW_CLOSED.equals(reason))
        {
            return "资源发布不在开放时间内";
        }
        if (REASON_REVOKED.equals(reason))
        {
            return "资源已撤回，无法开课";
        }
        if (REASON_PAGE_OUT_OF_RANGE.equals(reason))
        {
            return "页码超出资源范围";
        }
        return "资源未发布或版本无效";
    }
}
