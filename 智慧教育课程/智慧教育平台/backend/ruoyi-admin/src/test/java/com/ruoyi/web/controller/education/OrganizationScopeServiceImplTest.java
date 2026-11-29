package com.ruoyi.web.controller.education;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.domain.model.OrganizationScope;
import com.ruoyi.common.exception.OrganizationScopeException;
import org.junit.jupiter.api.Test;

class OrganizationScopeServiceImplTest {
    private final EduSchoolScope schoolScope = mock(EduSchoolScope.class);
    private final OrganizationScopeServiceImpl service = new OrganizationScopeServiceImpl(schoolScope);

    @Test
    void returnsNoneWhenNoOrganizationVisible() {
        LoginUser loginUser = loginUser(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_CUSTOM));
        when(schoolScope.visibleDepartments("education:overview:admin")).thenReturn(List.of());
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);

        OrganizationScope scope = service.currentScope(loginUser, "education:overview:admin");

        assertEquals(OrganizationScope.TYPE_NONE, scope.getScopeType());
        assertFalse(scope.isAllSchools());
        assertTrue(scope.getAttributionSchoolIds().isEmpty());
        assertTrue(scope.getOrganizationIds().isEmpty());
    }

    @Test
    void returnsAllForSuperAdmin() {
        LoginUser loginUser = loginUser(1L, 1L, role(1L, Constants.Dept.DATA_SCOPE_ALL));
        SysDept school = dept(1L, 0L, "0");
        when(schoolScope.visibleDepartments("education:overview:admin")).thenReturn(List.of(school));
        when(schoolScope.schools(anyList())).thenReturn(List.of(school));
        when(schoolScope.schoolIdOf(1L)).thenReturn(1L);

        OrganizationScope scope = service.currentScope(loginUser, "education:overview:admin");

        assertEquals(OrganizationScope.TYPE_ALL, scope.getScopeType());
        assertTrue(scope.isAllSchools());
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
        assertEquals(List.of(1L), scope.getOrganizationIds());
    }

    @Test
    void returnsAllForSuperAdminWithoutRoles() {
        LoginUser loginUser = loginUser(1L, 1L, null);
        SysDept school = dept(1L, 0L, "0");
        when(schoolScope.visibleDepartments("education:overview:admin")).thenReturn(List.of(school));
        when(schoolScope.schools(anyList())).thenReturn(List.of(school));
        when(schoolScope.schoolIdOf(1L)).thenReturn(1L);

        OrganizationScope scope = service.currentScope(loginUser, "education:overview:admin");

        assertEquals(OrganizationScope.TYPE_ALL, scope.getScopeType());
        assertTrue(scope.isAllSchools());
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
        assertEquals(List.of(1L), scope.getOrganizationIds());
    }

    @Test
    void returnsOrganizationIdsForNormalAdmin() {
        LoginUser loginUser = loginUser(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT));
        SysDept school = dept(1L, 0L, "0");
        SysDept college = dept(11L, 1L, "0,1");
        when(schoolScope.visibleDepartments("education:overview:admin")).thenReturn(List.of(school, college));
        when(schoolScope.schools(anyList())).thenReturn(List.of(school));
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);

        OrganizationScope scope = service.currentScope(loginUser, "education:overview:admin");

        assertEquals(OrganizationScope.TYPE_DEPT, scope.getScopeType());
        assertFalse(scope.isAllSchools());
        assertEquals(Long.valueOf(1L), scope.getSchoolId());
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
        assertEquals(List.of(1L, 11L), scope.getOrganizationIds());
    }

    @Test
    void returnsSelfWithoutExpandingToSchool() {
        LoginUser loginUser = loginUser(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_SELF));
        when(schoolScope.visibleDepartments("education:overview:admin")).thenReturn(List.of());
        when(schoolScope.schools(anyList())).thenReturn(List.of());
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);

        OrganizationScope scope = service.currentScope(loginUser, "education:overview:admin");

        assertEquals(OrganizationScope.TYPE_SELF, scope.getScopeType());
        assertFalse(scope.isAllSchools());
        assertEquals(List.of(11L), scope.getOrganizationIds());
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
    }

    @Test
    void doesNotTurnQueryFailureIntoEmptyScope() {
        LoginUser loginUser = loginUser(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT));
        when(schoolScope.visibleDepartments("education:overview:admin"))
                .thenThrow(new RuntimeException("db down"));

        OrganizationScopeException exception = assertThrows(OrganizationScopeException.class,
                () -> service.currentScope(loginUser, "education:overview:admin"));

        assertTrue(exception.getMessage().contains("组织范围查询失败"));
        assertTrue(exception.getCause() instanceof RuntimeException);
    }

    private LoginUser loginUser(Long userId, Long deptId, SysRole role) {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setDeptId(deptId);
        user.setRoles(role == null ? List.of() : List.of(role));
        return new LoginUser(userId, deptId, user, Set.of());
    }

    private SysRole role(Long roleId, String dataScope) {
        SysRole role = new SysRole();
        role.setRoleId(roleId);
        role.setDataScope(dataScope);
        role.setStatus("0");
        role.setPermissions(Set.of("education:overview:admin"));
        return role;
    }

    private SysDept dept(Long deptId, Long parentId, String ancestors) {
        SysDept dept = new SysDept();
        dept.setDeptId(deptId);
        dept.setParentId(parentId);
        dept.setAncestors(ancestors);
        dept.setDelFlag("0");
        return dept;
    }
}
