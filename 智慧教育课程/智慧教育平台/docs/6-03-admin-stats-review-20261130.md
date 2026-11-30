# 管理员组织统计独立复审收口（2026-11-30）

本轮仅处理独立复审的生产装配、成员段重叠误报和交付说明。全部为本地新增提交，
未推送、未创建或修改 PR、未合并 main。演示数据、账号和配置保持不变。

## 基线与本地提交

- 工作区：`G:/智慧教育全过程/_workspace/6-02-vue-real-backend-20261128`
- 分支：`feature/6-03-admin-overview-org-stats`
- 原 HEAD：`732e78ab44b4fad94eb243f19b00dc422b904f2f`，原 TREE：
  `18db78f1bda4ddfd4a694cf4d6df27a964bbbc02`；原提交完整保留，未 amend/rebase。
- 本轮开始工作区干净，已包含 #49@e5f76b9 和 #48@8d6d0d8，本轮没有合入 #47。
- 交接指定 main 为 `5daa8ca944ffcc3f39bbb3ad9ddb3487adddc02f`；实际本地 `main`
  引用为 `f21f51d55c363738c03ee6f626c7c67b904d6b36`。此差异原样披露，本轮未移动该引用。

| 提交 | 用途 |
| --- | --- |
| `29867f08073b4fb7367c00cac7922a379d42ea4c` | 以 #48@8d6d0d8 为直接父提交，增加生产构造器 `@Autowired` 和 Spring 容器回归；可独立同步给 #48 |
| `a8f83f9e54a7887e3f3781e886f9dcae699da8cb` | 将上述修复普通合入当前分支；732e78a 已有同一注解，合并增加回归测试 |
| `93b483340bb699cd9811edf4e98ec5e623277b4d` | 第 2 组查询识别同班同人有效成员段重叠，服务返回 UNAVAILABLE，并补限定回归 |

产品修复提交 TREE：`71ab72995a6b77d4c4cd96f4b480f3c92b1b173b`。
后续交付记录提交只包含文档及验证证据；最终 HEAD/TREE 由交付时 Git 输出确定。

第 2 组可以按顺序同步 `29867f0`、`93b4833` 两个普通修复提交；第二个提交仅触及
第 2 组服务、行映射、Mapper XML 与测试，不依赖第 6 组的新 SQL。
**正式发布前 #48 必须包含修复，不能先将无法启动的旧版本合入 main。**

## 真实启动故障和装配回归

原 #48 服务有两个构造器，缺少生产构造器标记。2026-11-29 的临时完整应用首次
启动实际失败，日志为 `No default constructor found`；732e78a 已加入 `@Autowired`
后重新启动，历史日志记录 `Started RuoYiApplication in 14.776 seconds`。
两次结果摘录在 [historical-startup.txt](evidence/admin-stats-review-20261130/historical-startup.txt)。

本轮 `EduAdminOrganizationScopeWiringTest` 使用真实
`AnnotationConfigApplicationContext`，只注册 Mapper 测试替身与服务类型，让
Spring 自行选择构造器；不手工 new 服务，不提供 Clock Bean。

- 在 #48 原代码上执行同一回归：1 项、1 error，复现相同装配故障，见
  [wiring-before.txt](evidence/admin-stats-review-20261130/wiring-before.txt)。
- 加入注解后执行：1/1 通过，见
  [wiring-after.txt](evidence/admin-stats-review-20261130/wiring-after.txt)。

本轮没有重新启动完整演示应用；轻量 Spring 通过与历史完整启动成功分别记录。

## 成员段违约与正常计数

`COUNT(*)` 仍用于合法成员段计数；同一条查询另外通过有效成员段的
`GROUP BY user_id HAVING COUNT(*) > 1` 返回内部 `overlapping_members` 标志。
有效时点条件均为 `joined_at <= at` 且 `left_at IS NULL OR left_at > at`。
服务发现重叠（或缺失检测结果）即返回整个来源 `UNAVAILABLE`，两个计数为 null、
范围为空，不返回部分正常数字，也不使用 DISTINCT 吞掉脏数据。

两条未来退班记录的生成列 `active_user_id` 均为 null，能通过原有唯一约束；测试夹具
补齐 user_id、该生成列唯一约束和退班时间 CHECK，证明重叠负例确实可以存储。
合法的同一学生跨班、不同学生同班和半开区间首尾相接不误报；一绑定一范围、
逐范围求和、未绑定班保留一条范围及真实零仍保留。没有修改生产 DDL。

第 6 组原适配器已把第 2 组 UNAVAILABLE 转为来源失败，聚合层与页面继续显示
“暂不可用”；本轮未改动总览适配器、统计聚合、Vue 或其他来源。

## 本轮限定验证

JDK 17；沿用既有依赖版本及本地 Maven 缓存。最终限定回归在 2026-11-30
13:23:25（北京时间）结束，见 [target-tests.txt](evidence/admin-stats-review-20261130/target-tests.txt)。
归档的 Maven 日志仅去除了行尾空白，测试输出与结果保留。

| 测试类 | 通过项数 | 主要验证 |
| --- | ---: | --- |
| EduAdminOrganizationScopeServiceTest | 8 | 原有状态、重复绑定求和、重叠或检测缺失失败关闭 |
| EduAdminOrganizationScopeWiringTest | 1 | 真实 Spring 选择生产构造器 |
| AdminOrganizationScopeMapperTest | 6 | 真实 MyBatis/H2 查询及服务：授权过滤、正常绑定、重叠负例、相邻成员段、真实零 |
| 合计 | 15 | 0 failures / 0 errors / 0 skipped |

在 backend 目录执行的测试选择：

```powershell
mvn -o -B -pl ruoyi-education -am `
  '-Dtest=EduAdminOrganizationScopeServiceTest,EduAdminOrganizationScopeWiringTest,AdminOrganizationScopeMapperTest' `
  '-Dsurefire.failIfNoSpecifiedTests=false' test
```

实际运行另指定既有 `G:/AI临时文件/m2/repository` 缓存，并通过已有 Byte Buddy
agent 启动 Mockito，避免本地沙箱中的自附加阻塞；未改依赖或构建配置。

独立复审原有 88 项后端目标测试、14 项管理员模块测试继续作为未改部分的依据：
`G:/gpt/2026-11-02/6a-6b-1-5-ai-ai/review-admin-stats-732e78a/education-target.log`
和 `admin-target.log`。15 项包含受影响部分的重跑，不与旧项数累计宣称全量通过。
未重跑公告通知、三端完整 E2E 或完整应用打包。

## 隔离 MySQL SQL 对照

本轮新建可丢弃 MySQL 8.0.43 数据目录，`skip_networking=1`，未连接演示库。
常规 TCP 连接被当前沙箱限制（WSAEACCES 10013），命名管道连接也因权限限制失败；
没有把这些尝试计为通过。最终通过 MySQL 的 `--init-file` 在实例启动时运行 SQL
断言；脚本只使用课程域四张最小测试表，结束执行 SHUTDOWN，日志确认正常关闭。

查询直接从当前 Mapper XML 展开 `<include>` 并替换固定统计时点与组织 ID。
未另写 DISTINCT 查询。执行的 SQL、生成过程和实际输出已留存：

- [mysql-init-proof.txt](evidence/admin-stats-review-20261130/mysql-init-proof.txt)
- [prepare-mysql-proof.py.txt](evidence/admin-stats-review-20261130/prepare-mysql-proof.py.txt)
- [mysql-results.tsv](evidence/admin-stats-review-20261130/mysql-results.tsv)
- [mysql-version.tsv](evidence/admin-stats-review-20261130/mysql-version.tsv)
- [mysql-server.txt](evidence/admin-stats-review-20261130/mysql-server.txt)

每个场景都使用 `CHECK(success=1)` 强制校验；结果如下：

| MySQL 场景 | 范围条数 | 原始逐范围学生合计 | 被标记重叠的范围数 | success |
| --- | ---: | ---: | ---: | ---: |
| 两名不同学生，两个有效绑定 | 2 | 4 | 0 | 1 |
| 同一学生两条未来退班重叠段，两个绑定 | 2 | 4 | 2 | 1 |
| 同一学生相邻两段，退班/入班恰在统计时点 | 2 | 2 | 0 | 1 |

重叠行的原始合计 4 **不是正常对外统计结果**；SQL 返回异常标志后由服务整体
拒绝，H2 真实 Mapper/Service 回归已断言 UNAVAILABLE / null / null / 空范围。
这轮 MySQL 验证针对改动 SQL，不宣称完成 MySQL JDBC/Service 或 HTTP 联调。

## 交付记录纠正与当前运行状态

- “未授权学院 1/1”是另一学院账号 `scopedenied` 查看其自身授权学院所得，
  不是原账号越权访问另一学院；来源导航表已改为明确表述。
- 2026-11-29 临时 UI 隔离库关闭验证码，该轮没有验证验证码链路。
- JSON 业务 code 与 HTTP 状态分开：既有真实 advice 兼容测试的业务拒绝断言为
  HTTP 200 / JSON code 403，参数错误为 HTTP 200 / JSON code 400；历史 UI 脚本
  没有留存逐请求 HTTP 状态，不补造抓包证据。403 不再写进班级/学生指标数值列。
- 按要求先执行既有 `G:/smart-edu-demo-20261128/status.cmd`，该命令因写入
  `run/processes.json` 遭 EPERM 中断，未得到有效状态。随后当前执行环境的只读
  `netstat -ano -p tcp` 未见 18090 监听。本轮没有新的登录页 HTTP 响应证据，
  不沿用昨晚“登录页 200”推断当前仍在运行，也未重启演示环境。

本轮剩余限制仅为上述明示的验证边界；正式发布仍须由第 2 组先同步修复。本轮不推送、
不改 PR、不合 main。
