package com.ruoyi.web.controller.education;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.domain.model.OrganizationScope;
import com.ruoyi.common.core.service.OrganizationScopeService;
import com.ruoyi.common.exception.OrganizationScopeException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * 复用 {@link EduSchoolScope} 的唯一权限规则，向业务模块暴露组织范围。
 *
 * <p>异步取数时调用方显式传入登录时的 {@link LoginUser}，本实现只在当前调用内临时绑定
 * SecurityContext，不依赖请求线程残留的 {@code PermissionContextHolder}。</p>
 */
@Service
public class OrganizationScopeServiceImpl implements OrganizationScopeService {
    private static final String DEFAULT_PERMISSION = "education:overview:admin";

    private final EduSchoolScope scope;

    public OrganizationScopeServiceImpl(EduSchoolScope scope) {
        this.scope = scope;
    }

    @Override
    public OrganizationScope currentScope(String permission) {
        LoginUser loginUser;
        try {
            loginUser = SecurityUtils.getLoginUser();
        } catch (RuntimeException ex) {
            throw new OrganizationScopeException("获取登录身份失败", ex);
        }
        if (loginUser == null) {
            throw new OrganizationScopeException("未登录，无法计算组织范围");
        }
        return currentScope(loginUser, permission);
    }

    @Override
    public OrganizationScope currentScope(LoginUser loginUser, String permission) {
        if (loginUser == null || loginUser.getUser() == null) {
            throw new OrganizationScopeException("未登录，无法计算组织范围");
        }
        String effectivePermission = StringUtils.isBlank(permission) ? DEFAULT_PERMISSION : permission;
        Authentication previousAuth = SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
            try {
                return compute(loginUser, effectivePermission);
            } catch (OrganizationScopeException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                throw new OrganizationScopeException("组织范围查询失败", ex);
            }
        } finally {
            if (previousAuth == null) {
                SecurityContextHolder.clearContext();
            } else {
                SecurityContextHolder.getContext().setAuthentication(previousAuth);
            }
        }
    }

    @Override
    public Long schoolIdOf(Long deptId) {
        if (deptId == null) {
            return null;
        }
        try {
            return scope.schoolIdOf(deptId);
        } catch (RuntimeException ex) {
            throw new OrganizationScopeException("学校归属查询失败", ex);
        }
    }

    private OrganizationScope compute(LoginUser loginUser, String permission) {
        SysUser user = loginUser.getUser();
        boolean superAdmin = user.isAdmin();
        List<SysRole> roles = superAdmin ? List.of() : qualifyingRoles(user, permission);
        if (!superAdmin && roles.isEmpty()) {
            return empty(loginUser, permission);
        }

        boolean allSchools = superAdmin || roles.stream()
                .anyMatch(role -> Constants.Dept.DATA_SCOPE_ALL.equals(role.getDataScope()));
        List<SysDept> visible = scope.visibleDepartments(permission);

        Set<Long> organizationIds = new LinkedHashSet<>();
        visible.stream().map(SysDept::getDeptId).filter(Objects::nonNull).forEach(organizationIds::add);

        boolean self = roles.stream()
                .anyMatch(role -> Constants.Dept.DATA_SCOPE_SELF.equals(role.getDataScope()));
        Long deptId = user.getDeptId();
        if (self && deptId != null) {
            organizationIds.add(deptId);
        }
        if (!allSchools && organizationIds.isEmpty()) {
            return empty(loginUser, permission);
        }

        OrganizationScope result = new OrganizationScope();
        result.setPermission(permission);
        result.setDeptId(deptId);
        result.setSchoolId(deptId == null ? null : scope.schoolIdOf(deptId));
        result.setAllSchools(allSchools);
        result.setScopeType(resolveScopeType(allSchools, organizationIds, roles));
        result.setOrganizationIds(new ArrayList<>(organizationIds));
        result.setAttributionSchoolIds(attributionSchoolIds(visible, self, deptId));
        return result;
    }

    private OrganizationScope empty(LoginUser loginUser, String permission) {
        Long deptId = loginUser.getUser().getDeptId();
        OrganizationScope result = new OrganizationScope();
        result.setPermission(permission);
        result.setDeptId(deptId);
        result.setSchoolId(deptId == null ? null : scope.schoolIdOf(deptId));
        result.setScopeType(OrganizationScope.TYPE_NONE);
        result.setAllSchools(false);
        return result;
    }

    private List<SysRole> qualifyingRoles(SysUser user, String permission) {
        if (user.getRoles() == null) {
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

    private String resolveScopeType(boolean allSchools, Set<Long> organizationIds, List<SysRole> roles) {
        if (allSchools) {
            return OrganizationScope.TYPE_ALL;
        }
        if (organizationIds.isEmpty()) {
            return OrganizationScope.TYPE_NONE;
        }
        Set<String> dataScopes = roles.stream()
                .map(SysRole::getDataScope)
                .filter(StringUtils::isNotEmpty)
                .collect(Collectors.toSet());
        if (dataScopes.size() == 1) {
            String dataScope = dataScopes.iterator().next();
            if (Constants.Dept.DATA_SCOPE_SELF.equals(dataScope)) {
                return OrganizationScope.TYPE_SELF;
            }
            if (Constants.Dept.DATA_SCOPE_DEPT.equals(dataScope)) {
                return OrganizationScope.TYPE_DEPT;
            }
            if (Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD.equals(dataScope)) {
                return OrganizationScope.TYPE_DEPT_AND_CHILD;
            }
        }
        return OrganizationScope.TYPE_CUSTOM;
    }

    private List<Long> attributionSchoolIds(List<SysDept> visible, boolean self, Long deptId) {
        LinkedHashSet<Long> schoolIds = new LinkedHashSet<>();
        scope.schools(visible).stream()
                .map(SysDept::getDeptId)
                .filter(Objects::nonNull)
                .forEach(schoolIds::add);
        if (self && deptId != null) {
            Long schoolId = scope.schoolIdOf(deptId);
            if (schoolId != null) {
                schoolIds.add(schoolId);
            }
        }
        return new ArrayList<>(schoolIds);
    }
}
