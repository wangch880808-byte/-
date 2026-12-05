<template>
  <div class="group3-prepare">
    <Group3ContextBar
      v-if="!contextBindingId"
      :list="list"
      :binding-id="bindingId"
      :loading="loading"
      :error="error"
      @select="select"
      @refresh="refresh"
    />

    <el-alert v-if="errorText" :title="errorText" type="warning" show-icon :closable="false" class="mb8" />

    <el-empty
      v-if="!bindingId && !loading"
      description="暂无获授权的课程，请联系教务管理员确认教学班任课关系"
    />

    <div v-else v-loading="pageLoading || loading">
      <div class="prepare-head">
        <div>
          <h2 class="prepare-title">课前准备</h2>
        </div>
        <div class="prepare-actions">
          <el-button @click="openHistory">选择课次</el-button>
          <el-button @click="openPrestudyOutline">预习大纲</el-button>
          <el-button @click="openPlanPackages">备课包</el-button>
          <el-button @click="openCreate('plan')">保存备课方案</el-button>
          <el-button @click="openMaterialCreate">发布资料阅读</el-button>
          <el-button @click="openDiscussionCreate">发布讨论</el-button>
          <el-button type="primary" @click="openCreate('quiz')">发布预习任务</el-button>
        </div>
      </div>

      <TeacherPrestudyOutline
        ref="prestudyOutlineRef"
        :binding-id="bindingId"
        :lessons="overview.lessons || []"
        :question-versions="overview.questionVersions || []"
        :material-versions="overview.materialVersions || []"
      />

      <el-row :gutter="12" class="stat-row">
        <el-col v-for="item in statCards" :key="item.label" :xs="12" :sm="6" :md="4">
          <el-card shadow="never" class="stat-card" :class="{ warn: item.warn }">
            <div class="stat-label">{{ item.label }}</div>
            <div class="stat-value">{{ item.value }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24" :md="24">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel-head">
                <span class="panel-title">课次环节</span>
                <el-tag
                  v-if="lessonDisplayLabel"
                  size="small"
                  :type="isHistoryLesson ? 'info' : 'success'"
                  effect="plain"
                >
                  {{ lessonDisplayLabel }} · {{ isHistoryLesson ? '历史课次' : '本堂课' }}
                </el-tag>
                <div class="panel-tools">
                  <span class="edu-hint">按课次查看环节</span>
                  <el-select v-model="filter" style="width: 160px">
                    <el-option
                      v-for="item in filterOptions"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </el-select>
                  <el-radio-group v-model="viewMode">
                    <el-radio-button value="timeline">卡片</el-radio-button>
                    <el-radio-button value="list">列表</el-radio-button>
                  </el-radio-group>
                  <el-button @click="openRemovedStages">已删除</el-button>
                </div>
              </div>
            </template>

            <template v-if="viewMode === 'timeline'">
              <div v-if="nodeGroups.length" class="timeline">
                <div v-for="group in nodeGroups" :key="group.key" class="day-group">
                  <div class="day-head">
                    <span class="day-dot"></span>
                    <strong>{{ group.label }}</strong>
                    <span class="day-count">{{ groupCountText(group) }}</span>
                    <template v-if="group.key !== 'unscheduled'">
                      <el-tooltip
                        v-if="group.progress"
                        :content="`当前课次 ${group.progress.stageCount} 个任务点；${group.progress.completedAll} / ${group.progress.studentCount} 名学生已完成全部任务点`"
                        placement="top"
                      >
                        <span class="day-progress">
                          <el-progress
                            :percentage="group.progress.percent"
                            :stroke-width="6"
                            :show-text="false"
                            class="day-progress-bar"
                          />
                          <span class="day-progress-text">
                            全员完成 {{ group.progress.completedAll }}/{{ group.progress.studentCount }}
                          </span>
                        </span>
                      </el-tooltip>
                      <span v-else class="day-progress-text muted">全员完成 —</span>
                    </template>
                    <el-tag v-if="isTodayGroup(group.key)" size="small" type="success">现在</el-tag>
                  </div>

                  <div v-for="node in group.nodes" :key="node.key" class="tl-item">
                    <div class="tl-time">
                      <strong>{{ formatDateTime(node.time) }}</strong>
                      <span>{{ node.closesAt ? '至 ' + formatDateTime(node.closesAt) : '开放' }}</span>
                    </div>
                    <div class="tl-dot" :class="'tone-' + kindOf(node).tone"></div>
                    <div
                      class="tl-card"
                      :class="['tone-' + kindOf(node).tone, { active: node.key === selectedKey }]"
                      role="button"
                      tabindex="0"
                      @click="selectNode(node)"
                      @keyup.enter="selectNode(node)"
                    >
                      <div class="tl-main">
                      <div class="tl-card-head">
                        <el-tag size="small" effect="plain">
                          {{ kindOf(node).icon }} {{ kindOf(node).label }}
                        </el-tag>
                        <span class="tl-seq" :class="{ muted: !node.seq }">
                          {{ node.seq ? `第 ${node.seq} / ${node.total} 环节` : '不计入序号' }}
                        </span>
                        <el-tag size="small" :type="stateTagType(node.state)">{{ stateLabel(node.state) }}</el-tag>
                        <el-tag v-if="node.private" size="small" type="info">仅自己可见</el-tag>
                        <el-tag v-for="tag in node.tags.slice(0, 2)" :key="tag" size="small" type="info" effect="plain">
                          {{ tag }}
                        </el-tag>
                        <span v-if="node.tags.length > 2" class="tl-more">+{{ node.tags.length - 2 }}</span>
                      </div>
                      <div class="tl-title">{{ node.title }}</div>
                      <div class="tl-subtitle" :title="node.subtitle || ''">{{ node.subtitle || '' }}</div>
                      </div>
                      <div class="tl-side">
                      <div class="tl-ideology">
                        <template v-if="ideologyOfNode(node).length">
                          <span class="tl-ideology-label">思政</span>
                          <el-tag
                            v-for="point in ideologyOfNode(node).slice(0, 2)"
                            :key="point.categoryId"
                            size="small"
                            type="warning"
                            effect="plain"
                            :title="point.note || point.categoryName"
                          >
                            {{ point.categoryName }}
                          </el-tag>
                          <span v-if="ideologyOfNode(node).length > 2" class="tl-more">+{{ ideologyOfNode(node).length - 2 }}</span>
                        </template>
                      </div>
                      <div class="tl-actions" @click.stop>
                        <el-button
                          v-if="canPreview(node)"
                          link
                          type="primary"
                          @click="openNodePreview(node)"
                        >
                          预览
                        </el-button>
                        <el-button
                          v-if="showVersions(node)"
                          link
                          type="primary"
                          @click="openVersions(node)"
                        >
                          版本
                        </el-button>
                        <el-button
                          v-if="canPublishDraft(node)"
                          link
                          type="primary"
                          @click="openPublish(node)"
                        >
                          设置开放并发布
                        </el-button>
                        <el-button
                          v-if="canReupload(node)"
                          link
                          type="primary"
                          @click="openReupload(node)"
                        >
                          重新上传
                        </el-button>
                        <el-button
                          link
                          type="danger"
                          @click="handleRemove(node)"
                        >
                          删除环节
                        </el-button>
                        <el-button link type="primary" @click="selectNode(node)">查看详情</el-button>
                      </div>
                      <div class="tl-remaining" :class="{ urgent: node.closesAt && isUrgentClose(node.closesAt) }">
                        {{ node.closesAt ? remainingText(node.closesAt) : '' }}
                      </div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <el-empty
                v-else
                description="当前筛选下没有环节"
              >
                <p class="edu-hint">调整筛选条件，或用右上角「发布预习任务」把资料与习题发布到该课次</p>
              </el-empty>
            </template>

            <el-table
              v-else
              :data="visibleNodes"
              border
              size="small"
              class="node-list"
              row-key="key"
              :highlight-current-row="true"
              :current-row-key="selectedKey"
              @row-click="selectNode"
            >
              <el-table-column label="标题 / 类型" min-width="200">
                <template #default="{ row }">
                  <div class="list-title-cell">
                    <el-tag size="small" effect="plain">
                      {{ kindOf(row).icon }} {{ kindOf(row).label }}
                    </el-tag>
                    <span class="list-title">{{ row.title }}</span>
                    <el-tag v-if="row.private" size="small" type="info">仅自己可见</el-tag>
                  </div>
                  <div v-if="row.subtitle" class="list-subtitle">{{ row.subtitle }}</div>
                </template>
              </el-table-column>
              <el-table-column label="所属天" width="140">
                <template #default="{ row }">
                  {{ row.time && dayKeyOf(row.time) ? dayLabelOf(row.time, serverNow) : '待编排' }}
                </template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag size="small" :type="stateTagType(row.state)">{{ stateLabel(row.state) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="开放时间" width="110">
                <template #default="{ row }">{{ row.opensAt ? formatTime(row.opensAt) : '未设置' }}</template>
              </el-table-column>
              <el-table-column label="截止时间" width="110">
                <template #default="{ row }">{{ row.closesAt ? formatTime(row.closesAt) : '不限' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="260" fixed="right">
                <template #default="{ row }">
                  <el-button
                    v-if="canPreview(row)"
                    link
                    type="primary"
                    @click.stop="openNodePreview(row)"
                  >
                    预览
                  </el-button>
                  <el-button
                    v-if="showVersions(row)"
                    link
                    type="primary"
                    @click.stop="openVersions(row)"
                  >
                    版本
                  </el-button>
                  <el-button
                    v-if="canPublishDraft(row)"
                    link
                    type="primary"
                    @click.stop="openPublish(row)"
                  >
                    发布
                  </el-button>
                  <el-button
                    v-if="canReupload(row)"
                    link
                    type="primary"
                    @click.stop="openReupload(row)"
                  >
                    重新上传
                  </el-button>
                  <el-button
                    v-if="canRevoke(row)"
                    link
                    type="danger"
                    @click.stop="revokeNode(row)"
                  >
                    撤回
                  </el-button>
                  <el-button
                    link
                    type="danger"
                    @click.stop="handleRemove(row)"
                  >
                    删除
                  </el-button>
                  <el-button link type="primary" @click.stop="selectNode(row)">查看详情</el-button>
                </template>
              </el-table-column>
              <template #empty>
                <span>当前筛选下没有环节，调整筛选条件或发布预习任务</span>
              </template>
            </el-table>
          </el-card>
        </el-col>

      </el-row>
    </div>

    <el-dialog
      v-model="detailVisible"
      width="min(1040px, 94vw)"
      top="5vh"
      append-to-body
      class="stage-detail-dialog"
    >
      <el-card shadow="never" class="panel detail-card">
            <template #header>
              <div class="panel-head">
                <span class="panel-title">环节详情</span>
                <template v-if="selectedNode">
                  <el-tag size="small">{{ kindOf(selectedNode).label }}</el-tag>
                  <el-tag size="small" :type="stateTagType(selectedNode.state)">
                    {{ stateLabel(selectedNode.state) }}
                  </el-tag>
                </template>
              </div>
            </template>
            <div class="stage-track">
              <div class="stage-track-label">
                <strong>{{ stageTrackTitle }}</strong>
                <span>{{ stageTrackHint }}</span>
              </div>
              <div v-for="group in displayStageGroups" :key="group.key" class="stage-group">
                <div class="stage-group-label">
                  <strong>{{ group.label }}</strong>
                  <span>本堂课 {{ group.nodes.length }} 个环节 · 独立编号 1–{{ group.nodes.length }}</span>
                </div>
                <div class="stage-track-steps">
                  <button
                    v-for="node in group.nodes"
                    :key="node.key"
                    type="button"
                    class="stage-step"
                    :class="['tone-' + kindOf(node).tone, { active: node.key === selectedKey }]"
                    :title="`第 ${node.seq} 环节 · ${node.title}`"
                    @click="selectNode(node)"
                  >
                    <span class="stage-step-no">{{ node.seq }}</span>
                    <span class="stage-step-text">
                      <strong>{{ node.title }}</strong>
                      <small>{{ stepHint(node) }}</small>
                    </span>
                  </button>
                </div>
              </div>
              <el-empty v-if="!displayStageGroups.length" description="还没有已编号的环节" :image-size="60" />
            </div>

            <el-divider />

            <template v-if="!selectedNode">
              <el-empty description="选择一个环节">
                <p class="edu-hint">点击时间轴上的卡片，查看内容、发布范围、完成情况和可执行操作</p>
              </el-empty>
            </template>

            <template v-else>
              <div class="detail-title">{{ selectedNode.title }}</div>
              <div v-if="selectedNode.subtitle" class="edu-hint">{{ selectedNode.subtitle }}</div>
              <el-alert
                v-if="failureMessage"
                :title="`处理结果：${failureMessage}`"
                type="error"
                show-icon
                :closable="false"
                class="mb8"
              >
                <template #default>
                  此版本不会对学生开放。可上传新版本替换，或检查文件后重新上传。
                </template>
              </el-alert>
              <el-alert
                v-if="privateNotes"
                title="教师私有备注"
                type="warning"
                show-icon
                :closable="false"
                class="mb8"
              >
                <template #default>
                  {{ privateNotes }}<br />
                  该内容只保存在备课包中，不会推送到学生时间轴。
                </template>
              </el-alert>

              <div class="detail-rows">
                <div v-for="row in detailRows" :key="row[0]" class="detail-row">
                  <span>{{ row[0] }}</span>
                  <strong>{{ row[1] }}</strong>
                </div>
              </div>

              <div v-if="selectedNode.tags.length" class="tl-tags">
                <el-tag v-for="tag in selectedNode.tags" :key="tag" size="small" type="info" effect="plain">
                  {{ tag }}
                </el-tag>
              </div>

              <el-divider v-if="ideologyTarget" />

              <div v-if="ideologyTarget" class="detail-section">
                <div class="discussion-section-head">
                  <h4>思政融入点</h4>
                  <el-button link type="primary" @click="openIdeologyEditor">设置思政融入点</el-button>
                </div>
                <div v-loading="ideologyLoading">
                  <div v-if="ideologyPoints.length" class="ideology-chip-list">
                    <el-tag
                      v-for="point in ideologyPoints"
                      :key="point.categoryId"
                      type="warning"
                      effect="plain"
                    >
                      {{ point.categoryName }}{{ point.categoryStatus && point.categoryStatus !== '0' ? '（已停用）' : '' }}
                    </el-tag>
                  </div>
                  <div v-for="point in ideologyPoints" :key="'note-' + point.categoryId" class="ideology-note">
                    <strong>{{ point.categoryName }}：</strong>{{ point.note || '（未填写融入说明）' }}
                  </div>
                  <p v-if="!ideologyLoading && !ideologyPoints.length" class="edu-hint">
                    尚未设置。设置后，学生在资料阅读、预习任务或讨论环节中会看到对应思政元素与融入说明。
                  </p>
                </div>
              </div>

              <el-divider />

              <div v-if="selectedNode.kind === 'QUIZ'" class="detail-section">
                <h4>本环节题目</h4>
                <div v-if="quizQuestionRows.length" class="question-list">
                  <div v-for="(row, index) in quizQuestionRows" :key="row.assignmentItemId || index" class="question-row">
                    <span class="q-no">{{ index + 1 }}</span>
                    <span>{{ row.stem || row.title || '题目' }}</span>
                  </div>
                </div>
                <p v-else class="edu-hint">该任务未返回题目明细，可在「课程建设」题库中查看版本。</p>
              </div>

              <div v-else-if="selectedNode.kind === 'PLAN'" class="detail-section">
                <h4>备课包内容（仅教师可见）</h4>
                <div v-if="planMaterials.length" class="plan-list">
                  <div v-for="item in planMaterials" :key="item.resourceVersionId" class="plan-row">
                    <span>{{ item.title || '未命名材料' }} · V{{ item.versionNo || 1 }}</span>
                    <el-button link type="primary" @click="openPreview(item.resourceVersionId, item.title)">预览</el-button>
                  </div>
                </div>
                <p v-else class="edu-hint">暂无纳入材料</p>
                <div v-if="planTemplates.length" class="plan-list">
                  <div v-for="item in planTemplates" :key="item.templateId" class="plan-row">
                    <span>{{ item.title || '课堂活动' }} · {{ item.durationSeconds || 0 }} 秒</span>
                  </div>
                </div>
              </div>

              <div v-else-if="selectedNode.kind === 'DISCUSSION'" class="detail-section">
                <div class="discussion-section-head">
                  <h4>讨论内容</h4>
                  <div class="discussion-section-tools">
                    <el-button link type="primary" @click="openDiscussionEdit(selectedNode)">修改设置</el-button>
                    <el-button link type="primary" :disabled="discussionActionLoading" @click="toggleDiscussionPin">
                      {{ discussionPinned ? '取消置顶' : '置顶' }}
                    </el-button>
                    <el-button link type="primary" :disabled="discussionActionLoading" @click="toggleDiscussionFeature">
                      {{ discussionFeatured ? '取消精华' : '设为精华' }}
                    </el-button>
                    <el-button
                      v-if="discussionArchived"
                      link
                      type="primary"
                      :disabled="discussionActionLoading"
                      @click="setDiscussionArchive('restore')"
                    >
                      恢复
                    </el-button>
                    <el-button
                      v-else
                      link
                      type="warning"
                      :disabled="discussionActionLoading"
                      @click="setDiscussionArchive('archive')"
                    >
                      归档
                    </el-button>
                  </div>
                </div>
                <p class="discussion-body">{{ discussionContent }}</p>
                <div class="discussion-setting-line">
                  <el-tag size="small" effect="plain">{{ discussionMeta.category || '未分类' }}</el-tag>
                  <el-tag v-if="discussionMeta.folderName" size="small" type="info" effect="plain">
                    {{ discussionMeta.folderName }}
                  </el-tag>
                  <span class="edu-hint">
                    匿名 {{ discussionMeta.allowAnonymous ? '允许' : '不允许' }} ·
                    回复 {{ discussionMeta.allowReply ? '允许' : '不允许' }} ·
                    学生发话题 {{ discussionMeta.allowStudentTopic ? '允许' : '不允许' }} ·
                    评分 {{ discussionMeta.scoreEnabled ? `满分 ${Number(discussionMeta.scoreMax || 0)}` : '未开启' }}
                  </span>
                </div>

                <el-divider />

                <div v-loading="discussionLoading" class="discussion-posts">
                  <el-alert
                    v-if="discussionError"
                    :title="discussionError"
                    type="error"
                    show-icon
                    :closable="false"
                    class="mb8"
                  >
                    <el-button size="small" @click="loadDiscussionDetail(selectedNode.id)">重试</el-button>
                  </el-alert>

                  <div class="discussion-composer">
                    <el-input
                      v-model="teacherPostContent"
                      type="textarea"
                      :rows="3"
                      maxlength="2000"
                      show-word-limit
                      placeholder="以教师身份参与讨论"
                    />
                    <div class="discussion-composer-actions">
                      <span class="edu-hint">教师回复默认实名发布</span>
                      <el-button
                        size="small"
                        type="primary"
                        :loading="discussionPostSubmitting"
                        @click="submitTeacherPost"
                      >
                        发布帖子
                      </el-button>
                    </div>
                  </div>

                  <p v-if="!discussionPosts.length && !discussionLoading" class="edu-hint">
                    还没有学生帖子。学生发帖后会出现在这里。
                  </p>

                  <div v-for="post in discussionPosts" :key="post.postId" class="discussion-post">
                    <div class="discussion-post-head">
                      <strong>{{ postAuthor(post) }}</strong>
                      <span class="edu-hint">{{ formatTime(post.createdAt) }}</span>
                      <el-tag v-if="post.myScore !== null && post.myScore !== undefined" size="small" type="success">
                        得分 {{ post.myScore }}
                      </el-tag>
                      <el-tag v-if="post.status && post.status !== 'ACTIVE'" size="small" type="info">
                        {{ post.status }}
                      </el-tag>
                    </div>
                    <p class="discussion-post-body">{{ post.content }}</p>
                    <div v-if="post.attachmentUrl" class="discussion-attachment">
                      <el-link type="primary" :href="post.attachmentUrl" target="_blank" rel="noopener noreferrer">
                        {{ post.attachmentName || '附件' }}
                      </el-link>
                    </div>
                    <div class="discussion-post-actions">
                      <span class="edu-hint">{{ Number(post.likeCount || 0) }} 赞</span>
                      <el-button link type="primary" @click="startDiscussionReply(post)">回复</el-button>
                      <template v-if="discussionMeta.scoreEnabled && current?.canGrade">
                        <el-input-number
                          :model-value="scoreOf(post)"
                          :min="0"
                          :max="discussionScoreMax"
                          size="small"
                          controls-position="right"
                          style="width: 96px"
                          @update:model-value="value => (scoreDrafts[post.postId] = value)"
                        />
                        <el-button link type="primary" @click="submitPostScore(post)">确认评分</el-button>
                      </template>
                      <span v-else-if="discussionMeta.scoreEnabled && post.myScore != null" class="edu-hint">
                        评分 {{ post.myScore }}
                      </span>
                      <el-button link type="danger" @click="removeDiscussionPost(post)">删除帖子</el-button>
                    </div>

                    <div v-if="post.replies && post.replies.length" class="discussion-replies">
                      <div v-for="reply in post.replies" :key="reply.postId" class="discussion-reply">
                        <div class="discussion-post-head">
                          <strong>{{ postAuthor(reply) }}</strong>
                          <span class="edu-hint">{{ formatTime(reply.createdAt) }}</span>
                          <el-button link type="danger" @click="removeDiscussionPost(reply)">删除</el-button>
                        </div>
                        <p class="discussion-post-body">{{ reply.content }}</p>
                      </div>
                    </div>

                    <div v-if="replyTargetId === post.postId" class="discussion-reply-box">
                      <el-input
                        v-model="teacherReplyContent"
                        type="textarea"
                        :rows="2"
                        maxlength="1000"
                        show-word-limit
                        :placeholder="`回复 ${postAuthor(post)}`"
                      />
                      <div class="discussion-composer-actions">
                        <el-button size="small" @click="cancelDiscussionReply">取消</el-button>
                        <el-button
                          size="small"
                          type="primary"
                          :loading="discussionPostSubmitting"
                          @click="submitTeacherReply(post)"
                        >
                          回复
                        </el-button>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <div class="detail-actions">
                <template v-if="selectedNode.kind === 'QUIZ'">
                  <el-button type="primary" @click="openCreate('quiz')">继续发布预习</el-button>
                  <template v-if="selectedNode.state !== 'ARCHIVED'">
                    <el-button @click="openQuizEdit(selectedNode)">修改设置</el-button>
                    <el-button type="warning" plain @click="handleRemove(selectedNode)">撤回发布</el-button>
                  </template>
                  <el-button
                    v-if="!Number(selectedNode.meta?.submissionCount || 0)"
                    type="danger"
                    plain
                    @click="deleteQuizTask(selectedNode)"
                  >
                    删除任务
                  </el-button>
                </template>
                <template v-else-if="selectedNode.kind === 'PLAN'">
                  <el-button type="primary" @click="openCreate('plan')">新建备课包</el-button>
                </template>
                <template v-else-if="selectedNode.kind === 'DISCUSSION'">
                  <el-button type="primary" @click="openDiscussionEdit(selectedNode)">修改设置</el-button>
                  <el-button @click="loadDiscussionDetail(selectedNode.id)">刷新帖子</el-button>
                  <el-button type="danger" plain @click="handleRemove(selectedNode)">删除环节</el-button>
                </template>
                <template v-else>
                  <el-button
                    v-if="canPublishDraft(selectedNode)"
                    type="primary"
                    @click="openPublish(selectedNode)"
                  >
                    设置开放并发布
                  </el-button>
                  <el-button
                    v-if="canReupload(selectedNode)"
                    type="primary"
                    @click="openReupload(selectedNode)"
                  >
                    重新上传
                  </el-button>
                  <el-button
                    v-if="selectedNode.state !== 'FAILED'"
                    :type="canPublishDraft(selectedNode) ? 'default' : 'primary'"
                    @click="openNodePreview(selectedNode)"
                  >
                    预览资料
                  </el-button>
                  <el-button @click="openVersions(selectedNode)">版本记录</el-button>
                  <el-button
                    v-if="selectedNode.state !== 'FAILED'"
                    @click="downloadNode(selectedNode)"
                  >
                    下载原文件
                  </el-button>
                  <el-button
                    v-if="canRevoke(selectedNode)"
                    type="danger"
                    @click="revokeNode(selectedNode)"
                  >
                    撤回发布
                  </el-button>
                  <el-button
                    type="danger"
                    plain
                    @click="handleRemove(selectedNode)"
                  >
                    删除环节
                  </el-button>
                  <el-button @click="openCreate('quiz')">继续编排预习</el-button>
                </template>
              </div>

              <p class="edu-hint">
                发布范围由页面顶部「课程 / 教学班」决定；开放、截止与解析公布均以服务端时间为准。
              </p>
            </template>
      </el-card>
    </el-dialog>

    <el-dialog
      v-model="ideologyEditorVisible"
      title="设置思政融入点"
      width="min(680px, 94vw)"
      top="8vh"
      append-to-body
      class="stage-detail-dialog"
    >
      <p class="edu-hint">
        选择本环节要融入的思政元素，并说明融入方式与教学意图；学生会在对应环节详情中看到这些内容。
      </p>
      <div v-if="ideologyEditorVisible" class="ideology-editor">
        <div v-for="cat in ideologyEditorCategories" :key="cat.id" class="ideology-editor-row">
          <el-checkbox v-model="ideologyDraft[cat.id].checked" :disabled="cat.disabled">
            {{ cat.name }}
            <el-tag v-if="cat.disabled" size="small" type="info" effect="plain">已停用，保存后移除</el-tag>
          </el-checkbox>
          <el-input
            v-model="ideologyDraft[cat.id].note"
            :disabled="cat.disabled || !ideologyDraft[cat.id].checked"
            maxlength="500"
            show-word-limit
            placeholder="融入说明，例如：结合案例讨论科学家精神"
          />
        </div>
      </div>
      <el-empty v-if="ideologyEditorVisible && !ideologyCategories.length" description="暂无可用的思政元素" />
      <template #footer>
        <el-button @click="ideologyEditorVisible = false">取消</el-button>
        <el-button type="primary" :loading="ideologySaving" @click="saveIdeologyPoints">保存</el-button>
      </template>
    </el-dialog>

    <!-- 已删除环节 -->
    <el-dialog
      v-model="removedVisible"
      title="已删除环节"
      width="min(880px, 94vw)"
      top="8vh"
      append-to-body
      class="stage-detail-dialog"
    >
      <div v-loading="removedLoading">
        <p class="edu-hint removed-hint">
          已删除或撤回的环节不会重新出现在时间轴上，学生端同样不可见。
        </p>
        <el-table :data="removedRows" border size="small" empty-text="暂无已删除环节">
          <el-table-column label="类型 / 标题" min-width="220">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ removedKindLabel(row.kind) }}</el-tag>
              <span class="removed-title">{{ row.title || '未命名环节' }}</span>
              <div v-if="row.subtitle" class="removed-sub">{{ row.subtitle }}</div>
            </template>
          </el-table-column>
          <el-table-column label="原开放时间" width="160">
            <template #default="{ row }">{{ row.opensAt ? formatTime(row.opensAt) : '—' }}</template>
          </el-table-column>
          <el-table-column label="删除时间" width="160">
            <template #default="{ row }">{{ row.removedAt ? formatTime(row.removedAt) : '—' }}</template>
          </el-table-column>
          <el-table-column label="原因" min-width="140" prop="reason" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openRemovedDetail(row)">详情</el-button>
              <el-button link type="success" @click="restoreRemovedStage(row)">恢复</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="removedVisible = false">关闭</el-button>
        <el-button type="primary" :loading="removedLoading" @click="loadRemovedStages">刷新</el-button>
      </template>
    </el-dialog>

    <!-- 已删除环节详情 -->
    <el-dialog
      v-model="removedDetailVisible"
      title="已删除环节详情"
      width="min(720px, 94vw)"
      top="8vh"
      append-to-body
      class="stage-detail-dialog"
    >
      <div v-if="removedDetail" v-loading="removedDetailLoading">
        <div class="removed-detail-head">
          <el-tag size="small" effect="plain">{{ removedKindLabel(removedDetail.kind) }}</el-tag>
          <strong>{{ removedDetail.title || '未命名环节' }}</strong>
        </div>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="原开放时间">
            {{ removedDetail.opensAt ? formatTime(removedDetail.opensAt) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="原截止时间">
            {{ removedDetail.closesAt ? formatTime(removedDetail.closesAt) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="删除时间">
            {{ removedDetail.removedAt ? formatTime(removedDetail.removedAt) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="删除原因">{{ removedDetail.reason || '—' }}</el-descriptions-item>
        </el-descriptions>

        <template v-if="removedDetail.kind === 'QUIZ'">
          <p class="removed-detail-label">任务说明</p>
          <p class="removed-detail-text">{{ removedDetail.instructions || '（无）' }}</p>
          <p class="removed-detail-label">题目（{{ removedDetail.itemCount || 0 }} 道）</p>
          <ol v-if="removedDetail.stems && removedDetail.stems.length" class="removed-stems">
            <li v-for="(stem, index) in removedDetail.stems" :key="index">{{ stem }}</li>
          </ol>
          <p v-else class="removed-detail-text">（暂无题目）</p>
        </template>
        <template v-else-if="removedDetail.kind === 'DISCUSSION'">
          <p class="removed-detail-label">话题内容</p>
          <p class="removed-detail-text">{{ removedDetail.content || '（无）' }}</p>
          <p class="removed-detail-label">互动数据</p>
          <p class="removed-detail-text">
            {{ removedDetail.replyCount || 0 }} 条回复 · {{ removedDetail.likeCount || 0 }} 个赞
          </p>
        </template>
        <template v-else-if="removedDetail.kind === 'PLAN'">
          <p class="removed-detail-label">备课信息</p>
          <p class="removed-detail-text">
            关联课次：{{ removedDetail.lessonTitle || '未关联' }} · 版本 V{{ removedDetail.versionNo || 1 }} ·
            材料 {{ removedDetail.materialCount || 0 }} 份
          </p>
          <p class="removed-detail-label">私有备注</p>
          <p class="removed-detail-text">{{ removedDetail.privateNotes || '（无）' }}</p>
        </template>
        <p v-else class="removed-detail-tip">
          资料文件仍保留在课程空间中，恢复后将按原开放时间重新出现在时间轴并恢复学生可见性。
        </p>
      </div>
      <template #footer>
        <el-button @click="removedDetailVisible = false">关闭</el-button>
        <el-button type="success" :loading="restoring" @click="restoreRemovedStage(removedDetail)">
          恢复该环节
        </el-button>
      </template>
    </el-dialog>

    <!-- 备课包 -->
    <el-dialog
      v-model="planPackagesVisible"
      title="备课包"
      width="min(960px, 94vw)"
      top="8vh"
      append-to-body
      class="stage-detail-dialog"
    >
      <p class="edu-hint plan-packages-hint">
        备课包仅教师可见，不进入学生时间轴；学生端只看到资料、练习和讨论。
      </p>
      <el-table :data="activePlans" border size="small" empty-text="暂无备课包">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="plan-detail">
              <p class="removed-detail-label">私有备注</p>
              <p class="removed-detail-text">{{ row.privateNotes || '（无）' }}</p>
              <p class="removed-detail-label">纳入材料（{{ (row.materials || []).length }}）</p>
              <div v-if="row.materials && row.materials.length" class="plan-list">
                <div v-for="item in row.materials" :key="item.resourceVersionId" class="plan-row">
                  <span>{{ item.title || '未命名材料' }} · V{{ item.versionNo || 1 }}</span>
                  <el-button link type="primary" @click="openPreview(item.resourceVersionId, item.title)">
                    预览
                  </el-button>
                </div>
              </div>
              <p v-else class="removed-detail-text">（无）</p>
              <p class="removed-detail-label">课堂活动（{{ (row.templates || []).length }}）</p>
              <div v-if="row.templates && row.templates.length" class="plan-list">
                <div v-for="item in row.templates" :key="item.templateId" class="plan-row">
                  <span>{{ item.title || '课堂活动' }} · {{ item.durationSeconds || 0 }} 秒</span>
                </div>
              </div>
              <p v-else class="removed-detail-text">（无）</p>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="备课包" min-width="180">
          <template #default="{ row }">
            <div class="list-title-cell">
              <strong class="plan-title">{{ row.title || '备课包' }}</strong>
              <el-tag size="small" :type="planStatusTag(row.status)">{{ planStatusLabel(row.status) }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="关联课次" min-width="150">
          <template #default="{ row }">{{ row.lessonTitle || '未关联' }}</template>
        </el-table-column>
        <el-table-column label="版本" width="70">
          <template #default="{ row }">V{{ row.versionNo || 1 }}</template>
        </el-table-column>
        <el-table-column label="材料 / 活动" width="100">
          <template #default="{ row }">
            {{ (row.materials || []).length }} / {{ (row.templates || []).length }}
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="130">
          <template #default="{ row }">{{ row.createdAt ? formatTime(row.createdAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" @click="removePlanPackage(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="planPackagesVisible = false">关闭</el-button>
        <el-button type="primary" @click="createPlanFromPackages">新建备课包</el-button>
      </template>
    </el-dialog>

    <!-- 资料版本记录 -->
    <el-dialog v-model="versionsVisible" title="资料版本记录" width="760px" append-to-body>
      <el-table v-loading="versionsLoading" :data="versionRows" border size="small">
        <el-table-column label="版本" width="90">
          <template #default="{ row }">V{{ row.versionNo }}</template>
        </el-table-column>
        <el-table-column label="处理状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="processTagType(row.processingStatus)">
              {{ processLabel(row.processingStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="预览页" width="100">
          <template #default="{ row }">{{ row.pageCount || 0 }} 页</template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="140">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPreview(row.versionId, `资料预览 · V${row.versionNo}`)">预览</el-button>
            <el-button link type="primary" @click="downloadFile(row.versionId, `V${row.versionNo}`)">下载</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span>暂无版本</span>
        </template>
      </el-table>
    </el-dialog>

    <!-- 资料预览 -->
    <el-dialog
      v-model="previewVisible"
      :title="previewTitle"
      width="900px"
      append-to-body
      destroy-on-close
      @closed="clearPreviewUrls"
    >
      <div v-loading="previewLoading" class="preview-body">
        <el-alert v-if="previewError" :title="previewError" type="error" show-icon :closable="false" />
        <template v-else-if="!previewLoading">
          <div v-if="previewKind === 'link'" class="preview-note">
            该资料为外部链接。
            <a :href="previewLink" target="_blank" rel="noopener noreferrer">打开链接</a>
          </div>
          <div v-else-if="previewKind === 'video'" class="preview-box">
            <video controls autoplay :src="previewImages[0]"></video>
          </div>
          <div v-else-if="previewKind === 'empty'" class="preview-note">
            该资料没有分页预览，可直接下载原文件阅读。
          </div>
          <template v-else>
            <div v-if="previewImages.length" class="preview-box">
              <img :src="previewImages[previewPage]" :alt="`第 ${previewPage + 1} 页`" />
            </div>
            <div v-if="previewImages.length > 1" class="preview-nav">
              <el-button :disabled="previewPage === 0" @click="previewPage -= 1">上一页</el-button>
              <span class="edu-hint">{{ previewPage + 1 }} / {{ previewImages.length }}</span>
              <el-button :disabled="previewPage === previewImages.length - 1" @click="previewPage += 1">下一页</el-button>
            </div>
          </template>
        </template>
      </div>
      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
        <el-button type="primary" @click="downloadPreview">下载原文件</el-button>
      </template>
    </el-dialog>

    <!-- 创建流程：发布预习任务 / 保存备课方案 -->
    <el-dialog
      v-model="createVisible"
      :title="createKind === 'quiz' ? '发布预习任务' : '保存备课方案'"
      width="900px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-steps :active="createStep" finish-status="success" align-center class="create-steps">
        <el-step
          v-for="step in createSteps"
          :key="step.title"
          :title="step.title"
          :description="step.hint"
        />
      </el-steps>

      <div v-show="createStep === 0" class="create-panel">
        <el-form v-if="createKind === 'quiz'" label-width="90px">
          <el-form-item label="环节名称" required>
            <el-input v-model="createForm.title" maxlength="200" placeholder="例如：第 3 章课前预习" />
          </el-form-item>
          <el-form-item label="关联课次">
            <el-select v-model="createForm.lessonId" clearable placeholder="不关联课次" style="width: 100%">
              <el-option
                v-for="item in lessonOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="向学生公布">
            <el-switch v-model="createForm.publishToStudents" />
            <span class="edu-hint" style="margin-left: 8px">公布后学生端课前学习可见并可直接作答</span>
          </el-form-item>
          <el-form-item v-if="createForm.publishToStudents" label="所属小节" required>
            <el-select v-model="createForm.publishUnitId" filterable placeholder="请选择小节" style="width: 100%">
              <el-option v-for="item in sectionOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="导学说明">
            <el-input
              v-model="createForm.instructions"
              type="textarea"
              :rows="3"
              placeholder="告诉学生先看什么、要完成什么、何时截止"
            />
          </el-form-item>
        </el-form>

        <div class="picker-lead">
          <strong>{{ createKind === 'quiz' ? '同步开放的资料' : '选择资料版本' }}</strong>
          <span>{{ materialOptions.length }} 个可用版本</span>
        </div>
        <div class="picker">
          <div class="picker-head">
            <el-input v-model="materialKeyword" placeholder="搜索资料名称或文件类型" clearable style="width: 260px" />
            <div class="picker-tools">
              <span class="edu-hint">已选 {{ createForm.materialVersionIds.length }} 项</span>
              <el-button link type="primary" @click="selectAllMaterials">全选</el-button>
              <el-button link type="primary" @click="createForm.materialVersionIds = []">清空</el-button>
            </div>
          </div>
          <el-checkbox-group v-model="createForm.materialVersionIds" class="picker-list">
            <el-checkbox
              v-for="item in filteredMaterials"
              :key="item.value"
              :value="item.value"
              class="picker-item"
            >
              <span class="picker-item-main">
                <span class="picker-item-title">
                  {{ item.title }}
                  <el-tag size="small" type="info" effect="plain">V{{ item.versionNo || 1 }}</el-tag>
                </span>
                <span class="picker-item-meta">{{ item.meta }}</span>
              </span>
            </el-checkbox>
          </el-checkbox-group>
          <el-empty
            v-if="!filteredMaterials.length"
            description="课程资源库里还没有可复用的资料版本"
            :image-size="60"
          />
        </div>
        <p class="edu-hint">
          {{ createKind === 'quiz'
            ? '勾选的资料按同一开放窗口按班发布；答案与解析在公布时间到达前不会返回给学生。'
            : '这里只列出可复用的资料版本；保存时直接引用版本 ID，不会重新上传文件。' }}
        </p>
      </div>

      <div v-show="createStep === 1" class="create-panel">
        <div class="picker-lead">
          <strong>{{ createKind === 'quiz' ? '从题库导入题目' : '随堂题预设（单选一道）' }}</strong>
          <span>{{ questionOptions.length }} 个可用版本</span>
          <el-button
            v-if="createKind === 'plan' && createForm.quizQuestionVersionId"
            link
            type="primary"
            @click="createForm.quizQuestionVersionId = null"
          >
            清空
          </el-button>
        </div>
        <div class="picker">
          <div class="picker-head">
            <el-input v-model="questionKeyword" placeholder="搜索题目名称、题干或题型" clearable style="width: 260px" />
            <div class="picker-tools">
              <span class="edu-hint">
                {{ createKind === 'quiz'
                  ? `已选 ${createForm.questionVersionIds.length} 项`
                  : (createForm.quizQuestionVersionId ? '已选 1 项' : '不预设') }}
              </span>
              <template v-if="createKind === 'quiz'">
                <el-button link type="primary" @click="selectAllQuestions">全选</el-button>
                <el-button link type="primary" @click="createForm.questionVersionIds = []">清空</el-button>
              </template>
            </div>
          </div>

          <el-checkbox-group
            v-if="createKind === 'quiz'"
            v-model="createForm.questionVersionIds"
            class="picker-list"
          >
            <el-checkbox
              v-for="item in filteredQuestions"
              :key="item.value"
              :value="item.value"
              class="picker-item"
            >
              <span class="picker-item-main">
                <span class="picker-item-title">{{ item.title }}</span>
                <span class="picker-item-meta">{{ item.meta }}</span>
                <span v-if="item.stem" class="picker-item-desc">{{ item.stem }}</span>
              </span>
            </el-checkbox>
          </el-checkbox-group>

          <el-radio-group v-else v-model="createForm.quizQuestionVersionId" class="picker-list">
            <el-radio
              v-for="item in filteredQuestions"
              :key="item.value"
              :value="item.value"
              class="picker-item"
            >
              <span class="picker-item-main">
                <span class="picker-item-title">{{ item.title }}</span>
                <span class="picker-item-meta">{{ item.meta }}</span>
                <span v-if="item.stem" class="picker-item-desc">{{ item.stem }}</span>
              </span>
            </el-radio>
          </el-radio-group>

          <el-empty
            v-if="!filteredQuestions.length"
            description="题库里还没有可用题目版本"
            :image-size="60"
          />
        </div>
        <p class="edu-hint">
          {{ createKind === 'quiz'
            ? '勾选多道题会作为一份整卷发布：学生在一张卷内统一作答、一次提交；未勾选任何题目时为纯资料导学环节。'
            : '随堂题从现有题库直接选用，不会重新录入；不选择则不预设活动。' }}
        </p>
      </div>

      <div v-show="createStep === 2" class="create-panel">
        <el-form v-if="createKind === 'quiz'" label-width="110px">
          <el-form-item label="开放时间" required>
            <el-date-picker v-model="createForm.opensAt" type="datetime" placeholder="请选择开放时间" style="width: 100%" />
          </el-form-item>
          <el-form-item label="截止时间" required>
            <el-date-picker v-model="createForm.closesAt" type="datetime" placeholder="请选择截止时间" style="width: 100%" />
          </el-form-item>
          <el-form-item label="解析公布时间" required>
            <el-date-picker v-model="createForm.answerOpensAt" type="datetime" placeholder="请选择解析公布时间" style="width: 100%" />
          </el-form-item>
          <el-form-item label="提交规则">
            <span class="edu-hint">重复提交由服务端幂等处理</span>
          </el-form-item>
        </el-form>

        <el-form v-else label-width="110px">
          <el-form-item label="关联课次" required>
            <el-select v-model="createForm.lessonId" placeholder="请选择课次" style="width: 100%">
              <el-option
                v-for="item in lessonOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="备课包名称" required>
            <el-input v-model="createForm.title" maxlength="160" placeholder="例如：第 3 章第 1 课时备课包" />
          </el-form-item>
          <el-form-item label="活动名称">
            <el-input v-model="createForm.quizTitle" maxlength="80" />
          </el-form-item>
          <el-form-item label="答题时长（秒）">
            <el-input-number v-model="createForm.durationSeconds" :min="60" :step="30" style="width: 100%" />
          </el-form-item>
          <el-form-item label="教师私有备注">
            <el-input
              v-model="createForm.privateNotes"
              type="textarea"
              :rows="3"
              placeholder="课堂节奏、提问设计、易错点……仅教师可见"
            />
          </el-form-item>
          <el-form-item label="保存为可用方案">
            <el-switch v-model="createForm.markReady" />
          </el-form-item>
        </el-form>
        <p v-if="createKind === 'plan'" class="edu-hint">
          备课包仅教师可见，保存在「备课包」入口中，不进入时间轴，也不会进入学生端。
        </p>
      </div>

      <div v-show="createStep === createSteps.length - 1" class="create-panel">
        <div class="summary-grid">
          <div v-for="row in confirmRows" :key="row[0]">
            <span>{{ row[0] }}</span>
            <strong>{{ row[1] }}</strong>
          </div>
        </div>
        <div v-if="confirmMaterials.length" class="summary-list">
          <span>选用的资料</span>
          <ul>
            <li v-for="item in confirmMaterials" :key="item.value">{{ item.title }}</li>
          </ul>
        </div>
        <div v-if="confirmQuestions.length" class="summary-list">
          <span>选用的题目</span>
          <ul>
            <li v-for="item in confirmQuestions" :key="item.value">{{ item.title }}</li>
          </ul>
        </div>
        <el-alert
          v-if="createKind === 'quiz' && !createForm.questionVersionIds.length && !createForm.materialVersionIds.length"
          title="请至少选择一份资料或一道题目后再发布"
          type="warning"
          show-icon
          :closable="false"
        />
        <el-alert
          v-else-if="createKind === 'quiz' && !createForm.questionVersionIds.length"
          title="未勾选题目，将生成一个纯资料导学环节"
          type="info"
          show-icon
          :closable="false"
        />
        <el-alert
          v-if="createKind === 'plan'"
          title="学生端不会收到私有备注与未公布答案；备课包不出现在时间轴，也不计入学生环节序号"
          type="info"
          show-icon
          :closable="false"
        />
      </div>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button v-if="createStep > 0" @click="prevCreateStep">上一步</el-button>
        <el-button v-if="createStep < createSteps.length - 1" type="primary" @click="nextCreateStep">
          下一步
        </el-button>
        <el-button v-else type="primary" :loading="submitting" @click="submitCreate">
          {{ createKind === 'quiz' ? '确认发布' : '保存备课包' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 修改预习任务设置 -->
    <el-dialog
      v-model="quizEdit.visible"
      title="修改预习任务"
      width="560px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="96px">
        <el-form-item label="任务名称" required>
          <el-input v-model="quizEdit.form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="导学说明">
          <el-input
            v-model="quizEdit.form.instructions"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="开放时间" required>
          <el-date-picker
            v-model="quizEdit.form.opensAt"
            type="datetime"
            placeholder="请选择开放时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="截止时间" required>
          <el-date-picker
            v-model="quizEdit.form.closesAt"
            type="datetime"
            placeholder="请选择截止时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="解析公布">
          <el-date-picker
            v-model="quizEdit.form.answerOpensAt"
            type="datetime"
            placeholder="选填，不早于截止时间"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <p class="edu-hint">题目内容发布后不可修改，如需换题请撤回后重新发布；时间窗修改会立即影响学生端。</p>
      <template #footer>
        <el-button @click="quizEdit.visible = false">取消</el-button>
        <el-button type="primary" :loading="quizEdit.saving" @click="submitQuizEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 设置开放时间并发布（待编排资料） -->
    <el-dialog
      v-model="publishVisible"
      title="设置开放时间并发布"
      width="520px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-form-item label="资料">
          <strong>{{ publishNode ? publishNode.title : '' }}</strong>
        </el-form-item>
        <el-form-item label="关联课次" required>
          <el-select v-model="publishForm.lessonId" placeholder="请选择课次" style="width: 100%">
            <el-option
              v-for="item in lessonOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="所属小节" required>
          <el-select v-model="publishForm.unitId" filterable placeholder="请选择小节" style="width: 100%">
            <el-option
              v-for="item in sectionOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="开放时间" required>
          <el-date-picker v-model="publishForm.opensAt" type="datetime" placeholder="请选择开放时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="截止时间" required>
          <el-date-picker v-model="publishForm.closesAt" type="datetime" placeholder="请选择截止时间" style="width: 100%" />
        </el-form-item>
      </el-form>
      <p class="edu-hint">发布到当前教学班；学生只在开放窗口内看到该版本，撤回后旧访问地址立即失效。</p>
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="submitPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <!-- 创建资料阅读环节 -->
    <el-dialog
      v-model="materialVisible"
      title="添加资料阅读环节"
      width="720px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="100px">
        <el-form-item label="开放时间" required>
          <el-date-picker v-model="materialForm.opensAt" type="datetime" placeholder="请选择开放时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="截止时间" required>
          <el-date-picker v-model="materialForm.closesAt" type="datetime" placeholder="请选择截止时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="向学生公布">
          <el-switch v-model="materialForm.publishToStudents" />
          <span class="edu-hint" style="margin-left: 8px">公布后学生端课前学习可见并可直接阅读</span>
        </el-form-item>
        <template v-if="materialForm.publishToStudents">
          <el-form-item label="关联课次" required>
            <el-select v-model="materialForm.lessonId" placeholder="请选择课次" style="width: 100%">
              <el-option v-for="item in lessonOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="所属小节" required>
            <el-select v-model="materialForm.publishUnitId" filterable placeholder="请选择小节" style="width: 100%">
              <el-option v-for="item in sectionOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item label="资料来源" required>
          <el-radio-group v-model="materialForm.source">
            <el-radio-button value="existing">选择已有资料</el-radio-button>
            <el-radio-button value="upload">上传新资料</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="materialForm.source === 'existing'">
          <el-form-item label="选择资料" required>
            <el-select
              v-model="materialForm.versionId"
              filterable
              placeholder="从本课程已有的资料版本中选择"
              style="width: 100%"
            >
              <el-option
                v-for="item in materialOptions"
                :key="item.value"
                :label="`${item.title} · V${item.versionNo || 1}`"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="环节标题">
            <el-input v-model="materialForm.title" maxlength="200" placeholder="不填写时使用文件名" />
          </el-form-item>
          <el-form-item label="选择文件" required>
            <el-upload
              :auto-upload="false"
              :limit="1"
              :on-change="onMaterialFileChange"
              :on-remove="onMaterialFileRemove"
              :file-list="materialFileList"
            >
              <el-button>选择文件</el-button>
              <template #tip>
                <span class="edu-hint">支持 .pptx / .pdf / 图片 / 视频 / .docx / .txt / .md，上传后自动转码</span>
              </template>
            </el-upload>
          </el-form-item>
        </template>
      </el-form>
      <p class="edu-hint">
        环节按开放时间归入对应上课日期并自动编号；选择已有资料直接复用版本，不会重复上传文件。
      </p>
      <template #footer>
        <el-button @click="materialVisible = false">取消</el-button>
        <el-button type="primary" :loading="materialSubmitting" @click="submitMaterialCreate">
          加入时间轴
        </el-button>
      </template>
    </el-dialog>

    <!-- 发布 / 修改讨论环节 -->
    <el-dialog
      v-model="discussionVisible"
      :title="editingDiscussionId ? '修改讨论环节设置' : '发布讨论'"
      width="720px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="100px">
        <el-form-item label="话题标题" required>
          <el-input v-model="discussionForm.title" maxlength="200" show-word-limit placeholder="例如：这节课的结论是否成立？" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input
            v-model="discussionForm.content"
            type="textarea"
            :rows="4"
            maxlength="2000"
            show-word-limit
            placeholder="补充讨论背景、要求与提示"
          />
        </el-form-item>
        <el-row v-if="!editingDiscussionId" :gutter="12">
          <el-col :xs="24" :sm="12">
            <el-form-item label="分类">
              <el-input v-model="discussionForm.category" maxlength="40" placeholder="例如：课堂讨论" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="知识点">
              <el-select
                v-model="discussionForm.knowledgePoint"
                filterable
                allow-create
                clearable
                placeholder="不关联知识点"
                style="width: 100%"
              >
                <el-option v-for="item in knowledgePointOptions" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item v-if="!editingDiscussionId" label="文件夹">
          <div class="discussion-folder-row">
            <el-select v-model="discussionForm.folderId" clearable placeholder="不放入文件夹" style="flex: 1">
              <el-option
                v-for="item in discussionFolders"
                :key="item.folderId"
                :label="`${item.name}（${Number(item.topicCount || 0)}）`"
                :value="item.folderId"
              />
            </el-select>
            <el-input v-model="newFolderName" maxlength="40" placeholder="新文件夹名称" style="width: 160px" />
            <el-button :loading="folderCreating" @click="submitNewFolder">新建</el-button>
          </div>
        </el-form-item>
        <el-form-item v-if="!editingDiscussionId" label="关联课次">
          <el-select v-model="discussionForm.lessonId" clearable placeholder="不关联课次" style="width: 100%">
            <el-option v-for="item in lessonOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <template v-if="!editingDiscussionId">
          <el-form-item label="向学生公布">
            <el-switch v-model="discussionForm.publishToStudents" />
            <span class="edu-hint" style="margin-left: 8px">公布后学生端课前学习可见并可参与讨论</span>
          </el-form-item>
          <el-form-item v-if="discussionForm.publishToStudents" label="所属小节" required>
            <el-select v-model="discussionForm.publishUnitId" filterable placeholder="请选择小节" style="width: 100%">
              <el-option v-for="item in sectionOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12">
            <el-form-item label="开放时间" required>
              <el-date-picker v-model="discussionForm.opensAt" type="datetime" placeholder="请选择开放时间" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="截止时间">
              <el-date-picker v-model="discussionForm.closesAt" type="datetime" placeholder="不设置则长期开放" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item v-if="!editingDiscussionId" label="发布范围">
          <el-select v-model="discussionForm.publishScope" style="width: 100%">
            <el-option v-for="item in publishScopeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!editingDiscussionId" label="互动设置">
          <div class="discussion-switches">
            <el-checkbox v-model="discussionForm.allowAnonymous">允许匿名</el-checkbox>
            <el-checkbox v-model="discussionForm.allowReply">允许回复</el-checkbox>
            <el-checkbox v-model="discussionForm.allowStudentTopic">允许学生发话题</el-checkbox>
          </div>
        </el-form-item>
        <el-form-item v-if="!editingDiscussionId" label="评分">
          <el-switch v-model="discussionForm.scoreEnabled" />
          <template v-if="discussionForm.scoreEnabled">
            <el-input-number v-model="discussionForm.scoreMax" :min="1" :max="100" size="small" style="margin-left: 8px" />
            <span class="edu-hint" style="margin-left: 8px">满分</span>
          </template>
        </el-form-item>
        <el-form-item v-if="!editingDiscussionId" label="时间轴标记">
          <el-checkbox v-model="discussionForm.pinned">置顶</el-checkbox>
          <el-checkbox v-model="discussionForm.featured">精华</el-checkbox>
        </el-form-item>
      </el-form>
      <p class="edu-hint">
        讨论环节按开放时间进入当天课堂时间轴并参与环节编号；未开放、已截止或归档后学生端只读。
        <template v-if="editingDiscussionId">当前接口仅支持修改标题、正文说明与开放/截止时间。</template>
      </p>
      <template #footer>
        <el-button @click="discussionVisible = false">取消</el-button>
        <el-button type="primary" :loading="discussionFormSubmitting" @click="submitDiscussion">
          {{ editingDiscussionId ? '保存设置' : '确认发布' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="historyVisible" title="选择课次" width="440px" append-to-body>
      <p class="edu-hint">选择一个课次，确定后下方环节与统计只显示该课次的内容。</p>
      <el-radio-group v-model="historyDraftKey" class="history-list">
        <el-radio v-for="item in lessonSessions" :key="item.key" :value="item.key" border>
          <span class="history-label">
            {{ item.title }}
            <el-tag v-if="item.key === currentLessonKey" size="small" type="success">本堂课</el-tag>
          </span>
          <span class="edu-hint">
            {{ item.dateLabel }} · {{ item.total }} 个环节<template v-if="item.total > item.numbered">（{{ item.numbered }} 个已编号）</template>
          </span>
        </el-radio>
      </el-radio-group>
      <el-empty v-if="!lessonSessions.length" description="暂无可选择的课次" :image-size="60" />
      <template #footer>
        <el-button @click="historyVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!historyDraftKey" @click="applyHistoryLesson">确定</el-button>
      </template>
    </el-dialog>

    <input
      ref="reuploadInput"
      type="file"
      class="hidden-file"
      accept=".pptx,.pdf,.png,.jpg,.jpeg,.gif,.webp,.mp4,.webm,.mov,.docx,.txt,.md"
      @change="onReuploadFile"
    />
    <a ref="downloadAnchor" class="download-anchor" :href="downloadHref" :download="downloadName">下载</a>
  </div>
</template>

<script setup name="EduTeacherPrepare">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Group3ContextBar from './Group3ContextBar.vue'
import TeacherPrestudyOutline from './TeacherPrestudyOutline.vue'
import { useGroup3Binding } from './useGroup3Binding'
import { PROCESSING_LABELS, PROCESSING_STATUS, RELEASE_SOURCE } from './constants'
import {
  bindPrestudyTask,
  createDiscussion,
  createDiscussionFolder,
  createDiscussionPost,
  createPlan,
  createPreviewTask,
  createRelease,
  createResource,
  createResourceVersion,
  deletePreviewTask,
  discussionAction,
  downloadVersion,
  getClassCompletion,
  getDiscussion,
  getOverview,
  getPrepareOutline,
  getStageIdeologyPoints,
  getVersion,
  getVersionPage,
  listDiscussionFolders,
  listDiscussions,
  listPlans,
  listPreviewTasks,
  listPublicCategories,
  listRemovedStages,
  listResourceVersions,
  removeStage,
  restoreStage,
  revokeRelease,
  saveStageIdeologyPoints,
  updateStage,
  withdrawPrestudyStage,
  withdrawPrestudyStages
} from '@/api/education/group3'

const KINDS = {
  MATERIAL: { label: '资料阅读', tone: 'blue', icon: '▤' },
  QUIZ: { label: '预习习题', tone: 'teal', icon: '✎' },
  DISCUSSION: { label: '讨论环节', tone: 'purple', icon: '◍' },
  PLAN: { label: '备课包', tone: 'amber', icon: '◈' },
  DRAFT: { label: '待编排资料', tone: 'slate', icon: '◌' }
}

/** 预习环节发布记录：以 publish 的课次与时间窗为准，供时间轴归组与撤回联动。 */
const outlineStages = ref([])
const now = ref(Date.now())
let remainingTimer = null
const stageIndex = computed(() => {
  const map = {}
  outlineStages.value.forEach(stage => {
    if (!stage || stage.publishId == null) return
    if (stage.stageKind === 'RESOURCE' && stage.releaseId != null) {
      map[`RESOURCE_RELEASE:${stage.releaseId}`] = stage
    }
    if (stage.refId != null) {
      map[`${stage.stageKind}_REF:${stage.refId}`] = stage
    }
    if (stage.assignmentId != null) {
      map[`QUIZ_ID:${stage.assignmentId}`] = stage
    }
    if (stage.topicId != null) {
      map[`DISCUSSION_ID:${stage.topicId}`] = stage
    }
  })
  return map
})

function stageOfNode(kind, meta) {
  const index = stageIndex.value
  if (kind === 'MATERIAL') {
    if (meta.releaseId != null && index[`RESOURCE_RELEASE:${meta.releaseId}`]) {
      return index[`RESOURCE_RELEASE:${meta.releaseId}`]
    }
    return meta.versionId != null ? index[`RESOURCE_REF:${meta.versionId}`] || null : null
  }
  if (kind === 'QUIZ') {
    const id = meta.assignmentId != null ? meta.assignmentId : meta.id
    return id != null ? index[`QUIZ_ID:${id}`] || index[`QUIZ_REF:${id}`] || null : null
  }
  if (kind === 'DISCUSSION') {
    const id = meta.topicId != null ? meta.topicId : meta.id
    return id != null ? index[`DISCUSSION_ID:${id}`] || index[`DISCUSSION_REF:${id}`] || null : null
  }
  return null
}

function stageMetaFields(stage) {
  return {
    stageId: stage ? stage.stageId : null,
    stageKind: stage ? stage.stageKind : null,
    publishedLessonId: stage ? stage.publishedLessonId : null
  }
}

const STATE_LABELS = {
  DRAFT: '待编排',
  FAILED: '处理失败',
  UPCOMING: '未开放',
  OPEN: '进行中',
  CLOSED: '已截止',
  ARCHIVED: '已归档',
  PRIVATE: '仅教师可见'
}

const QUESTION_KIND_LABELS = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  TRUE_FALSE: '判断题',
  SHORT_TEXT: '简答题'
}

const FILTER_OPTIONS = [
  { value: 'all', label: '全部' },
  { value: 'DRAFT', label: '待编排' },
  { value: 'UPCOMING', label: '未开放' },
  { value: 'OPEN', label: '进行中' },
  { value: 'CLOSED', label: '已截止' }
]

const filterOptions = FILTER_OPTIONS

const props = defineProps({ contextBindingId: { type: String, default: '' } })
const { list, bindingId, current, loading, error, load, select } = useGroup3Binding(() => props.contextBindingId)

const overview = ref({})
const taskRows = ref([])
const planRows = ref([])
const discussionRows = ref([])
const discussionFolders = ref([])
const nodes = ref([])
const classCompletion = ref(null)
const serverNow = ref('')
const selectedKey = ref('')
const detailVisible = ref(false)
const removedVisible = ref(false)
const removedLoading = ref(false)
const removedRows = ref([])
const removedDetailVisible = ref(false)
const removedDetail = ref(null)
const removedDetailLoading = ref(false)
const restoring = ref(false)
const planPackagesVisible = ref(false)
const filter = ref('all')
const viewMode = ref('timeline')
const pageLoading = ref(false)
const errorText = ref('')
const selectedLessonKey = ref('')
const historyVisible = ref(false)
const historyDraftKey = ref('')

let syncing = false

watch(bindingId, () => {
  if (!syncing) {
    selectedLessonKey.value = ''
    loadData()
  }
})

onMounted(() => {
  refresh()
  remainingTimer = setInterval(() => { now.value = Date.now() }, 60000)
})

onBeforeUnmount(() => {
  if (remainingTimer) clearInterval(remainingTimer)
  clearPreviewUrls()
})

async function refresh() {
  syncing = true
  try {
    await load()
  } finally {
    syncing = false
  }
  await loadData()
}

async function loadData() {
  selectedKey.value = ''
  detailVisible.value = false
  clearPreviewUrls()
  if (!bindingId.value) {
    overview.value = {}
    taskRows.value = []
    planRows.value = []
    discussionRows.value = []
    discussionFolders.value = []
    nodes.value = []
    ideologyMap.value = {}
    classCompletion.value = null
    outlineStages.value = []
    selectedLessonKey.value = ''
    return
  }
  pageLoading.value = true
  errorText.value = ''
  const requested = String(bindingId.value)
  try {
    const [overviewRes, taskRes, planRes, discussionRes, folderRes, ideologyRes, completionRes, outlineRes] = await Promise.all([
      getOverview(bindingId.value),
      listPreviewTasks(bindingId.value),
      listPlans(bindingId.value),
      listDiscussions(bindingId.value).catch(() => ({ data: [] })),
      listDiscussionFolders(bindingId.value).catch(() => ({ data: [] })),
      getStageIdeologyPoints({ bindingId: bindingId.value }).catch(() => null),
      getClassCompletion(bindingId.value).catch(() => null),
      getPrepareOutline(bindingId.value).catch(() => null)
    ])
    if (String(bindingId.value) !== requested) return
    overview.value = overviewRes.data || {}
    outlineStages.value = outlineRes && outlineRes.data && Array.isArray(outlineRes.data.stages)
      ? outlineRes.data.stages
      : []
    taskRows.value = Array.isArray(taskRes.data) ? taskRes.data : []
    planRows.value = Array.isArray(planRes.data) ? planRes.data : []
    discussionRows.value = listRows(discussionRes.data)
    discussionFolders.value = listRows(folderRes.data)
    ideologyMap.value = buildIdeologyMap(ideologyRes && Array.isArray(ideologyRes.data) ? ideologyRes.data : [])
    classCompletion.value = completionRes && completionRes.data ? completionRes.data : null
    serverNow.value = overview.value.serverTime || ''
    nodes.value = numberStages(
      collectTeacherNodes(overview.value, taskRows.value, discussionRows.value),
      current.value
    )
    syncSelectedLesson()
  } catch (e) {
    if (!e || !e.cancelled) {
      errorText.value = e && e.message ? e.message : '课前时间轴加载失败'
      overview.value = {}
      taskRows.value = []
      planRows.value = []
      discussionRows.value = []
      discussionFolders.value = []
      nodes.value = []
      outlineStages.value = []
      selectedLessonKey.value = ''
    }
  } finally {
    pageLoading.value = false
  }
}

function listRows(data) {
  if (Array.isArray(data)) return data
  return data && Array.isArray(data.rows) ? data.rows : []
}

/* ---------- 已删除环节 ---------- */

const REMOVED_KIND_LABELS = {
  MATERIAL: '资料阅读',
  DRAFT: '资料草稿',
  QUIZ: '预习任务',
  DISCUSSION: '讨论',
  PLAN: '备课方案'
}

function removedKindLabel(kind) {
  return REMOVED_KIND_LABELS[String(kind || '').toUpperCase()] || '环节'
}

async function openRemovedStages() {
  removedVisible.value = true
  await loadRemovedStages()
}

async function loadRemovedStages() {
  if (!bindingId.value) {
    removedRows.value = []
    return
  }
  const requested = String(bindingId.value)
  removedLoading.value = true
  try {
    const res = await listRemovedStages(bindingId.value)
    if (String(bindingId.value) !== requested) return
    removedRows.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    removedRows.value = []
    ElMessage.error(e?.message || '已删除环节加载失败')
  } finally {
    removedLoading.value = false
  }
}

async function openRemovedDetail(row) {
  if (!row) return
  removedDetail.value = {
    ...row,
    kind: String(row.kind || '').toUpperCase(),
    stems: []
  }
  removedDetailVisible.value = true
  const kind = removedDetail.value.kind
  if (kind === 'QUIZ') {
    const items = taskRows.value.filter(item => String(item.assignmentId) === String(row.stageId))
    removedDetail.value.itemCount = items.length
    removedDetail.value.instructions = items.length ? items[0].instructions || '' : ''
    removedDetail.value.stems = items.map(item => item.stem).filter(Boolean)
  } else if (kind === 'PLAN') {
    const plan = planRows.value.find(item => String(item.planId) === String(row.stageId))
    if (plan) {
      removedDetail.value.lessonTitle = plan.lessonTitle
      removedDetail.value.versionNo = plan.versionNo
      removedDetail.value.privateNotes = plan.privateNotes
      removedDetail.value.materialCount = (plan.materials || []).length
    }
  } else if (kind === 'DISCUSSION') {
    removedDetailLoading.value = true
    try {
      const res = await getDiscussion(row.stageId, bindingId.value)
      const topic = res.data || {}
      removedDetail.value.content = topic.content
      removedDetail.value.replyCount = topic.replyCount
      removedDetail.value.likeCount = topic.likeCount
    } catch (e) {
      ElMessage.error(e?.message || '话题详情加载失败')
    } finally {
      removedDetailLoading.value = false
    }
  }
}

async function restoreRemovedStage(row) {
  if (!row || !row.stageId) {
    ElMessage.warning('无法确定该环节')
    return
  }
  const kind = String(row.kind || '').toUpperCase()
  try {
    await ElMessageBox.confirm(
      `确认恢复“${row.title || '该环节'}”？\n\n恢复后会重新出现在时间轴上，学生按原开放/截止时间可见。`,
      '恢复环节',
      { confirmButtonText: '确认恢复', cancelButtonText: '取消', type: 'info' }
    )
  } catch (_) {
    return
  }
  restoring.value = true
  try {
    await restoreStage({ bindingId: Number(bindingId.value), kind, id: row.stageId })
    ElMessage.success('环节已恢复')
    removedDetailVisible.value = false
    await loadRemovedStages()
    await loadData()
  } catch (e) {
    ElMessage.error(e?.message || '恢复失败，请稍后重试')
  } finally {
    restoring.value = false
  }
}

/* ---------- 备课包 ---------- */

const activePlans = computed(() =>
  planRows.value.filter(plan => String(plan.status || '').toUpperCase() !== 'ARCHIVED')
)

const prestudyOutlineRef = ref(null)

function openPrestudyOutline() {
  if (!bindingId.value) {
    ElMessage.warning('请先选择课程与教学班')
    return
  }
  if (prestudyOutlineRef.value) prestudyOutlineRef.value.open()
}

function openPlanPackages() {
  planPackagesVisible.value = true
}

function planStatusLabel(status) {
  return String(status || '').toUpperCase() === 'DRAFT' ? '草稿' : '已保存'
}

function planStatusTag(status) {
  return String(status || '').toUpperCase() === 'DRAFT' ? 'info' : 'success'
}

function createPlanFromPackages() {
  planPackagesVisible.value = false
  openCreate('plan')
}

async function removePlanPackage(row) {
  if (!row || !row.planId) return
  try {
    await ElMessageBox.confirm(
      `确认删除备课包“${row.title || '备课包'}”？删除后可在「已删除」中查看并恢复。`,
      '删除备课包',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (_) {
    return
  }
  try {
    await removeStage({ bindingId: Number(bindingId.value), kind: 'PLAN', id: row.planId })
    ElMessage.success('备课包已删除')
    await loadData()
    if (removedVisible.value) await loadRemovedStages()
  } catch (e) {
    ElMessage.error(e?.message || '删除失败，请稍后重试')
  }
}

/* ---------- 时间与文案 ---------- */

function formatClock(value) {
  if (!value) return '--:--'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '--:--'
  const pad = number => String(number).padStart(2, '0')
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function formatDateTime(value) {
  if (!value) return '--'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '--'
  const pad = number => String(number).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function remainingText(value) {
  if (!value) return ''
  const end = new Date(value).getTime()
  if (Number.isNaN(end)) return ''
  const diff = end - now.value
  if (diff <= 0) return '已截止'
  const totalMinutes = Math.floor(diff / 60000)
  if (totalMinutes <= 0) return '剩余不足 1 分钟'
  const hours = Math.floor(totalMinutes / 60)
  const minutes = totalMinutes % 60
  if (hours <= 0) return `剩余 ${minutes} 分钟`
  return `剩余 ${hours} 小时 ${minutes} 分钟`
}

function isUrgentClose(value) {
  if (!value) return false
  const end = new Date(value).getTime()
  if (Number.isNaN(end)) return false
  const diff = end - now.value
  return diff > 0 && diff <= 24 * 60 * 60 * 1000
}

function formatTime(value) {
  if (!value) return '不限'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }).format(date)
}

function dayKeyOf(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function dayLabelOf(value, now) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '未安排时间'
  const today = dayKeyOf(now || new Date())
  const key = dayKeyOf(value)
  const tomorrow = new Date(date.getTime())
  tomorrow.setDate(tomorrow.getDate() - 1)
  const yesterday = new Date(date.getTime())
  yesterday.setDate(yesterday.getDate() + 1)
  if (key === today) return '今天'
  if (dayKeyOf(tomorrow) === today) return '明天'
  if (dayKeyOf(yesterday) === today) return '昨天'
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][date.getDay()]
  return `${date.getMonth() + 1} 月 ${date.getDate()} 日 · ${week}`
}

function stateLabel(state) {
  return STATE_LABELS[state] || state || '未知'
}

function stateTagType(state) {
  if (state === 'OPEN') return 'success'
  if (state === 'UPCOMING') return 'warning'
  if (state === 'FAILED') return 'danger'
  if (state === 'DRAFT' || state === 'PRIVATE' || state === 'ARCHIVED' || state === 'CLOSED') return 'info'
  return ''
}

function processLabel(status) {
  const value = String(status || '').toUpperCase()
  return PROCESSING_LABELS[value] || status || '未知'
}

function processTagType(status) {
  const value = String(status || '').toUpperCase()
  if (value === PROCESSING_STATUS.READY) return 'success'
  if (value === PROCESSING_STATUS.FAILED) return 'danger'
  return 'warning'
}

function kindOf(node) {
  return KINDS[node.kind] || KINDS.MATERIAL
}

/* ---------- 节点模型 ---------- */

function timeState(opensAt, closesAt, now) {
  const currentTime = now ? new Date(now).getTime() : Date.now()
  const opens = opensAt ? new Date(opensAt).getTime() : null
  const closes = closesAt ? new Date(closesAt).getTime() : null
  if (opens != null && Number.isFinite(opens) && currentTime < opens) return 'UPCOMING'
  if (closes != null && Number.isFinite(closes) && currentTime >= closes) return 'CLOSED'
  return 'OPEN'
}

function makeNode(fields) {
  return Object.assign(
    {
      key: '',
      kind: 'MATERIAL',
      id: null,
      title: '',
      subtitle: '',
      time: null,
      opensAt: null,
      closesAt: null,
      state: 'OPEN',
      tags: [],
      private: false,
      meta: {}
    },
    fields
  )
}

function collectTeacherNodes(ov, taskList, discussionList) {
  const now = ov.serverTime
  const result = []

  ;(ov.resources || []).forEach(item => {
    const status = String(item.processingStatus || 'PENDING').toUpperCase()
    const released = Boolean(item.releaseId)
    // 课前准备只管理自己上传的草稿；课程建设资料仅在已发布到课前时作为阅读环节出现。
    const ownDraft = String(item.origin || 'STUDIO').toUpperCase() === 'PREPARE'
    if (!ownDraft && !released) return
    const tags = [`V${item.versionNo || 1}`, `${Number(item.pageCount || 0)} 页`]
    if (item.mediaKind) tags.push(item.mediaKind)
    const stage = stageOfNode('MATERIAL', item)
    const base = {
      id: item.versionId,
      resourceId: item.resourceId,
      releaseId: item.releaseId || null,
      title: item.title || '未命名资料',
      subtitle: item.processingMessage || '',
      opensAt: item.opensAt || null,
      closesAt: item.closesAt || null,
      time: item.opensAt || item.createdAt || null,
      tags,
      meta: { ...item, ...stageMetaFields(stage) }
    }
    if (status === 'FAILED') {
      result.push(makeNode({
        ...base,
        kind: 'DRAFT',
        key: `draft-${item.resourceId}`,
        state: 'FAILED',
        time: null,
        private: true
      }))
    } else if (released) {
      result.push(makeNode({
        ...base,
        kind: 'MATERIAL',
        key: `material-${item.resourceId}`,
        state: timeState(item.opensAt, item.closesAt, now)
      }))
    } else if (item.removedBefore) {
      // 已删除的课前准备资料环节，只在“已删除”入口查看。
      return
    } else {
      const reason = status === 'PENDING' ? '资料处理中，暂不能发布' : '尚未设置开放时间，学生看不到'
      result.push(makeNode({
        ...base,
        kind: 'DRAFT',
        key: `draft-${item.resourceId}`,
        state: 'DRAFT',
        subtitle: reason,
        time: null,
        private: true
      }))
    }
  })

  const quizMap = new Map()
  ;(taskList || []).forEach(row => {
    if (String(row.status || '').toUpperCase() === 'ARCHIVED') return
    const key = String(row.assignmentId)
    if (!quizMap.has(key)) quizMap.set(key, { row, items: [] })
    if (row.assignmentItemId) quizMap.get(key).items.push(row)
  })
  quizMap.forEach(({ row, items }) => {
    const state = String(row.status || '').toUpperCase() === 'ARCHIVED'
      ? 'ARCHIVED'
      : timeState(row.opensAt, row.closesAt, now)
    const tags = [`${items.length} 道题`]
    if (row.lessonId && (ov.lessons || []).some(item => Number(item.lessonId) === Number(row.lessonId))) tags.push('已关联课次')
    const stage = stageOfNode('QUIZ', row)
    result.push(makeNode({
      key: `quiz-${row.assignmentId}`,
      kind: 'QUIZ',
      id: row.assignmentId,
      title: row.title || '预习任务',
      subtitle: row.instructions || row.stem || '',
      opensAt: row.opensAt,
      closesAt: row.closesAt,
      time: row.opensAt,
      state,
      tags,
      meta: {
        ...row,
        ...stageMetaFields(stage),
        itemCount: items.length,
        submissionCount: row.submissionCount,
        targetCount: row.targetCount,
        answerOpensAt: row.answerOpensAt
      }
    }))
  })

  ;(discussionList || []).forEach(row => {
    const status = String(row.status || '').toUpperCase()
    if (status === 'ARCHIVED') return
    const stage = stageOfNode('DISCUSSION', row)
    // 只有教师编排过的讨论（有环节记录）或教师草稿才算环节；学生自发话题不进时间轴。
    if (!stage && status !== 'DRAFT') return
    const state = status === 'DRAFT'
      ? status
      : (String(row.state || '').toUpperCase() || timeState(row.opensAt, row.closesAt, now))
    const tags = []
    if (row.category) tags.push(row.category)
    if (row.knowledgePoint) tags.push(row.knowledgePoint)
    if (row.folderName) tags.push(row.folderName)
    tags.push(`${Number(row.replyCount || 0)} 回复`, `${Number(row.likeCount || 0)} 赞`)
    result.push(makeNode({
      key: `discussion-${row.topicId}`,
      kind: 'DISCUSSION',
      id: row.topicId,
      title: row.title || '讨论话题',
      subtitle: row.content || '',
      opensAt: row.opensAt || null,
      closesAt: row.closesAt || null,
      time: row.opensAt || row.createdAt || null,
      state,
      tags,
      meta: { ...row, ...stageMetaFields(stage) }
    }))
  })

  return result
}

/* ---------- 堂课编号 ---------- */

function isNumberedStage(node) {
  return !node.private
    && (node.kind === 'MATERIAL' || node.kind === 'QUIZ' || node.kind === 'DISCUSSION')
    && node.state !== 'ARCHIVED'
}

function stageGroupKey(node, context) {
  const lessonId = lessonIdOfNode(node)
  if (!lessonId) return ''
  return `${lessonId}|${context ? context.bindingId : bindingId.value}`
}

function stageGroupLabel(node, context) {
  const lessonId = lessonIdOfNode(node)
  const lesson = (overview.value.lessons || [])
    .find(item => String(item.lessonId) === lessonId)
  if (lesson && lesson.title) return lesson.title
  return context ? `${context.courseTitle} · ${context.className}` : '未关联课次'
}

function numberStages(nodeList, context) {
  const rank = { MATERIAL: 0, QUIZ: 1, DISCUSSION: 2 }
  const stamp = node => {
    const value = new Date(node.opensAt || node.time || 0).getTime()
    return Number.isFinite(value) ? value : 0
  }
  const buckets = new Map()
  nodeList.filter(isNumberedStage).forEach(node => {
    const key = stageGroupKey(node, context)
    if (!key) return
    if (!buckets.has(key)) {
      buckets.set(key, { key, label: stageGroupLabel(node, context), nodes: [] })
    }
    buckets.get(key).nodes.push(node)
  })
  const meta = new Map()
  buckets.forEach(bucket => {
    bucket.nodes.sort((a, b) => {
      if (stamp(a) !== stamp(b)) return stamp(a) - stamp(b)
      if (rank[a.kind] !== rank[b.kind]) return rank[a.kind] - rank[b.kind]
      return String(a.key).localeCompare(String(b.key))
    })
    bucket.nodes.forEach((node, index) => meta.set(node.key, {
      seq: index + 1,
      total: bucket.nodes.length,
      groupKey: bucket.key,
      groupLabel: bucket.label
    }))
  })
  return nodeList.map(node => Object.assign(
    {},
    node,
    meta.get(node.key) || { seq: null, total: null, groupKey: '', groupLabel: '' }
  ))
}

function buildStageGroups(nodeList) {
  const groups = []
  const index = new Map()
  nodeList
    .filter(node => node.seq)
    .slice()
    .sort((a, b) => String(a.groupKey).localeCompare(String(b.groupKey)) || a.seq - b.seq)
    .forEach(node => {
      if (!index.has(node.groupKey)) {
        index.set(node.groupKey, groups.length)
        groups.push({ key: node.groupKey, label: node.groupLabel, nodes: [] })
      }
      groups[index.get(node.groupKey)].nodes.push(node)
    })
  return groups
}

/* ---------- 时间轴分组 ---------- */

function filterNodes(nodeList, value) {
  if (!value || value === 'all') return nodeList.slice()
  if (value === 'DRAFT') {
    return nodeList.filter(node => node.state === 'DRAFT' || node.state === 'FAILED')
  }
  return nodeList.filter(node => node.state === value)
}

/* ---------- 视图数据 ---------- */

/* ---------- 本堂课 / 历史课次 ---------- */

const sortedLessons = computed(() => (overview.value.lessons || []).slice().sort((a, b) => {
  const ta = a.scheduledAt ? new Date(a.scheduledAt).getTime() : Number.MAX_SAFE_INTEGER
  const tb = b.scheduledAt ? new Date(b.scheduledAt).getTime() : Number.MAX_SAFE_INTEGER
  return ta - tb
}))

/** 默认课次：优先今天；当天没有则取日期距离今天最近的一次课。 */
function defaultLessonKey() {
  const lessons = sortedLessons.value
  if (!lessons.length) return ''
  const dated = lessons.filter(item => item.scheduledAt)
  if (!dated.length) return String(lessons[0].lessonId)
  const todayKey = dayKeyOf(serverNow.value || new Date())
  const today = dated.find(item => dayKeyOf(item.scheduledAt) === todayKey)
  if (today) return String(today.lessonId)
  const todayStamp = new Date(`${todayKey}T00:00:00`).getTime()
  const nearest = dated.slice().sort((a, b) => {
    const da = Math.abs(new Date(a.scheduledAt).getTime() - todayStamp)
    const db = Math.abs(new Date(b.scheduledAt).getTime() - todayStamp)
    return da - db
  })[0]
  return nearest ? String(nearest.lessonId) : ''
}

function syncSelectedLesson() {
  const keys = sortedLessons.value.map(item => String(item.lessonId))
  if (!keys.length) {
    selectedLessonKey.value = ''
    return
  }
  if (!keys.includes(selectedLessonKey.value)) {
    selectedLessonKey.value = defaultLessonKey()
  }
}

const currentLessonKey = computed(() => defaultLessonKey())

/** 环节所属课次：优先使用环节自身 lessonId，其次按开放日期匹配，最后归入默认课次。 */
function lessonIdOfNode(node) {
  const meta = node.meta || {}
  // 已发布环节以发布记录的课次为唯一依据，避免按日期推断造成归属漂移。
  if (meta.publishedLessonId != null && meta.publishedLessonId !== '') {
    return String(meta.publishedLessonId)
  }
  const explicit = meta.lessonId
  if (explicit != null && explicit !== '') return String(explicit)
  if (node.time) {
    const dateKey = dayKeyOf(node.time)
    const sameDay = sortedLessons.value.find(item => item.scheduledAt && dayKeyOf(item.scheduledAt) === dateKey)
    if (sameDay) return String(sameDay.lessonId)
    const stamp = new Date(node.time).getTime()
    if (Number.isFinite(stamp)) {
      const nearest = sortedLessons.value
        .filter(item => item.scheduledAt)
        .slice()
        .sort((a, b) => Math.abs(new Date(a.scheduledAt).getTime() - stamp)
          - Math.abs(new Date(b.scheduledAt).getTime() - stamp))[0]
      if (nearest) return String(nearest.lessonId)
    }
  }
  return currentLessonKey.value
}

const nodesByLesson = computed(() => {
  const map = new Map()
  sortedLessons.value.forEach(item => map.set(String(item.lessonId), []))
  nodes.value.forEach(node => {
    const key = lessonIdOfNode(node)
    if (!map.has(key)) map.set(key, [])
    map.get(key).push(node)
  })
  return map
})

const lessonSessions = computed(() => sortedLessons.value.map((item, index) => {
  const key = String(item.lessonId)
  const list = nodesByLesson.value.get(key) || []
  return {
    key,
    lessonId: item.lessonId,
    title: item.title || `第 ${index + 1} 次课`,
    dateLabel: item.scheduledAt ? dayLabelOf(item.scheduledAt, serverNow.value) : '未安排时间',
    scheduledAt: item.scheduledAt || null,
    numbered: list.filter(node => node.seq).length,
    total: list.length
  }
}))

const selectedLesson = computed(() =>
  lessonSessions.value.find(item => item.key === selectedLessonKey.value) || null)

const lessonDisplayLabel = computed(() => (selectedLesson.value ? selectedLesson.value.title : ''))

const isHistoryLesson = computed(() =>
  Boolean(selectedLessonKey.value) && selectedLessonKey.value !== currentLessonKey.value)

/** 当前展示的课次环节；未关联时间的待编排条目归入默认课次。 */
const lessonNodes = computed(() => {
  const key = selectedLessonKey.value
  if (!key) return nodes.value.slice()
  return nodesByLesson.value.get(key) || []
})

function openHistory() {
  if (!lessonSessions.value.length) {
    ElMessage.warning('暂无可选择的课次')
    return
  }
  historyDraftKey.value = selectedLessonKey.value || currentLessonKey.value
  historyVisible.value = true
}

function applyHistoryLesson() {
  if (!historyDraftKey.value) {
    ElMessage.warning('请选择课次')
    return
  }
  selectedLessonKey.value = historyDraftKey.value
  selectedKey.value = ''
  detailVisible.value = false
  historyVisible.value = false
  const target = lessonSessions.value.find(item => item.key === historyDraftKey.value)
  ElMessage.success(target ? `已切换到 ${target.title}` : '已切换课次')
}

const visibleNodes = computed(() => filterNodes(lessonNodes.value, filter.value))

/** 学情接口返回的“环节 → 完成学生集合”，键与环节卡片一致。 */
const completionStageSets = computed(() => {
  const map = {}
  const data = classCompletion.value
  if (data && Array.isArray(data.stages)) {
    data.stages.forEach(stage => {
      if (stage && stage.kind && stage.refId != null) {
        map[`${stage.kind}:${stage.refId}`] = new Set(
          Array.isArray(stage.completedStudentIds) ? stage.completedStudentIds : []
        )
      }
    })
  }
  return map
})

function completionKeyOf(node) {
  if (!node) return ''
  if (node.kind === 'MATERIAL') {
    const resourceId = (node.meta && node.meta.resourceId) || node.resourceId
    return resourceId ? `VIDEO:${resourceId}` : ''
  }
  if (node.kind === 'QUIZ') return node.id ? `QUIZ:${node.id}` : ''
  if (node.kind === 'DISCUSSION') return node.id ? `DISCUSSION:${node.id}` : ''
  return ''
}

/** 完成本堂课全部可统计环节的学生人数（未开放环节不计入分母）。 */
function groupCompletion(group) {
  const data = classCompletion.value
  if (!group || group.key === 'unscheduled' || !data || !data.studentCount) return null
  const keys = []
  group.nodes.forEach(node => {
    if (node.state === 'UPCOMING') return
    const key = completionKeyOf(node)
    if (key && completionStageSets.value[key]) keys.push(key)
  })
  const uniqueKeys = [...new Set(keys)]
  if (!uniqueKeys.length) return null
  const sets = uniqueKeys.map(key => completionStageSets.value[key])
  const smallest = sets.reduce((a, b) => (a.size <= b.size ? a : b))
  let completedAll = 0
  smallest.forEach(studentId => {
    if (sets.every(set => set.has(studentId))) completedAll += 1
  })
  return {
    completedAll,
    studentCount: data.studentCount,
    stageCount: uniqueKeys.length,
    percent: Math.round((completedAll * 100) / data.studentCount)
  }
}

const nodeGroups = computed(() => {
  if (!visibleNodes.value.length) return []
  const nodesInLesson = visibleNodes.value.slice().sort((a, b) => {
    const ta = a.time ? new Date(a.time).getTime() : -Infinity
    const tb = b.time ? new Date(b.time).getTime() : -Infinity
    if (tb !== ta) return tb - ta
    return String(a.key).localeCompare(String(b.key))
  })
  const group = {
    key: selectedLessonKey.value || 'lesson',
    label: selectedLesson.value ? selectedLesson.value.dateLabel : '当前课次',
    nodes: nodesInLesson
  }
  return [{ ...group, progress: groupCompletion(group) }]
})
const stageGroups = computed(() => buildStageGroups(lessonNodes.value))
const stageTotal = computed(() => stageGroups.value.reduce((sum, group) => sum + group.nodes.length, 0))
const nodeIndex = computed(() => {
  const map = {}
  nodes.value.forEach(node => { map[node.key] = node })
  return map
})
const selectedNode = computed(() => nodeIndex.value[selectedKey.value] || null)

/* ---------- 环节思政融入点 ---------- */

const ideologyPoints = ref([])
const ideologyLoading = ref(false)
const ideologyEditorVisible = ref(false)
const ideologySaving = ref(false)
const ideologyCategories = ref([])
const ideologyDraft = reactive({})
const ideologyMap = ref({})
let ideologyToken = 0

/** 编辑弹窗里同时保留“已停用但已保存”的元素，避免保存时无提示丢失。 */
const ideologyEditorCategories = computed(() => {
  const list = ideologyCategories.value.map(cat => ({ ...cat, disabled: false }))
  ideologyPoints.value.forEach(point => {
    if (!list.some(cat => String(cat.id) === String(point.categoryId))) {
      list.push({ id: point.categoryId, name: point.categoryName, disabled: true })
    }
  })
  return list
})

function buildIdeologyMap(rows) {
  const map = {}
  ;(rows || []).forEach(row => {
    const key = `${row.stageKind}:${row.stageId}`
    if (!map[key]) map[key] = []
    map[key].push(row)
  })
  return map
}

const IDEOLOGY_STAGE_KINDS = ['RESOURCE', 'QUIZ', 'DISCUSSION']

function ideologyStageKindOf(node) {
  if (!node) return null
  const kind = (node.meta && node.meta.stageKind) || (node.kind === 'MATERIAL' ? 'RESOURCE' : node.kind)
  return IDEOLOGY_STAGE_KINDS.includes(kind) ? kind : null
}

/** 环节卡片上展示的思政元素；与环节详情统一按 edu_preview_stage.id 绑定。 */
function ideologyOfNode(node) {
  const target = ideologyStageOf(node)
  return target ? ideologyMap.value[`${target.stageKind}:${target.stageId}`] || [] : []
}

function ideologyStageOf(node) {
  const stageId = node && node.meta ? node.meta.stageId : null
  const stageKind = ideologyStageKindOf(node)
  return stageId && stageKind ? { stageKind, stageId } : null
}

const ideologyTarget = computed(() => ideologyStageOf(selectedNode.value))

async function loadIdeologyPoints(node) {
  const target = ideologyStageOf(node)
  if (!bindingId.value || !target) {
    ideologyPoints.value = []
    return
  }
  const token = ++ideologyToken
  ideologyLoading.value = true
  try {
    const res = await getStageIdeologyPoints({
      bindingId: bindingId.value,
      stageKind: target.stageKind,
      stageId: target.stageId
    })
    if (token !== ideologyToken) return
    ideologyPoints.value = Array.isArray(res.data) ? res.data : []
  } catch (err) {
    if (token !== ideologyToken) return
    ideologyPoints.value = []
  } finally {
    if (token === ideologyToken) ideologyLoading.value = false
  }
}

watch(selectedKey, () => {
  loadIdeologyPoints(selectedNode.value)
})

async function openIdeologyEditor() {
  if (!ideologyTarget.value || !bindingId.value) return
  if (!ideologyCategories.value.length) {
    try {
      const res = await listPublicCategories('IDEOLOGY')
      ideologyCategories.value = Array.isArray(res.data) ? res.data : []
    } catch (err) {
      ElMessage.error('思政元素加载失败：' + (err && err.message ? err.message : err))
      return
    }
  }
  Object.keys(ideologyDraft).forEach(key => { delete ideologyDraft[key] })
  ideologyEditorCategories.value.forEach(cat => {
    ideologyDraft[cat.id] = { checked: false, note: '' }
  })
  ideologyPoints.value.forEach(point => {
    ideologyDraft[point.categoryId] = { checked: true, note: point.note || '' }
  })
  ideologyEditorVisible.value = true
}

async function saveIdeologyPoints() {
  const target = ideologyTarget.value
  if (!target || !bindingId.value) return
  const points = ideologyEditorCategories.value
    .filter(cat => !cat.disabled && ideologyDraft[cat.id] && ideologyDraft[cat.id].checked)
    .map(cat => ({ categoryId: cat.id, note: (ideologyDraft[cat.id].note || '').trim() }))
  ideologySaving.value = true
  try {
    const res = await saveStageIdeologyPoints({
      bindingId: Number(bindingId.value),
      stageKind: target.stageKind,
      stageId: Number(target.stageId),
      points
    })
    const rows = Array.isArray(res.data) ? res.data : []
    ideologyPoints.value = rows
    ideologyMap.value = { ...ideologyMap.value, [`${target.stageKind}:${target.stageId}`]: rows }
    ideologyEditorVisible.value = false
    ElMessage.success('思政融入点已保存')
  } catch (err) {
    ElMessage.error('保存失败：' + (err && err.message ? err.message : err))
  } finally {
    ideologySaving.value = false
  }
}

const selectedGroup = computed(() => {
  if (!selectedNode.value || !selectedNode.value.groupKey) return null
  return stageGroups.value.find(group => group.key === selectedNode.value.groupKey) || null
})

const displayStageGroups = computed(() => {
  if (selectedGroup.value) return [selectedGroup.value]
  return stageGroups.value
})

const stageTrackTitle = computed(() => (selectedGroup.value
  ? (isHistoryLesson.value ? '历史课次环节' : '本堂课环节')
  : '按堂课编排'))

const stageTrackHint = computed(() => (selectedGroup.value
  ? `共 ${selectedGroup.value.nodes.length} 个环节 · 序号只在这一堂课内排序`
  : `共 ${stageGroups.value.length} 个课次 / ${stageTotal.value} 个环节 · 换班级、换课程、换课次都从 1 重新编号`))

const statCards = computed(() => [
  { label: '当前课次环节（已编号）', value: lessonNodes.value.filter(node => node.seq).length, warn: false },
  { label: '资料阅读', value: lessonNodes.value.filter(node => node.kind === 'MATERIAL').length, warn: false },
  { label: '预习习题', value: lessonNodes.value.filter(node => node.kind === 'QUIZ').length, warn: false },
  { label: '讨论环节', value: lessonNodes.value.filter(node => node.kind === 'DISCUSSION').length, warn: false },
  { label: '待编排 / 失败', value: lessonNodes.value.filter(node => node.kind === 'DRAFT').length, warn: lessonNodes.value.some(node => node.kind === 'DRAFT') }
])

const detailRows = computed(() => {
  const node = selectedNode.value
  if (!node) return []
  const meta = node.meta || {}
  const rows = []
  rows.push(['环节序号', node.seq ? `第 ${node.seq} / ${node.total} 环节` : '不计入序号（教师私有 / 待编排）'])
  rows.push(['环节类型', kindOf(node).label])
  rows.push(['当前状态', stateLabel(node.state)])
  rows.push(['开放时间', node.opensAt ? formatTime(node.opensAt) : '未设置'])
  rows.push(['截止时间', node.closesAt ? formatTime(node.closesAt) : '不限'])
  if (node.kind === 'QUIZ') {
    rows.push(['解析公布', meta.answerOpensAt ? formatTime(meta.answerOpensAt) : '未设置'])
    rows.push(['提交进度', `${Number(meta.submissionCount || 0)} / ${Number(meta.targetCount || 0)} 人`])
    rows.push(['题目数量', `${Number(meta.itemCount || 0)} 道`])
  }
  if (node.kind === 'MATERIAL' || node.kind === 'DRAFT') {
    rows.push(['资料版本', `V${meta.versionNo || 1}`])
    rows.push(['处理状态', processLabel(meta.processingStatus)])
  }
  if (node.kind === 'PLAN') {
    rows.push(['关联课次', meta.lessonTitle || '未关联'])
    rows.push(['备课材料', `${(meta.materials || []).length} 份`])
    rows.push(['活动预设', `${(meta.templates || []).length} 项`])
  }
  if (node.kind === 'DISCUSSION') {
    rows.push(['分类', meta.category || '未分类'])
    rows.push(['知识点', meta.knowledgePoint || '未关联'])
    rows.push(['所属文件夹', meta.folderName || '未归档'])
    rows.push(['发布范围', meta.publishScope || '本教学班'])
    rows.push(['回复 / 点赞', `${Number(meta.replyCount || 0)} / ${Number(meta.likeCount || 0)}`])
    rows.push(['浏览人数', `${Number(meta.viewCount || 0)} 人`])
    rows.push(['互动设置', `匿名 ${meta.allowAnonymous ? '允许' : '不允许'} · 回复 ${meta.allowReply ? '允许' : '不允许'} · 学生发话题 ${meta.allowStudentTopic ? '允许' : '不允许'}`])
    rows.push(['评分', meta.scoreEnabled ? `开启 · 满分 ${Number(meta.scoreMax || 0)}` : '未开启'])
  }
  return rows
})

const failureMessage = computed(() => {
  const node = selectedNode.value
  if (!node || node.state !== 'FAILED') return ''
  return (node.meta && node.meta.processingMessage) || '资料转换失败'
})

const privateNotes = computed(() => {
  const node = selectedNode.value
  if (!node || node.kind !== 'PLAN') return ''
  return (node.meta && node.meta.privateNotes) || ''
})

const quizQuestionRows = computed(() => {
  const node = selectedNode.value
  if (!node || node.kind !== 'QUIZ') return []
  return taskRows.value.filter(row =>
    String(row.assignmentId) === String(node.id) && row.assignmentItemId)
})

const planMaterials = computed(() => {
  const node = selectedNode.value
  if (!node || node.kind !== 'PLAN') return []
  return (node.meta && node.meta.materials) || []
})

const planTemplates = computed(() => {
  const node = selectedNode.value
  if (!node || node.kind !== 'PLAN') return []
  return (node.meta && node.meta.templates) || []
})

function isTodayGroup(key) {
  if (!key) return false
  const lesson = lessonSessions.value.find(item => item.key === key)
  return Boolean(lesson && lesson.scheduledAt
    && dayKeyOf(lesson.scheduledAt) === dayKeyOf(serverNow.value || new Date()))
}

function groupCountText(group) {
  const numbered = group.nodes.filter(node => node.seq).length
  return `${group.nodes.length} 个环节`
    + (group.nodes.length > numbered ? ` · 另有 ${group.nodes.length - numbered} 条待编排` : '')
}

function stepHint(node) {
  const parts = [kindOf(node).label]
  if (node.kind === 'QUIZ' && node.meta && node.meta.submitted) parts.push('已提交')
  if (node.state === 'UPCOMING') parts.push('未开放')
  return parts.filter(Boolean).join(' · ')
}

function selectNode(node) {
  selectedKey.value = node.key
  detailVisible.value = true
}

function canPreview(node) {
  return Boolean(node.meta && node.meta.versionId) && node.state !== 'FAILED'
}

function showVersions(node) {
  return (node.kind === 'MATERIAL' || node.kind === 'DRAFT') && Boolean(node.meta && node.meta.resourceId)
}

function canRevoke(node) {
  return node.kind === 'MATERIAL' && Boolean(node.meta && node.meta.releaseId)
}

function canPublishDraft(node) {
  const status = String(node.meta && node.meta.processingStatus || '').toUpperCase()
  return node.kind === 'DRAFT'
    && node.state === 'DRAFT'
    && (status === PROCESSING_STATUS.READY || status === PROCESSING_STATUS.PENDING)
    && Boolean(node.meta && node.meta.versionId)
}

function canReupload(node) {
  return node.state === 'FAILED' && Boolean(node.meta && node.meta.resourceId)
}

function stageRemoveTarget(node) {
  if (!node) return null
  const kind = (node.kind || '').toUpperCase()
  const meta = node.meta || {}
  if (kind === 'QUIZ') return { kind: 'QUIZ', id: node.id || node.assignmentId }
  if (kind === 'PLAN') return { kind: 'PLAN', id: node.id || node.planId }
  if (kind === 'MATERIAL') return { kind: 'MATERIAL', id: meta.resourceId || node.id }
  if (kind === 'DRAFT') return { kind: 'DRAFT', id: meta.resourceId || node.id }
  if (kind === 'DISCUSSION') return { kind: 'DISCUSSION', id: meta.topicId || node.id }
  return null
}

const quizEdit = reactive({
  visible: false,
  saving: false,
  assignmentId: null,
  form: {
    title: '',
    instructions: '',
    opensAt: null,
    closesAt: null,
    answerOpensAt: null
  }
})

function openQuizEdit(node) {
  const meta = node.meta || {}
  quizEdit.assignmentId = node.id
  quizEdit.form.title = meta.title || node.title || ''
  quizEdit.form.instructions = meta.instructions || ''
  quizEdit.form.opensAt = node.opensAt ? new Date(node.opensAt) : null
  quizEdit.form.closesAt = node.closesAt ? new Date(node.closesAt) : null
  quizEdit.form.answerOpensAt = meta.answerOpensAt ? new Date(meta.answerOpensAt) : null
  quizEdit.visible = true
}

async function submitQuizEdit() {
  const form = quizEdit.form
  if (!form.title.trim()) {
    ElMessage.warning('请填写任务名称')
    return
  }
  if (!form.opensAt || !form.closesAt) {
    ElMessage.warning('请选择开放与截止时间')
    return
  }
  if (new Date(form.closesAt) <= new Date(form.opensAt)) {
    ElMessage.warning('截止时间必须晚于开放时间')
    return
  }
  if (form.answerOpensAt && new Date(form.answerOpensAt) < new Date(form.closesAt)) {
    ElMessage.warning('解析公布时间不能早于截止时间')
    return
  }
  quizEdit.saving = true
  try {
    await updateStage({
      bindingId: Number(bindingId.value),
      kind: 'QUIZ',
      id: quizEdit.assignmentId,
      title: form.title.trim(),
      instructions: form.instructions.trim(),
      opensAt: form.opensAt.toISOString(),
      closesAt: form.closesAt.toISOString(),
      answerOpensAt: form.answerOpensAt ? form.answerOpensAt.toISOString() : null
    })
    quizEdit.visible = false
    ElMessage.success('任务设置已更新')
    await loadData()
  } catch (e) {
    ElMessage.error(e?.message || '保存失败，请稍后重试')
  } finally {
    quizEdit.saving = false
  }
}

async function deleteQuizTask(node) {
  if (Number(node.meta?.submissionCount || 0) > 0) {
    ElMessage.warning('已有学生提交，不能删除；请使用撤回')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认删除“${node.title || '预习任务'}”？\n\n删除后不可恢复，学生端立即不可见。`,
      '删除预习任务',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch (_) {
    return
  }
  try {
    await deletePreviewTask(node.id, Number(bindingId.value))
    ElMessage.success('预习任务已删除')
    detailVisible.value = false
    selectedKey.value = ''
    await loadData()
  } catch (e) {
    ElMessage.error(e?.message || '删除失败，请稍后重试')
  }
}

const removing = ref(false)
async function handleRemove(node) {
  const target = stageRemoveTarget(node)
  if (!target || !target.id) {
    ElMessage.warning('无法确定该环节的目标 ID')
    return
  }
  const isQuiz = target.kind === 'QUIZ'
  try {
    await ElMessageBox.confirm(
      isQuiz
        ? `确认撤回“${node.title || '预习任务'}”？\n\n`
          + `· 撤回后学生端立即不可见，已有提交与答案保留\n`
          + `· 撤回后该任务不能再修改或继续作答\n`
          + `· 无学生提交时可在撤回后直接删除任务`
        : `确认删除“${node.title || '环节'}”？\n\n`
          + `· 仅删除当前课前准备环节，不影响课程建设中的同名资料\n`
          + `· 学生端课前学习立即不可见，课程资料保持不变\n`
          + `· 已提交的预习答案、成绩等历史数据完整保留\n`
          + `· 本堂课其他环节的序号会重新编排`,
      isQuiz ? '撤回预习任务' : '删除环节',
      {
        confirmButtonText: isQuiz ? '确认撤回' : '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch (_) {
    return
  }
  removing.value = true
  try {
    await removeStage({ bindingId: bindingId.value, kind: target.kind, id: target.id })
    ElMessage.success(isQuiz ? '预习任务已撤回' : '环节已删除')
    detailVisible.value = false
    selectedKey.value = ''
    await loadData()
  } catch (e) {
    ElMessage.error(e?.message || '删除失败，请稍后重试')
  } finally {
    removing.value = false
  }
}

/* ---------- 对象 URL ---------- */

let objectUrls = []
const downloadAnchor = ref(null)
const downloadHref = ref('')
const downloadName = ref('resource')

function trackUrl(url) {
  objectUrls.push(url)
  return url
}

/* ---------- 资料预览 / 下载 ---------- */

const previewVisible = ref(false)
const previewLoading = ref(false)
const previewTitle = ref('')
const previewKind = ref('image')
const previewImages = ref([])
const previewPage = ref(0)
const previewLink = ref('')
const previewError = ref('')
const previewVersionId = ref(null)

function clearPreviewUrls() {
  objectUrls.forEach(url => {
    try { URL.revokeObjectURL(url) } catch { /* 已释放 */ }
  })
  objectUrls = []
  previewImages.value = []
}

async function openPreview(versionId, title) {
  if (!versionId) {
    ElMessage.warning('该环节没有可预览的资料版本')
    return
  }
  clearPreviewUrls()
  previewVisible.value = true
  previewTitle.value = title || '资料预览'
  previewLoading.value = true
  previewError.value = ''
  previewKind.value = 'image'
  previewPage.value = 0
  previewLink.value = ''
  previewVersionId.value = versionId
  try {
    const res = await getVersion(versionId, bindingId.value)
    const version = res.data || {}
    if (version.mediaKind === 'LINK' && version.externalUri) {
      previewKind.value = 'link'
      previewLink.value = version.externalUri
      return
    }
    if (version.mediaKind === 'VIDEO') {
      const blob = await downloadVersion(versionId, bindingId.value)
      previewKind.value = 'video'
      previewImages.value = [trackUrl(URL.createObjectURL(blob))]
      return
    }
    const pages = Array.isArray(version.pages) ? version.pages : []
    if (!pages.length) {
      previewKind.value = 'empty'
      return
    }
    for (const page of pages) {
      const blob = await getVersionPage(versionId, page.pageNo, bindingId.value)
      previewImages.value = previewImages.value.concat(trackUrl(URL.createObjectURL(blob)))
    }
  } catch (e) {
    if (e && e.cancelled) return
    previewError.value = e && e.message ? e.message : '预览失败'
  } finally {
    previewLoading.value = false
  }
}

function openNodePreview(node) {
  if (!node) return
  openPreview(node.meta && node.meta.versionId, node.title)
}

function downloadNode(node) {
  if (!node) return
  downloadFile(node.meta && node.meta.versionId, node.title)
}

function downloadPreview() {
  downloadFile(previewVersionId.value, previewTitle.value)
}

function extensionOf(blob) {
  const type = (blob && blob.type) || ''
  if (type.includes('pdf')) return '.pdf'
  if (type.includes('word')) return '.docx'
  if (type.includes('presentation')) return '.pptx'
  if (type.includes('video')) return '.mp4'
  if (type.startsWith('image/')) return `.${type.split('/')[1].split('+')[0]}`
  return ''
}

async function downloadFile(versionId, title) {
  if (!versionId) {
    ElMessage.warning('该资料没有可下载的版本')
    return
  }
  try {
    const blob = await downloadVersion(versionId, bindingId.value)
    const url = trackUrl(URL.createObjectURL(blob))
    downloadHref.value = url
    const ext = extensionOf(blob)
    const base = String(title || 'resource').replace(/[\\/:*?"<>|]/g, '_')
    downloadName.value = ext && !base.toLowerCase().endsWith(ext) ? `${base}${ext}` : base
    await nextTick()
    if (downloadAnchor.value) downloadAnchor.value.click()
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '下载失败')
  }
}

/* ---------- 版本记录 ---------- */

const versionsVisible = ref(false)
const versionsLoading = ref(false)
const versionRows = ref([])

async function openVersions(node) {
  if (!node || !node.meta || !node.meta.resourceId) {
    ElMessage.warning('该环节没有可查询的版本记录')
    return
  }
  versionsVisible.value = true
  versionsLoading.value = true
  versionRows.value = []
  try {
    const res = await listResourceVersions(node.meta.resourceId, bindingId.value)
    versionRows.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '版本记录加载失败')
  } finally {
    versionsLoading.value = false
  }
}

/* ---------- 发布 / 撤回 / 重新上传 ---------- */

const publishVisible = ref(false)
const publishing = ref(false)
const publishNode = ref(null)
const publishForm = reactive({ opensAt: null, closesAt: null, lessonId: null, unitId: null })

function openPublish(node) {
  if (!node || !node.meta || !node.meta.versionId) {
    ElMessage.warning('该环节没有可发布的资料版本')
    return
  }
  publishNode.value = node
  const now = Date.now()
  publishForm.opensAt = new Date(now)
  publishForm.closesAt = new Date(now + 7 * 86400000)
  publishForm.lessonId = selectedLessonKey.value
    ? Number(selectedLessonKey.value)
    : (todayLessonId() || null)
  publishForm.unitId = sectionOptions.value.length ? Number(sectionOptions.value[0].value) : null
  publishVisible.value = true
}

async function submitPublish() {
  const node = publishNode.value
  if (!node) return
  if (!publishForm.opensAt) {
    ElMessage.warning('请选择开放时间')
    return
  }
  if (!publishForm.closesAt) {
    ElMessage.warning('请选择截止时间')
    return
  }
  if (new Date(publishForm.closesAt) <= new Date(publishForm.opensAt)) {
    ElMessage.warning('截止时间必须晚于开放时间')
    return
  }
  if (!publishForm.lessonId) {
    ElMessage.warning('请选择关联课次')
    return
  }
  if (!publishForm.unitId) {
    ElMessage.warning('请选择所属小节')
    return
  }
  publishing.value = true
  try {
    await createRelease({
      bindingId: Number(bindingId.value),
      resourceVersionId: Number(node.meta.versionId),
      opensAt: publishForm.opensAt.toISOString(),
      closesAt: publishForm.closesAt.toISOString(),
      source: RELEASE_SOURCE.PREPARE
    })
    // 同步生成预习环节，保证时间轴、预习大纲与学生端数量一致。
    await bindCreatedTask({
      lessonId: publishForm.lessonId,
      unitId: publishForm.unitId,
      stageKind: 'RESOURCE',
      refId: Number(node.meta.versionId),
      title: node.title || '资料阅读',
      opensAt: publishForm.opensAt.toISOString(),
      closesAt: publishForm.closesAt.toISOString()
    })
    ElMessage.success('环节已发布到时间轴')
    publishVisible.value = false
    await loadData()
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '发布失败')
  } finally {
    publishing.value = false
  }
}

async function revokeNode(node) {
  if (!node || !node.meta) return
  const stageId = node.meta.stageId
  if (!stageId && !node.meta.releaseId) return
  try {
    await ElMessageBox.confirm(
      `确认撤回「${node.title}」的发布？撤回后学生旧链接立即失效。`,
      '撤回发布',
      { confirmButtonText: '确认撤回', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  try {
    if (stageId) {
      // 与预习大纲共用撤回入口：同时撤销发布记录与底层资料发布。
      const payload = { bindingId: Number(bindingId.value), stageIds: [Number(stageId)] }
      if (node.meta.publishedLessonId != null && node.meta.publishedLessonId !== '') {
        await withdrawPrestudyStages(node.meta.publishedLessonId, payload)
      } else {
        await withdrawPrestudyStage(stageId, payload)
      }
    } else {
      await revokeRelease(node.meta.releaseId, bindingId.value, '教师从课前时间轴撤回')
    }
    ElMessage.success('资料已撤回，学生端不再可见')
    await loadData()
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '撤回失败')
  }
}

const reuploadInput = ref(null)
const reuploadNode = ref(null)

function openReupload(node) {
  if (!node || !node.meta || !node.meta.resourceId) {
    ElMessage.warning('该环节没有可替换的资料')
    return
  }
  reuploadNode.value = node
  if (reuploadInput.value) {
    reuploadInput.value.value = ''
    reuploadInput.value.click()
  }
}

async function onReuploadFile(event) {
  const input = event.target
  const file = input && input.files && input.files[0]
  const node = reuploadNode.value
  if (!file || !node) return
  const data = new FormData()
  data.append('bindingId', String(bindingId.value))
  data.append('releaseSource', RELEASE_SOURCE.NONE)
  data.append('origin', RELEASE_SOURCE.PREPARE)
  data.append('file', file)
  try {
    const res = await createResourceVersion(node.meta.resourceId, data)
    const result = res.data || {}
    const ready = String(result.processingStatus || '').toUpperCase() === PROCESSING_STATUS.READY
    if (ready) {
      ElMessage.success('新版本已保存，可设置开放时间发布')
    } else {
      ElMessage.success('新版本已保存，可立即发布，转换完成后学生可见')
    }
    await loadData()
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '重新上传失败')
  } finally {
    if (input) input.value = ''
  }
}

/* ---------- 创建流程 ---------- */

const createVisible = ref(false)
const createKind = ref('quiz')
const createStep = ref(0)
const submitting = ref(false)
const materialKeyword = ref('')
const questionKeyword = ref('')

const createForm = reactive({
  title: '',
  instructions: '',
  lessonId: null,
  materialVersionIds: [],
  questionVersionIds: [],
  quizQuestionVersionId: null,
  quizTitle: '课前测验',
  durationSeconds: 900,
  privateNotes: '',
  markReady: true,
  opensAt: new Date(),
  closesAt: new Date(Date.now() + 3 * 86400000),
  answerOpensAt: new Date(Date.now() + 4 * 86400000),
  publishToStudents: true,
  publishUnitId: null
})

const createSteps = computed(() => (createKind.value === 'quiz'
  ? [
      { title: '资料与基本信息', hint: '名称 / 课次 / 资料版本' },
      { title: '选择题目', hint: '从题库导入' },
      { title: '设置时间', hint: '开放 / 截止 / 解析公布' },
      { title: '确认提交', hint: '核对发布内容' }
    ]
  : [
      { title: '选择资料版本', hint: '纳入备课包的课件' },
      { title: '选择题目', hint: '随堂题预设' },
      { title: '备课信息', hint: '课次 / 名称 / 私有备注' },
      { title: '确认提交', hint: '核对备课包内容' }
    ]))

const materialOptions = computed(() => (overview.value.materialVersions || []).map(item => ({
  value: Number(item.versionId),
  title: item.title || '未命名资料',
  versionNo: item.versionNo || 1,
  meta: `${item.mimeType || '文件'} · ${Number(item.pageCount || 0)} 页`
    + (item.createdAt ? ` · 上传于 ${formatTime(item.createdAt)}` : ''),
  search: `${item.title || ''} ${item.mimeType || ''}`.toLowerCase()
})))

const questionOptions = computed(() => (overview.value.questionVersions || []).map(item => ({
  value: Number(item.versionId),
  title: item.title || '未命名题目',
  meta: `${QUESTION_KIND_LABELS[item.questionKind] || item.questionKind || '题目'} · ${Number(item.maxScore || 0)} 分 · V${item.versionNo || 1}`,
  stem: item.stem || '',
  search: `${item.title || ''} ${item.stem || ''} ${QUESTION_KIND_LABELS[item.questionKind] || ''}`.toLowerCase()
})))

const lessonOptions = computed(() => (overview.value.lessons || []).map(item => ({
  value: Number(item.lessonId),
  label: `${item.title || '未命名课次'}${item.scheduledAt ? ` · ${formatTime(item.scheduledAt)}` : ''}`
})))

/** 小节选项：用于“向学生公布”时确定环节在预习大纲中的位置。 */
const sectionOptions = computed(() => {
  const units = overview.value.outline || []
  const byId = new Map(units.map(item => [String(item.unitId), item]))
  return units
    .filter(item => String(item.unitKind || '').toUpperCase() === 'SECTION')
    .map(item => {
      const parent = item.parentUnitId ? byId.get(String(item.parentUnitId)) : null
      return {
        value: Number(item.unitId),
        label: parent ? `${parent.title} · ${item.title}` : item.title
      }
    })
})

/** 默认选中今天的课次，没有则留空由教师选择。 */
function todayLessonId() {
  const todayKey = dayKeyOf(new Date())
  const match = (overview.value.lessons || [])
    .find(item => item.scheduledAt && dayKeyOf(item.scheduledAt) === todayKey)
  return match ? Number(match.lessonId) : null
}

/** 创建任务时把任务绑定为已发布的预习环节（不重复创建底层任务）。 */
async function bindCreatedTask(payload) {
  if (!bindingId.value || !payload || !payload.refId) return
  try {
    await bindPrestudyTask({
      bindingId: Number(bindingId.value),
      lessonId: Number(payload.lessonId),
      unitId: Number(payload.unitId),
      stageKind: payload.stageKind,
      refId: Number(payload.refId),
      title: payload.title || '',
      opensAt: payload.opensAt || null,
      closesAt: payload.closesAt || null
    })
    ElMessage.success('已向学生公布，可在学生端课前学习查看')
  } catch (e) {
    if (e && e.cancelled) return
    ElMessage.warning('任务已创建，但向学生公布失败：' + (e && e.message ? e.message : '请稍后在预习大纲中发布'))
  }
}

function requirePublishTarget(form) {
  if (!form.publishUnitId) {
    ElMessage.warning('向学生公布需要先选择所属小节')
    return false
  }
  if (!form.lessonId) {
    ElMessage.warning('向学生公布需要先选择关联课次')
    return false
  }
  return true
}

const filteredMaterials = computed(() => {
  const keyword = materialKeyword.value.trim().toLowerCase()
  if (!keyword) return materialOptions.value
  return materialOptions.value.filter(item => item.search.includes(keyword))
})

const filteredQuestions = computed(() => {
  const keyword = questionKeyword.value.trim().toLowerCase()
  if (!keyword) return questionOptions.value
  return questionOptions.value.filter(item => item.search.includes(keyword))
})

const confirmMaterials = computed(() =>
  materialOptions.value.filter(item => createForm.materialVersionIds.includes(item.value)))

const confirmQuestions = computed(() => {
  if (createKind.value === 'quiz') {
    return questionOptions.value.filter(item => createForm.questionVersionIds.includes(item.value))
  }
  return questionOptions.value.filter(item => item.value === createForm.quizQuestionVersionId)
})

const confirmRows = computed(() => {
  if (createKind.value === 'quiz') {
    const count = createForm.questionVersionIds.length
    return [
      ['环节名称', createForm.title || '未填写'],
      ['提交方式', count ? `整卷 ${count} 道题统一作答` : '纯资料导学（无题目）'],
      ['同步资料', `${createForm.materialVersionIds.length} 份`],
      ['导入题目', `${count} 道`],
      ['开放', formatTime(createForm.opensAt)],
      ['截止', formatTime(createForm.closesAt)],
      ['解析公布', formatTime(createForm.answerOpensAt)]
    ]
  }
  const lesson = lessonOptions.value.find(item => item.value === createForm.lessonId)
  return [
    ['备课包名称', createForm.title || '未填写'],
    ['关联课次', lesson ? lesson.label : '未选择'],
    ['纳入资料', `${createForm.materialVersionIds.length} 份`],
    ['随堂题预设', createForm.quizQuestionVersionId ? '已选择 1 道' : '不预设'],
    ['活动时长', `${Number(createForm.durationSeconds) || 0} 秒`],
    ['状态', createForm.markReady ? '可用方案' : '草稿']
  ]
})

function openCreate(kind) {
  if (!bindingId.value) {
    ElMessage.warning('请先选择课程与教学班')
    return
  }
  if (kind === 'plan' && !lessonOptions.value.length) {
    ElMessage.warning('当前教学班还没有课次，请先由教务侧维护课次后再保存备课包')
    return
  }
  createKind.value = kind
  const now = Date.now()
  Object.assign(createForm, {
    title: '',
    instructions: '',
    lessonId: kind === 'quiz' ? todayLessonId() : null,
    materialVersionIds: [],
    questionVersionIds: [],
    quizQuestionVersionId: null,
    quizTitle: '课前测验',
    durationSeconds: 900,
    privateNotes: '',
    markReady: true,
    opensAt: new Date(now),
    closesAt: new Date(now + (kind === 'quiz' ? 3 : 14) * 86400000),
    answerOpensAt: new Date(now + 4 * 86400000),
    publishToStudents: true,
    publishUnitId: null
  })
  materialKeyword.value = ''
  questionKeyword.value = ''
  createStep.value = 0
  createVisible.value = true
}

function selectAllMaterials() {
  createForm.materialVersionIds = filteredMaterials.value.map(item => item.value)
}

function selectAllQuestions() {
  createForm.questionVersionIds = filteredQuestions.value.map(item => item.value)
}

function validateCreateStep(step, silent) {
  const fail = message => {
    if (!silent) ElMessage.warning(message)
    return false
  }
  if (createKind.value === 'quiz') {
    if (step === 0 && !createForm.title.trim()) return fail('请填写环节名称')
    if (step === 2) {
      if (!createForm.opensAt) return fail('请选择开放时间')
      if (!createForm.closesAt) return fail('请选择截止时间')
      if (new Date(createForm.closesAt) <= new Date(createForm.opensAt)) return fail('截止时间必须晚于开放时间')
      if (!createForm.answerOpensAt) return fail('请选择解析公布时间')
      if (new Date(createForm.answerOpensAt) < new Date(createForm.closesAt)) return fail('解析公布时间不能早于截止时间')
    }
  } else if (step === 2) {
    if (!createForm.title.trim()) return fail('请填写备课包名称')
    if (!createForm.lessonId) return fail('请选择课次')
    if (Number(createForm.durationSeconds) < 60) return fail('答题时长不能少于 60 秒')
  }
  return true
}

function nextCreateStep() {
  if (!validateCreateStep(createStep.value, false)) return
  createStep.value = Math.min(createSteps.value.length - 1, createStep.value + 1)
}

function prevCreateStep() {
  createStep.value = Math.max(0, createStep.value - 1)
}

function validateAllSteps() {
  for (let index = 0; index < createSteps.value.length; index += 1) {
    if (!validateCreateStep(index, true)) {
      createStep.value = index
      validateCreateStep(index, false)
      return false
    }
  }
  return true
}

async function submitCreate() {
  if (!validateAllSteps()) return
  if (
    createKind.value === 'quiz'
    && !createForm.materialVersionIds.length
    && !createForm.questionVersionIds.length
  ) {
    createStep.value = 0
    ElMessage.warning('请至少选择一份资料或一道题目')
    return
  }
  if (createKind.value === 'quiz' && createForm.publishToStudents && !requirePublishTarget(createForm)) {
    createStep.value = 0
    return
  }
  submitting.value = true
  let published = 0
  let expected = 1
  try {
    if (createKind.value === 'quiz') {
      const base = {
        bindingId: Number(bindingId.value),
        lessonId: createForm.lessonId ? Number(createForm.lessonId) : null,
        title: createForm.title.trim(),
        instructions: createForm.instructions.trim(),
        opensAt: createForm.opensAt ? createForm.opensAt.toISOString() : null,
        closesAt: createForm.closesAt ? createForm.closesAt.toISOString() : null,
        answerOpensAt: createForm.answerOpensAt ? createForm.answerOpensAt.toISOString() : null,
        resourceVersionIds: createForm.materialVersionIds.map(Number)
      }
      const questionIds = createForm.questionVersionIds.map(Number)
      const body = {
        ...base,
        questionVersionIds: questionIds
      }
      const result = await createPreviewTask(body)
      published += 1
      const publishedCount = Number(result?.data?.itemCount ?? questionIds.length)
      if (result?.data?.idempotent) {
        ElMessage.info('相同的预习任务已存在，未重复创建')
      } else {
        ElMessage.success(publishedCount > 1
          ? `整卷已发布：${publishedCount} 道题统一作答，合计 ${result?.data?.totalScore ?? '—'} 分`
          : '预习习题环节已加入时间轴')
        if (createForm.publishToStudents && result?.data?.assignmentId) {
          await bindCreatedTask({
            lessonId: createForm.lessonId,
            unitId: createForm.publishUnitId,
            stageKind: 'QUIZ',
            refId: result.data.assignmentId,
            title: createForm.title.trim() || '课前测验',
            opensAt: createForm.opensAt ? createForm.opensAt.toISOString() : null,
            closesAt: createForm.closesAt ? createForm.closesAt.toISOString() : null
          })
        }
      }
    } else {
      const body = {
        bindingId: Number(bindingId.value),
        lessonId: createForm.lessonId ? Number(createForm.lessonId) : null,
        title: createForm.title.trim(),
        privateNotes: createForm.privateNotes.trim(),
        materialVersionIds: createForm.materialVersionIds.map(Number),
        quizQuestionVersionId: createForm.quizQuestionVersionId ? Number(createForm.quizQuestionVersionId) : null,
        quizTitle: createForm.quizTitle.trim(),
        durationSeconds: Number(createForm.durationSeconds) || 900,
        markReady: createForm.markReady
      }
      await createPlan(body)
      ElMessage.success('备课包已保存，可在「备课包」中查看')
    }
    createVisible.value = false
    selectedKey.value = ''
    await loadData()
  } catch (e) {
    if (e && e.cancelled) return
    const message = e && e.message ? e.message : '提交失败，请稍后重试'
    ElMessage.error(createKind.value === 'quiz' && published > 0
      ? `已发布 ${published} / ${expected} 个环节，剩余未发布：${message}`
      : message)
    if (published > 0) await loadData()
  } finally {
    submitting.value = false
  }
}

/* ---------- 创建资料阅读环节 ---------- */

const materialVisible = ref(false)
const materialSubmitting = ref(false)
const materialFileList = ref([])
const materialFile = ref(null)

const materialForm = reactive({
  title: '',
  opensAt: new Date(),
  closesAt: new Date(Date.now() + 7 * 86400000),
  source: 'existing',
  versionId: null,
  lessonId: null,
  publishToStudents: true,
  publishUnitId: null
})

function openMaterialCreate() {
  if (!bindingId.value) {
    ElMessage.warning('请先选择课程与教学班')
    return
  }
  const now = Date.now()
  Object.assign(materialForm, {
    title: '',
    opensAt: new Date(now),
    closesAt: new Date(now + 7 * 86400000),
    source: materialOptions.value.length ? 'existing' : 'upload',
    versionId: null,
    lessonId: todayLessonId(),
    publishToStudents: true,
    publishUnitId: null
  })
  materialFile.value = null
  materialFileList.value = []
  materialVisible.value = true
}

function onMaterialFileChange(file, files) {
  materialFile.value = file && file.raw ? file.raw : null
  materialFileList.value = files.slice(-1)
}

function onMaterialFileRemove() {
  materialFile.value = null
  materialFileList.value = []
}

function selectNodeByVersionId(versionId) {
  if (!versionId) return
  const key = `material-${versionId}`
  const hit = nodes.value.find(node => node.key === key || String(node.id) === String(versionId))
  if (hit) {
    selectedKey.value = hit.key
    detailVisible.value = true
    return
  }
  const byMeta = nodes.value.find(node => node.meta && String(node.meta.versionId) === String(versionId))
  if (byMeta) {
    selectedKey.value = byMeta.key
    detailVisible.value = true
  }
}

async function submitMaterialCreate() {
  if (!materialForm.opensAt) {
    ElMessage.warning('请选择开放时间')
    return
  }
  if (!materialForm.closesAt) {
    ElMessage.warning('请选择截止时间')
    return
  }
  if (new Date(materialForm.closesAt) <= new Date(materialForm.opensAt)) {
    ElMessage.warning('截止时间必须晚于开放时间')
    return
  }
  if (materialForm.source === 'existing' && !materialForm.versionId) {
    ElMessage.warning('请选择要发布的资料版本')
    return
  }
  if (materialForm.source === 'upload' && !materialFile.value) {
    ElMessage.warning('请选择要上传的文件')
    return
  }
  if (materialForm.publishToStudents && !requirePublishTarget(materialForm)) {
    return
  }
  const opensAt = materialForm.opensAt.toISOString()
  const closesAt = materialForm.closesAt.toISOString()
  materialSubmitting.value = true
  try {
    let versionId = materialForm.versionId ? Number(materialForm.versionId) : null
    let converting = false
    if (materialForm.source === 'upload') {
      const data = new FormData()
      data.append('bindingId', String(bindingId.value))
      data.append('releaseSource', RELEASE_SOURCE.NONE)
      data.append('origin', RELEASE_SOURCE.PREPARE)
      data.append('title', materialForm.title.trim())
      data.append('file', materialFile.value)
      const res = await createResource(data)
      const uploaded = res.data || {}
      // 上传后版本为 PENDING 也允许发布：学生端只读取 READY 版本，转换完成后自然可见。
      if (!uploaded.versionId) {
        ElMessage.warning(uploaded.processingMessage || '资料上传失败，请重试')
        return
      }
      converting = String(uploaded.processingStatus || '').toUpperCase() !== PROCESSING_STATUS.READY
      versionId = Number(uploaded.versionId)
    }
    await createRelease({
      bindingId: Number(bindingId.value),
      resourceVersionId: versionId,
      opensAt,
      closesAt,
      source: RELEASE_SOURCE.PREPARE
    })
    ElMessage.success(converting ? '资料阅读已发布，转换完成后学生可见' : '资料阅读环节已加入时间轴')
    if (materialForm.publishToStudents && versionId) {
      const boundTitle = materialForm.title.trim()
        || ((materialOptions.value.find(item => item.value === Number(versionId)) || {}).title)
        || '资料阅读'
      await bindCreatedTask({
        lessonId: materialForm.lessonId,
        unitId: materialForm.publishUnitId,
        stageKind: 'RESOURCE',
        refId: versionId,
        title: boundTitle,
        opensAt,
        closesAt
      })
    }
    materialVisible.value = false
    await loadData()
    selectNodeByVersionId(versionId)
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '发布失败，请稍后重试')
  } finally {
    materialSubmitting.value = false
  }
}

/* ---------- 讨论环节 ---------- */

const knowledgePointOptions = computed(() => {
  const seen = new Set()
  ;(overview.value.knowledgePoints || []).forEach(item => {
    const name = typeof item === 'string' ? item : (item && item.name)
    if (name && !seen.has(name)) seen.add(name)
  })
  return Array.from(seen)
})

const publishScopeOptions = [
  { value: 'CLASS', label: '本教学班' },
  { value: 'COURSE', label: '本课程全部教学班' }
]

const discussionVisible = ref(false)
const discussionFormSubmitting = ref(false)
const editingDiscussionId = ref(null)
const newFolderName = ref('')
const folderCreating = ref(false)
const discussionDetail = ref(null)
const discussionLoading = ref(false)
const discussionError = ref('')
const discussionActionLoading = ref(false)
const teacherPostContent = ref('')
const teacherReplyContent = ref('')
const replyTargetId = ref(null)
const discussionPostSubmitting = ref(false)
const scoreDrafts = reactive({})

const discussionForm = reactive({
  title: '',
  content: '',
  category: '',
  knowledgePoint: '',
  folderId: '',
  lessonId: null,
  publishScope: 'CLASS',
  opensAt: new Date(),
  closesAt: new Date(Date.now() + 7 * 86400000),
  allowAnonymous: true,
  allowReply: true,
  allowStudentTopic: true,
  scoreEnabled: false,
  scoreMax: 10,
  pinned: false,
  featured: false,
  publishToStudents: true,
  publishUnitId: null
})

const discussionMeta = computed(() => {
  if (discussionDetail.value) return discussionDetail.value
  return (selectedNode.value && selectedNode.value.meta) || {}
})

const discussionContent = computed(() => {
  const content = discussionMeta.value.content
  return content || '未填写讨论正文'
})

const discussionPinned = computed(() => Boolean(discussionMeta.value.pinned))
const discussionFeatured = computed(() => Boolean(discussionMeta.value.featured))
const discussionArchived = computed(() => {
  const state = String(discussionMeta.value.state || (selectedNode.value && selectedNode.value.state) || '').toUpperCase()
  const status = String(discussionMeta.value.status || '').toUpperCase()
  return state === 'ARCHIVED' || status === 'ARCHIVED'
})
const discussionScoreMax = computed(() => Number(discussionMeta.value.scoreMax || 100))

function postStamp(post) {
  const value = new Date((post && post.createdAt) || 0).getTime()
  return Number.isFinite(value) ? value : 0
}

const discussionPosts = computed(() => {
  const rows = (discussionDetail.value && discussionDetail.value.posts) || []
  return rows.slice()
    .sort((a, b) => postStamp(a) - postStamp(b))
    .map(post => Object.assign({}, post, {
      replies: (post.replies || []).slice().sort((a, b) => postStamp(a) - postStamp(b))
    }))
})

function postAuthor(post) {
  return post && post.anonymous ? '匿名同学' : ((post && post.authorName) || '学生')
}

function scoreOf(post) {
  const draft = scoreDrafts[post.postId]
  if (draft !== undefined && draft !== null) return draft
  return Number(post.myScore || 0)
}

async function loadDiscussionDetail(topicId) {
  discussionDetail.value = null
  discussionError.value = ''
  replyTargetId.value = null
  teacherReplyContent.value = ''
  Object.keys(scoreDrafts).forEach(key => delete scoreDrafts[key])
  if (!topicId || !bindingId.value) return
  discussionLoading.value = true
  try {
    const res = await getDiscussion(topicId, bindingId.value)
    if (String(selectedNode.value && selectedNode.value.id) !== String(topicId)) return
    discussionDetail.value = res.data || null
  } catch (e) {
    if (!e || !e.cancelled) discussionError.value = e && e.message ? e.message : '讨论内容加载失败'
  } finally {
    discussionLoading.value = false
  }
}

watch(selectedKey, key => {
  const node = nodeIndex.value[key]
  if (node && node.kind === 'DISCUSSION') {
    loadDiscussionDetail(node.id)
  } else {
    discussionDetail.value = null
    discussionError.value = ''
    replyTargetId.value = null
    teacherReplyContent.value = ''
  }
})

function openDiscussionCreate() {
  if (!bindingId.value) {
    ElMessage.warning('请先选择课程与教学班')
    return
  }
  const now = Date.now()
  editingDiscussionId.value = null
  Object.assign(discussionForm, {
    title: '',
    content: '',
    category: '',
    knowledgePoint: '',
    folderId: '',
    lessonId: todayLessonId(),
    publishScope: 'CLASS',
    opensAt: new Date(now),
    closesAt: new Date(now + 7 * 86400000),
    allowAnonymous: true,
    allowReply: true,
    allowStudentTopic: true,
    scoreEnabled: false,
    scoreMax: 10,
    pinned: false,
    featured: false,
    publishToStudents: true,
    publishUnitId: null
  })
  newFolderName.value = ''
  discussionVisible.value = true
}

function openDiscussionEdit(node) {
  if (!node) return
  const meta = node.meta || {}
  editingDiscussionId.value = meta.topicId || node.id
  Object.assign(discussionForm, {
    title: meta.title || '',
    content: meta.content || '',
    category: meta.category || '',
    knowledgePoint: meta.knowledgePoint || '',
    folderId: meta.folderId || '',
    lessonId: meta.lessonId || null,
    publishScope: meta.publishScope || 'CLASS',
    opensAt: meta.opensAt ? new Date(meta.opensAt) : new Date(),
    closesAt: meta.closesAt ? new Date(meta.closesAt) : null,
    allowAnonymous: Boolean(meta.allowAnonymous),
    allowReply: Boolean(meta.allowReply),
    allowStudentTopic: Boolean(meta.allowStudentTopic),
    scoreEnabled: Boolean(meta.scoreEnabled),
    scoreMax: Number(meta.scoreMax || 10),
    pinned: Boolean(meta.pinned),
    featured: Boolean(meta.featured)
  })
  discussionVisible.value = true
}

async function submitNewFolder() {
  const name = newFolderName.value.trim()
  if (!name) {
    ElMessage.warning('请输入文件夹名称')
    return
  }
  folderCreating.value = true
  try {
    await createDiscussionFolder({ bindingId: Number(bindingId.value), name })
    const res = await listDiscussionFolders(bindingId.value)
    discussionFolders.value = listRows(res.data)
    const created = discussionFolders.value.find(item => item.name === name)
    if (created) discussionForm.folderId = created.folderId
    newFolderName.value = ''
    ElMessage.success('文件夹已创建')
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '新建文件夹失败')
  } finally {
    folderCreating.value = false
  }
}

async function submitDiscussion() {
  if (!bindingId.value) {
    ElMessage.warning('请先选择课程与教学班')
    return
  }
  const title = discussionForm.title.trim()
  if (!title) {
    ElMessage.warning('请填写话题标题')
    return
  }
  const content = discussionForm.content.trim()
  if (!content) {
    ElMessage.warning('请填写讨论正文')
    return
  }
  if (!discussionForm.opensAt) {
    ElMessage.warning('请选择开放时间')
    return
  }
  const opensAt = new Date(discussionForm.opensAt)
  const closesAt = discussionForm.closesAt ? new Date(discussionForm.closesAt) : null
  if (closesAt && closesAt <= opensAt) {
    ElMessage.warning('截止时间必须晚于开放时间')
    return
  }
  if (!editingDiscussionId.value && discussionForm.publishToStudents && !requirePublishTarget(discussionForm)) {
    return
  }
  discussionFormSubmitting.value = true
  try {
    if (editingDiscussionId.value) {
      await updateStage({
        bindingId: Number(bindingId.value),
        kind: 'DISCUSSION',
        id: Number(editingDiscussionId.value),
        title,
        instructions: content,
        privateNotes: '',
        opensAt: opensAt.toISOString(),
        closesAt: closesAt ? closesAt.toISOString() : null,
        answerOpensAt: null
      })
      ElMessage.success('讨论环节设置已更新')
      discussionVisible.value = false
      await refreshDiscussionTopic()
      return
    }
    const res = await createDiscussion({
      bindingId: Number(bindingId.value),
      lessonId: discussionForm.lessonId ? Number(discussionForm.lessonId) : null,
      folderId: discussionForm.folderId ? Number(discussionForm.folderId) : null,
      title,
      content,
      category: discussionForm.category.trim(),
      knowledgePoint: discussionForm.knowledgePoint || '',
      publishScope: discussionForm.publishScope,
      opensAt: opensAt.toISOString(),
      closesAt: closesAt ? closesAt.toISOString() : null,
      allowAnonymous: discussionForm.allowAnonymous,
      allowAttachment: false,
      allowReply: discussionForm.allowReply,
      allowStudentTopic: discussionForm.allowStudentTopic,
      scoreEnabled: discussionForm.scoreEnabled,
      scoreMax: discussionForm.scoreEnabled ? Number(discussionForm.scoreMax) : null,
      pinned: discussionForm.pinned,
      featured: discussionForm.featured
    })
    const created = (res && res.data) || {}
    const topicId = created.topicId || created.id || null
    let discussionPublished = false
    if (topicId) {
      try {
        await discussionAction({
          bindingId: Number(bindingId.value),
          topicId: Number(topicId),
          postId: null,
          action: 'publish',
          value: null
        })
        discussionPublished = true
      } catch (err) {
        if (!err || !err.cancelled) {
          ElMessage.warning('话题已保存为草稿，发布未成功：' + (err && err.message ? err.message : '请稍后重试'))
        }
      }
    }
    if (discussionPublished && discussionForm.publishToStudents) {
      await bindCreatedTask({
        lessonId: discussionForm.lessonId,
        unitId: discussionForm.publishUnitId,
        stageKind: 'DISCUSSION',
        refId: topicId,
        title,
        opensAt: opensAt.toISOString(),
        closesAt: closesAt ? closesAt.toISOString() : null
      })
    }
    ElMessage.success('讨论环节已加入时间轴')
    discussionVisible.value = false
    await loadData()
    if (topicId && nodes.value.some(item => item.kind === 'DISCUSSION' && String(item.id) === String(topicId))) {
      selectedKey.value = `discussion-${topicId}`
    }
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '保存讨论环节失败')
  } finally {
    discussionFormSubmitting.value = false
  }
}

async function refreshDiscussionTopic() {
  const node = selectedNode.value
  const topicId = node && node.kind === 'DISCUSSION' ? node.id : null
  await loadData()
  if (topicId && nodes.value.some(item => item.kind === 'DISCUSSION' && String(item.id) === String(topicId))) {
    selectedKey.value = `discussion-${topicId}`
  }
}

async function runDiscussionAction(action, { postId = null, value = null, success = '操作成功', confirm = '' } = {}) {
  const node = selectedNode.value
  if (!node || node.kind !== 'DISCUSSION') return
  if (confirm) {
    try {
      await ElMessageBox.confirm(confirm, '确认操作', {
        confirmButtonText: '确认',
        cancelButtonText: '取消',
        type: 'warning'
      })
    } catch (_) {
      return
    }
  }
  discussionActionLoading.value = true
  try {
    await discussionAction({
      bindingId: Number(bindingId.value),
      topicId: Number(node.id),
      postId: postId ? Number(postId) : null,
      action,
      value
    })
    ElMessage.success(success)
    await refreshDiscussionTopic()
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '操作失败')
  } finally {
    discussionActionLoading.value = false
  }
}

function toggleDiscussionPin() {
  runDiscussionAction(discussionPinned.value ? 'unpin' : 'pin', {
    success: discussionPinned.value ? '已取消置顶' : '已置顶'
  })
}

function toggleDiscussionFeature() {
  runDiscussionAction(discussionFeatured.value ? 'unfeature' : 'feature', {
    success: discussionFeatured.value ? '已取消精华' : '已设为精华'
  })
}

function setDiscussionArchive(action) {
  runDiscussionAction(action, {
    success: action === 'archive' ? '讨论已归档' : '讨论已恢复',
    confirm: action === 'archive' ? '归档后学生端不再显示该讨论，确认归档？' : ''
  })
}

async function submitDiscussionPost(parentPostId, content) {
  const node = selectedNode.value
  const text = String(content || '').trim()
  if (!node || node.kind !== 'DISCUSSION') return
  if (!text) {
    ElMessage.warning('请输入内容')
    return
  }
  discussionPostSubmitting.value = true
  try {
    await createDiscussionPost(node.id, {
      bindingId: Number(bindingId.value),
      topicId: Number(node.id),
      parentPostId: parentPostId ? Number(parentPostId) : null,
      content: text,
      anonymous: false,
      attachmentName: null,
      attachmentUrl: null
    })
    ElMessage.success(parentPostId ? '回复已发布' : '帖子已发布')
    await refreshDiscussionTopic()
    return true
  } catch (e) {
    if (!e || !e.cancelled) ElMessage.error(e && e.message ? e.message : '发布失败')
    return false
  } finally {
    discussionPostSubmitting.value = false
  }
}

async function submitTeacherPost() {
  const ok = await submitDiscussionPost(null, teacherPostContent.value)
  if (ok) teacherPostContent.value = ''
}

async function submitTeacherReply(post) {
  const ok = await submitDiscussionPost(post.postId, teacherReplyContent.value)
  if (ok) {
    teacherReplyContent.value = ''
    replyTargetId.value = null
  }
}

function startDiscussionReply(post) {
  replyTargetId.value = post.postId
  teacherReplyContent.value = ''
}

function cancelDiscussionReply() {
  replyTargetId.value = null
  teacherReplyContent.value = ''
}

function removeDiscussionPost(post) {
  runDiscussionAction('remove-post', {
    postId: post.postId,
    success: '帖子已删除',
    confirm: '确认删除该帖子？删除后学生端不再显示。'
  })
}

function submitPostScore(post) {
  const value = Number(scoreDrafts[post.postId] !== undefined
    ? scoreDrafts[post.postId]
    : (post.myScore || 0))
  if (!Number.isFinite(value) || value < 0) {
    ElMessage.warning('请输入有效分数')
    return
  }
  runDiscussionAction('score', { postId: post.postId, value, success: '评分已保存' })
}
</script>

<style scoped>
.group3-prepare {
  padding-bottom: 24px;
}
.mb8 {
  margin-bottom: 12px;
}
.prepare-head {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 12px;
}
.prepare-title {
  margin: 0;
  font-size: 22px;
  color: #303133;
}
.prepare-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.history-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.history-list :deep(.el-radio) {
  width: 100%;
  height: auto;
  margin-right: 0;
  padding: 8px 12px;
  align-items: flex-start;
}
.history-list :deep(.el-radio__label) {
  display: flex;
  flex-direction: column;
  gap: 2px;
  white-space: normal;
}
.history-label {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  color: #303133;
}
.stat-row {
  margin-bottom: 4px;
}
.stat-card {
  margin-bottom: 12px;
  border-radius: 6px;
}
.stat-card.warn {
  border-color: #f3d19e;
  background: #fdf6ec;
}
.stat-label {
  font-size: 14px;
  color: #909399;
}
.stat-value {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 600;
  color: #303133;
}
.panel {
  border-radius: 6px;
  margin-bottom: 16px;
}
.panel-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.panel-title {
  font-weight: 600;
  color: #303133;
  font-size: 16px;
}
.panel-tools {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}
.edu-hint {
  font-size: 14px;
  color: #909399;
}
.removed-hint {
  margin: 0 0 10px;
}
.removed-title {
  margin-left: 8px;
  font-weight: 600;
  color: #303133;
}
.removed-sub {
  margin-top: 2px;
  font-size: 12px;
  color: #909399;
}
.removed-detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  color: #303133;
}
.removed-detail-label {
  margin: 14px 0 4px;
  font-size: 13px;
  font-weight: 600;
  color: #606266;
}
.removed-detail-text {
  margin: 0;
  font-size: 13px;
  color: #303133;
  white-space: pre-wrap;
  word-break: break-word;
}
.removed-detail-tip {
  margin: 14px 0 0;
  font-size: 12px;
  color: #909399;
}
.removed-stems {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
  color: #303133;
}
.removed-stems li + li {
  margin-top: 4px;
}
.plan-packages-hint {
  margin: 0 0 10px;
}
.plan-title {
  color: #303133;
}
.plan-detail {
  padding: 4px 12px 8px;
}
.timeline {
  max-height: 760px;
  overflow-y: auto;
  padding-right: 4px;
}
.day-group + .day-group {
  margin-top: 16px;
}
.day-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  color: #303133;
  font-size: 15px;
}
.day-head strong {
  font-size: 16px;
}
.day-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #409eff;
}
.day-count {
  font-size: 14px;
  color: #909399;
}
.day-progress {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  cursor: help;
}
.day-progress-bar {
  width: 110px;
}
.day-progress-text {
  font-size: 14px;
  color: #606266;
}
.day-progress-text.muted {
  color: #c0c4cc;
}
.tl-item {
  display: grid;
  grid-template-columns: 158px 16px 1fr;
  gap: 10px;
  margin-bottom: 12px;
}
.tl-time {
  text-align: right;
  padding-top: 8px;
  color: #606266;
}
.tl-time strong {
  display: block;
  font-size: 14px;
}
.tl-time span {
  font-size: 13px;
  color: #909399;
}
.tl-remaining {
  height: 18px;
  line-height: 18px;
  margin: 0;
  font-size: 12px;
  color: #909399;
  text-align: right;
  white-space: nowrap;
}
.tl-remaining.urgent {
  color: #f56c6c;
}
.tl-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  margin-top: 10px;
  margin-left: 2px;
  background: #c0c4cc;
}
.tl-dot.tone-blue {
  background: #409eff;
}
.tl-dot.tone-teal {
  background: #13c2c2;
}
.tl-dot.tone-purple {
  background: #8b5cf6;
}
.tl-dot.tone-amber {
  background: #e6a23c;
}
.tl-dot.tone-slate {
  background: #909399;
}
.tl-card {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  column-gap: 16px;
  align-items: start;
  border: 1px solid #ebeef5;
  border-left: 4px solid #c0c4cc;
  border-radius: 8px;
  padding: 14px 16px;
  background: #fff;
  cursor: pointer;
  transition: box-shadow 0.2s, border-color 0.2s;
}
.tl-main {
  grid-column: 1;
  min-width: 0;
}
.tl-side {
  grid-column: 2;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
  min-width: 0;
}
.tl-card:hover {
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.08);
}
.tl-card.active {
  border-color: #409eff;
  background: #f5f9ff;
}
.tl-card.tone-blue {
  border-left-color: #409eff;
}
.tl-card.tone-teal {
  border-left-color: #13c2c2;
}
.tl-card.tone-purple {
  border-left-color: #8b5cf6;
}
.tl-card.tone-amber {
  border-left-color: #e6a23c;
}
.tl-card.tone-slate {
  border-left-color: #909399;
}
.tl-card-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: nowrap;
  overflow: hidden;
  height: 24px;
}
.tl-card-head > * {
  flex: 0 0 auto;
}
.tl-seq {
  font-size: 13px;
  color: #606266;
}
.tl-seq.muted {
  color: #c0c4cc;
}
.tl-title {
  margin-top: 8px;
  font-size: 16px;
  font-weight: 600;
  line-height: 24px;
  color: #303133;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.tl-subtitle {
  margin-top: 4px;
  height: 18px;
  line-height: 18px;
  font-size: 13px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tl-ideology {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 24px;
  flex-wrap: nowrap;
  overflow: hidden;
}
.tl-more {
  flex: 0 0 auto;
  font-size: 12px;
  color: #909399;
}
.tl-ideology-label {
  font-size: 13px;
  font-weight: 600;
  color: #b45309;
  background: #fdf6ec;
  border: 1px solid #f5dab1;
  border-radius: 4px;
  padding: 0 8px;
  line-height: 22px;
}
.tl-actions {
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 14px;
  min-height: 24px;
  overflow-x: auto;
  overflow-y: hidden;
  scrollbar-width: none;
}
.tl-actions::-webkit-scrollbar {
  display: none;
}
@media (max-width: 1200px) {
  .tl-card {
    grid-template-columns: minmax(0, 1fr);
  }
  .tl-main {
    grid-column: 1;
  }
  .tl-side {
    grid-column: 1;
    flex-direction: row;
    align-items: center;
    gap: 12px;
  }
  .tl-remaining {
    margin-left: auto;
  }
}
.stage-track {
  background: #fafafa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px 12px;
}
.stage-track-label {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.stage-track-label strong {
  color: #303133;
  font-size: 14px;
}
.stage-track-label span {
  color: #909399;
  font-size: 12px;
}
.stage-group + .stage-group {
  margin-top: 10px;
}
.stage-group-label {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}
.stage-group-label strong {
  font-size: 13px;
  color: #606266;
}
.stage-group-label span {
  font-size: 12px;
  color: #909399;
}
.stage-track-steps {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.stage-step {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  text-align: left;
  max-width: 240px;
}
.stage-step.active {
  border-color: #409eff;
  background: #ecf5ff;
}
.stage-step-no {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #fff;
  background: #c0c4cc;
  flex: none;
}
.stage-step.tone-blue .stage-step-no {
  background: #409eff;
}
.stage-step.tone-purple .stage-step-no {
  background: #8b5cf6;
}
.stage-step.tone-teal .stage-step-no {
  background: #13c2c2;
}
.stage-step-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.stage-step-text strong {
  font-size: 12px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.stage-step-text small {
  font-size: 11px;
  color: #909399;
}
.detail-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}
.detail-rows {
  margin-top: 10px;
}
.detail-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px dashed #ebeef5;
  font-size: 13px;
}
.detail-row span {
  color: #909399;
}
.detail-row strong {
  color: #303133;
  font-weight: 500;
  text-align: right;
}
.detail-section h4 {
  margin: 0 0 8px;
  font-size: 14px;
  color: #303133;
}
.question-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.question-row {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  font-size: 13px;
  color: #606266;
}
.q-no {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: #f0f2f5;
  color: #909399;
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.plan-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 8px;
}
.plan-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  color: #606266;
}
.detail-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin: 12px 0 8px;
}
.preview-body {
  min-height: 160px;
}
.preview-note {
  padding: 24px 0;
  text-align: center;
  color: #606266;
  font-size: 14px;
}
.preview-box {
  display: flex;
  justify-content: center;
  background: #f5f7fa;
  border-radius: 6px;
  padding: 8px;
}
.preview-box img,
.preview-box video {
  max-width: 100%;
  max-height: 68vh;
  object-fit: contain;
}
.preview-nav {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 10px;
}
.create-steps {
  margin-bottom: 18px;
}
.create-panel {
  min-height: 220px;
}
.picker-lead {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 8px 0;
  flex-wrap: wrap;
}
.picker-lead strong {
  font-size: 14px;
  color: #303133;
}
.picker-lead span {
  font-size: 12px;
  color: #909399;
}
.picker {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px;
}
.picker-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.picker-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}
.picker-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 320px;
  overflow-y: auto;
}
.picker-item {
  width: 100%;
  height: auto;
  margin: 0;
  padding: 8px 10px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  align-items: flex-start;
}
.picker-item :deep(.el-checkbox__label),
.picker-item :deep(.el-radio__label) {
  width: 100%;
  white-space: normal;
}
.picker-item-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.picker-item-title {
  font-size: 13px;
  color: #303133;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.picker-item-meta {
  font-size: 12px;
  color: #909399;
}
.picker-item-desc {
  font-size: 12px;
  color: #606266;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 10px;
}
.summary-grid > div {
  background: #fafafa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px 12px;
}
.summary-grid span {
  display: block;
  font-size: 12px;
  color: #909399;
}
.summary-grid strong {
  display: block;
  margin-top: 4px;
  font-size: 14px;
  color: #303133;
}
.summary-list {
  margin-top: 12px;
  font-size: 13px;
  color: #606266;
}
.summary-list ul {
  margin: 6px 0 0;
  padding-left: 18px;
}
.summary-list li {
  line-height: 1.8;
}
.download-anchor {
  display: none;
}
.hidden-file {
  display: none;
}
.node-list {
  max-height: 760px;
}
.list-title-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.list-title {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}
.list-subtitle {
  margin-top: 2px;
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.node-list :deep(.el-table__row) {
  cursor: pointer;
}
.discussion-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.discussion-section-head h4 {
  margin: 0;
}
.discussion-section-tools {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.discussion-body {
  margin: 0;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
  white-space: pre-wrap;
  word-break: break-word;
}
.discussion-setting-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 8px;
}
.discussion-composer {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px;
  background: #fafafa;
  margin-bottom: 12px;
}
.discussion-composer-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}
.discussion-posts {
  min-height: 60px;
}
.discussion-post {
  border-bottom: 1px dashed #ebeef5;
  padding: 10px 0;
}
.discussion-post:last-child {
  border-bottom: none;
}
.discussion-post-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.discussion-post-head strong {
  font-size: 13px;
  color: #303133;
}
.discussion-post-body {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
  white-space: pre-wrap;
  word-break: break-word;
}
.discussion-post-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 6px;
}
.discussion-attachment {
  margin-top: 4px;
  font-size: 13px;
}
.discussion-replies {
  margin: 8px 0 0 14px;
  padding-left: 10px;
  border-left: 2px solid #ebeef5;
}
.discussion-reply {
  padding: 4px 0;
}
.discussion-reply-box {
  margin-top: 8px;
  padding: 8px;
  background: #fafafa;
  border-radius: 6px;
}
.discussion-folder-row {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  flex-wrap: wrap;
}
.discussion-switches {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}
@media (max-width: 768px) {
  .discussion-section-tools {
    width: 100%;
  }
  .discussion-post-actions {
    gap: 8px;
  }
}
.ideology-chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}
.ideology-note {
  font-size: 13px;
  line-height: 1.7;
  color: #4b5563;
  padding: 4px 0;
}
.ideology-editor {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 12px;
}
.ideology-editor-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-bottom: 12px;
  border-bottom: 1px dashed #e5e7eb;
}
.ideology-editor-row:last-child {
  border-bottom: none;
}
</style>
