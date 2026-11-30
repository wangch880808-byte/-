# 6-01 已接通总览指标来源导航（2026-11-28）

本文记录当前四项已接通总览指标的来源入口、范围明细接口和边界。指标公式、三态和
未去重口径沿用 `OverviewQueryService` 与 `CourseScopePort` 的现有实现，不在此另立
统计口径。

## 1. 指标与来源

| 指标 | 卡片口径 | 来源入口 |
| --- | --- | --- |
| `teacher.class.count` | 授权范围条数 `scopes.size()`，未按教学班去重 | 总览内“查看范围明细” |
| `teacher.student.count` | 各范围 `studentCount` 求和，未跨班去重；任一为 null 时卡片为 NO_DATA | 总览内“查看范围明细” |
| `student.class.count` | 学生有效在班范围条数，未按教学班去重 | 总览内“查看范围明细” |
| `student.notice.unread` | 本人全部未读通知数；0 为真实零 | 已注册业务页面 `student-notices`，查询 `scope=all&tab=notices` |

来源入口只使用 `@/education/ui-pages` 中已注册的业务页面和 `canOpen`。后端
`actionPath` 不参与前端导航，不能作为任意 URL 执行；上述四项的 `actionPath`
已置为 `null`。UNAVAILABLE、响应异常和指标级违约保持原样，不生成入口。

学生通知来源页进入后固定“本人全部当前可见通知”：`scope=all` 会忽略旧的
`courseSpaceId/classId/bindingId` 上下文；页签往返、公告来源跳转和顶栏通知入口
继续保留 `scope=all`，不会恢复旧教学班。通知详情、单条已读、全部已读和公告
跳转沿用原页面能力。

## 2. 范围明细接口

### 教师

`GET /education/teacher/overview/scopes`

- 权限：`education:overview:teacher`
- 参数：可选 `classId`，正 Long；非正整数 400，非本人授权范围 403。
- 身份：服务端认证上下文；不接收 `userId`、`teacherId` 或组织参数。

### 学生

`GET /education/student/today-todos/scopes`

- 权限：`education:overview:student`
- 参数：无；不接收 `userId`、`classId`、`bindingId` 或组织参数。
- 身份：服务端认证上下文。

### 响应

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "asOf": "2026-11-28T08:00:00Z",
    "status": "OK",
    "classCount": 2,
    "studentCount": 4,
    "ranges": [
      {
        "teachingClassId": "910000000001",
        "bindingId": "910000000001",
        "courseSpaceId": "910000000001",
        "className": "演示教学班 A",
        "courseName": null,
        "studentCount": 3
      }
    ]
  }
}
```

- `classCount` 与对应班级数卡片同口径；`studentCount` 与教师学生数卡片同口径。
- 学生端点没有全量学生数契约时，`studentCount` 为 `null`，不是 0。
- `NO_DATA`/`UNAVAILABLE` 时 `classCount`、`studentCount` 均为 `null`，`ranges` 为空。
- ID 以字符串返回，避免 19 位 Long 精度损失。
- 明细只消费 `CourseScopePort` 已公开的教学班、绑定和汇总学生数，不读取课程、
  教学班或成员私有表，也不返回学生名单。

## 3. 管理员统计：已接入第一组/第二组公共契约

管理员班级数和学生数已接通：

- 请求线程通过 `OrganizationScopeService.captureCurrent()` 捕获不可变
  `OrganizationScope` 快照；异步线程不再调用组织范围服务。
- 只把快照的 `organizationIds` 传给第二组
  `EduAdminOrganizationScopeService.listAuthorizedRanges`；不使用 `deptId`、
  `schoolId`、`attributionSchoolIds`，也不因 `allSchools=true` 跳过过滤。
- 第二组返回的教学班范围映射为 `CourseScope`；`admin.class.count` 使用范围条数，
  `admin.student.count` 使用逐范围学生数求和，仍不按教学班去重。
- 适配器校验每条记录的 `organizationId` 属于快照组织，并校验
  `rangeCount`/`studentCount` 与明细一致；违约失败关闭为 UNAVAILABLE。
- `SELF` 单独时 `organizationIds` 为空，不补传部门，课程统计不纳入个人记录，
  返回 NO_DATA 并在 `scopeNotice` 说明；`SELF` 与其他角色混合时仅统计明确授权
  组织，并在页面说明个人范围记录未纳入。
- `NO_DATA` 与 `UNAVAILABLE` 分开，计数均为 null；真实空班学生数 0 保持 OK 0。
- 管理员另外三项来源、管理员待办和教师未读保持既有策略；管理员待办仍
  NO_DATA / 口径待确认。

## 4. 验证边界

- 后端服务/控制器：覆盖范围明细计数、classId 过滤、越权 403、NO_DATA、
  UNAVAILABLE、真实零和身份缺失。
- 前端夹具：覆盖学生全部范围（旧班级不窄化）、详情/已读、教师/学生范围明细、
  classId 同步、真实零、缺权限/缺路由隐藏入口、UNAVAILABLE 无入口、403 和离开
  页面后的迟到响应。
- 不重跑既有 89 项、24 项完整回归；不把夹具通过表述为真实生产联调。

## 5. 本地真实登录联调（2026-11-29）

使用独立临时 MySQL/Redis/后端（非演示库）和普通管理员账号验证：

| 场景 | admin.class.count | admin.student.count | 页面说明 |
| --- | ---: | ---: | --- |
| 授权学院（2 个班，其中 1 个空班） | 2 | 2 | 无 |
| 另一学院账号（scopedenied）的自身授权学院 | 1 | 1 | 无；该账号只统计自身被授权学院 |
| SELF 单独 | NO_DATA | NO_DATA | 仅本人范围，个人记录未纳入 |
| SELF + 授权学院混合 | 2 | 2 | 仅明确授权组织，SELF 未纳入 |
| 无范围 | NO_DATA | NO_DATA | 无 |
| 仅零人班 | 1 | 0 | 无，真实 0 保留 |
| 无 `education:overview:admin` 权限 | — | — | 请求被拒绝；JSON 业务 code=403，不是指标值 |

两个数字与授权范围内数据库记录一致；未授权学院班级未计入。管理员另外三项
来源仍为 NO_DATA，管理员待办仍保持原策略。

原“未授权学院 1/1”指 `scopedenied` 登录后得到其**自身授权学院**的 1 个班、1 名
学生，不代表 `scopeauth` 越权看见另一学院。临时 UI 脚本使用的隔离库关闭了
验证码（`sys.account.captchaEnabled=false`），因此该轮未验证验证码链路；未改动
演示库的配置、数据或账号。

表中拒绝场景的 `403` 是 JSON 业务 code，不能写成 HTTP 403。既有真实 advice
兼容回归明确断言总览业务拒绝为 **HTTP 200 / JSON code 403**；参数错误同样为
HTTP 200 / JSON code 400。历史 UI 脚本未逐请求留存 HTTP 状态，故不将该回归
断言冒充该轮 UI 的 HTTP 抓包；数字行仅记录指标结果，不额外补造 HTTP 状态。

### 本次独立复审补充（2026-11-30）

完整应用首次启动曾因第二组服务双构造器未标记而出现 `No default constructor found`；
`732e78a` 中增加生产构造器 `@Autowired` 后，临时环境另有成功启动日志。这两次
真实启动均应披露，不能只记录最终成功。后续新增 Spring 装配回归及重叠成员失败关闭
验证见 [复审收口记录](6-03-admin-stats-review-20261130.md)。

本轮先执行既有 `G:/smart-edu-demo-20261128/status.cmd`，在写入
`run/processes.json` 时遭遇 EPERM，未输出有效服务状态；随后只读 `netstat -ano -p tcp`
核对未见 18090 监听。未重启或修改演示环境。昨晚“登录页 200”仅为历史证据，
不能据此宣称当前仍在运行；本轮没有新的登录页 HTTP 响应证据。
