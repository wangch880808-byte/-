package com.ruoyi.common.core.service;

import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.domain.model.OrganizationScope;

/**
 * 业务层可复用的组织范围服务。
 *
 * <p>该接口放在 {@code ruoyi-common}，业务模块只依赖接口，不直接访问
 * {@code ruoyi-admin} 或 {@code ruoyi-framework} 的内部实现。权限规则只在实现层维护一份。</p>
 */
public interface OrganizationScopeService {
    /**
     * 返回指定登录账号在指定权限下可访问的学校/组织范围。
     *
     * <p>异步线程必须使用该方法并显式传入登录时保存的 {@link LoginUser}，
     * 不能依赖请求线程的 {@code SecurityContext} 或 {@code PermissionContextHolder}。</p>
     *
     * <p>权限范围查询失败时抛出 {@code OrganizationScopeException}，调用方必须按“暂不可用”处理，
     * 不能当成空范围或零值。</p>
     *
     * @param loginUser  登录身份
     * @param permission 权限串，例如 {@code education:overview:admin}
     * @return 组织范围；不会返回 {@code null}
     */
    OrganizationScope currentScope(LoginUser loginUser, String permission);

    /**
     * 当前请求线程的便捷方法，仅供同步请求使用；异步线程请使用
     * {@link #currentScope(LoginUser, String)}。
     *
     * @param permission 权限串，例如 {@code education:overview:admin}
     * @return 组织范围；不会返回 {@code null}
     */
    OrganizationScope currentScope(String permission);

    /**
     * 把任意部门 ID 映射到所属学校根部门 ID。
     *
     * @param deptId 部门 ID，可为空
     * @return 学校根部门 ID；无法归属学校时返回 {@code null}
     */
    Long schoolIdOf(Long deptId);
}
