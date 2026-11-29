package com.ruoyi.education.overview.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.model.OrganizationScope;
import com.ruoyi.common.core.service.OrganizationScopeService;
import com.ruoyi.education.overview.dto.OverviewWindow;
import com.ruoyi.education.overview.exception.OverviewValidationException;
import com.ruoyi.education.overview.security.OverviewIdentityProvider;
import com.ruoyi.education.overview.service.OverviewQueryService;
import com.ruoyi.education.overview.support.OverviewWindowFactory;

/**
 * 三端总览聚合接口。
 *
 * <p>控制器只从服务端身份提供者取用户/组织，不接受客户端传入 userId/studentId。
 * 具体数据由 {@link OverviewQueryService} 通过端口聚合；端口缺失时返回
 * UNAVAILABLE item，不返回假数据。</p>
 *
 * <p>TODO：`education:overview:teacher`、`education:overview:student`、
 * `education:overview:admin` 权限串待第 1 组配置菜单/角色后联调；
 * 解除条件为权限数据落库、真实登录可用，并完成角色拦截验证。</p>
 */
@RestController
@RequestMapping("/education")
public class OverviewController
{
    private final OverviewQueryService queryService;

    private final OverviewWindowFactory windowFactory;

    private final OverviewIdentityProvider identityProvider;

    private final OrganizationScopeService organizationScopeService;

    /**
     * 创建总览控制器。
     *
     * @param queryService             聚合服务
     * @param windowFactory            时间窗工厂
     * @param identityProvider         可信身份提供者
     * @param organizationScopeService 第一组管理员组织范围契约
     */
    public OverviewController(OverviewQueryService queryService,
            OverviewWindowFactory windowFactory,
            OverviewIdentityProvider identityProvider,
            OrganizationScopeService organizationScopeService)
    {
        this.queryService = queryService;
        this.windowFactory = windowFactory;
        this.identityProvider = identityProvider;
        this.organizationScopeService = organizationScopeService;
    }

    /**
     * 教师教学总览。
     *
     * @param from    可选开始时间，RFC 3339 UTC
     * @param to      可选结束时间，RFC 3339 UTC
     * @param classId 可选教学班过滤；只能传本人授权班级，非正整数返回 400
     * @return 统一响应体，data 为总览响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:teacher')")
    @GetMapping("/teacher/overview")
    public AjaxResult teacherOverview(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Long classId)
    {
        OverviewWindow window = windowFactory.fromQuery(from, to);
        if (classId != null && classId <= 0L)
        {
            throw new OverviewValidationException("classId 必须为正整数");
        }
        Long userId = identityProvider.currentUserId();
        return AjaxResult.success(queryService.teacherOverview(userId, classId, window));
    }

    /**
     * 教师授权范围明细。
     *
     * <p>身份来自服务端认证上下文；classId 只用于在已授权范围内过滤，
     * 不允许借此读取其他教师或班级。权限与教师总览相同。</p>
     *
     * @param classId 可选教学班过滤；非正整数返回 400，非本人范围返回 403
     * @return 统一响应体，data 为范围明细响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:teacher')")
    @GetMapping("/teacher/overview/scopes")
    public AjaxResult teacherScopeDetail(@RequestParam(required = false) Long classId)
    {
        if (classId != null && classId <= 0L)
        {
            throw new OverviewValidationException("classId 必须为正整数");
        }
        Long userId = identityProvider.currentUserId();
        return AjaxResult.success(queryService.teacherScopeDetail(userId, classId));
    }

    /**
     * 学生今日待办。
     *
     * @param from 可选开始时间，RFC 3339 UTC
     * @param to   可选结束时间，RFC 3339 UTC
     * @return 统一响应体，data 为总览响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:student')")
    @GetMapping("/student/today-todos")
    public AjaxResult studentTodayTodos(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to)
    {
        OverviewWindow window = windowFactory.fromQuery(from, to);
        Long userId = identityProvider.currentUserId();
        return AjaxResult.success(queryService.studentTodayTodos(userId, window));
    }

    /**
     * 学生授权范围明细。
     *
     * <p>身份来自服务端认证上下文；不接收 userId、classId 或 bindingId。
     * 权限与学生总览相同。</p>
     *
     * @return 统一响应体，data 为范围明细响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:student')")
    @GetMapping("/student/today-todos/scopes")
    public AjaxResult studentScopeDetail()
    {
        Long userId = identityProvider.currentUserId();
        return AjaxResult.success(queryService.studentScopeDetail(userId));
    }

    /**
     * 管理员管理总览。
     *
     * @param from 可选开始时间，RFC 3339 UTC
     * @param to   可选结束时间，RFC 3339 UTC
     * @return 统一响应体，data 为总览响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:admin')")
    @GetMapping("/admin/overview")
    public AjaxResult adminOverview(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to)
    {
        OverviewWindow window = windowFactory.fromQuery(from, to);
        // 必须在请求线程捕获；异步源线程只使用不可变快照，不再次调用组织范围服务。
        OrganizationScope organizationScope = organizationScopeService.captureCurrent();
        return AjaxResult.success(queryService.adminOverview(organizationScope, window));
    }

    /**
     * 管理员待办事项。
     *
     * <p>来源未确认前只返回 NO_DATA/UNAVAILABLE，不返回自造待办。</p>
     *
     * @param from 可选开始时间，RFC 3339 UTC
     * @param to   可选结束时间，RFC 3339 UTC
     * @return 统一响应体，data 为总览响应
     */
    @PreAuthorize("@ss.hasPermi('education:overview:admin')")
    @GetMapping("/admin/todos")
    public AjaxResult adminTodos(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to)
    {
        OverviewWindow window = windowFactory.fromQuery(from, to);
        Long organizationId = identityProvider.currentOrganizationId();
        return AjaxResult.success(queryService.adminTodos(organizationId, window));
    }
}
