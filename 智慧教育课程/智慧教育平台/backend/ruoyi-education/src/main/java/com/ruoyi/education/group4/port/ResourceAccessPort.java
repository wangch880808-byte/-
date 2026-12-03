package com.ruoyi.education.group4.port;

import java.util.Map;

/**
 * 资源发布与投影预览访问端口。
 *
 * <p>实现委托第 3 组 {@code group3.contract.ClassroomResourceProvider}，
 * 课堂侧不再直读 {@code edu_resource_class_release} / {@code edu_resource_page} /
 * {@code edu_question_version}。</p>
 */
public interface ResourceAccessPort
{
    /**
     * 校验发布版本：归属、生效窗口、撤回状态与页码范围。
     *
     * @param pageNo 可为空，为空时只校验版本不校验页码
     * @throws com.ruoyi.common.exception.ServiceException 校验不通过（422，消息带原因）
     */
    void validateRelease(Long bindingId, Long releaseId, Long resourceVersionId, Integer pageNo);

    /**
     * 生成课堂投影用的匿名签名地址。
     *
     * @param sessionId 课堂会话 ID，参与签名；结束后由调用方停止下发
     * @return 带 exp/sig 的相对路径；参数缺失返回 null
     */
    String anonymousPreviewUrl(Long bindingId, Long releaseId, Long resourceVersionId,
            Long sessionId, Integer pageNo);

    int countPages(Long resourceVersionId);

    Map<String, Object> getQuestionPublicSnapshot(Long questionVersionId);

    Map<String, Object> getQuestionTeacherSnapshot(Long questionVersionId);
}
