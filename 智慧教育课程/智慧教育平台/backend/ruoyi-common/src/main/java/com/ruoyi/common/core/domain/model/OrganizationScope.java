package com.ruoyi.common.core.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import com.ruoyi.common.exception.ServiceException;

/**
 * 当前管理员在 {@code education:overview:admin} 下可访问的组织范围快照。
 *
 * <p>该对象必须在请求线程捕获，之后可以安全传给异步线程；范围本身不再依赖
 * {@code RequestContextHolder} 或 {@code PermissionContextHolder}。</p>
 *
 * <p>{@code organizationIds} 是唯一的数据过滤依据，包含授权范围内的学校、学院和
 * 部门节点；{@code attributionSchoolIds} 只用于归属识别，不能作为授权过滤条件。
 * 只授权某学院的账号不得被扩大成整校范围。</p>
 */
public class OrganizationScope {
    /** 超管或全部数据权限。 */
    public static final String TYPE_ALL = "ALL";
    /** 自定义、部门、部门及以下、仅本人等多角色并集。 */
    public static final String TYPE_CUSTOM = "CUSTOM";
    /** 本部门数据权限。 */
    public static final String TYPE_DEPT = "DEPT";
    /** 本部门及以下数据权限。 */
    public static final String TYPE_DEPT_AND_CHILD = "DEPT_AND_CHILD";
    /** 仅本人数据权限。 */
    public static final String TYPE_SELF = "SELF";
    /** 没有任何可访问组织。 */
    public static final String TYPE_NONE = "NONE";

    private final OrganizationScopeStatus status;
    private final Long userId;
    private final Long deptId;
    private final Long schoolId;
    private final List<Long> attributionSchoolIds;
    private final List<Long> organizationIds;
    private final List<Long> collegeIds;
    private final List<Long> departmentIds;
    private final String scopeType;
    private final boolean allSchools;
    private final Long selfUserId;
    private final boolean selfOnly;
    private final String permission;
    private final Instant asOf;
    private final String reason;

    private OrganizationScope(OrganizationScopeStatus status, Long userId, Long deptId, Long schoolId,
            List<Long> attributionSchoolIds, List<Long> organizationIds, List<Long> collegeIds,
            List<Long> departmentIds, String scopeType, boolean allSchools, Long selfUserId,
            boolean selfOnly, String permission, Instant asOf, String reason) {
        if (status == null) {
            throw new ServiceException("组织范围状态不能为空");
        }
        if (asOf == null) {
            throw new ServiceException("组织范围 asOf 不能为空");
        }
        this.status = status;
        this.userId = userId;
        this.deptId = deptId;
        this.schoolId = schoolId;
        this.attributionSchoolIds = immutable(attributionSchoolIds);
        this.organizationIds = immutable(organizationIds);
        this.collegeIds = immutable(collegeIds);
        this.departmentIds = immutable(departmentIds);
        this.scopeType = scopeType;
        this.allSchools = allSchools;
        this.selfUserId = selfUserId;
        this.selfOnly = selfOnly;
        this.permission = permission;
        this.asOf = asOf;
        this.reason = reason;
        validate();
    }

    /**
     * @return OK 快照
     */
    public static OrganizationScope ok(Long userId, Long deptId, Long schoolId,
            List<Long> attributionSchoolIds, List<Long> organizationIds, List<Long> collegeIds,
            List<Long> departmentIds, String scopeType, boolean allSchools, Long selfUserId,
            boolean selfOnly, String permission, Instant asOf) {
        return new OrganizationScope(OrganizationScopeStatus.OK, userId, deptId, schoolId,
                attributionSchoolIds, organizationIds, collegeIds, departmentIds, scopeType,
                allSchools, selfUserId, selfOnly, permission, asOf, null);
    }

    /**
     * @return 授权成功但没有任何组织范围
     */
    public static OrganizationScope noData(Long userId, Long deptId, Long schoolId, String permission,
            Instant asOf) {
        return new OrganizationScope(OrganizationScopeStatus.NO_DATA, userId, deptId, schoolId,
                List.of(), List.of(), List.of(), List.of(), TYPE_NONE, false, null, false,
                permission, asOf, null);
    }

    /**
     * @return 来源查询失败；调用方按“暂不可用”处理，不能当成空范围
     */
    public static OrganizationScope unavailable(Long userId, Long deptId, Long schoolId, String permission,
            Instant asOf, String reason) {
        return new OrganizationScope(OrganizationScopeStatus.UNAVAILABLE, userId, deptId, schoolId,
                List.of(), List.of(), List.of(), List.of(), TYPE_NONE, false, null, false,
                permission, asOf, reason);
    }

    private void validate() {
        if (status == OrganizationScopeStatus.OK) {
            if (organizationIds.isEmpty() && selfUserId == null) {
                throw new ServiceException("OK 状态必须有组织范围或本人范围");
            }
            if (reason != null) {
                throw new ServiceException("OK 状态不能有失败原因");
            }
            if (scopeType == null || scopeType.isBlank()) {
                throw new ServiceException("OK 状态必须有范围类型");
            }
            if (selfOnly && (selfUserId == null || !organizationIds.isEmpty())) {
                throw new ServiceException("仅本人范围不能包含部门范围");
            }
            if (!selfOnly && selfUserId != null && organizationIds.isEmpty()) {
                throw new ServiceException("仅本人范围必须标记 selfOnly");
            }
        } else {
            if (!organizationIds.isEmpty() || !attributionSchoolIds.isEmpty()
                    || !collegeIds.isEmpty() || !departmentIds.isEmpty() || selfUserId != null || selfOnly) {
                throw new ServiceException("非 OK 状态不得返回范围");
            }
            if (!TYPE_NONE.equals(scopeType)) {
                throw new ServiceException("非 OK 状态的范围类型必须是 NONE");
            }
            if (status == OrganizationScopeStatus.NO_DATA && reason != null) {
                throw new ServiceException("NO_DATA 状态不能有失败原因");
            }
            if (status == OrganizationScopeStatus.UNAVAILABLE
                    && (reason == null || reason.isBlank())) {
                throw new ServiceException("UNAVAILABLE 状态必须提供原因");
            }
        }
    }

    private static List<Long> immutable(List<Long> values) {
        if (values == null || values.stream().anyMatch(Objects::isNull)) {
            throw new ServiceException("组织范围列表不能为 null 或包含 null");
        }
        return List.copyOf(values);
    }

    public OrganizationScopeStatus getStatus() {
        return status;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public Long getSchoolId() {
        return schoolId;
    }

    public List<Long> getAttributionSchoolIds() {
        return attributionSchoolIds;
    }

    public List<Long> getOrganizationIds() {
        return organizationIds;
    }

    public List<Long> getCollegeIds() {
        return collegeIds;
    }

    public List<Long> getDepartmentIds() {
        return departmentIds;
    }

    public String getScopeType() {
        return scopeType;
    }

    public boolean isAllSchools() {
        return allSchools;
    }

    public Long getSelfUserId() {
        return selfUserId;
    }

    public boolean isSelfOnly() {
        return selfOnly;
    }

    public String getPermission() {
        return permission;
    }

    public Instant getAsOf() {
        return asOf;
    }

    public String getReason() {
        return reason;
    }
}
