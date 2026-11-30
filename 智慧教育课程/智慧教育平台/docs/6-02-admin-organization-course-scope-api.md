# 6-02 管理员组织范围课程只读契约（第二组）

本契约在**第一组已授权组织范围**内批量返回教学班、当前有效课程绑定和当前
有效学生数。它不接收客户端传入的用户、角色或组织参数，不读取
`sys_dept`，也不重复实现组织权限规则。

## 1. 公共类型

包：`com.ruoyi.education.course.api`

- `EduAdminOrganizationScopeService`
  - `EduAdminOrganizationScopeResult listAuthorizedRanges(Collection<Long> organizationIds)`
- `EduAdminOrganizationScopeResult`
  - `status`：`OK` / `NO_DATA` / `UNAVAILABLE`
  - `rangeCount`：范围条数；非 OK 为 null
  - `studentCount`：各行学生数合计；非 OK 为 null；OK 时允许真实 0
  - `ranges`：范围明细
  - `asOf`：查询时间，UTC
  - `reason`：UNAVAILABLE 的简短原因
- `EduAdminOrganizationClassRange`
  - `organizationId`、`teachingClassId`、`className`、`classCode`、`classStatus`
  - `bindingId`、`courseSpaceId`、`courseName`；未绑定时前两者为 null
  - `studentCount`：该教学班当前有效学生数，非负

实现：`com.ruoyi.education.course.api.impl.EduAdminOrganizationScopeServiceImpl`
（`ruoyi-education` 内 Spring Bean）。Mapper：
`com.ruoyi.education.course.mapper.AdminOrganizationScopeMapper`。

## 2. 查询口径

- 只返回 `edu_teaching_class.status = 'ACTIVE'` 的教学班。
- 只展开当前有效绑定：
  `published_at <= at` 且 `(ended_at IS NULL OR ended_at > at)`。
- 当前有效学生：
  `joined_at <= at` 且 `(left_at IS NULL OR left_at > at)`。
- 同班同一学生在统计时点存在多条有效成员段属于来源违约，即使各段的
  `left_at` 都为未来时间、满足现有唯一约束，也返回 `UNAVAILABLE`；不以
  `COUNT(DISTINCT user_id)` 静默修正。检测与原始计数在同一条批量查询中完成。
- 一个当前有效绑定一条记录；同一教学班多个绑定会重复出现。
- 没有当前绑定的教学班仍保留一条 `bindingId/courseSpaceId` 为 null 的记录。
- `rangeCount` 是记录条数，`studentCount` 是逐条学生数之和；不按教学班去重，
  与第六组现有范围计数口径一致。
- 组织 ID 必须在第一组已授权组织范围内；本契约不提供 HTTP 端点，也不对
  客户端暴露。

## 3. 状态

| 场景 | 返回 |
| --- | --- |
| 授权组织内存在 ACTIVE 教学班范围 | `OK`，含范围和计数 |
| 输入组织为空，或授权组织内确实没有范围 | `NO_DATA`，两个计数为 null |
| 数据库/来源查询失败、行字段不完整或同班成员段重叠 | `UNAVAILABLE`，两个计数为 null、范围为空 |
| `organizationIds` 为 null 或含非正整数 | `IllegalArgumentException`（调用方编程错误） |

## 4. 调用示例

第六组在请求线程先捕获第一组快照，再把 organizationIds 传给本契约：

```java
OrganizationScope organizationScope =
        organizationScopeService.captureCurrent();

if (organizationScope.getStatus() == OrganizationScopeStatus.UNAVAILABLE) {
    // 总览 item UNAVAILABLE
    return;
}
if (organizationScope.getStatus() == OrganizationScopeStatus.NO_DATA) {
    // 总览 item NO_DATA
    return;
}

EduAdminOrganizationScopeResult result =
        courseScopeService.listAuthorizedRanges(organizationScope.getOrganizationIds());

if (result.status() == EduAdminOrganizationScopeStatus.UNAVAILABLE) {
    // 总览 item UNAVAILABLE；不要写 0
}
if (result.status() == EduAdminOrganizationScopeStatus.NO_DATA) {
    // 总览 item NO_DATA
}
List<EduAdminOrganizationClassRange> ranges = result.ranges();
```

不要把第一组 `captureCurrent()` 放进异步源线程；本契约可以接收捕获后的
organizationIds 并在异步线程执行，因为不再依赖 `PermissionContextHolder`。

## 5. 装配与发布前置条件（2026-11-30）

原 #48@8d6d0d8 同时提供生产构造器和固定时钟测试构造器，却未标记生产构造器。
真实完整应用曾因此启动失败：`No default constructor found`。`732e78a` 已采用
`@Autowired` 显式选择生产构造器；本轮另在 #48 基线上建立普通新增提交
`29867f08073b4fb7367c00cac7922a379d42ea4c`，包含同一修复及轻量 Spring
容器装配回归，并普通合入第六组当前分支。该回归未手工 new 服务，不提供 Clock Bean。

**正式发布时 #48 必须先包含该修复及本轮重叠成员检测，不能先把无法启动的旧版本合入 main。**
限定测试、隔离 MySQL 和同步说明见 [独立复审收口记录](6-03-admin-stats-review-20261130.md)。
