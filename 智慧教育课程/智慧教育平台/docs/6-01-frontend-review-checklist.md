# 6-01 三端总览前后端逐项核对清单

> 状态：**核对中，不是联调完成，也不是前后端评审通过。**
>
> 核对日期：2026-11-02；2026-11-04 第一轮修复复核；2026-11-04 第二轮预算边界收口；2026-11-04 记录 6B 答复；2026-11-21 同步 #23@99c1b6f/main@232f463 并更新 Vue Draft 状态
>
> 2026-11-04 第一、二轮修复：教师 `assignment.pending` 的 `classId` binding 过滤、`classId<=0` 400、单次请求总预算、嵌套端口结果违约收敛；第二轮补充来源提交/排队前预算检查与取消语义。仍不代表 6B 已确认或真实联调完成。
>
> 2026-11-04 6B 明确答复：6-03/6-04 总览前端尚未实现，无可核验页面/API/字段/三态/导航版本。该答复只记录开发状态，不等于接口契约确认或真实联调。
>
> 范围：第六组后端 6A 的 6-01 四端点，与 6B 前端 6-03/6-04 的接口/字段/状态/路由对齐。
>
> 依据：`docs/6-01-overview-contract.md`、`docs/6-01-frontend-api-handoff.md`、`feature/6-01-overview-api` 当前 PR head；`22898ae27a90779709b0c29b846181aa7054e0b0` 只是历史代码快照。
>
> 本文只记录核对事实和待确认项。2026-11-04 曾收到 6B “总览前端未实现”的答复（历史）；当前已有 Vue Draft，但仍**不写“前后端已确认”，不写“已完成联调”**。
>
> **2026-11-21 当前 Vue 状态**：`#35` 公告通知、`#36` 教师/学生总览、`#37` 管理员组件均已实现；`#37` 仍仅隔离测试入口。三者均为 Draft，只有夹具/隔离验证，不代表 6B 再次确认或真实联调。下文未特别标注的“6B 未实现”均为 2026-11-04 历史记录。

## 0. 证据层级与结论边界

| 层级 | 含义 | 本文用法 |
| --- | --- | --- |
| L0 | 文档/口头描述，未对代码或运行实例核对 | 仅作为待核对输入 |
| L1 | 静态源码、DTO、配置、现有文档 | 后端事实的主要证据 |
| L2 | MockMvc/Mockito/单元测试等隔离测试 | 只证明隔离行为，不证明真实 HTTP/登录/权限/数据库 |
| L3 | 真实 HTTP、真实登录、真实角色拦截、真实数据/数据库 | 本轮未完成 |

“代码看起来一致”与“6B 已确认”分开记录；“6B 已确认”与“真实联调通过”也分开记录。

## 1. 版本与评审状态

### 1.1 版本

| 项目 | 实际版本/引用 | 证据 | 代码核对状态 | 6A 确认 | 6B 确认 | 真实联调 |
| --- | --- | --- | --- | --- | --- | --- |
| 后端 6-01 API | `feature/6-01-overview-api`，PR #24，当前远端 head `233ee45a2af2d73e96fe09f110a87bcb39362df2`；本地已预合并 #23@99c1b6f，待独立复审。上一代码快照 `22898ae...`、`3ce2451...` 为历史记录 | `git rev-parse` / GitHub API；2026-11-21 核验 | 已做静态核对（L1）；`337 tests` 对应历史代码版本 `7df24a3`；本轮另行验证结果见第 9 节 | 待确认（不代签） | 当前 Vue 为 Draft；接口契约仍待确认 | 未开始 |
| 后端契约分支 | `feature/6-01-overview-contract@99c1b6f3fc6a2c6c030475043322d9b1fac90df5`，PR #23；`9883073...`、`3ce2451...` 为历史 head | 远端引用；契约文档 | 已同步 main 并更正文引用 | 待确认 | 不适用 | 未完成 |
| 6B 前端 6-03/6-04 | **Vue Draft 已实现**：`#35` 公告通知、`#36` 教师/学生总览、`#37` 管理员组件（仅隔离入口）；均为夹具/隔离验证 | 2026-11-21 当前分支状态；`#35@d1ffbc4`、`#36@fe4f4f2`、`#37@97460b2` | 已做入口与页面级夹具核对，未做真实联调 | 待确认 | 未再次签署；2026-11-04 的“未实现”仅作历史 | 未开始 |
| 交接文档 | `docs/6-01-frontend-api-handoff.md` v1.5（2026-11-21 同步 #23/main 并更新 Vue Draft 状态），位于 #24 分支 | 文档正文与本次修订 | 已核对并修订参数/时间/错误/过滤/预算/取消/当前 Vue 状态 | 待确认 | 待逐项确认 | 不适用 |
| main 基线 | `232f463f73800a40d6b8e48b8b4f6b47b78a3170` | `git ls-remote` / GitHub API；2026-11-21 核验 | 已核对 | 不适用 | 不适用 | 未完成 |

### 1.2 版本获取与前端检索证据

- 2026-11-02 `git fetch origin --prune` 成功；2026-11-04 重新核验 `main=f21f51d...`、#23 `3ce2451...`（历史）、#24 `a8ba69c...`（历史，修复前）；当前 #23 head `9883073...`，当前 #24 head 见 PR。
- 2026-11-21 重新核验：main `232f463...`、#23 `99c1b6f...`、#24 `233ee45...`；#24 本地预合并 #23@99c1b6f，待独立复审。以下 2026-11-04 的检索和答复保留为历史。
- GitHub API 查询：远端分支 28 个、PR（`state=all`）29 个；没有 `6-03`/`6-04` 命名的分支或 PR。
- 2026-11-04 历史静态壳记录（不适用于当前 Vue 接入）：本地 `frontend/` 当时是静态联调壳，`frontend/README.md` 明确“内容区仍待实现”“尚未接入若依 Vue 前端”；`role-home.js` 只做登录/角色/菜单壳，不调用总览端点。
- 搜索过的非 6B 外壳：PR #26（第 2 组 `feat/course-2-03-2-04-teaching-pages`）文件清单无总览端点；`feature/login-role-style`、`feat/admin`、`liu`、`qln`、`six`、`hzt1254-patch-1`、`feature-demo` 的树中也未发现 overview/todo 命名文件。**这些都不作为 6B 已完成实现。**
- 2026-11-04 历史 6B 答复（仅作事实记录，不适用于当前 Vue 接入）：6-03 三端总览页面当时未实现，无分支、PR、页面或总览 API 封装；项目当时采用角色 HTML 与 `Views.register` 挂载视图，没有前端路由框架；`admin.html` 尚未接入 view-host。以上仅为当时状态，不代表当前实现。
- 结论（2026-11-21）：已有 Vue Draft `#35`/`#36`/`#37` 实现；接口契约、字段、三态和导航仍需逐项确认，真实联调未完成，不能填“字段一致”“页面已接”“路由可用”或“真实联调通过”。

### 1.3 确认记录

| 角色/维度 | 姓名/账号 | 日期 | 核对范围 | 结论 |
| --- | --- | --- | --- | --- |
| 6A | 待填 | 待填 | 后端四端点/字段/错误语义 | 待确认（不代签） |
| 6B 开发状态（历史） | 6B | 2026-11-04 | 6-03/6-04 当时是否实现 | 历史：当时未实现；该回复不代表当前状态 |
| 6B 接口契约 | 6B | 待逐项 | 路径、参数、字段、三态、错误、actionPath | **待逐项确认；开发状态答复不等于接口签署** |
| 6B 当前 Vue 实现 | 第 6 组 | 2026-11-21 | `#35`/`#36`/`#37` 页面与入口 | **Draft/夹具验证；#37 仅隔离入口；未真实联调** |
| 真实联调 | 6A/6B | 未开始 | HTTP/登录/授权/数据 | **未开始** |
| 负责人/产品 | 待填 | 待填 | 默认时间窗、指标口径、管理员待办来源 | 待确认 |

## 2. 四端点矩阵

> 前端“消费页面”名称以当前 Vue Draft 为准：`#36` 教师/学生总览已实现，`#37` 管理员组件仅隔离入口；页面名称、路由和导航仍需逐项确认。
>
> **当前状态覆盖（2026-11-21）**：Vue Draft `#35`/`#36` 已实现，`#37` 管理员组件仅隔离入口。下文未特别标注日期的“6B 未实现”均为 2026-11-04 历史核对，不代表当前状态，也不构成真实联调结论。

| 端点 | 消费页面（待 6B 确认） | 方法/路径 | 参数 | 权限串 | 响应包装 | 后端证据 | 前端证据 | 差异/待确认 | 处理建议 | 确认状态 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 教师教学总览 | 教师教学总览（6-03 候选） | `GET /education/teacher/overview` | `from`、`to`、`classId` | `education:overview:teacher` | HTTP 200；`AjaxResult`：`code/msg/data`，`data=OverviewResponse` | `OverviewController.teacherOverview`；`OverviewQueryService.teacherOverview` | `#36` Draft：教师独立总览 `/teacher/teaching-overview`（夹具） | D-01、D-02、D-05、D-09、D-10、D-11、D-12、D-13、D-18 | 逐项确认字段/三态/参数；页面已实现但未真实联调 | 后端 L1 已核；#36 Draft 已实现（夹具） |
| 学生今日待办 | 学生今日待办（6-04 候选） | `GET /education/student/today-todos` | `from`、`to` | `education:overview:student` | 同上 | `OverviewController.studentTodayTodos`；`OverviewQueryService.studentTodayTodos` | `#36` Draft：学生独立总览 `/student/today-todos`（夹具） | D-01、D-02、D-03、D-09、D-10、D-11、D-12、D-13、D-18 | 逐项确认 `from/to` 与三态；不发送 `date`/`classId` | 后端 L1 已核；#36 Draft 已实现（夹具） |
| 管理员管理总览 | 管理员管理总览（6-03 候选） | `GET /education/admin/overview` | `from`、`to` | `education:overview:admin` | 同上 | `OverviewController.adminOverview`；`OverviewQueryService.adminOverview` | `#37`：管理员组件仅隔离测试入口；未注册生产页面 | D-01、D-02、D-04、D-09、D-10、D-11、D-12、D-13、D-14、D-18 | 确认字段/组织范围；生产入口仍未接 | 后端 L1 已核；#37 仅隔离组件 |
| 管理员待办事项 | 管理员待办事项（6-04 候选） | `GET /education/admin/todos` | `from`、`to` | `education:overview:admin` | 同上 | `OverviewController.adminTodos`；`OverviewQueryService.adminTodos` | `#37`：管理员待办仅隔离测试入口；未注册生产页面 | D-01、D-02、D-04、D-10、D-15 | 确认 `admin.todo.pending` 的 NO_DATA 展示；禁止 0/全部完成 | 后端 L1 已核；#37 仅隔离组件 |

通用差异 D-06（sampleCount）、D-07（window）、D-08（asOf）、D-09（时间序列化）适用于全部端点；行内只列端点特有或最直接相关的差异。

### 2.1 参数与时间窗细则

| 检查项 | 实际后端行为 | 证据 | 结论/待确认 |
| --- | --- | --- | --- |
| `from`/`to` 成对 | 都缺省/都空白 → 默认窗口；只传一个 → `OverviewValidationException`（400）；都传 → 解析后校验 `from < to` | `OverviewWindowFactory.fromQuery/defaultWindow/parse`；`OverviewWindowFactoryTest` 参数测试；`OverviewWindowTest` 时间窗校验测试 | 成对和顺序已核；前端必须成对发送 |
| 时间格式 | `Instant.parse` 接受 `Z` 或 RFC 3339 偏移（JDK 17 实测 `+08:00` 归一化为 UTC）；不接受非 RFC 3339 字符串 | `OverviewWindowFactory.parse`；JDK 17 `Instant.parse` 行为核对 | 建议前端统一发 `Z`；不依赖偏移格式 |
| 左闭右开 | DTO/Javadoc 规定 `[startsAt, endsAt)`；服务端只把窗口传给课堂/作业端口，不能从聚合层验证下游适配器是否遵守 | `OverviewWindow`；`OverviewQueryService.teacherOverview/studentTodayTodos/adminOverview` | 契约语义已记录；下游适配器未接入，无法 L3 验证 |
| 默认窗口 | 当前按服务端 UTC 自然日：`LocalDate.now(clock).atStartOfDay(ZoneOffset.UTC)` 到次日 | `OverviewWindowFactory.defaultWindow`；`OverviewWindowFactoryTest.defaultWindowUsesCurrentUtcDay` | 与前端本地“今天”可能不一致，D-02 待产品决策 |
| `classId` 支持端点 | 仅教师端点接收，类型 `Long`；学生/管理员方法签名不接收 | `OverviewController` 四端点签名 | 前端不得向学生/管理员发送 `classId`；未知参数不会触发 400 |
| `classId` 校验与越权 | `classId<=0` 在调用课程端口前 → 400；课程范围源为 `OK` 且正数 `classId` 不在授权范围 → 403；课程范围源为 `NO_DATA/UNAVAILABLE` → 返回对应 `NO_DATA/UNAVAILABLE`，不返回 403 | `OverviewController.teacherOverview`；`OverviewQueryService.java` 的 `validateClassId` / `teacherOverview`；`OverviewQueryServiceTest` 的 `nonPositiveClassIdIsRejectedBeforeCoursePort`、`rejectsMissingIdentityAndUnauthorizedClass` | D-05 待决策：是否要求 scope 不可用时也 fail-closed 403；非正整数已定为 400 |
| 教师 `classId` 对 assignment 的过滤 | 课程范围 `OK` 时按选中 `teachingClassId` 对应 `bindingIds` 过滤教师待办；授权范围内但未选中的班级正常排除；授权范围外的 `bindingId` 属于契约违约 → `UNAVAILABLE` | `OverviewQueryService` 的 `teacherOverview` / `assignmentItem`；`OverviewQueryServiceTest` 的 `teacherClassIdFiltersAssignmentTodosBySelectedBinding`、`teacherClassIdWithNoIncludedTodosReturnsNoData`、`teacherAssignmentOutsideAuthorizedBindingsIsUnavailable` | 已修；统计单位仍是待确认项 D-12 |
| 管理员组织范围 | 请求线程 `OrganizationScopeService.captureCurrent()`；不读取客户端 `organizationId`；无权限 403，空范围 NO_DATA，来源失败 UNAVAILABLE | `SecurityOverviewIdentityProvider.currentUserId/currentOrganizationId`；`OverviewQueryService.adminOverview/adminTodos` | 符合“不信任客户端”；管理员总览使用第一组快照，管理员待办仍保持 NO_DATA，D-04 已收口总览部分 |
| 身份 | 服务端 `SecurityUtils.getUserId()`；不接收 `userId/studentId` | `SecurityOverviewIdentityProvider.currentUserId`；`OverviewController` 身份获取调用 | 已核 |
| 未知查询参数 | 方法签名不声明的参数（如学生 `date`、管理员 `organizationId`、学生/管理员 `classId`）按 Spring MVC 默认不会触发 400；未做真实 HTTP 验证 | Controller 方法签名；未做真实 HTTP 验证 | 前端不得发送；6A 合同/handoff 已修，6B 待确认，D-03/D-04 |

### 2.2 HTTP 状态与 body.code

| 场景 | HTTP | body.code | 证据 | 前端动作 |
| --- | --- | --- | --- | --- |
| 正常聚合 | 200 | 200 | `OverviewController` 四端点返回调用；`AjaxResult` | 读 `data` |
| 业务参数/越权 | 200 | 400/403 | `OverviewExceptionHandler.handleOverviewException/handleTypeMismatch`；`OverviewException.java` | 同时判断 HTTP 与 `body.code` |
| `@PreAuthorize` 权限拒绝 | 200 | 403 | `GlobalExceptionHandler.java:35-41` | 显示无权限，清空旧数据 |
| 未认证/令牌失效 | 200（当前 RuoYi handler；网关可能 401） | 401 | `AuthenticationEntryPointImpl.java:27-33`；`ServletUtils.java:139-146` | 清登录态并跳登录 |
| 缺适配器/单源失败 | 200 | 200 + item `UNAVAILABLE` | `OverviewSourceGuard.query`；服务测试 | 单卡片“暂不可用”，其他卡片正常 |
| 网关/网络失败 | 非 200/无响应 | 无 | 未验证 | 网络错误，可重试；不得把缓存标最新 |

### 2.3 总预算与嵌套端口契约

| 检查项 | 实际行为 | 证据 | 结论 |
| --- | --- | --- | --- |
| 总预算 | 一次聚合调用创建一个单调时钟 deadline；课程范围阶段与后续并行阶段共享 `overallTimeout`，不会各得一份；每个来源提交前检查，源线程真正调用端口前再检查 | `OverviewQueryService` 的 `RequestBudget`、`async`、`awaitSingle`、`awaitAll`；`OverviewSourceGuard` 的预算重载；`OverviewConfiguration` 的超时常量 | 已修；预算耗尽后未派发/未完成来源 UNAVAILABLE，已完成来源保留 |
| 取消语义 | 外层 `CompletableFuture.cancel(true)` 只改变完成状态，不主动中断执行线程；SourceGuard 内部 `FutureTask` 的取消才请求中断，且不保证底层阻塞 I/O 停止 | `OverviewQueryService` 的 `awaitSingle` / `awaitAll` / `RequestBudget` 注释；`OverviewSourceGuard` 类注释 | 文档已写明；请求返回不代表源任务已停止，不能把 future 已取消当作 I/O 已停止 |
| 嵌套列表 null | 课程范围、session、assignment 列表含 null → 受影响指标 UNAVAILABLE | `OverviewQueryService` 的 `userScopeView` / `organizationScopeView` / `sessionItem` / `assignmentItem` / `bindingAssignmentItem`；新增测试 | 已修；不让 NPE 变成整个请求 500 |
| Map key/对象 ID | `SessionStatus`、`GradeTodo`、按绑定的 `AssignmentTodo` 的 `bindingId` 与 key 不一致，或 `NoticeSummary.recipientUserId` 与请求用户不一致 → UNAVAILABLE | 同上；新增 mismatch 测试 | 已修；不计入错误数据 |
| 用户维度待办范围 | 教师/学生 `AssignmentTodo.bindingId` 不在授权 binding 集合 → UNAVAILABLE；教师合法但未选中的班级正常排除 | `OverviewQueryService` 的 `assignmentItem`；新增测试 | 已修；统计单位仍待 D-12 |

## 3. 字段与指标矩阵

### 3.1 通用字段

| 字段 | 实际类型/输出 | 证据 | 前端要求/待确认 |
| --- | --- | --- | --- |
| `asOf` | `Instant`，服务端响应时刻；不是每个来源的截止时间 | `OverviewResponse`；`OverviewQueryService.response` | 显示“数据截至”；D-08 |
| `window.startsAt/endsAt` | `Instant`；默认 UTC 自然日或显式 `from/to`；左闭右开 | `OverviewWindow`；`OverviewWindowFactory.fromQuery/defaultWindow/parse` | 显示服务端返回窗口，不自行算“今天”；D-02 |
| `items` | 非空数组；DTO 拒绝空数组 | `OverviewResponse` 构造校验 | 不得用 `items.length===0` 表示无数据 |
| `metricCode` | 稳定字符串；实际 16 个编码见 3.2-3.5 | `OverviewQueryService.teacherOverview/studentTodayTodos/adminOverview/adminTodos` | 按编码映射卡片，不按数组下标 |
| `value` | `BigDecimal` 或 null；OK 非 null，NO_DATA/UNAVAILABLE 为 null | `OverviewItem` 构造校验 | 0 是真实值；null 不得显示为 0 |
| `unit` | 当前所有指标均为 `COUNT` | `OverviewQueryService` 各 item 构造方法 | 不要假设 PERCENT/SCORE |
| `status` | `OK`/`NO_DATA`/`UNAVAILABLE` | `OverviewStatus.java`；`OverviewItem.java` | 三态分别展示 |
| `source` | `course`/`classroom`/`assignment`/`grade`/`notice`/`pending_product_confirmation` | `OverviewQueryService` 的 SOURCE_* 常量；各 item 构造 | 用于诊断/标签，不替代 status |
| `sampleCount` | `Long` 或 null；不同指标含义不同 | 3.2-3.5；`OverviewQueryService` 各 item 构造方法 | 不得当统一分母；D-06 |
| `actionPath` | 后端相对路径或 null；实际值见 3.2-3.5 | `OverviewQueryService.teacherOverview/studentTodayTodos/adminOverview/adminTodos` | 后端候选；当前 Vue 页面/路由映射待确认；D-10 |

### 3.2 教师端点实际指标

| metricCode | 业务含义/实际公式 | source | unit | window | sampleCount | 空值/三态 | actionPath |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `teacher.class.count` | 授权课程范围条数 `scopes.size()`；未按 teachingClassId 去重，适配器是否每班唯一未证明（D-18） | course | COUNT | 否（快照） | 课程范围条数 | 范围空 List → NO_DATA；非空 → OK ≥1；无 OK 0 | `/teacher/classes` |
| `teacher.student.count` | 各范围 `studentCount` 求和；任一为 null → NO_DATA；是否跨班去重未证明（D-13） | course | COUNT | 否（快照） | 课程范围条数 | 范围空或任一学生数 null → NO_DATA；有范围且全非 null → OK（可为 0） | `/teacher/classes` |
| `teacher.session.running` | 绑定范围内 `RUNNING` 或 `PAUSED` 的课堂数；`PAUSED` 也计入（D-11） | classroom | COUNT | 是（传给端口） | 去重绑定 ID 数 | 无绑定/窗口内无课堂 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；有课堂但无 RUNNING/PAUSED → OK 0 | `/teacher/classes` |
| `teacher.assignment.pending` | 按 `classId` 选中 binding 过滤后，各 `AssignmentTodo` 的 `max(0,targetCount-submittedCount)` 求和；是待提交学生数，不是任务条数（D-12）；授权范围外 binding → UNAVAILABLE | assignment | COUNT | 是（传给端口） | 过滤后待办记录数 | 无记录/选中班无记录 → NO_DATA；Map 缺教师 key 或越权 binding → UNAVAILABLE；有记录且合计 0 → OK 0 | `/teacher/assignments` |
| `teacher.grade.pending` | 各绑定 `pendingGradeCount + pendingPublishCount` 求和；两个计数是否互斥未定义（D-14） | grade | COUNT | 否（快照） | 去重绑定 ID 数 | 无绑定 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；有绑定且合计 0 → OK 0 | `/teacher/grades` |
| `teacher.notice.unread` | `NoticeSummary.unreadCount`；0 是真实未读 0 | notice | COUNT | 否（当前快照） | null | 适配器缺失/摘要缺失 → UNAVAILABLE；0 → OK 0 | `/teacher/notices` |

### 3.3 学生端点实际指标

| metricCode | 业务含义/实际公式 | source | unit | window | sampleCount | 空值/三态 | actionPath |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `student.class.count` | 有效在班范围条数 `scopes.size()`；未按 teachingClassId 去重，是否去重取决于适配器（D-18） | course | COUNT | 否（快照） | 课程范围条数 | 空 List → NO_DATA；非空 → OK ≥1；无 OK 0 | `/student/classes` |
| `student.session.active` | 绑定范围内 `RUNNING` 或 `PAUSED` 的课堂数；`PAUSED` 也计入（D-11） | classroom | COUNT | 是（传给端口） | 去重绑定 ID 数 | 无绑定/窗口内无课堂 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；无活动但有课堂 → OK 0 | `/student/todos` |
| `student.assignment.due` | 过滤授权 binding 后的 `AssignmentTodo` 记录条数；不是 `pendingCount` 求和（D-12）；越权 binding → UNAVAILABLE | assignment | COUNT | 是（传给端口） | 过滤后待办记录数 | 空 List → NO_DATA；Map 缺学生 key 或越权 binding → UNAVAILABLE；非空 → OK ≥1；无 OK 0 | `/student/todos` |
| `student.notice.unread` | `NoticeSummary.unreadCount`；0 是真实未读 0 | notice | COUNT | 否（当前快照） | null | 适配器缺失/摘要缺失 → UNAVAILABLE；0 → OK 0 | `/student/notices` |

### 3.4 管理员总览实际指标

| metricCode | 业务含义/实际公式 | source | unit | window | sampleCount | 空值/三态 | actionPath |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `admin.class.count` | 组织授权范围条数 `scopes.size()`；未按 teachingClassId 去重，是否去重取决于适配器（D-18） | course | COUNT | 否（快照） | 课程范围条数 | 空 List → NO_DATA；非空 → OK ≥1；无 OK 0 | `/admin/classes` |
| `admin.student.count` | 各范围 `studentCount` 求和；任一 null → NO_DATA；是否跨班去重未证明（D-13） | course | COUNT | 否（快照） | 课程范围条数 | 空范围或任一 null → NO_DATA；有范围且全非 null → OK（可为 0） | `/admin/classes` |
| `admin.session.running` | 绑定范围内 `RUNNING`/`PAUSED` 课堂数；`PAUSED` 也计入（D-11） | classroom | COUNT | 是（传给端口） | 去重绑定 ID 数 | 无绑定/窗口内无课堂 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；无活动 → OK 0 | `/admin/classes` |
| `admin.assignment.pending` | 各绑定 `pendingCount` 求和；是待提交学生数，不是任务条数（D-12） | assignment | COUNT | 是（传给端口） | 去重绑定 ID 数 | 无记录 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；有记录且合计 0 → OK 0 | `/admin/assignments` |
| `admin.grade.pending` | 各绑定 `pendingGradeCount + pendingPublishCount` 求和；重叠未定义（D-14） | grade | COUNT | 否（快照） | 去重绑定 ID 数 | 无绑定 → NO_DATA；Map 缺绑定 key → UNAVAILABLE；有绑定且合计 0 → OK 0 | `/admin/grades` |

### 3.5 管理员待办实际指标

| metricCode | 业务含义/实际公式 | source | unit | window | sampleCount | 空值/三态 | actionPath |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `admin.todo.pending` | 当前固定 `NO_DATA`；不调用任何业务端口，不返回数量或待办明细 | pending_product_confirmation | COUNT | 否（无来源） | null | 恒为 NO_DATA，value=null；无 OK 0 | null |

### 3.6 指标口径结论

- 通用失败规则：端口缺失/异常/超时 → 对应 item `UNAVAILABLE`；Map 缺请求 key 或值为 null → `UNAVAILABLE`；空 List/空范围 → `NO_DATA`；显式计数 0 → `OK` + `value=0`（`OverviewQueryService.userScopeView` 与各 item 构造方法）。
- 代码实际输出的 metricCode 共 16 个：教师 6、学生 4、管理员总览 5、管理员待办 1；没有其他动态编码。
- `unit` 当前全部为 `COUNT`；`value` 是 JSON 数值，不是字符串。
- 响应没有独立 `denominator` 字段；`sampleCount` 不是统一分母：班级/学生数是范围条数，课堂/管理员作业/成绩是绑定数，教师/学生作业是记录条数，通知为 null（D-06）。
- `window` 只实际传给课堂和作业端口；班级/学生/成绩/通知是当前快照，管理员待办无来源（D-07）。
- `asOf` 是响应时刻；`NoticeSummary.asOf` 未被聚合层使用，不能当作每项来源的截止时间（D-08）。
- 教师/管理员的 `assignment.pending` 是“待提交学生数合计”，不是“待处理任务条数”；学生 `assignment.due` 是记录条数。前端卡片标题必须按实际口径写，不能只按字段名猜（D-12）。
- 班级数按授权范围条数计数，未按 teachingClassId 去重；同一教学班多个 binding 可能多算（D-18）。
- 学生数按班级求和，是否跨班去重未证明；若同一学生在多个班，可能重复计数（D-13）。
- 课堂/作业/成绩按绑定汇总；同一课堂/任务/成绩跨多个绑定是否重复未证明，需适配器保证粒度。
- 成绩待办把 `pendingGradeCount` 与 `pendingPublishCount` 直接相加；若同一成绩同时处于两个待办状态，可能重复（D-14）。
- 上述口径需要第 2/5 组适配器契约和产品负责人确认，不能由 6A 自行改口径。

### 3.7 actionPath 核对

| metricCode | 后端 actionPath | 现有前端路由证据 | 结论 |
| --- | --- | --- | --- |
| `teacher.class.count`/`teacher.student.count`/`teacher.session.running` | `/teacher/classes` | `#36` Draft 总览/页面已实现；具体卡片/actionPath 映射待确认 | 未确认 |
| `teacher.assignment.pending` | `/teacher/assignments` | `#36` Draft；映射待确认 | 未确认 |
| `teacher.grade.pending` | `/teacher/grades` | `#36` Draft；映射待确认 | 未确认 |
| `teacher.notice.unread` | `/teacher/notices` | `#36` Draft；映射待确认 | 未确认 |
| `student.class.count` | `/student/classes` | `#36` Draft；映射待确认 | 未确认 |
| `student.session.active`/`student.assignment.due` | `/student/todos` | `#36` Draft；映射待确认 | 未确认 |
| `student.notice.unread` | `/student/notices` | `#36` Draft；映射待确认 | 未确认 |
| `admin.class.count`/`admin.student.count`/`admin.session.running` | `/admin/classes` | `#37` 仅隔离组件；生产页面/映射待确认 | 未确认 |
| `admin.assignment.pending` | `/admin/assignments` | `#37` 仅隔离组件；映射待确认 | 未确认 |
| `admin.grade.pending` | `/admin/grades` | `#37` 仅隔离组件；映射待确认 | 未确认 |
| `admin.todo.pending` | `null` | `#37` 仅隔离组件；后端明确无下钻 | 前端不得拼接 |

**当前 Vue Draft 已有页面（#36）或隔离组件（#37），但卡片、路由与 actionPath 映射仍需逐项确认；不得由 6A 擅自新增或改写前端路由。**

2026-11-04 历史静态壳记录（不适用于当前 Vue 接入）：6B 当时称项目采用角色 HTML 与 `Views.register` 挂载视图，没有前端路由框架；总览拟挂 `(0,0)`，公告/通知占 `(0,3)`，`admin.html` 尚未接入 view-host。该记录仅保留为历史，当前接入不以角色 HTML 或 `Views.register` 为前提。

当前 Vue Draft 的卡片名称、分组、下钻参数和空态文案仍需逐项确认；3.2-3.5 只记录后端 `actionPath`，不能当作前端映射已确认。

## 4. 三态展示矩阵

> 后端三态语义来自 `OverviewStatus`、`OverviewItem`、`OverviewResponse`；当前 Vue Draft `#36`/`#37` 有夹具证据，但未做真实联调。以下“前端预期”是核对要求，不是已实现或联调结论。

| 场景 | 后端输入/预期 | 前端预期 | 证据 | 当前状态 |
| --- | --- | --- | --- | --- |
| OK 且 `value=0` | 真实测量 0，status=OK，value=0；例如通知未读 0、成绩待办 0 | 显示“0”，不得显示“暂无数据” | `OverviewItemTest.okZeroIsMeasuredZeroNotNoData`；`OverviewQueryServiceTest.emptyListsAreNoDataButExplicitZeroCountsAreOk` | 现有 L2 用例（2026-11-04 已运行）；Vue Draft 夹具，未真实联调 |
| OK 且有值 | status=OK，value>0 | 显示数值；保留卡片位置 | `OverviewQueryServiceTest` 正常聚合测试 | 现有 L2 用例（2026-11-04 已运行）；Vue Draft 夹具，未真实联调 |
| NO_DATA 且 `value=null` | 源可用但无证据/空列表；value=null | 显示“暂无数据”；不得显示 0、空数组或空白卡 | `OverviewQueryServiceTest.emptyListsAreNoDataButExplicitZeroCountsAreOk`；`OverviewResponse` 构造校验 | 现有 L2 用例（2026-11-04 已运行）；Vue Draft 夹具，未真实联调 |
| UNAVAILABLE 且 `value=null` | 适配器缺失/超时/异常/契约违约；value=null | 显示“暂不可用/稍后重试”；保留卡片标题，不显示 0 | `OverviewQueryServiceTest.partialSourceFailureOnlyMarksThatItemUnavailable`、`missingAdaptersReturnUnavailableNotZero`；`OverviewSourceGuard.query` | 现有 L2 用例（2026-11-04 已运行）；Vue Draft 夹具，未真实联调 |
| 单卡片失败、其他正常 | 单源 UNAVAILABLE，其他项 OK；HTTP 200/code 200 | 只替换对应卡片；其他卡片继续显示 | `OverviewQueryServiceTest.partialSourceFailureOnlyMarksThatItemUnavailable` | 现有 L2 用例（2026-11-04 已运行）；Vue Draft 夹具，未真实联调 |
| 请求整体失败 | 参数 400/越权 403/未认证 401/网络失败；无完整 data | 显示页面级错误；保留页面结构；清空或标记旧数据 | `OverviewControllerTest` 错误场景测试；认证/网络仅 L1/L0 | 后端部分 L2；Vue Draft 夹具，真实 HTTP 未验证 |
| 切换角色/课程/教学班 | 后端不保存前端状态；新请求返回新 window | 清理旧角色/班级数据、旧错误和旧缓存，显示加载态 | `#36` 夹具切换/迟到响应用例 | Vue Draft 夹具；真实联调未核对 |
| 刷新失败后缓存值 | 请求失败时无新 `asOf`/window | 若保留缓存，必须显示旧数据时间/失败标识，不能标“最新” | `#36` 夹具刷新失败用例 | Vue Draft 夹具；真实联调未核对 |

补充：

- 后端不会返回空 `items`；`OverviewResponse` 构造器拒绝空列表（`OverviewResponse` 构造校验）。前端不得用 `items.length===0` 判断无数据。
- `NO_DATA` 和 `UNAVAILABLE` 的 `value` 必须为 null；不得把“无数据/源不可用”显示为 0。
- 单卡片失败不等于整个请求失败；前端必须按 `metricCode` 合并，不应按数组下标。

## 5. 管理员待办专节

当前后端固定输出（`OverviewQueryService.adminTodos`；`OverviewQueryServiceTest.adminTodosNeverFabricatesSource`）：

| 字段 | 值 |
| --- | --- |
| `metricCode` | `admin.todo.pending` |
| `status` | `NO_DATA` |
| `source` | `pending_product_confirmation` |
| `value` | `null` |
| `unit` | `COUNT` |
| `sampleCount` | `null` |
| `actionPath` | `null` |

含义：

- 来源尚待产品确认；**不是待办数为 0，也不是“全部处理完成”**。
- 前端不得显示“0 条”“全部处理完成”，不得自行拼造待办标题、数量或下钻路径。
- `window` 仍返回请求/默认窗口，但该 item 没有来源，窗口对数值没有意义。
- 候选来源、处理人、权限和状态机只列为建议，待负责人确认；本轮不定义、不实现。
- 前端必须为这个 item 显示“待产品确认/暂无数据来源”，而不是普通“暂无数据”掩盖来源未定。

## 6. 错误与验证场景

> 下表的 L2 指现有测试源码及 2026-11-04 运行结果；L2 只证明隔离行为，不代表真实 HTTP/登录/数据库验证。L3 一栏为空即未验证。

| 场景 | 输入 | 后端预期 | 前端预期 | 证据 | 验证层级 |
| --- | --- | --- | --- | --- | --- |
| `from`/`to` 单个缺失 | 只传 `from` 或只传 `to` | HTTP 200；body.code=400 | 参数错误提示；不重试同参数 | `OverviewWindowFactory.fromQuery`；`OverviewWindowFactoryTest.rejectsSingleBound` | L1/L2 |
| 时间格式错误 | `from=not-a-time` | HTTP 200；body.code=400 | 参数错误；不重试 | `OverviewWindowFactory.parse`；`OverviewControllerTest.invalidWindowMapsTo400` | L1/L2 |
| 时间窗为空/反向 | `from >= to` | HTTP 200；body.code=400 | 参数错误 | `OverviewWindow` 构造校验；`OverviewWindowTest` 时间窗校验测试 | L1/L2 |
| `classId` 类型错误 | `classId=abc` | HTTP 200；body.code=400 | 参数错误 | `OverviewExceptionHandler.handleTypeMismatch`；`OverviewControllerTest.invalidClassIdTypeMapsTo400` | L1/L2 |
| 教师班级越权（范围 OK） | `classId` 不在授权范围 | HTTP 200；body.code=403 | “无权查看该范围”；清空旧数据 | `OverviewQueryService.teacherOverview`；`OverviewQueryServiceTest.rejectsMissingIdentityAndUnauthorizedClass` | L1/L2 |
| 教师班级范围不可用 | `classId` 任意；课程范围源 NO_DATA/UNAVAILABLE | HTTP 200；body.code=200；对应 item NO_DATA/UNAVAILABLE，不返回 403 | 显示“暂无数据/暂不可用”，不得显示“有权限” | `OverviewQueryService.userScopeView`；D-05 | L1/L2 |
| 管理员总览组织范围缺失 | `OrganizationScopeService.captureCurrent()` 无权限/无范围 | 无权限 403；空范围 NO_DATA；来源失败 UNAVAILABLE | 无权限/无数据/不可用分开 | `OverviewQueryService.adminOverview`；`OverviewControllerTest.missingAdminOrganizationMapsTo403` | L1/L2/L3 |
| 未登录/令牌失效 | 无/失效 token | 当前 RuoYi handler：HTTP 200 + body.code=401；网关可能 HTTP 401 | 清登录态，跳登录 | `AuthenticationEntryPointImpl.java:27-33`；`ServletUtils.java:139-146` | L1；L3 未验证 |
| 权限串不匹配 | 有登录但无 `education:overview:*` | HTTP 200 + body.code=403（GlobalExceptionHandler） | 显示无权限；不显示数据 | `OverviewController` 权限注解；`GlobalExceptionHandler.java:35-41`；`OverviewControllerTest.usesPlannedPermissionAnnotations`（仅反射） | L1/L2；L3 未验证 |
| 缺适配器/源不可用 | 端口为 null/超时/异常 | HTTP 200 + body.code=200；对应 item UNAVAILABLE | 单卡“暂不可用”；其他卡片正常 | `OverviewSourceGuard.query`；`OverviewQueryServiceTest.missingAdaptersReturnUnavailableNotZero` | L1/L2 |
| 部分源失败 | 一个端口抛异常，其他正常 | 该项 UNAVAILABLE，其他 OK | 只替换失败卡片 | `OverviewQueryServiceTest.partialSourceFailureOnlyMarksThatItemUnavailable` | L1/L2 |
| 网络失败 | 请求未到后端/连接断开 | 无 body | 网络错误提示；可重试；不把缓存标最新 | 无 L3 证据 | L0 |
| 学生/管理员发未知参数 | 学生发 `date`/`classId`，管理员发 `organizationId` | 方法签名不接收；默认忽略，不 400 | 前端不得发送；按支持参数表调用 | Controller 签名；D-03/D-04 | L1；L3 未验证 |

说明：

- 现有 `OverviewControllerTest` 是 standalone MockMvc + Mockito，`@PreAuthorize` 不执行；权限只做了注解反射断言，不能当真实角色拦截证据。
- 现有 `OverviewQueryServiceTest` 是服务编排和失败收敛的隔离测试；不能证明生产适配器、真实 SQL、真实数据口径。
- 当前没有生产适配器；不能为演示制造适配器或假数据。
- 真实 HTTP、登录、角色拦截、审计落库、MySQL 8.0.46 均未验证。

## 7. 差异与确认记录

### 7.1 差异表

| 编号 | 问题 | 影响 | 证据 | 建议负责方 | 处理建议 | 是否阻塞契约确认 |
| --- | --- | --- | --- | --- | --- | --- |
| D-01 | 已有 Vue Draft：`#36` 教师/学生总览已实现（`/teacher/teaching-overview`、`/student/today-todos`）；`#37` 管理员组件仅隔离入口。逐项契约确认和真实联调尚未完成 | 页面已存在，但字段/三态/参数/导航仍需逐项核对；夹具通过不等于真实联调 | `#36@fe4f4f2`、`#37@97460b2`；当前 Vue Draft 页面与夹具 | 6B/第 6 组 | 按当前 Vue Draft 逐项确认契约；真实联调另列，不要求提供“未实现”证据 | 是（契约与真实联调未完成，不再以“未实现”阻塞） |
| D-02 | 默认窗口是 UTC 自然日；前端可能按本地时区显示“今天” | 跨时区用户看到的“今日”范围与卡片/待办日期可能不一致 | `OverviewWindowFactory.defaultWindow`；handoff 参数节；契约 2.2/3.2 待评审 | 产品/6A/6B | 决定业务时区或当前学期；前端显示服务端 window；不自行改口径 | 是（展示口径） |
| D-03 | 6A 合同/handoff 已统一学生端点为 `from/to`，本轮已修；6B 是否仍发送 `date` 尚未确认 | 6B 若仍按旧合同发 `date`，参数会被忽略 | 契约 3.2；`OverviewController.studentTodayTodos`；handoff 参数节 | 6B | 6B 按 `from/to` 调用；如坚持 `date` 另立需求 | 部分（6A 文档已修，6B 待确认） |
| D-04 | 6A 合同/handoff 已改为 `from/to` + 服务端 `getDeptId()`，本轮已修；6B 是否仍发送 `organizationId`、deptId 与组织范围映射尚未确认 | 6B 若仍传 organizationId 会被忽略；组织范围可能不符合业务预期 | 契约 3.3/3.4；`OverviewController.adminOverview/adminTodos`；`SecurityOverviewIdentityProvider.currentOrganizationId` | 6B/第 1、2 组 | 6B 不传 organizationId；第 1/2 组确认 deptId 映射 | 部分（6A 文档已修，6B/第2组待确认） |
| D-05 | `classId` 越权只在课程范围源 OK 时返回 403；范围源 NO_DATA/UNAVAILABLE 时返回 NO_DATA/UNAVAILABLE | 前端无法用 403 区分“无权限”和“范围源不可用”；无数据泄露但错误语义不同 | `OverviewQueryService.teacherOverview/userScopeView` | 产品/6A/6B | 决定 scope 不可用时是否也 fail-closed 403；至少前端分别展示 | 是（权限语义） |
| D-06 | `sampleCount` 口径不统一：范围条数/绑定数/记录条数/null | 前端若当统一分母会误标“样本数” | `OverviewQueryService` 各 item 构造方法 | 6A/产品/6B | 逐指标定义 sampleCount 展示；必要时后续增加 denominator 字段 | 部分 |
| D-07 | `window` 只传给课堂/作业端口；班级/学生/成绩/通知是当前快照 | 前端把 window 当所有卡片统计范围会误导 | `OverviewQueryService.teacherOverview/studentTodayTodos/adminOverview/gradeItem/noticeItem` | 6A/产品/6B | 标出每个指标是否受 window 影响；不要统一显示“统计范围” | 部分 |
| D-08 | 顶层 `asOf` 是响应时刻；`NoticeSummary.asOf` 未使用；无逐项来源截止时间 | 前端“数据截至”可能早于/晚于实际来源；无法判断单项新鲜度 | `OverviewResponse`；`OverviewQueryService.noticeItem/response` | 6A/6B | 明确 asOf 语义；后续如需逐项 asOf 再扩展字段 | 部分 |
| D-09 | 契约/交接示例固定 `.000Z`；实际 Java `Instant`/Jackson 序列化精度未在真实 HTTP 验证 | 前端若硬编码毫秒位数可能解析失败 | 契约 2.2；`OverviewWindowFactory.parse`；JDK 17 `Instant.parse` 核对 | 6A/6B | 前端用 RFC 3339 解析器；请求统一 `Z`；L3 再确认实际字符串 | 否（解析健壮即可） |
| D-10 | 后端 actionPath 已给出；`#36` Vue 页面/路由已实现，但 actionPath 与当前 Vue 页面/路由、serviceRoute 和实际 `getRouters` 的映射待确认；`#37` 管理员页未接生产入口 | 下钻可能无法定位；不能确认卡片可点击 | `OverviewQueryService.teacherOverview/studentTodayTodos/adminOverview/adminTodos`；`#36@fe4f4f2`、`#37@97460b2` | 6B/第 6 组/第 1 组 | 按当前 Vue 页面/路由逐项确认 actionPath 映射；不存在就返回 null/改路径，不由 6A 猜；不再要求角色 HTML/Views.register | 是（下钻确认） |
| D-11 | `session.running`/`session.active` 把 `PAUSED` 也计入 | 卡片写“进行中”会把暂停课堂算进去 | `OverviewQueryService.sessionItem` | 产品/6A/6B | 明确标签“进行中/暂停”或调整口径 | 部分 |
| D-12 | 教师/管理员 `assignment.pending` 是待提交学生数合计；学生 `assignment.due` 是记录条数；classId 过滤已修，统计单位未定 | 前端按“任务数”展示会误读；不同端不可直接比较 | `OverviewQueryService` 的 `assignmentItem` / `bindingAssignmentItem` | 6A/第 5 组/6B | 卡片标题按实际口径；确认适配器数据粒度 | 是（指标口径） |
| D-13 | 学生数是各范围 `studentCount` 求和，未证明跨班去重 | 同一学生多班可能重复计数 | `OverviewQueryService.studentCountItem`；`CourseScope` 定义 | 第 2 组/产品/6A | 确认适配器是否按人去重；前端标题写“班内人次/人数”需明确 | 是（指标口径） |
| D-14 | 成绩待办 `pendingGradeCount + pendingPublishCount` 直接相加，重叠未定义 | 同一成绩可能被计两次 | `OverviewQueryService.gradeItem`；`GradeTodo` | 第 5 组/产品/6A | 要求适配器保证互斥或调整公式 | 是（指标口径） |
| D-15 | 管理员待办来源未确认，当前恒为 NO_DATA | 前端可能误显示 0/全部完成 | `OverviewQueryService.adminTodos`；服务测试 | 产品/6A/6B | 保持 NO_DATA；前端显示“待产品确认”；不拼造 | 是（产品口径） |
| D-18 | `class.count` 当前按授权范围条数计数，未按 teachingClassId 去重 | 同一教学班多个 binding 可能多算；不能把范围条数称为去重教学班数 | `OverviewQueryService` 的 `classCountItem`；`CourseScope` 定义 | 第 2 组/产品/6A | 单独确认范围粒度/是否按教学班去重，不与学生去重合并 | 是（指标口径） |
| D-16 | 生产适配器未接入；当前真实调用多为 UNAVAILABLE | 无法验证真实数据、样本、性能、时间窗 | `OverviewConfiguration.overviewQueryService`；`OverviewQueryServiceTest` 全 Mockito | 第 2/4/5 组/6A | 接入后重新 L3 核对 | 是（真实联调） |
| D-17 | 权限串/菜单/角色未配置；真实登录/拦截/审计未验证 | 无法确认 403/401 真实行为 | Controller 注解；`OverviewControllerTest.usesPlannedPermissionAnnotations` 仅反射 | 第 1 组/6A | 配置后用真实账号验证 | 是（真实联调） |

### 7.2 分类汇总

**6A 本 PR 已修正/可直接处理**

- F-01–F-05：已在 2026-11-04 第一、二轮修订中修复，详见 7.3。
- D-03、D-04：6A 合同和 handoff 已改为实际 `from/to`、服务端组织来源；6B 是否按此调用仍待确认；deptId 映射待第 1/2 组。
- D-05：handoff 已把 classId 403 条件写清；清单保留待决策。
- D-09：handoff 已提示不要依赖 `.000Z`；真实序列化仍需 L3。
- D-12：classId 过滤已修，但“学生数/任务数”统计单位仍未定。
- D-06、D-07、D-08、D-11、D-13、D-14、D-18：已在本清单逐项记录；是否改契约/产品口径不在本轮。

**需要 6B 修改或确认**

- D-01：已有 Vue Draft（`#36` 教师/学生总览、`#37` 管理员隔离组件）；按当前页面逐项确认契约、字段、三态和参数，真实联调另行记录，不再要求确认“未实现”。
- D-03/D-04：6B 确认只发 `from/to`；管理员不传 `organizationId`；学生/管理员不发 `classId`/`date`。
- D-05：区分 403 与 NO_DATA/UNAVAILABLE。
- D-06/D-07：按指标口径展示 sampleCount/window。
- D-08：正确处理 asOf；不要把顶层 asOf 当逐项来源时间。
- D-10：按当前 Vue 页面/路由确认 actionPath 映射，并确认 serviceRoute 候选与实际 `getRouters`；不再要求角色 HTML/Views.register 映射。
- D-11/D-12/D-13/D-14：按实际口径写卡片标题和单位。
- D-15：管理员待办不得显示 0/全部完成。
- 三态矩阵、单卡失败、整体失败、角色/班级切换、刷新失败缓存，全部需要 6B 证据。

**需要负责人/产品决定**

- D-02 默认 UTC 自然日 vs 业务时区/当前学期。
- D-05 课程范围不可用时 classId 是否 fail-closed 403。
- D-06 sampleCount 的对外语义。
- D-07 哪些指标受 window 影响。
- D-08 asOf 的对外语义。
- D-11 PAUSED 是否计入“进行中”。
- D-12 教师/管理员 assignment pending 的口径与卡片标题。
- D-13 学生数是否按人去重。
- D-18 班级数是否按教学班去重。
- D-14 成绩两个待办计数是否互斥。
- D-15 管理员待办来源、处理人、权限、状态机。

**外部契约/权限/真实数据阻塞**

- D-16：第 2/4/5 组生产适配器未接入；真实数据、样本、时间窗、性能未验证。
- D-17：第 1 组权限/菜单/角色/审计未配置；真实 401/403 未验证。
- 真实 HTTP、登录、角色拦截、审计落库、MySQL 8.0.46 未验证。

### 7.3 2026-11-04 第一、二轮修复记录

| 编号 | 已修问题 | 修复方式 | 测试证据 |
| --- | --- | --- | --- |
| F-01 | 教师 `classId` 未过滤 `assignment.pending` | `teacherOverview` 保留授权 binding 集合，按选中 class 的 binding 过滤 `AssignmentTodo`；授权外 binding → UNAVAILABLE；选中班无记录 → NO_DATA | `teacherClassIdFiltersAssignmentTodosBySelectedBinding`、`teacherClassIdWithNoIncludedTodosReturnsNoData`、`teacherAssignmentOutsideAuthorizedBindingsIsUnavailable` |
| F-02 | `classId=0`/负数返回 403 或 NO_DATA | Controller 和 Service 在课程端口前校验 `classId > 0`，否则 400 | `nonPositiveClassIdIsRejectedBeforeCoursePort`、`nonPositiveClassIdMapsTo400` |
| F-03 | 课程阶段和并行阶段各用一份 overallTimeout；来源排队后仍可能重新获得完整单源超时 | 引入单调时钟 `RequestBudget`，两阶段共享 deadline；每个来源提交前检查、SourceGuard 在真正调用端口前再次检查；单源等待取“单源超时/剩余预算”较小值；已完成结果保留 | `budgetExpiredAfterCourseSkipsNewSources`、`budgetExpiredDuringSourceSubmissionSkipsLaterSources`、`courseConsumptionLeavesOnlyRemainingBudgetForParallelSources`、`overallBudgetTimeoutPreservesCompletedSources`、`budgetExpiredAfterQueueSkipsSupplierBeforePortCall`、`timeoutDoesNotProveBlockingSupplierStopped` |
| F-04 | 嵌套端口违约导致 NPE/500 或错误计数 | 校验列表 null、map value null、bindingId/recipientUserId 与 key 一致；违约指标 UNAVAILABLE，独立通知仍按自身结果 | `nullCourseScopeElement...`、`nullSessionElement...`、`nullAssignmentElement...`、`gradeBindingMismatch...`、`adminAssignmentBindingMismatch...`、`noticeRecipientMismatch...`、`nullSessionMapValue...` |
| F-05 | 学生用户维度待办未校验 binding 授权范围 | 学生 `AssignmentTodo.bindingId` 不在授权 binding 集合 → UNAVAILABLE | `studentAssignmentOutsideAuthorizedBindingsIsUnavailable` |

仍未关闭：

- D-05：课程范围源 NO_DATA/UNAVAILABLE 时 classId 是否 fail-closed 403 未定。
- D-12：assignment.pending 统计单位/卡片名称未定；本轮只修 classId 过滤。
- D-03/D-04：6A 合同/handoff 参数文字已修；6B 调用方式、deptId/组织映射仍待确认。
- D-06/D-07/D-08/D-10/D-11/D-13/D-14/D-15/D-18：sampleCount/window/asOf/actionPath/PAUSED/学生与班级去重/成绩重叠/管理员待办口径未定。
- 共享固定线程池 + 无界队列：保留为生产接入前风险；本轮未做容量、拒绝策略、隔离改造。
- 生产适配器、真实 HTTP/登录/授权/审计、MySQL 仍未验证。

本轮明确不自行改公式、指标编码或宣称冻结：`class.count` 是教学班数还是绑定范围条数、`student.count` 是否跨班去重、`assignment.pending` 统计单位与卡片名称、`PAUSED` 是否计入活跃、成绩两项计数是否互斥、`deptId` 与组织范围映射、UTC 默认窗口、`sampleCount`/`asOf`、`actionPath` 均仍待确认。现有各班汇总人数不能推出跨班去重人数；不通过读取学生明细或其他组私有表补算。

## 8. 给 6B 的核对请求（草稿，未发送）

以下内容只起草，不代发。发送前请负责人确认收件人和版本。

```text
6B 同学好，当前 6-03 总览已有 Vue Draft，请按当前 Vue 页面/路由逐项核对契约。以下后端版本为本地预合并结果，#24 尚未发布，文档以 PR #24 发布后为准。

文档：当前本地同步版 handoff 为 v1.5（待发布）；PR #24 发布后以最新版本为准。
PR：#24 https://github.com/wangch880808-byte/-/pull/24
后端版本：#24 本地预合并 #23@99c1b6f（main@232f463），待独立复审；远端 #24 head 233ee45a2af2d73e96fe09f110a87bcb39362df2
后端 base：#23 feature/6-01-overview-contract@99c1b6f3fc6a2c6c030475043322d9b1fac90df5
main 基线：232f463f73800a40d6b8e48b8b4f6b47b78a3170

请回复：
1. 当前 Vue Draft：`#36` 教师/学生总览已实现，请提供/确认对应页面、路由、API 调用和字段映射；`#37` 管理员组件仅隔离入口，生产入口未接；`#35` 公告通知已实现。三者均为 Draft/夹具验证。
2. D-01：请按当前 Vue Draft 确认契约理解、字段、三态和参数；不再确认“未实现、无可核验版本”。
3. D-03/D-04：学生端点是否只发 from/to；管理员端点是否不传 organizationId；是否已移除 date/organizationId/学生/管理员 classId。
4. D-05：课程范围源 NO_DATA/UNAVAILABLE 时，前端如何区分“无权限”和“暂不可用”。
5. D-06/D-07/D-08：sampleCount、window、asOf 的卡片展示方式；是否把 window 当所有指标统一统计范围。
6. D-10：请确认 actionPath 与当前 Vue 页面/路由、serviceRoute 候选及实际 getRouters 的映射；不再要求角色 HTML/Views.register 映射。
7. D-11/D-12/D-13/D-14/D-18：课堂 PAUSED、assignment pending 学生数口径、学生数去重、班级数去重、成绩两计数重叠的展示文案。
8. D-15：管理员待办当前 admin.todo.pending / NO_DATA / source=pending_product_confirmation / value=null / actionPath=null，前端是否避免显示 0 或“全部处理完成”。
9. 三态与失败展示：请按当前 Vue Draft 确认 OK 0、OK 有值、NO_DATA、UNAVAILABLE、单卡失败、整体失败、角色/班级切换旧数据清理、刷新失败缓存标识；截图/代码/测试证据另行提供，夹具通过不等于真实联调。
10. 错误场景：参数 400、业务 403、未登录 401、源不可用、网络失败、部分源失败；请说明是否同时判断 HTTP 状态和 body.code。
11. 预算与取消：教师 classId 过滤 assignment.pending；classId=0/负数返回 400；一次请求共用总预算，来源提交前和端口调用前检查；嵌套端口结果违约对应 item UNAVAILABLE；取消不等于 I/O 停止。请按 handoff v1.5（本地待发布）核对，不要把 D-12 统计单位当作已冻结。

请明确区分“Vue Draft 已实现”“接口契约已确认”“真实联调通过”。在逐项确认和真实联调前，6A 不会宣称前后端评审完成或联调完成。
```

## 9. 检查记录与未验证项

### 9.1 已执行检查

- 2026-11-04 `git fetch`/GitHub API：main `f21f51d...`；#23 当前 `9883073...`（`3ce2451...` 为历史 head）；#24 当前 head 见 PR（`a8ba69c...` 为历史修复前快照）。
- 后端源码/测试静态核对：Controller、DTO、WindowFactory、QueryService、ExceptionHandler、IdentityProvider、RuoYi 安全处理链、AjaxResult。
- 证据路径：业务代码在 `backend/ruoyi-education/src/main/java/com/ruoyi/education/overview/`；测试在 `backend/ruoyi-education/src/test/java/com/ruoyi/education/overview/`；安全处理在 `backend/ruoyi-framework/src/main/java/com/ruoyi/framework/`；统一响应在 `backend/ruoyi-common/src/main/java/com/ruoyi/common/core/domain/AjaxResult.java`。
- 2026-11-04 历史前端检索：远端分支/PR、本地 `frontend/`、PR #26/`feature/login-role-style`/`feat/admin` 树和文件；当时未发现 6-03/6-04 总览实现；6B 当时答复未实现，`six`/`#32`/`ffa1cf2` 仅含公告/通知。该结论不代表当前状态。
- 2026-11-21 当前前端状态：`#35` 公告通知、`#36` 教师/学生总览已实现；`#37` 管理员组件仅隔离入口。均为 Draft/夹具验证。
- 2026-11-04 已运行：
  - `mvn -B -o -pl ruoyi-education -am test`：337 tests，0 failures/errors，5 skipped（真实 MySQL 用例）；测试记录对应代码版本 `7df24a3`，此后纯文档修订未重跑。
  - `mvn -B -o -pl ruoyi-admin -am -DskipTests package`：BUILD SUCCESS。
  - `git diff --check`：通过。
- Markdown 表格列数检查：通过（含转义 `\|` 的表格）。
- 代码—文档一致性：实际 metricCode 16 个与清单一致；10 个 actionPath 在源码中均有对应。2026-11-04 修改后部分行号有偏移，以方法名/章节为准。
- D-03/D-04 的 6A 合同/handoff 文字差异本轮已修；6B 调用方式、deptId/组织映射仍待确认。
- 2026-11-21 Java17 本地预合并验证（#23@99c1b6f 合入 #24@233ee45，待独立复审）：
  - `mvn -B -pl ruoyi-education -am clean test`：**363 tests，0 failures，0 errors，5 skipped**；其中 #24 总览 Controller/Service/Guard/Window 测试全部通过。
  - `mvn -B -pl ruoyi-admin -am -Dtest=OverviewAdviceCompatibilityTest -Dsurefire.failIfNoSpecifiedTests=false test`：**6 tests 通过**，同时加载真实总览、公告/通知、EduForbidden 和全局处理器。
  - `mvn -B -pl ruoyi-admin -am -DskipTests package`：**BUILD SUCCESS**。
  - 5 个 skipped 为 `StudentNoticeMySqlConcurrencyTest` 1 个与 `NoticeMySqlHardeningTest` 4 个，均因未提供真实 MySQL 参数；不代表 MySQL、HTTP、登录、角色拦截、审计或完整 Spring 上下文验证通过。

### 9.2 未验证

- 未运行真实 HTTP、未登录、未验证角色拦截/权限串、未验证审计落库。
- 未接入生产课程/课堂/作业/成绩/通知适配器；真实数据、样本、时间窗、性能未验证。
- 未执行 MySQL 8.0.46、未连接数据库、未执行 SQL；`StudentNoticeMySqlConcurrencyTest` 1 个、`NoticeMySqlHardeningTest` 4 个因缺少真实 MySQL 参数 skipped，不能宣称真实 MySQL 验证通过。
- 2026-11-04 历史记录为“前端未实现”；2026-11-21 当前已有 Vue Draft #35/#36/#37，但仍只有夹具/隔离验证；真实页面、API 调用、字段映射、三态展示、导航、缓存/切换清理未做真实联调核对。
- 已运行 ruoyi-education 测试和 ruoyi-admin 打包；没有启动完整 Spring 上下文，没有真实 HTTP/登录/角色拦截/审计联调。
- 现有 MockMvc/Mockito 仅隔离测试证据；不作为真实联调结论。
- 未由 6A/6B 负责人签署确认；确认记录见 1.3。

## 10. 停止点

- 2026-11-04 第一、二轮修订改 #24 的 overview 聚合代码、对应测试和两个文档；最终文档收口同步修改 #23 合同并普通合入 #24；不改前端、SQL、权限配置或生产适配器。
- 2026-11-21 本地普通合入 #23@99c1b6f（main@232f463），并补充真实 Advice 共存测试；更新 handoff v1.5、checklist 与合同同步说明；不接生产适配器。
- 不修改 #29；#23/#24 均保持 Draft，不标 Ready、不合并。
- 等待独立复审；当前 Vue Draft 的接口契约仍待逐项确认，真实联调仍未开始。
