package com.ruoyi.web.controller.education;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.domain.model.OrganizationScope;
import com.ruoyi.common.core.domain.model.OrganizationScopeStatus;
import com.ruoyi.common.core.service.OrganizationScopeService;
import com.ruoyi.common.exception.ForbiddenException;
import com.ruoyi.framework.security.context.PermissionContextHolder;
import com.ruoyi.system.service.ISysDeptService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class OrganizationScopeServiceImplTest {
    private static final String PERMISSION = OrganizationScopeService.ADMIN_OVERVIEW_PERMISSION;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        try {
            PermissionContextHolder.setContext(null);
        } catch (RuntimeException ignored) {
            // 没有请求属性时无需清理
        }
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void capturesDepartmentsInRequestThreadAndSnapshotWorksInAsync() throws Exception {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT));
        SysDept school = dept(1L, 0L, "0", "SCHOOL", "演示学校");
        SysDept college = dept(11L, 1L, "0,1", "COLLEGE", "演示学院");
        SysDept department = dept(12L, 11L, "0,1,11", "MAJOR", "演示专业");
        ISysDeptService departments = mock(ISysDeptService.class);
        when(departments.selectDeptList(any())).thenReturn(List.of(school, college, department));
        when(departments.selectDeptById(11L)).thenReturn(college);
        OrganizationScopeServiceImpl service =
                new OrganizationScopeServiceImpl(new EduSchoolScope(departments));

        OrganizationScope snapshot = service.captureCurrent();

        assertEquals(OrganizationScopeStatus.OK, snapshot.getStatus());
        assertEquals(List.of(1L, 11L, 12L), snapshot.getOrganizationIds());
        assertEquals(List.of(11L), snapshot.getCollegeIds());
        assertEquals(List.of(12L), snapshot.getDepartmentIds());
        assertEquals(List.of(1L), snapshot.getAttributionSchoolIds());
        assertEquals(OrganizationScope.TYPE_DEPT, snapshot.getScopeType());
        assertFalse(snapshot.isAllSchools());

        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        OrganizationScope async = CompletableFuture.supplyAsync(() -> snapshot)
                .get(5, TimeUnit.SECONDS);
        assertSame(snapshot, async);
        assertEquals(List.of(1L, 11L, 12L), async.getOrganizationIds());
    }

    @Test
    void doesNotReplaceSharedSecurityContextOrPermissionContext() {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT));
        Authentication previousAuthentication = SecurityContextHolder.getContext().getAuthentication();
        PermissionContextHolder.setContext("previous:permission");
        ISysDeptService departments = mock(ISysDeptService.class);
        when(departments.selectDeptList(any())).thenReturn(List.of(
                dept(1L, 0L, "0", "SCHOOL", "演示学校")));
        OrganizationScopeServiceImpl service =
                new OrganizationScopeServiceImpl(new EduSchoolScope(departments));

        service.captureCurrent();

        assertSame(previousAuthentication, SecurityContextHolder.getContext().getAuthentication());
        assertEquals("previous:permission", PermissionContextHolder.getContext());
    }

    @Test
    void selfOnlyDoesNotAddDeptToOrganizationIds() {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_SELF));
        EduSchoolScope schoolScope = mock(EduSchoolScope.class);
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);
        when(schoolScope.authorizedDepartments(PERMISSION)).thenReturn(List.of());
        when(schoolScope.attributionSchools(anyList())).thenReturn(List.of());
        OrganizationScopeServiceImpl service = new OrganizationScopeServiceImpl(schoolScope);

        OrganizationScope scope = service.captureCurrent();

        assertEquals(OrganizationScopeStatus.OK, scope.getStatus());
        assertEquals(OrganizationScope.TYPE_SELF, scope.getScopeType());
        assertEquals(List.of(), scope.getOrganizationIds());
        assertEquals(List.of(), scope.getCollegeIds());
        assertEquals(List.of(), scope.getDepartmentIds());
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
        assertEquals(2L, scope.getSelfUserId());
        assertTrue(scope.isSelfOnly());
        assertFalse(scope.isAllSchools());
    }

    @Test
    void selfCombinedWithDeptDoesNotExpandToSelfDept() {
        login(2L, 99L, role(2L, Constants.Dept.DATA_SCOPE_SELF),
                role(3L, Constants.Dept.DATA_SCOPE_DEPT));
        EduSchoolScope schoolScope = mock(EduSchoolScope.class);
        SysDept school = dept(1L, 0L, "0", "SCHOOL", "演示学校");
        SysDept college = dept(11L, 1L, "0,1", "COLLEGE", "演示学院");
        when(schoolScope.schoolIdOf(99L)).thenReturn(1L);
        when(schoolScope.authorizedDepartments(PERMISSION)).thenReturn(List.of(school, college));
        when(schoolScope.attributionSchools(anyList())).thenReturn(List.of(school));
        OrganizationScopeServiceImpl service = new OrganizationScopeServiceImpl(schoolScope);

        OrganizationScope scope = service.captureCurrent();

        assertEquals(OrganizationScopeStatus.OK, scope.getStatus());
        assertEquals(OrganizationScope.TYPE_CUSTOM, scope.getScopeType());
        assertEquals(List.of(1L, 11L), scope.getOrganizationIds());
        assertFalse(scope.getOrganizationIds().contains(99L));
        assertEquals(List.of(1L), scope.getAttributionSchoolIds());
        assertEquals(2L, scope.getSelfUserId());
        assertFalse(scope.isSelfOnly());
    }

    @Test
    void noOrganizationAndNoSelfIsNoData() {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_CUSTOM));
        EduSchoolScope schoolScope = mock(EduSchoolScope.class);
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);
        when(schoolScope.authorizedDepartments(PERMISSION)).thenReturn(List.of());
        OrganizationScopeServiceImpl service = new OrganizationScopeServiceImpl(schoolScope);

        OrganizationScope scope = service.captureCurrent();

        assertEquals(OrganizationScopeStatus.NO_DATA, scope.getStatus());
        assertEquals(OrganizationScope.TYPE_NONE, scope.getScopeType());
        assertEquals(List.of(), scope.getOrganizationIds());
        assertEquals(List.of(), scope.getAttributionSchoolIds());
        assertNull(scope.getSelfUserId());
        assertFalse(scope.isSelfOnly());
    }

    @Test
    void sourceFailureIsUnavailableNotNoData() {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT));
        EduSchoolScope schoolScope = mock(EduSchoolScope.class);
        when(schoolScope.schoolIdOf(11L)).thenReturn(1L);
        when(schoolScope.authorizedDepartments(PERMISSION))
                .thenThrow(new IllegalStateException("source down"));
        OrganizationScopeServiceImpl service = new OrganizationScopeServiceImpl(schoolScope);

        OrganizationScope scope = service.captureCurrent();

        assertEquals(OrganizationScopeStatus.UNAVAILABLE, scope.getStatus());
        assertEquals(OrganizationScope.TYPE_NONE, scope.getScopeType());
        assertEquals(List.of(), scope.getOrganizationIds());
        assertNull(scope.getSelfUserId());
        assertTrue(scope.getReason().contains("暂不可用"));
    }

    @Test
    void missingPermissionIsForbidden() {
        login(2L, 11L, role(2L, Constants.Dept.DATA_SCOPE_DEPT), "education:course:list");
        OrganizationScopeServiceImpl service =
                new OrganizationScopeServiceImpl(mock(EduSchoolScope.class));

        assertThrows(ForbiddenException.class, service::captureCurrent);
    }

    @Test
    void missingLoginIsForbidden() {
        OrganizationScopeServiceImpl service =
                new OrganizationScopeServiceImpl(mock(EduSchoolScope.class));

        assertThrows(ForbiddenException.class, service::captureCurrent);
    }

    private void login(Long userId, Long deptId, SysRole role, String... permissions) {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setDeptId(deptId);
        user.setUserName("admin");
        user.setRoles(List.of(role));
        Set<String> perms = permissions.length == 0 ? Set.of(PERMISSION) : Set.of(permissions);
        LoginUser loginUser = new LoginUser(userId, deptId, user, perms);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    private void login(Long userId, Long deptId, SysRole firstRole, SysRole secondRole) {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setDeptId(deptId);
        user.setUserName("admin");
        user.setRoles(List.of(firstRole, secondRole));
        LoginUser loginUser = new LoginUser(userId, deptId, user, Set.of(PERMISSION));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    private SysRole role(Long roleId, String dataScope) {
        SysRole role = new SysRole();
        role.setRoleId(roleId);
        role.setDataScope(dataScope);
        role.setStatus("0");
        role.setPermissions(Set.of(PERMISSION));
        return role;
    }

    private SysDept dept(Long deptId, Long parentId, String ancestors, String deptType, String name) {
        SysDept dept = new SysDept();
        dept.setDeptId(deptId);
        dept.setParentId(parentId);
        dept.setAncestors(ancestors);
        dept.setDeptType(deptType);
        dept.setDeptName(name);
        dept.setDelFlag("0");
        dept.setStatus("0");
        return dept;
    }
}
