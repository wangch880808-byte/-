package com.ruoyi.web.controller.education;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.constant.SysDeptType;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.domain.model.OrganizationScope;
import com.ruoyi.common.core.service.OrganizationScopeService;
import com.ruoyi.common.exception.ForbiddenException;
import com.ruoyi.common.exception.OrganizationScopeException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 管理员组织范围契约的默认实现。
 *
 * <p>只在请求线程读取当前登录身份和部门数据权限；返回快照后，异步线程不再
 * 调用本实现，也不依赖 {@code PermissionContextHolder}。不修改调用方已有的
 * SecurityContext；{@link EduSchoolScope} 只做权限串的保存和恢复。</p>
 */
@Service
public class OrganizationScopeServiceImpl implements OrganizationScopeService {
    private final EduSchoolScope scope;

    public OrganizationScopeServiceImpl(EduSchoolScope scope) {
        this.scope = scope;
    }

    @Override
    public OrganizationScope captureCurrent() {
        Instant asOf = Instant.now();
        LoginUser loginUser;
        try {
            loginUser = SecurityUtils.getLoginUser();
        } catch (RuntimeException exception) {
            throw new ForbiddenException("缺少可信登录身份");
        }
        if (loginUser == null || loginUser.getUserId() == null) {
            throw new ForbiddenException("缺少可信登录身份");
        }
        try {
            if (!SecurityUtils.hasPermi(ADMIN_OVERVIEW_PERMISSION)) {
                throw new ForbiddenException("没有教育总览权限");
            }
        } catch (ForbiddenException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ForbiddenException("缺少可信登录身份或权限");
        }

        Long userId = loginUser.getUserId();
        Long deptId = loginUser.getUser() == null ? null : loginUser.getUser().getDeptId();
        Long schoolId = null;
        try {
            schoolId = scope.schoolIdOf(deptId);
            boolean superAdmin = loginUser.getUser() != null && loginUser.getUser().isAdmin();
            List<SysRole> roles = superAdmin
                    ? List.of() : qualifyingRoles(loginUser.getUser(), ADMIN_OVERVIEW_PERMISSION);
            if (!superAdmin && roles.isEmpty()) {
                return OrganizationScope.noData(userId, deptId, schoolId,
                        ADMIN_OVERVIEW_PERMISSION, asOf);
            }

            boolean allSchools = superAdmin || roles.stream()
                    .anyMatch(role -> Constants.Dept.DATA_SCOPE_ALL.equals(role.getDataScope()));
            boolean anySelf = roles.stream()
                    .anyMatch(role -> Constants.Dept.DATA_SCOPE_SELF.equals(role.getDataScope()));
            boolean onlySelf = anySelf && roles.stream()
                    .allMatch(role -> Constants.Dept.DATA_SCOPE_SELF.equals(role.getDataScope()));
            Long selfUserId = anySelf ? userId : null;

            List<SysDept> visible = scope.authorizedDepartments(ADMIN_OVERVIEW_PERMISSION);
            Set<Long> organizationIds = new LinkedHashSet<>();
            Set<Long> collegeIds = new LinkedHashSet<>();
            Set<Long> departmentIds = new LinkedHashSet<>();
            for (SysDept department : visible) {
                if (department == null || department.getDeptId() == null) {
                    continue;
                }
                organizationIds.add(department.getDeptId());
                SysDeptType deptType = SysDeptType.effectiveType(department, null);
                if (deptType == SysDeptType.COLLEGE) {
                    collegeIds.add(department.getDeptId());
                } else if (deptType != SysDeptType.SCHOOL) {
                    departmentIds.add(department.getDeptId());
                }
            }

            List<Long> attributionSchoolIds = attributionSchoolIds(visible, anySelf, schoolId);
            if (onlySelf) {
                return OrganizationScope.ok(userId, deptId, schoolId, attributionSchoolIds,
                        List.of(), List.of(), List.of(), OrganizationScope.TYPE_SELF,
                        false, selfUserId, true, ADMIN_OVERVIEW_PERMISSION, asOf);
            }
            if (organizationIds.isEmpty()) {
                if (anySelf) {
                    return OrganizationScope.ok(userId, deptId, schoolId, attributionSchoolIds,
                            List.of(), List.of(), List.of(), OrganizationScope.TYPE_SELF,
                            false, selfUserId, true, ADMIN_OVERVIEW_PERMISSION, asOf);
                }
                return OrganizationScope.noData(userId, deptId, schoolId,
                        ADMIN_OVERVIEW_PERMISSION, asOf);
            }
            return OrganizationScope.ok(userId, deptId, schoolId, attributionSchoolIds,
                    new ArrayList<>(organizationIds), new ArrayList<>(collegeIds),
                    new ArrayList<>(departmentIds), resolveScopeType(allSchools, anySelf, roles),
                    allSchools, selfUserId, false, ADMIN_OVERVIEW_PERMISSION, asOf);
        } catch (ForbiddenException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            // 含异步线程缺少请求上下文、部门来源异常或数据库失败；不把异常文本返回。
            return OrganizationScope.unavailable(userId, deptId, schoolId,
                    ADMIN_OVERVIEW_PERMISSION, asOf, "管理员组织范围来源暂不可用");
        }
    }

    @Override
    public Long schoolIdOf(Long deptId) {
        if (deptId == null) {
            return null;
        }
        try {
            return scope.schoolIdOf(deptId);
        } catch (RuntimeException exception) {
            throw new OrganizationScopeException("学校归属查询失败", exception);
        }
    }

    private List<SysRole> qualifyingRoles(SysUser user, String permission) {
        if (user == null || user.getRoles() == null) {
            return List.of();
        }
        return user.getRoles().stream()
                .filter(role -> UserConstants.ROLE_NORMAL.equals(role.getStatus()))
                .filter(role -> role.isAdmin() || hasPermission(role, permission))
                .toList();
    }

    private boolean hasPermission(SysRole role, String permission) {
        Set<String> permissions = role.getPermissions();
        return permissions != null
                && (permissions.contains(Constants.ALL_PERMISSION) || permissions.contains(permission));
    }

    private String resolveScopeType(boolean allSchools, boolean anySelf, List<SysRole> roles) {
        if (allSchools) {
            return OrganizationScope.TYPE_ALL;
        }
        if (anySelf) {
            return OrganizationScope.TYPE_CUSTOM;
        }
        Set<String> dataScopes = roles.stream()
                .map(SysRole::getDataScope)
                .filter(StringUtils::isNotEmpty)
                .collect(Collectors.toSet());
        if (dataScopes.size() == 1) {
            String dataScope = dataScopes.iterator().next();
            if (Constants.Dept.DATA_SCOPE_DEPT.equals(dataScope)) {
                return OrganizationScope.TYPE_DEPT;
            }
            if (Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD.equals(dataScope)) {
                return OrganizationScope.TYPE_DEPT_AND_CHILD;
            }
        }
        return OrganizationScope.TYPE_CUSTOM;
    }

    private List<Long> attributionSchoolIds(List<SysDept> visible, boolean anySelf, Long schoolId) {
        LinkedHashSet<Long> schoolIds = new LinkedHashSet<>();
        scope.attributionSchools(visible).stream()
                .map(SysDept::getDeptId)
                .filter(Objects::nonNull)
                .forEach(schoolIds::add);
        if (anySelf && schoolId != null) {
            schoolIds.add(schoolId);
        }
        return new ArrayList<>(schoolIds);
    }
}
