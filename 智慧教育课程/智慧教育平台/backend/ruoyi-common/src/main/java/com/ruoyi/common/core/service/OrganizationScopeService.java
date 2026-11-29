package com.ruoyi.common.core.service;

import com.ruoyi.common.core.domain.model.OrganizationScope;

/**
 * 业务层可复用的管理员组织范围契约。
 *
 * <p>该接口放在 {@code ruoyi-common}，业务模块只依赖接口，不直接访问
 * {@code ruoyi-admin} 或 {@code ruoyi-framework} 的内部实现。权限规则只在实现层维护一份。</p>
 */
public interface OrganizationScopeService {
    /**
     * 管理员总览权限串。
     */
    String ADMIN_OVERVIEW_PERMISSION = "education:overview:admin";

    /**
     * 在请求线程捕获当前管理员在 {@code education:overview:admin} 下的组织范围。
     *
     * <p>若依部门数据权限依赖请求线程的 {@code PermissionContextHolder}，
     * 因此本方法必须在请求线程调用；返回的快照可以安全传给异步线程，
     * 异步线程不得再次调用本方法。</p>
     *
     * <p>无权限或无可信登录身份抛 {@code ForbiddenException}；
     * 来源查询失败返回 {@code UNAVAILABLE}，不能当成 {@code NO_DATA}。</p>
     *
     * @return 不可变组织范围快照；不会返回 {@code null}
     */
    OrganizationScope captureCurrent();

    /**
     * 把任意部门 ID 映射到所属学校根部门 ID。
     *
     * @param deptId 部门 ID，可为空
     * @return 学校根部门 ID；无法归属学校时返回 {@code null}
     */
    Long schoolIdOf(Long deptId);
}
