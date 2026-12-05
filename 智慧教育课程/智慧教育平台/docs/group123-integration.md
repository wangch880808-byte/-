# 第一、二、三组对接说明

本文件说明当前 `group3/` 目录中实际存在的代码与数据边界，作为源码交付的内部索引。部署与启动步骤以根目录 `运行说明.md` 为准。

## 1. 工程边界

- 唯一前端：`frontend/`，若依 Vue3 + Vite 工程，哈希路由。第一组登录/布局/系统页面保留；第二组教务与课程页面、第三组课程建设、课前准备与预习页面接入其中。
- 唯一后端入口：`backend/ruoyi-admin/src/main/java/com/ruoyi/RuoYiApplication.java`。Maven reactor 共 8 个项目：父 POM、common、system、framework、education、quartz、generator、admin。
- 教学业务主体：`backend/ruoyi-education/`。第二组教务/课程接口位于 `com.ruoyi.web.controller.education`（admin 模块），第三组业务位于 `com.ruoyi.education.group3`（education 模块）。
- 数据库脚本：`sql/`。全新空库使用 `install-fresh.sql`；已有库按 `sql/README.md` 的说明逐个执行增量脚本。

## 2. 第三组已实现能力

| 领域 | 主要入口 | 说明 |
|---|---|---|
| 课程建设 | `TeacherStudio.vue`、`/education/group3` | 资料多版本、分页预览、发布/撤回、资料文件夹（新建/改名/上架/下架/打包下载/批量移动）、章节与知识点（内容概览、学生进度、详情、正文）、ZIP 导入导出、题库 Excel 导入导出、题库文件夹（含归档）、题目资源库、课程思政素材库（公共资源库 `kind=IDEOLOGY`） |
| 课前准备 | `TeacherPrepare.vue`、`TeacherPrestudyOutline.vue`、`/education/group3` | 时间轴编排、按课次分组、备课包管理（查看/删除）、资料阅读、预习任务（整卷多题一次发布、编辑设置、无提交时永久删除）、预习大纲（章节/小节建环节、按课次发布/撤回）、课堂讨论环节与详情、环节思政融入点、课堂分组“全员完成”进度、已删除环节的查看与恢复 |
| 学生端 | `StudentMaterials.vue`、`StudentPrestudy.vue`、`StudentDiscussion.vue` | 课程资料（文件夹层级导航）、课前学习（按已发布阶段大纲查看环节并作答）、课堂讨论（公开范围、搜索、详情深链）；环节卡片展示思政元素，详情只读展示融入说明；均通过服务端按班级、时间窗和角色过滤 |
| 学生学习看板 | `StudentProgressBoard.vue`、`/education/group3/student/dashboard`、`/education/group3/student/answer-review` | 汇总视频任务点、预习提交与计分讨论的完成状态；提示新发布/即将截止/逾期任务；解析公布后提供作答回看、错题本与知识点归集；支持个人笔记读取与保存 |
| 公共教学资源库 | 教师端课程建设中的 `PublicLibrary.vue`、`/education/group3/public/*` | 分类浏览、文件或外链详情、分页预览、收藏、我的提交，并可把公共资源加入当前课程资料；使用独立的 `edu_public_resource_*` 表，不复用课程私有资源表。`kind=IDEOLOGY` 另作课程思政素材库，与教学资源库互相隔离 |
| 外部契约 | `PublishedResourceProvider`、`PreviewTaskProvider`、`PreviewSubmissionHandler`、`LearningAnalyticsProvider`、`ClassroomResourceProvider` | 供课堂、作业、统计/AI 等下游组读取已发布资源、预习任务与学情数据；`ClassroomResourceProvider` 向第四组课堂模块提供发布校验、匿名签名预览地址与题目快照；提交持久化默认走本地实现，可由 `@Primary` 实现替换 |
| 学情数据契约 | `LearningAnalyticsProvider`、`Group3LearningAnalyticsService`、`/education/group3/contracts/learning-analytics/{bindingId}` | 面向统计/AI 组提供全班任务完成率、逐题作答记录、讨论参与度；仅本班具备发布权限的任课教师可读，解析公布前不返回答案/解析 |

第三组用第一组的身份入口与有效角色判定，通过第二组的课程、教学班和任课契约校验每个绑定。教师需要对教学班有发布权限，批量导出及讨论评分另需对应权限。课程建设中的章节、知识点写入复用第二组的大纲服务，课程负责人操作后，两处课程页面读取同一份数据。

### 2.1 近期新增接口

以下接口均挂在 `/education/group3` 下，沿用 `Group3Security` 的教师绑定与学生绑定校验。

| 能力 | 接口 | 说明 |
| --- | --- | --- |
| 题目资源库发布 | `POST /questions/library/share` | 请求体为 `{bindingId, questionIds}`；按题目当前版本生成共享快照，重复共享会被跳过 |
| 题目资源库撤回 | `POST /questions/library/withdraw` | 请求体为 `{bindingId, shareIds}`；只允许撤回本人课程发布的共享 |
| 题目资源库检索 | `GET /questions/library` | 可选参数 `keyword`、`questionKind`、`difficulty`、`collegeId`；只返回 `PUBLISHED` 记录 |
| 题目资源库学院 | `GET /questions/library/colleges` | 按共享题目的来源课程归集学院，用于筛选下拉 |
| 题目资源库详情 | `GET /questions/library/{shareId}` | 返回共享题目的题干、答案与解析 |
| 题目资源库引入 | `POST /questions/library/import` | 请求体为 `{bindingId, folderId, shareIds}`；在当前课程生成题目副本并写入 `origin_share_id`，同一共享记录在同一课程只引入一次 |
| 题库文件夹 | `POST/PATCH/DELETE /folders`、`/folders/{folderId}` | `kind=QUESTION` 时操作题库文件夹；删除只解除文件夹归属，不删除题目 |
| 题库文件夹归档 | `POST /folders/{folderId}/archive` | 请求体 `{bindingId, kind:"QUESTION", archived}`；仅题库文件夹支持 |
| 题库导入模板 | `GET /questions/template` | 参数 `bindingId`；返回 xlsx 模板，首行为表头，另含「填写说明」工作表 |
| 题库导入行校验 | `POST /questions/import/validate` | 参数 `bindingId`，请求体为单行预览字段；返回规范化后的题目及 `valid`、`errors`，不落库，供预览表格就地修改后重新校验 |
| 资料文件夹发布 | `POST /folders/{folderId}/release`、`/revoke` | 文件夹整体上架或下架，内部按来源独立生效 |
| 文件夹打包下载 | `GET /folders/{folderId}/download` | 以 ZIP 返回文件夹内文件型资料 |
| 批量移动 | `POST /folders/move` | 请求体 `{bindingId, kind, folderId, ids}`；`folderId` 为空表示移到根目录 |
| 章节详情 | `GET /outline/units/{unitId}/detail` | 返回章节信息、该章及子节的知识点、未归档资料与题目 |
| 知识点详情 | `GET /outline/knowledge-points/{pointId}/detail` | 返回知识点信息与关联题目 |
| 整卷发布 | `POST /preview-tasks` | 请求体在原有字段上增加 `questionVersionIds`；多题一次发布为同一份预习任务，学生统一作答、统一提交 |
| 环节设置更新 | `POST /stages/update` | 请求体 `{bindingId, kind, id, title?, instructions?, opensAt?, closesAt?, answerOpensAt?}`；`kind` 取 `DISCUSSION/MATERIAL/QUIZ/PLAN`，用于时间轴环节改名、改文案与调整时间；已撤回的预习任务需先恢复才能修改 |
| 环节归档 | `POST /stages/remove` | 请求体 `{bindingId, kind, id}`，`kind` 取 `DISCUSSION/QUIZ/PLAN/MATERIAL/DRAFT`；仅对课前准备环节做软归档，课程建设资料不在此处理 |
| 已删除环节 | `GET /stages/removed` | 参数 `bindingId`；返回 `kind`、`stageId`、`title`、`subtitle`、`opensAt`、`closesAt`、`removedAt`、`reason`，按删除时间倒序 |
| 恢复环节 | `POST /stages/restore` | 请求体 `{bindingId, kind, id}`，`kind` 取 `DISCUSSION/QUIZ/PLAN/MATERIAL/DRAFT`；按类型还原归属与状态，不改变原开放/截止时间 |
| 删除预习任务 | `DELETE /preview-tasks/{assignmentId}` | 参数 `bindingId`；仅在没有学生提交时永久删除，否则返回 409 并提示改用撤回 |
| 教师预习大纲 | `GET /prepare/outline` | 参数 `bindingId`；返回课程大纲与各小节下的预习阶段，已发布阶段带 `publishId` 和课次 |
| 新建预习环节 | `POST /prepare/stages` | 请求体 `{bindingId, unitId, stageKind, refId?, title?, content?, sortOrder?}`；`stageKind` 取 `QUIZ/RESOURCE/DISCUSSION`，讨论会同时创建草稿话题 |
| 修改预习环节 | `PATCH /prepare/stages/{stageId}` | 请求体 `{bindingId, title?, sortOrder?}`；至少提供一个字段 |
| 删除预习环节 | `DELETE /prepare/stages/{stageId}` | 参数 `bindingId`；已发布阶段先撤回并归档底层对象 |
| 绑定已有任务 | `POST /prepare/tasks/bind` | 请求体 `{bindingId, lessonId, unitId, stageKind, refId, title?, opensAt?, closesAt?}`；创建资料/测验/讨论后直接向学生公布时使用 |
| 按课次发布 | `POST /prepare/lessons/{lessonId}/publish` | 请求体 `{bindingId, stageIds, opensAt, closesAt}`；生成预习任务、资料发布和话题窗口，发布记录是学生端唯一权威 |
| 按课次撤回 | `POST /prepare/lessons/{lessonId}/withdraw` | 请求体 `{bindingId, stageIds}`；`stageIds` 为空时撤回该课次全部已发布阶段 |
| 撤回单个阶段 | `POST /prepare/stages/{stageId}/withdraw` | 请求体 `{bindingId}`；撤回后学生端立即变为未开放 |
| 学生预习大纲 | `GET /student/prestudy/outline` | 参数 `bindingId`；只返回已发布阶段，`state` 为 `NOT_OPEN/OPEN/CLOSED`，不含题目或资料正文 |
| 学生阶段详情 | `GET /student/prestudy/stages/{stageId}` | 参数 `bindingId`；未发布、未开放或已截止返回 423 |
| 讨论列表 | `GET /discussions` | 参数 `bindingId`，可选 `view/keyword/searchType/folderId/sort/scope`；`searchType` 取 `TITLE/AUTHOR/REPLIER` |
| 新建讨论 | `POST /discussions` | 教师创建 `CLASS/COURSE` 草稿；学生创建 `PRIVATE/CLASS/CUSTOM` 已发布话题，`CUSTOM` 需传 `publishUserIds` |
| 删除讨论 | `DELETE /discussions/{topicId}` | 参数 `bindingId`；学生只能删除自己的话题，教师可删除本班公开话题和自己创建的话题 |
| 讨论成员 | `GET /discussions/members` | 参数 `bindingId`；返回本班在班学生，供 `CUSTOM` 选择指定人 |
| 学生笔记 | `GET/PUT /student/note` | 按 `bindingId` 读写本人笔记，请求体 `{bindingId, content}` |
| 公共资源库 | `GET /public/categories`、`GET /public/resources`、`GET /public/resources/{id}`、`POST /public/resources/{id}/import` 等 | 分类、列表、详情、上传、外链、预览页、下载、收藏、我的提交与加入课程资料；`kind` / `categoryKind` 支持 `IDEOLOGY`，用于课程思政素材库 |
| 环节思政读取 | `GET /ideology/stage-points` | 参数 `bindingId`；可选 `stageKind` + `stageId`，省略时返回本班全部环节的融入点，供时间轴批量渲染；教师、学生均可读，按各自绑定校验 |
| 环节思政保存 | `PUT /ideology/stage-points` | 请求体 `{bindingId, stageKind, stageId, points:[{categoryId, note}]}`；教师整体覆盖该环节的融入点，`stageKind` 取 `RESOURCE/QUIZ/DISCUSSION`，保存操作写入操作日志 |
| 课堂完成度 | `GET /analytics/class-completion` | 参数 `bindingId`；返回在班学生数与每个可统计环节的完成学生 ID，前端按堂课求交集统计“全员完成”人数 |
| 课堂投影匿名预览 | `GET /public/previews/{releaseId}/{pageNo}` | 参数 `bindingId`、`resourceVersionId`、`sessionId`、`exp`、`sig`；`@Anonymous` 免登录，校验签名、有效期、发布窗口与页码后返回 `image/png`；错误签名或过期 401、发布撤回/窗口关闭 410、页码越界 404 |

题目创建接口 `POST /questions` 支持可选的 `folderId`，题目名称留空时自动取题干前 30 字；题库列表返回 `folderId`、`shareId`、`shareStatus`，并附带 `usageCount`（被预习/作业任务引用的数量）、`answerCount`、`correctCount` 与 `accuracy`（客观题正确率），供前端区分根目录、文件夹内与已共享题目并展示统计。

### 2.2 操作审计

第三组 `Group3Controller` 的教师端管理类写接口已标注若依 `@Log(title, businessType)`，由日志切面写入 `sys_oper_log`，记录操作人、时间、模块标题、业务类型与执行结果；管理员可在「系统监控 → 操作日志」按操作人、时间与模块筛选查看。覆盖范围包括：课程资料的上传、外链、新版本、转码重试、导入、发布、撤回、编辑、归档与讲解信息；题库的分享/撤回、导入、题目新建/版本与状态更新、组卷；备课方案、时间轴环节的更新/归档/恢复、预习任务发布与删除；课程章节与知识点；讨论、讨论操作与讨论文件夹；资料文件夹的新建/修改/删除/归档/上下架/批量移动；公共资源库的上传、外链与加入课程；环节思政融入点的保存。查询接口，以及学生观看、笔记、预习提交、导入预览、导入行校验、讨论回复和公共资源收藏不记录日志。

## 3. 关键数据约定

- 资料归属：`edu_resource.origin` 区分 `STUDIO`（课程建设）与 `PREPARE`（课前准备）。
- 发布来源：`edu_resource_class_release.release_source` 按来源独立生效，课程建设与课前准备的发布、撤回互不影响。
- 课前准备环节的删除是软归档：`QUIZ` 置 `edu_assignment.status=ARCHIVED`（撤回预习任务）；`PLAN` 置 `edu_lesson_plan.status=ARCHIVED`；`DISCUSSION` 置 `edu_discussion_topic.status=ARCHIVED`，`deleted_at` 保持 NULL 以保留回复与评分；`MATERIAL` 结束课前准备发布（`end_kind=REVOKED`、`end_reason='课前准备删除资料环节'`）；`DRAFT` 置 `edu_resource.status=ARCHIVED`。
- 恢复 `POST /stages/restore` 按类型还原：`QUIZ→PUBLISHED`、`PLAN→READY`、`DISCUSSION→PUBLISHED`、`MATERIAL` 清空对应发布记录的 `ended_*` 字段（该资料须没有其他有效发布）、`DRAFT→ACTIVE`。恢复测验、资料、讨论时会同时把对应 `edu_preview_stage` 恢复为 `READY`，并恢复最近一次 `edu_preview_stage_publish`；学生端仍按原开放/截止时间判定可见性。
- 已删除列表：`GET /stages/removed` 汇总上述归档记录；`QUIZ` 无删除时间，`removedAt` 为空，`DISCUSSION` 取 `updated_at`，`MATERIAL` 取最近一次结束发布的 `ended_at`，`PLAN/DRAFT` 取记录时间。
- 预习任务永久删除：`DELETE /preview-tasks/{assignmentId}` 直接删除 `edu_assignment` 及其题目、目标记录，仅允许在没有学生提交时执行；已有提交请改用 `POST /stages/remove`（`kind=QUIZ`）撤回，撤回可恢复。
- 预习阶段：`edu_preview_stage` 按 `(binding_id, unit_id, sort_order)` 组织，`stage_kind` 为 `RESOURCE/QUIZ/DISCUSSION`，`ref_id` 分别指向资料版本、题目版本或讨论话题；`edu_preview_stage_publish` 以 `state='ACTIVE'` 和生成列 `active_stage_id` 保证同一阶段只有一个有效发布。学生大纲只读取有有效发布的阶段，详情接口在未发布或不在窗口内返回 423。
- 时间轴同步：`POST /stages/update` 修改标题或开放/截止时间后，会同步已发布阶段的 `title` 与 `opens_at/closes_at`；学生端与教师时间轴保持一致。
- 历史内容：升级前已发布的旧测验、资料、讨论不会自动生成预习阶段。升级后需在教师端「预习大纲」中重新发布；未重新发布的内容不会出现在新的学生预习大纲中。
- 章节归属：`edu_resource.unit_id` 关联 `edu_course_unit(id, course_space_id)`，上传时传入的 `unitId` 会落库。
- 章节与知识点正文：`edu_course_unit.content_text`、`edu_knowledge_point.content_text` 由第二组大纲服务统一保存，单条上限 4000 字；教师端详情接口按章节聚合子节、知识点、未归档资料、题目与学习进度。
- 题目资源库：`edu_question_share` 以题目版本（`question_version_id`）为单位保存共享快照，`status` 为 `PUBLISHED/WITHDRAWN`，同一版本最多一条共享记录；引入时在当前课程生成题目副本，`edu_question.origin_share_id` 指向来源共享记录，不复制原课程的知识点关联。
- 题库文件夹：`edu_question_folder.archived_at` 标记归档，NULL 表示未归档；归档文件夹及其题目不进入根目录的常规展示。
- 题库统计：`GET /questions` 的 `usageCount` 为引用该题的预习/作业任务数；`answerCount`、`correctCount` 只统计当前课程空间内最新有效提交的客观题（单选、多选、判断）作答，`accuracy` 为答对占比四舍五入的百分数，无人作答或仅简答题作答时为 NULL；简答题不参与正确率。
- 学生笔记：`edu_student_note` 按 `(binding_id, user_id)` 唯一，读写均取当前登录用户，只能访问本人笔记。
- 公共资源库：`edu_public_resource_category/resource/version/page/favorite` 五张表独立于课程资源；加入课程时复制为当前课程的 `edu_resource`、版本、预览页与班级发布记录，之后与原公共资源互不影响。
- 课程思政素材库：公共资源分类 `kind='IDEOLOGY'` 预置 6 个主题与 8 条种子素材；教学资源库列表与收藏/我的上传固定排除 `IDEOLOGY`，思政素材通过 `categoryKind=IDEOLOGY` 单独读取，允许教师直接上传、暂不审核。
- 环节思政融入点：`edu_stage_ideology` 按 `(binding_id, stage_kind, stage_id, category_id)` 唯一，`category_id` 引用 `kind='IDEOLOGY'` 的分类作为思政元素，`note` 为融入说明；教师保存为整体覆盖，学生只读。`stage_id` 统一指向 `edu_preview_stage.id`，不再使用资源 ID、作业 ID 或话题 ID。
- 课堂全员完成：`GET /analytics/class-completion` 只返回可统计环节（开启任务点的已发布资料、已发布必做预习任务、计分讨论）及完成学生 ID；前端按时间轴日期分组后对学生集合取交集，未开放环节不计入分母。
- 课堂投影签名：`ClassroomResourceProvider.anonymousPreviewUrl` 生成 `/education/group3/public/previews/{releaseId}/{pageNo}` 相对地址，签名原文为 `releaseId|resourceVersionId|bindingId|sessionId|pageNo|exp`，`sig` 为 HMAC-SHA256 小写十六进制；`exp` 为 epoch 秒，默认有效期 120 秒。暂停（PAUSED）期间继续可投影，课堂结束（ENDED）后由第四组停止下发新链接，旧链接最迟在有效期结束失效。密钥取 `education.preview.sign-secret`，留空回退 `ruoyi.token.secret`。
- 题目快照：公开版含 `questionId`、`questionVersionId`、`questionKind`、`stem`、`options`、`maxScore`；教师版在此基础上增加 `answer`、`explanation`。判分按选项值而非下标，兼容服务端选项顺序变化。
- 时间：Java 侧 `Group3Time` 以 UTC 墙钟写入，SQL 侧以 `UTC_TIMESTAMP(3)` 判断开放窗口；JDBC 连接按 `运行说明.md` 的示例配置。
- 文件存储：`${ruoyi.profile}/education`，支持的文件类型见 `Group3FileStorageService`；转换在独立异步线程池执行，状态为 PENDING/READY/FAILED。
- 学习进度：看板只统计视频任务点、预习提交和开启评分的讨论话题；未开放任务不计完成率。作答回看严格按 `answer_opens_at` 过滤，简答题只展示参考答案，不自动判分。
- 学情数据契约口径：
  - `courseProgress`：完成率分母为「有效在班学生数 × 任务点数」，任务点包括开启任务化的已发布视频、`PREVIEW` 已发布预习任务和开启评分的讨论话题；每个任务点的完成人数不超过在班人数。草稿资料、草稿任务与不评分话题不计入。
  - `submissionRecords`：每人每题一条最新有效提交（`superseded_at IS NULL`），最多 500 条，`total` 为真实总数、`truncated` 标记是否被截断。`answerVisible=false` 时只有提交事实，不含 `correctAnswer / studentAnswer / explanation / correct`；简答题不判分。
  - `discussionParticipation`：仅统计未删除话题下的 `NORMAL` 帖；匿名帖计入参与次数但不返回正文或作者名。`records` 按学生汇总，`topicBreakdown` 为话题×学生明细。
  - 学生属于第二组课程数据，分母来自 `EduCourseAccessService.activeMembers`，第三组不直接读课程私有表。

## 4. 验证状态

已用独立 MySQL 8.0、Redis 环境验证单脚本空库初始化、增量脚本重跑、三端登录和课程详情。浏览器检查了课程建设、课前准备、学生资料、课前学习和讨论标签。联调覆盖课程大纲同步、资料上传和预览、资料 ZIP 和题库 Excel 导入导出、备课、预习提交、讨论回复、学习进度及跨班访问拦截。

本轮通过真实接口补充验证了题目资源库的发布、重复发布跳过、引入、重复引入跳过、撤回与按学院筛选，题库批量发布，章节与知识点详情及正文保存回读，以及学生笔记读写。整卷发布沿用既有预习任务接口，通过 `questionVersionIds` 一次提交多题。

课程思政相关接口已用教师、学生账号验证：教师可保存并读回资料、习题、讨论三类环节的融入点，学生只能读取本班数据，保存请求返回 403，非法环节返回 404；教学资源库列表不再出现思政素材，思政分类下可正常浏览与上传。课堂完成度接口已验证教师可读、学生返回 403，并核对 3 名在班学生、3 个习题环节下的全员完成人数。

课堂资源契约已用真实发布数据验证：有效签名返回 `200 image/png`，错误签名返回 401，发布窗口已关闭返回 410；题目快照查询字段与 `edu_question_version` 表一致，单元测试覆盖签名篡改、过期、五种发布校验原因与教师版字段裁剪。

本轮补充的预习阶段同步与恢复逻辑已纳入单元测试：`Group3DiscussionServiceTest` 覆盖测验环节改名和调整时间后同步 `edu_preview_stage` 与 `edu_preview_stage_publish`，`Group3PrestudyStageServiceTest` 覆盖空更新拒绝、截止时间校验以及恢复时激活最近发布并撤回冲突发布。`mvn -f backend/pom.xml test` 全量后端测试通过，前端 `npm run build:prod` 通过。本轮未重新连接 MySQL 执行全量安装脚本，`install-fresh.sql` 仅做表数量、重复定义和关键索引的静态检查。
