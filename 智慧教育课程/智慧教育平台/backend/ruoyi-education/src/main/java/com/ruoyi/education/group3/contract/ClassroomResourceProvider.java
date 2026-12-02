package com.ruoyi.education.group3.contract;

import java.util.Map;

/**
 * 课堂投影与随堂题所需的资源/题目契约，供第四组课堂模块注入使用。
 *
 * 版本校验、签名预览地址、题目快照的口径见与第四组确认的对接文档。
 */
public interface ClassroomResourceProvider
{
    /**
     * 校验发布版本：release 归属、生效窗口、撤回状态与页码范围。
     *
     * @param pageNo 可为空，为空时只校验版本不校验页码
     */
    ReleaseValidation validateRelease(Long bindingId, Long releaseId, Long resourceVersionId, Integer pageNo);

    /**
     * 生成课堂投影用的匿名签名地址，任意必填参数为空时返回 null。
     *
     * @return 相对路径，第四组原样放入快照的 previewUrl
     */
    String anonymousPreviewUrl(Long bindingId, Long releaseId, Long resourceVersionId, Long sessionId, Integer pageNo);

    /** 资源版本总页数。 */
    int countPages(Long resourceVersionId);

    /** 题目公开快照：不含答案与解析，保留满分供投影展示。 */
    Map<String, Object> questionPublicSnapshot(Long questionVersionId);

    /** 题目教师快照：在公开快照基础上补充答案与解析。 */
    Map<String, Object> questionTeacherSnapshot(Long questionVersionId);

    /** 发布校验结果。 */
    record ReleaseValidation(boolean valid, String reason)
    {
        public static ReleaseValidation ok()
        {
            return new ReleaseValidation(true, null);
        }

        public static ReleaseValidation fail(String reason)
        {
            return new ReleaseValidation(false, reason);
        }
    }
}
