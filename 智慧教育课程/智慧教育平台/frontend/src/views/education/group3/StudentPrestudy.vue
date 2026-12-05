<template>
  <div class="g3-student-page">
    <Group3ContextBar
      v-if="!contextBindingId"
      :list="list"
      :binding-id="bindingId"
      :loading="loading"
      :error="error"
      @select="handleSelect"
      @refresh="refresh"
    />

    <el-empty v-if="!bindingId" description="暂无在修课程，请联系任课教师确认教学班成员关系" />

    <template v-else>
      <div class="g3-page-head">
        <div class="g3-title-block">
          <h2>课前学习</h2>
          <el-tag
            v-if="lessonDisplayLabel"
            size="small"
            :type="isHistoryLesson ? 'info' : 'success'"
            effect="plain"
          >
            {{ lessonDisplayLabel }} · {{ isHistoryLesson ? '历史课次' : '本堂课' }}
          </el-tag>
        </div>
        <el-button @click="openHistory">选择课次</el-button>
      </div>

      <StudentProgressBoard :binding-id="bindingId" />

      <el-alert v-if="loadError" :title="loadError" type="warning" show-icon :closable="false" class="g3-gap" />

      <el-card shadow="never" class="g3-timeline-panel">
        <template #header>
          <div class="g3-panel-head">
            <span class="g3-panel-title">课次环节</span>
            <span class="g3-hint">按课次查看环节</span>
          </div>
        </template>
        <div v-loading="loadingList">
          <div v-if="timelineItems.length" class="timeline">
            <div v-for="node in timelineItems" :key="node.key" class="tl-item">
              <div class="tl-time">
                <strong>{{ formatDateTime(node.opensAt) }}</strong>
                <span>{{ node.closesAt ? '至 ' + formatDateTime(node.closesAt) : '开放' }}</span>
              </div>
              <div class="tl-dot" :class="'tone-' + kindOf(node).tone"></div>
              <div
                class="tl-card"
                :class="['tone-' + kindOf(node).tone, { active: node.key === selectedKey, locked: node.state !== 'OPEN' }]"
                role="button"
                tabindex="0"
                @click="openNode(node)"
                @keyup.enter="openNode(node)"
              >
                <div class="tl-main">
                  <div class="tl-card-head">
                    <el-tag size="small" effect="plain">
                      {{ kindOf(node).icon }} {{ kindOf(node).label }}
                    </el-tag>
                    <span class="tl-seq" :class="{ muted: !node.seq }">{{ seqText(node) }}</span>
                    <el-tag size="small" :type="stateTagType(node.state)">{{ studentStateLabel(node.state) }}</el-tag>
                    <el-tag v-if="node.kind === 'QUIZ' && node.meta.submitted" size="small" type="success" effect="plain">
                      已提交
                    </el-tag>
                    <el-tag v-if="node.chapterTitle" class="tl-chapter" size="small" type="info" effect="plain">
                      {{ node.chapterTitle }}<template v-if="node.sectionTitle"> · {{ node.sectionTitle }}</template>
                    </el-tag>
                  </div>
                  <div class="tl-title">{{ node.title }}</div>
                  <div class="tl-subtitle">{{ subtitleOf(node) }}</div>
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
                    <el-button link type="primary" @click="openNode(node)">{{ actionLabel(node) }}</el-button>
                  </div>
                  <div class="tl-remaining" :class="{ urgent: node.closesAt && isUrgentClose(node.closesAt) }">
                    {{ node.closesAt ? remainingText(node.closesAt) : '' }}
                  </div>
                </div>
              </div>
            </div>
          </div>
          <el-empty
            v-else-if="!loadingList"
            :description="lessons.length ? '该课次暂无预习环节' : '教师尚未在大纲的章节下安排预习环节'"
            :image-size="90"
          />
        </div>
      </el-card>

    <el-dialog v-model="historyVisible" title="选择课次" width="440px" append-to-body>
      <p class="g3-hint">选择一个课次，确定后只显示该课次的预习环节。</p>
      <el-radio-group v-model="historyDraftKey" class="g3-history-list">
        <el-radio v-for="item in lessonGroups" :key="item.key" :value="item.key" border>
          <span class="g3-history-label">
            {{ item.title }}
            <el-tag v-if="item.key === currentLessonId" size="small" type="success">本堂课</el-tag>
          </span>
          <span class="g3-hint">{{ item.label }} · {{ item.total }} 个环节</span>
        </el-radio>
      </el-radio-group>
      <el-empty v-if="!lessonGroups.length" description="暂无可选择的课次" :image-size="60" />
      <template #footer>
        <el-button @click="historyVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!historyDraftKey" @click="applyHistoryLesson">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="detailVisible"
      width="min(920px, 94vw)"
      top="6vh"
      append-to-body
      class="g3-detail-dialog"
    >
          <el-card v-if="selectedNode && selectedNode.kind === 'QUIZ'" shadow="never" class="g3-detail">
            <template #header>
              <div class="g3-detail-head">
                <span class="g3-kind">预习习题</span>
                <el-tag size="small" effect="plain">{{ seqText(selectedNode) }}</el-tag>
                <el-tag size="small" :type="stateTagType(detailState)">{{ stateLabel(detailState) }}</el-tag>
                <el-button
                  class="g3-enter-study"
                  size="small"
                  type="primary"
                  plain
                  @click="showIndependent = true"
                >
                  独立作答
                </el-button>
              </div>
            </template>

            <div v-loading="detailLoading" class="g3-detail-body">
              <el-alert v-if="detailError" :title="detailError" type="error" show-icon :closable="false" class="g3-gap">
                <el-button size="small" @click="loadDetail(selectedNode)">重试</el-button>
              </el-alert>

              <template v-else-if="detail">
                <h3 class="g3-detail-title">{{ detail.title }}</h3>
                <p class="g3-hint g3-detail-time">
                  开放：{{ formatTime(detail.opensAt) }} 至 {{ formatTime(detail.closesAt) }}
                </p>

                <el-alert
                  v-if="detail.instructions"
                  :title="detail.instructions"
                  type="info"
                  :closable="false"
                  class="g3-gap"
                />

                <div v-if="ideologyPoints.length" class="g3-ideology-block">
                  <div class="g3-ideology-head">思政融入</div>
                  <div v-for="point in ideologyPoints" :key="point.categoryId" class="g3-ideology-row">
                    <el-tag size="small" type="warning" effect="plain">{{ point.categoryName }}</el-tag>
                    <span v-if="point.note">{{ point.note }}</span>
                  </div>
                </div>

                <el-alert
                  v-if="!canSubmit && !detail.submitted"
                  :title="blockReason"
                  type="warning"
                  show-icon
                  :closable="false"
                  class="g3-gap"
                />

                <el-empty v-if="detail.state === 'UPCOMING'" description="任务尚未开放" :image-size="80" />
                <el-empty
                  v-else-if="!items.length"
                  description="本任务没有题目，可先阅读课程资料"
                  :image-size="80"
                />

                <div v-for="(item, index) in items" :key="item.assignmentItemId" class="g3-question">
                  <div class="g3-question-stem">
                    <span class="g3-q-no">{{ index + 1 }}</span>
                    <span>{{ item.prompt || item.stem }}</span>
                    <el-tag size="small" effect="plain" type="info">{{ questionKindLabel(item.questionKind) }}</el-tag>
                  </div>

                  <template v-if="!detail.submitted">
                    <el-radio-group
                      v-if="item.questionKind === 'SINGLE'"
                      v-model="answers[String(item.assignmentItemId)]"
                      :disabled="!canSubmit"
                      class="g3-options"
                    >
                      <el-radio
                        v-for="(option, optionIndex) in optionsOf(item)"
                        :key="optionIndex"
                        :value="optionIndex"
                        class="g3-option"
                      >
                        {{ option }}
                      </el-radio>
                    </el-radio-group>

                    <el-radio-group
                      v-else-if="item.questionKind === 'TRUE_FALSE'"
                      v-model="answers[String(item.assignmentItemId)]"
                      :disabled="!canSubmit"
                      class="g3-options"
                    >
                      <el-radio :value="0" class="g3-option">正确</el-radio>
                      <el-radio :value="1" class="g3-option">错误</el-radio>
                    </el-radio-group>

                    <el-checkbox-group
                      v-else-if="item.questionKind === 'MULTIPLE'"
                      v-model="answers[String(item.assignmentItemId)]"
                      :disabled="!canSubmit"
                      class="g3-options"
                    >
                      <el-checkbox
                        v-for="(option, optionIndex) in optionsOf(item)"
                        :key="optionIndex"
                        :value="optionIndex"
                        class="g3-option"
                      >
                        {{ option }}
                      </el-checkbox>
                    </el-checkbox-group>

                    <el-input
                      v-else
                      v-model="answers[String(item.assignmentItemId)]"
                      type="textarea"
                      :rows="3"
                      :disabled="!canSubmit"
                      placeholder="填写你的回答"
                    />
                  </template>

                  <div v-if="item.answerVisible && item.answer" class="g3-feedback">
                    <div><strong>参考答案：</strong>{{ formatAnswer(item.answer, item.questionKind) }}</div>
                    <div v-if="item.explanation"><strong>解析：</strong>{{ item.explanation }}</div>
                  </div>
                </div>

                <div v-if="items.length && !detail.submitted" class="g3-submit">
                  <el-button type="primary" :loading="submitting" :disabled="!canSubmit" @click="handleSubmit">
                    提交预习
                  </el-button>
                  <span class="g3-hint">
                    {{ canSubmit
                      ? '提交后不可重复提交；参考答案按教师设置的公布时间显示。'
                      : '按钮按当前开放窗口禁用，这不是页面故障，原因见上方提示。' }}
                  </span>
                </div>

                <el-alert
                  v-if="detail.submitted"
                  type="success"
                  :closable="false"
                  show-icon
                  class="g3-gap g3-submitted"
                  :title="submittedTitle"
                  :description="detail.answerVisible ? '参考答案与解析已公布。' : '参考答案将在教师设置的公布时间显示。'"
                />

                <p v-if="detail.answerVisible && detail.answerVisibleAt" class="g3-hint">
                  解析公布时间：{{ formatTime(detail.answerVisibleAt) }}
                </p>

                <template v-if="detail.resources && detail.resources.length">
                  <el-divider content-position="left">本班当前开放资料</el-divider>
                  <div class="g3-resource-links">
                    <el-button
                      v-for="resource in detail.resources"
                      :key="resource.versionId"
                      size="small"
                      :loading="downloadingId === resource.versionId"
                      @click="downloadResource(resource)"
                    >
                      {{ resource.title }} · V{{ resource.versionNumber || resource.versionNo }}
                    </el-button>
                  </div>
                </template>
              </template>

              <el-empty v-else description="正在加载任务" :image-size="80" />
            </div>
          </el-card>

          <el-card v-else-if="selectedNode" shadow="never" class="g3-detail">
            <template #header>
              <div class="g3-detail-head">
                <span class="g3-kind">{{ selectedNode.kind === 'DISCUSSION' ? '讨论环节' : '资料阅读' }}</span>
                <el-tag size="small" effect="plain">{{ seqText(selectedNode) }}</el-tag>
                <el-tag size="small" :type="stateTagType(selectedNode.state)">{{ stateLabel(selectedNode.state) }}</el-tag>
                <el-button
                  v-if="selectedNode.kind === 'MATERIAL'"
                  size="small"
                  type="primary"
                  plain
                  @click="openMaterial(selectedNode)"
                >
                  打开资料
                </el-button>
                <el-button
                  v-else
                  size="small"
                  type="primary"
                  plain
                  @click="openDiscussionTopic(selectedNode.meta && selectedNode.meta.topicId, selectedNode.id)"
                >
                  进入讨论
                </el-button>
              </div>
            </template>
            <h3 class="g3-detail-title">{{ selectedNode.title }}</h3>
            <p class="g3-hint">
              开放：{{ formatTime(selectedNode.opensAt) }} 至 {{ formatTime(selectedNode.closesAt) }}
            </p>
            <p v-if="selectedNode.subtitle" class="g3-hint">{{ selectedNode.subtitle }}</p>
            <div v-if="selectedNode.tags && selectedNode.tags.length" class="g3-material-tags">
              <el-tag v-for="(tag, index) in selectedNode.tags" :key="index" size="small" effect="plain">{{ tag }}</el-tag>
            </div>
          </el-card>

          <el-card v-else shadow="never" class="g3-detail">
            <template #header><span>环节详情</span></template>
            <el-empty description="选择一个环节" :image-size="90">
              <p class="g3-hint">预习任务可逐题作答、提交并查看允许公开的反馈；资料与讨论可直接查看。</p>
            </el-empty>
          </el-card>
    </el-dialog>
    </template>

    <el-dialog
      v-model="materialVisible"
      :title="materialNode ? materialNode.title : '资料阅读'"
      width="860px"
      append-to-body
      class="g3-material-dialog"
    >
      <div v-loading="materialLoading" class="g3-material-body">
        <el-alert
          v-if="materialError"
          :title="materialError"
          type="error"
          show-icon
          :closable="false"
          class="g3-gap"
        >
          <el-button size="small" @click="materialNode && openMaterial(materialNode)">重试</el-button>
        </el-alert>
        <template v-else>
          <p v-if="materialNode" class="g3-hint g3-material-meta">
            开放：{{ formatTime(materialNode.opensAt) }} 至 {{ formatTime(materialNode.closesAt) }}
            <span v-if="materialNode.meta">· V{{ materialNode.meta.versionNo || 1 }} · {{ Number(materialNode.meta.pageCount || 0) }} 页</span>
          </p>
          <div v-if="ideologyPoints.length" class="g3-ideology-block">
            <div class="g3-ideology-head">思政融入</div>
            <div v-for="point in ideologyPoints" :key="point.categoryId" class="g3-ideology-row">
              <el-tag size="small" type="warning" effect="plain">{{ point.categoryName }}</el-tag>
              <span v-if="point.note">{{ point.note }}</span>
            </div>
          </div>
          <div v-if="materialVideoUrl" class="g3-material-video">
            <video :src="materialVideoUrl" controls />
          </div>
          <div v-else-if="materialPages.length" class="g3-material-pages">
            <img
              v-for="(url, index) in materialPages"
              :key="index"
              :src="url"
              :alt="`第 ${index + 1} 页`"
            />
          </div>
          <el-empty
            v-else-if="!materialLoading"
            description="该资料暂无可预览页面，可下载查看"
            :image-size="80"
          />
        </template>
      </div>
      <template #footer>
        <el-button @click="materialVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :loading="downloadingId === (materialNode && materialNode.meta && materialNode.meta.versionId)"
          @click="downloadMaterial"
        >
          下载资料
        </el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="showIndependent"
      size="92%"
      direction="rtl"
      :with-header="false"
      :modal="false"
      append-to-body
      class="g3-study-drawer"
    >
      <div class="g3-independent-head">
        <el-button size="small" @click="showIndependent = false">← 返回</el-button>
        <el-button
          size="small"
          :disabled="!indepPrevNode"
          @click="jumpIndep(indepPrevNode)"
        >上一个任务</el-button>
        <el-tag size="default" effect="plain">
          {{ seqText(selectedNode || indepCurrentNode) }}
        </el-tag>
        <span class="g3-independent-title">
          {{ (selectedNode || indepCurrentNode) ? (selectedNode || indepCurrentNode).title : '—' }}
        </span>
        <el-button
          size="small"
          :disabled="!indepNextNode"
          @click="jumpIndep(indepNextNode)"
        >下一个任务</el-button>
      </div>

      <div v-if="detail" class="g3-independent-body">
        <div v-loading="detailLoading" class="g3-detail-body">
          <el-alert v-if="detailError" :title="detailError" type="error" show-icon :closable="false" class="g3-gap">
            <el-button size="small" @click="loadDetail(selectedNode)">重试</el-button>
          </el-alert>

          <template v-else>
            <h3 class="g3-detail-title">{{ detail.title }}</h3>
            <p class="g3-hint g3-detail-time">
              开放：{{ formatTime(detail.opensAt) }} 至 {{ formatTime(detail.closesAt) }}
            </p>

            <el-alert
              v-if="detail.instructions"
              :title="detail.instructions"
              type="info"
              :closable="false"
              class="g3-gap"
            />
            <el-alert
              v-if="!canSubmit && !detail.submitted"
              :title="blockReason"
              type="warning"
              show-icon
              :closable="false"
              class="g3-gap"
            />

            <el-empty v-if="detail.state === 'UPCOMING'" description="任务尚未开放" :image-size="80" />
            <el-empty
              v-else-if="!items.length"
              description="本任务没有题目，可先阅读课程资料"
              :image-size="80"
            />

            <div v-for="(item, index) in items" :key="item.assignmentItemId" class="g3-question">
              <div class="g3-question-stem">
                <span class="g3-q-no">{{ index + 1 }}</span>
                <span>{{ item.prompt || item.stem }}</span>
                <el-tag size="small" effect="plain" type="info">{{ questionKindLabel(item.questionKind) }}</el-tag>
              </div>

              <template v-if="!detail.submitted">
                <el-radio-group
                  v-if="item.questionKind === 'SINGLE'"
                  v-model="answers[String(item.assignmentItemId)]"
                  :disabled="!canSubmit"
                  class="g3-options"
                >
                  <el-radio
                    v-for="(option, optionIndex) in optionsOf(item)"
                    :key="optionIndex"
                    :value="optionIndex"
                    class="g3-option"
                  >
                    {{ option }}
                  </el-radio>
                </el-radio-group>

                <el-radio-group
                  v-else-if="item.questionKind === 'TRUE_FALSE'"
                  v-model="answers[String(item.assignmentItemId)]"
                  :disabled="!canSubmit"
                  class="g3-options"
                >
                  <el-radio :value="0" class="g3-option">正确</el-radio>
                  <el-radio :value="1" class="g3-option">错误</el-radio>
                </el-radio-group>

                <el-checkbox-group
                  v-else-if="item.questionKind === 'MULTIPLE'"
                  v-model="answers[String(item.assignmentItemId)]"
                  :disabled="!canSubmit"
                  class="g3-options"
                >
                  <el-checkbox
                    v-for="(option, optionIndex) in optionsOf(item)"
                    :key="optionIndex"
                    :value="optionIndex"
                    class="g3-option"
                  >
                    {{ option }}
                  </el-checkbox>
                </el-checkbox-group>

                <el-input
                  v-else
                  v-model="answers[String(item.assignmentItemId)]"
                  type="textarea"
                  :rows="3"
                  :disabled="!canSubmit"
                  placeholder="填写你的回答"
                />
              </template>

              <div v-if="item.answerVisible && item.answer" class="g3-feedback">
                <div><strong>参考答案：</strong>{{ formatAnswer(item.answer, item.questionKind) }}</div>
                <div v-if="item.explanation"><strong>解析：</strong>{{ item.explanation }}</div>
              </div>
            </div>

            <div v-if="items.length && !detail.submitted" class="g3-submit">
              <el-button type="primary" :loading="submitting" :disabled="!canSubmit" @click="handleSubmit">
                提交预习
              </el-button>
              <span class="g3-hint">
                {{ canSubmit
                  ? '提交后不可重复提交；参考答案按教师设置的公布时间显示。'
                  : '按钮按当前开放窗口禁用，这不是页面故障，原因见上方提示。' }}
              </span>
            </div>

            <el-alert
              v-if="detail.submitted"
              type="success"
              :closable="false"
              show-icon
              class="g3-gap g3-submitted"
              :title="submittedTitle"
              :description="detail.answerVisible ? '参考答案与解析已公布。' : '参考答案将在教师设置的公布时间显示。'"
            />

            <p v-if="detail.answerVisible && detail.answerVisibleAt" class="g3-hint">
              解析公布时间：{{ formatTime(detail.answerVisibleAt) }}
            </p>

            <template v-if="detail.resources && detail.resources.length">
              <el-divider content-position="left">本班当前开放资料</el-divider>
              <div class="g3-resource-links">
                <el-button
                  v-for="resource in detail.resources"
                  :key="resource.versionId"
                  size="small"
                  :loading="downloadingId === resource.versionId"
                  @click="downloadResource(resource)"
                >
                  {{ resource.title }} · V{{ resource.versionNumber || resource.versionNo }}
                </el-button>
              </div>
            </template>
          </template>
        </div>
      </div>

      <el-empty v-else description="选择环节后进入独立作答" :image-size="90" />
    </el-drawer>
  </div>
</template>

<script setup name="StudentPrestudy">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { saveAs } from 'file-saver'
import {
  downloadVersion,
  getStageIdeologyPoints,
  getStudentPrestudyOutline,
  getStudentPrestudyStage,
  getVersion,
  getVersionPage,
  submitStudentPreview
} from '@/api/education/group3'
import Group3ContextBar from './Group3ContextBar.vue'
import StudentProgressBoard from './StudentProgressBoard.vue'
import { useGroup3Binding } from './useGroup3Binding.js'

const props = defineProps({ contextBindingId: { type: String, default: '' } })
const { list, bindingId, loading, error, load, select } = useGroup3Binding(() => props.contextBindingId)
const router = useRouter()
const route = useRoute()

const STATE_LABELS = {
  NOT_OPEN: '未开放',
  UPCOMING: '未开放',
  OPEN: '进行中',
  CLOSED: '已截止',
  ARCHIVED: '已归档'
}

const QUESTION_KIND_LABELS = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  TRUE_FALSE: '判断题',
  SHORT_TEXT: '简答题'
}

const outlineUnits = ref([])
const outlineStages = ref([])
const lessons = ref([])
const selectedKey = ref('')
const detailVisible = ref(false)
const loadingList = ref(false)
const loadError = ref('')
const selectedLessonId = ref('')
const historyVisible = ref(false)
const historyDraftKey = ref('')

const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref('')
const answers = reactive({})
const answerDrafts = new Map()
const submitting = ref(false)
const downloadingId = ref(null)

// 课前准备资料阅读
const materialVisible = ref(false)
const materialNode = ref(null)
const materialLoading = ref(false)
const materialError = ref('')
const materialDetail = ref(null)
const materialPages = ref([])
const materialVideoUrl = ref('')

let listToken = 0
let detailToken = 0
let materialToken = 0

// 独立模式
const showIndependent = ref(false)
const indepCurrentNode = ref(null)

const indepNodes = computed(() => visibleNodes.value.filter(node => node.kind === 'QUIZ'))
const indepIndex = computed(() => {
  if (!selectedKey.value) return -1
  return indepNodes.value.findIndex(n => n.key === selectedKey.value)
})
const indepPrevNode = computed(() => {
  const idx = indepIndex.value
  return idx > 0 ? indepNodes.value[idx - 1] : null
})
const indepNextNode = computed(() => {
  const idx = indepIndex.value
  if (idx < 0) return null
  return idx < indepNodes.value.length - 1 ? indepNodes.value[idx + 1] : null
})

function jumpIndep(target) {
  if (!target) return
  handleStageClick(target)
}

watch(showIndependent, (v) => {
  if (v && selectedKey.value) {
    indepCurrentNode.value = selectedNode.value
  } else if (v) {
    const firstNavigable = indepNodes.value.find(n => n.state !== 'CLOSED') || indepNodes.value[0]
    if (firstNavigable) handleStageClick(firstNavigable)
  }
})

function pad(value) {
  return String(value).padStart(2, '0')
}

function formatTime(value) {
  if (!value) return '不限'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function dayKeyOf(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function actionableMessage(err) {
  const message = err && err.message ? err.message : String(err || '未知错误')
  const status = err && err.status
  if (status === 401) return '登录已失效，请重新登录后再操作。'
  if (status === 403) return `无权访问该内容（${message}）。请确认页面顶部选中的课程 / 教学班；若已被移出班级，旧链接会立即失效。`
  if (status === 404) return `内容不存在或已被撤回（${message}）。请刷新页面后重试。`
  if (status === 409) return `状态已变化（${message}）。请刷新页面，确认最新状态后再操作。`
  if (status === 423) return message || '该环节未开放'
  if (status >= 500) return `服务暂时不可用（${message}）。请稍后重试；若持续失败，请联系管理员并提供操作时间。`
  return message
}

const KINDS = {
  MATERIAL: { label: '资料阅读', tone: 'blue', icon: '▤' },
  QUIZ: { label: '预习习题', tone: 'teal', icon: '✎' },
  DISCUSSION: { label: '讨论环节', tone: 'purple', icon: '◍' }
}

function kindOf(node) {
  return KINDS[node.kind] || KINDS.MATERIAL
}

function actionLabel(node) {
  if (node.kind === 'MATERIAL') return '打开资料'
  if (node.kind === 'DISCUSSION') return '进入讨论'
  return node.meta && node.meta.submitted ? '查看作答' : '去作答'
}

function subtitleOf(node) {
  const state = node.state
  if (node.kind === 'QUIZ') {
    if (node.meta && node.meta.submitted) return '已提交，可查看作答与反馈'
    if (state === 'OPEN') return '待作答，提交后可查看反馈'
    return state === 'CLOSED' ? '已截止，不可提交' : '开放后可作答'
  }
  if (node.kind === 'DISCUSSION') {
    return state === 'OPEN' ? '可参与讨论' : state === 'CLOSED' ? '讨论已截止' : '开放后可参与'
  }
  return state === 'OPEN' ? '资料可用，点击阅读' : state === 'CLOSED' ? '资料已截止' : '开放后可阅读'
}

function studentStateLabel(state) {
  return STATE_LABELS[state] || '未开放'
}

/* ---------- 本堂课 / 历史课次 ---------- */

function lessonDateLabel(value) {
  if (!value) return '未安排时间'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '未安排时间'
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][date.getDay()]
  const prefix = dayKeyOf(date) === dayKeyOf(new Date()) ? '今天 · ' : ''
  return `${prefix}${date.getMonth() + 1} 月 ${date.getDate()} 日 · ${week}`
}

/** 已公布环节按课次归组，进入课次后只查看该课次下的环节。 */
const sortedLessons = computed(() => (lessons.value || []).slice().sort((a, b) => {
  const ta = a.scheduledAt ? new Date(a.scheduledAt).getTime() : Number.MAX_SAFE_INTEGER
  const tb = b.scheduledAt ? new Date(b.scheduledAt).getTime() : Number.MAX_SAFE_INTEGER
  return ta - tb
}))

const lessonGroups = computed(() => {
  const groups = sortedLessons.value.map((lesson, index) => {
    const key = String(lesson.lessonId)
    const stages = (outlineStages.value || []).filter(stage => String(stage.lessonId) === key)
    return {
      key,
      lessonId: lesson.lessonId,
      title: lesson.title || `第 ${index + 1} 次课`,
      label: lesson.scheduledAt ? lessonDateLabel(lesson.scheduledAt) : '未安排时间',
      scheduledAt: lesson.scheduledAt || null,
      total: stages.length,
      open: stages.some(stage => String(stage.state || '').toUpperCase() === 'OPEN')
    }
  })
  const loose = unplannedStages.value
  if (loose.length) {
    groups.push({
      key: '',
      lessonId: null,
      title: '未安排课次',
      label: '按开放时间',
      scheduledAt: null,
      total: loose.length,
      open: loose.some(stage => String(stage.state || '').toUpperCase() === 'OPEN')
    })
  }
  return groups
})

/** 已向学生公布但未关联课次的环节。 */
const unplannedStages = computed(() =>
  (outlineStages.value || []).filter(stage => stage.lessonId == null || stage.lessonId === ''))

/** 本堂课：优先今天；当天没有则取日期距离今天最近的一次课。 */
const currentLessonId = computed(() => {
  const groups = lessonGroups.value
  if (!groups.length) return ''
  const dated = groups.filter(group => group.scheduledAt)
  if (!dated.length) return groups[0].key
  const todayKey = dayKeyOf(new Date())
  const today = dated.find(group => dayKeyOf(group.scheduledAt) === todayKey)
  if (today) return today.key
  const todayStamp = new Date(`${todayKey}T00:00:00`).getTime()
  const nearest = dated.slice().sort((a, b) => {
    const da = Math.abs(new Date(a.scheduledAt).getTime() - todayStamp)
    const db = Math.abs(new Date(b.scheduledAt).getTime() - todayStamp)
    return da - db
  })[0]
  return nearest ? nearest.key : ''
})

const selectedLesson = computed(() =>
  lessonGroups.value.find(group => group.key === selectedLessonId.value) || null)

const lessonDisplayLabel = computed(() => (selectedLesson.value ? selectedLesson.value.title : ''))

const isHistoryLesson = computed(() =>
  Boolean(selectedLessonId.value) && selectedLessonId.value !== currentLessonId.value)

/** 当前展示的课次环节。 */
const lessonStages = computed(() => {
  const key = selectedLessonId.value
  if (key === '') return unplannedStages.value
  if (!key) return []
  return (outlineStages.value || []).filter(stage => String(stage.lessonId) === key)
})

function syncSelectedLesson() {
  const keys = lessonGroups.value.map(group => group.key)
  if (!keys.length) {
    selectedLessonId.value = ''
    return
  }
  if (!selectedLessonId.value || !keys.includes(selectedLessonId.value)) {
    selectedLessonId.value = currentLessonId.value
  }
}

function openHistory() {
  if (!lessonGroups.value.length) {
    ElMessage.warning('暂无可选择的课次')
    return
  }
  historyDraftKey.value = selectedLessonId.value || currentLessonId.value
  historyVisible.value = true
}

function applyHistoryLesson() {
  if (!historyDraftKey.value) {
    ElMessage.warning('请选择课次')
    return
  }
  selectedLessonId.value = historyDraftKey.value
  selectedKey.value = ''
  detailVisible.value = false
  materialVisible.value = false
  historyVisible.value = false
  const target = lessonGroups.value.find(group => group.key === historyDraftKey.value)
  ElMessage.success(target ? `已切换到 ${target.title}` : '已切换课次')
}

/** 每条环节所属章节，用于卡片标签。 */
const unitInfoOf = computed(() => {
  const byId = new Map()
  ;(outlineUnits.value || []).forEach(unit => byId.set(String(unit.unitId), unit))
  return unitId => {
    const unit = byId.get(String(unitId))
    if (!unit) return { chapterTitle: '', sectionTitle: '' }
    const isSection = String(unit.unitKind || '').toUpperCase() === 'SECTION'
    const parent = unit.parentUnitId ? byId.get(String(unit.parentUnitId)) : null
    return {
      chapterTitle: isSection ? (parent ? parent.title : '') : unit.title,
      sectionTitle: isSection ? unit.title : ''
    }
  }
})

const now = ref(Date.now())
let remainingTimer = null

function formatClock(value) {
  if (!value) return '待定'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '待定'
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function formatDateTime(value) {
  if (!value) return '待定'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '待定'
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

const nodes = computed(() => {
  const list = (lessonStages.value || []).map(stage => ({
    key: `stage-${stage.stageId}`,
    kind: stage.stageKind === 'RESOURCE' ? 'MATERIAL' : stage.stageKind,
    id: stage.stageId,
    title: stage.title,
    subtitle: '',
    opensAt: stage.opensAt || null,
    closesAt: stage.closesAt || null,
    time: stage.opensAt || null,
    state: String(stage.state || 'NOT_OPEN').toUpperCase(),
    tags: [],
    ...unitInfoOf.value(stage.unitId),
    meta: { ...stage }
  }))
  const ordered = list.slice().sort((a, b) => {
    const ta = a.opensAt ? new Date(a.opensAt).getTime() : Number.MAX_SAFE_INTEGER
    const tb = b.opensAt ? new Date(b.opensAt).getTime() : Number.MAX_SAFE_INTEGER
    return ta - tb
  })
  ordered.forEach((node, index) => {
    node.seq = index + 1
    node.total = ordered.length
  })
  return list
})

/** 时间轴展示顺序：按开放时间倒序，未定时间的排在最后。 */
const timelineItems = computed(() => nodes.value.slice().sort((a, b) => {
  const ta = a.opensAt ? new Date(a.opensAt).getTime() : -Infinity
  const tb = b.opensAt ? new Date(b.opensAt).getTime() : -Infinity
  if (tb !== ta) return tb - ta
  return (a.seq || 0) - (b.seq || 0)
}))

function openNode(node) {
  if (!node) return
  handleStageClick(node.meta)
}

const visibleNodes = computed(() => nodes.value)

const selectedNode = computed(() => nodes.value.find(node => node.key === selectedKey.value) || null)

/* ---------- 环节思政融入点（只读） ---------- */
const ideologyPoints = ref([])
const ideologyLoading = ref(false)
const ideologyMap = ref({})
let ideologyToken = 0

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

/** 学生环节按 edu_preview_stage.id 读取思政点，与教师端保存口径一致。 */
function ideologyStageOf(node) {
  if (!node || !node.id) return null
  const stageKind = ideologyStageKindOf(node)
  return stageKind ? { stageKind, stageId: node.id } : null
}

function ideologyOfNode(node) {
  const target = ideologyStageOf(node)
  return target ? ideologyMap.value[`${target.stageKind}:${target.stageId}`] || [] : []
}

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
const items = computed(() => (detail.value && Array.isArray(detail.value.items) ? detail.value.items : []))
const detailState = computed(() => (detail.value && detail.value.state) || (selectedNode.value && selectedNode.value.state) || '')
const canSubmit = computed(() => Boolean(
  detail.value && detail.value.state === 'OPEN' && !detail.value.submitted && items.value.length
))
const blockReason = computed(() => submitBlockReason(detail.value))
const submittedTitle = computed(() => {
  const submission = (detail.value && detail.value.submission) || {}
  const late = submission.late ? '（逾期提交）' : ''
  return `已于 ${formatTime(submission.submittedAt)} 提交${late}`
})

function stateLabel(state) {
  return STATE_LABELS[state] || state || '未知'
}

function stateTagType(state) {
  if (state === 'OPEN') return 'success'
  if (state === 'NOT_OPEN' || state === 'UPCOMING') return 'warning'
  return 'info'
}

function seqText(node) {
  return node && node.seq ? `第 ${node.seq} / ${node.total} 环节` : '不计入序号'
}

function questionKindLabel(kind) {
  return QUESTION_KIND_LABELS[kind] || '题目'
}

function optionsOf(item) {
  return Array.isArray(item.options) ? item.options : []
}

function formatAnswer(answer, kind) {
  if (answer == null) return '未设置'
  if (kind === 'TRUE_FALSE') return answer.correctBoolean ? '正确' : '错误'
  if (kind === 'SINGLE') return `选项 ${Number(answer.choiceIndex) + 1}`
  if (kind === 'MULTIPLE') return `选项 ${(answer.choiceIndices || []).map(index => Number(index) + 1).join('、')}`
  if (kind === 'SHORT_TEXT') return answer.referenceAnswer || '参考答案'
  return String(answer)
}

function submitBlockReason(data) {
  if (!data) return ''
  if (data.state === 'UPCOMING') return `本环节尚未开放，${formatTime(data.opensAt)} 开放后才能提交。`
  if (data.state === 'CLOSED') {
    return `本环节已于 ${formatTime(data.closesAt)} 截止，服务端不再接收提交；当前填写的内容不会写入完成记录。`
  }
  if (data.submitted) {
    return `本环节已于 ${formatTime(data.submission && data.submission.submittedAt)} 提交，无需重复提交。`
  }
  if (!(data.items || []).length) return '本环节没有可提交的题目。'
  if (data.state !== 'OPEN') return `本环节当前为「${stateLabel(data.state)}」，暂不可提交。`
  return ''
}

function resetAnswers() {
  Object.keys(answers).forEach(key => {
    delete answers[key]
  })
}

function initAnswers() {
  resetAnswers()
  items.value.forEach(item => {
    const id = String(item.assignmentItemId)
    answers[id] = item.questionKind === 'MULTIPLE' ? [] : ''
  })
}

function captureDraft() {
  const data = detail.value
  if (!data || data.submitted) return
  const id = String(data.assignmentId || '')
  if (!id) return
  answerDrafts.set(id, JSON.parse(JSON.stringify(answers)))
}

function restoreDraft() {
  const data = detail.value
  if (!data || data.submitted) return
  const draft = answerDrafts.get(String(data.assignmentId || ''))
  if (!draft) return
  Object.keys(draft).forEach(id => {
    if (Object.prototype.hasOwnProperty.call(answers, id)) {
      const value = draft[id]
      answers[id] = Array.isArray(value) ? value.slice() : value
    }
  })
}

async function loadDetail(node) {
  captureDraft()
  detail.value = null
  detailError.value = ''
  resetAnswers()
  if (!node || !bindingId.value) return
  const token = ++detailToken
  detailLoading.value = true
  try {
    const res = await getStudentPrestudyStage(node.id, bindingId.value)
    if (token !== detailToken) return
    detail.value = res.data || null
    initAnswers()
    restoreDraft()
  } catch (err) {
    if (token !== detailToken) return
    detailError.value = actionableMessage(err)
  } finally {
    if (token === detailToken) detailLoading.value = false
  }
}

async function handleSubmit() {
  if (!canSubmit.value || submitting.value) return
  const payload = {}
  for (const item of items.value) {
    const id = String(item.assignmentItemId)
    const value = answers[id]
    if (item.questionKind === 'SINGLE') {
      if (value === '' || value === null || value === undefined) {
        ElMessage.warning('请完成所有题目后再提交')
        return
      }
      payload[id] = { choiceIndex: Number(value) }
    } else if (item.questionKind === 'TRUE_FALSE') {
      if (value === '' || value === null || value === undefined) {
        ElMessage.warning('请完成所有题目后再提交')
        return
      }
      payload[id] = { correctBoolean: Number(value) === 0 }
    } else if (item.questionKind === 'MULTIPLE') {
      if (!Array.isArray(value) || !value.length) {
        ElMessage.warning('请完成所有题目后再提交')
        return
      }
      payload[id] = { choiceIndices: value.map(Number).sort((a, b) => a - b) }
    } else {
      if (!String(value || '').trim()) {
        ElMessage.warning('请完成所有题目后再提交')
        return
      }
      payload[id] = String(value).trim()
    }
  }
  submitting.value = true
  try {
    const assignmentId = (detail.value && detail.value.assignmentId) || (selectedNode.value && selectedNode.value.id)
    await submitStudentPreview(assignmentId, bindingId.value, { answers: payload })
    ElMessage.success('预习已提交')
    const key = selectedKey.value
    await loadOutline()
    const node = nodes.value.find(item => item.key === key)
    if (node) {
      selectedKey.value = key
      await loadDetail(node)
    } else {
      selectedKey.value = ''
      detail.value = null
    }
    answerDrafts.delete(String(assignmentId))
  } catch (err) {
    ElMessage.error(actionableMessage(err))
  } finally {
    submitting.value = false
  }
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

async function downloadResource(resource) {
  if (!resource || !bindingId.value || downloadingId.value) return
  downloadingId.value = resource.versionId
  try {
    const blob = await downloadVersion(resource.versionId, bindingId.value)
    if (!(blob instanceof Blob)) throw new Error('接口未返回文件')
    saveAs(blob, `${resource.title || '课程资料'}${extensionOf(blob)}`)
  } catch (err) {
    ElMessage.error(actionableMessage(err))
  } finally {
    downloadingId.value = null
  }
}

function revokeMaterialUrls() {
  materialPages.value.forEach(url => URL.revokeObjectURL(url))
  materialPages.value = []
  if (materialVideoUrl.value) URL.revokeObjectURL(materialVideoUrl.value)
  materialVideoUrl.value = ''
}

/** 打开课前准备发布的资料阅读环节。 */
async function openMaterial(node) {
  if (!node || !bindingId.value) return
  const versionId = node.meta.versionId || node.id
  materialNode.value = node
  materialVisible.value = true
  materialDetail.value = null
  materialError.value = ''
  revokeMaterialUrls()
  const token = ++materialToken
  materialLoading.value = true
  try {
    const res = await getVersion(versionId, bindingId.value)
    if (token !== materialToken) return
    const data = res.data || {}
    materialDetail.value = data
    if (data.mediaKind === 'VIDEO') {
      const blob = await downloadVersion(versionId, bindingId.value)
      if (token !== materialToken) return
      if (blob instanceof Blob) materialVideoUrl.value = URL.createObjectURL(blob)
      return
    }
    const pages = Array.isArray(data.pages) ? data.pages : []
    for (const page of pages) {
      const blob = await getVersionPage(versionId, page.pageNo, bindingId.value)
      if (token !== materialToken) {
        return
      }
      materialPages.value.push(URL.createObjectURL(blob))
    }
  } catch (err) {
    if (token === materialToken) materialError.value = actionableMessage(err)
  } finally {
    if (token === materialToken) materialLoading.value = false
  }
}

function downloadMaterial() {
  const meta = materialNode.value && materialNode.value.meta
  if (meta) downloadResource(meta)
}

/** 跳转到学生讨论页并定位话题；携带环节 ID 以便展示该环节的思政融入点。 */
function openDiscussionTopic(topicId, stageId) {
  if (!topicId || !bindingId.value) return
  const { assignmentId, resourceId, ...query } = route.query
  router.push({
    name: 'course-detail',
    params: route.params,
    query: {
      ...query,
      courseSpaceId: route.params.courseId,
      tab: 'discuss',
      bindingId: bindingId.value,
      topicId,
      stageId: stageId || undefined
    }
  })
}

watch(materialVisible, visible => {
  if (!visible) {
    materialToken += 1
    revokeMaterialUrls()
  }
})

async function loadOutline() {
  loadError.value = ''
  if (!bindingId.value) return
  const token = ++listToken
  loadingList.value = true
  try {
    const [outlineRes, ideologyRes] = await Promise.all([
      getStudentPrestudyOutline(bindingId.value),
      getStageIdeologyPoints({ bindingId: bindingId.value }).catch(() => null)
    ])
    if (token !== listToken) return
    const data = (outlineRes && outlineRes.data) || {}
    outlineUnits.value = Array.isArray(data.units) ? data.units : []
    outlineStages.value = Array.isArray(data.stages) ? data.stages : []
    lessons.value = Array.isArray(data.lessons) ? data.lessons : []
    ideologyMap.value = buildIdeologyMap(ideologyRes && Array.isArray(ideologyRes.data) ? ideologyRes.data : [])
    syncSelectedLesson()
    openTargetFromQuery()
  } catch (err) {
    if (token !== listToken) return
    loadError.value = actionableMessage(err)
  } finally {
    if (token === listToken) loadingList.value = false
  }
}

/** 大纲中的环节：未发布或不在窗口内只提示，不发起内容请求。 */
async function handleStageClick(stage) {
  if (!stage) return
  const state = String(stage.state || 'NOT_OPEN').toUpperCase()
  if (state === 'NOT_OPEN' || state === 'UPCOMING') {
    ElMessage.warning('该环节未开放')
    return
  }
  if (state === 'CLOSED') {
    ElMessage.warning('该环节已截止')
    return
  }
  const stageId = stage.stageId || stage.id
  const node = nodes.value.find(item => String(item.id) === String(stageId))
  if (!node) return
  if (node.kind === 'DISCUSSION') {
    try {
      const res = await getStudentPrestudyStage(node.id, bindingId.value)
      openDiscussionTopic(res.data && res.data.topicId, node.id)
    } catch (err) {
      ElMessage.error(actionableMessage(err))
    }
    return
  }
  if (node.kind === 'MATERIAL') {
    selectedKey.value = node.key
    try {
      const res = await getStudentPrestudyStage(node.id, bindingId.value)
      node.meta = { ...node.meta, ...(res.data || {}), versionId: res.data && res.data.resourceVersionId }
      openMaterial(node)
    } catch (err) {
      ElMessage.error(actionableMessage(err))
    }
    return
  }
  if (node.key === selectedKey.value) {
    detailVisible.value = true
    return
  }
  captureDraft()
  selectedKey.value = node.key
  indepCurrentNode.value = node
  loadDetail(node)
  detailVisible.value = true
}

function openTargetFromQuery() {
  // 新入口优先使用 stageId；学习看板等旧入口仍可能只带 assignmentId。
  const stageId = route.query.stageId
  const assignmentId = route.query.assignmentId
  if (!stageId && !assignmentId) return
  const stage = (stageId
    ? outlineStages.value.find(item => String(item.stageId) === String(stageId))
    : null)
    || (assignmentId
      ? outlineStages.value.find(item => String(item.assignmentId) === String(assignmentId))
      : null)
  if (stage) {
    const lessonKey = stage.lessonId != null ? String(stage.lessonId) : ''
    if (lessonKey && lessonGroups.value.some(group => group.key === lessonKey)) {
      selectedLessonId.value = lessonKey
    }
    handleStageClick(stage)
  }
}

async function handleSelect(value) {
  captureDraft()
  select(value)
  selectedKey.value = ''
  selectedLessonId.value = ''
  detailVisible.value = false
  detail.value = null
  detailToken += 1
  await loadOutline()
}

async function refresh() {
  await load()
  await loadOutline()
}

onMounted(async () => {
  await load()
  await loadOutline()
  remainingTimer = setInterval(() => { now.value = Date.now() }, 60000)
})

onBeforeUnmount(() => {
  if (remainingTimer) clearInterval(remainingTimer)
  listToken += 1
  detailToken += 1
  materialToken += 1
  revokeMaterialUrls()
})
</script>

<style scoped>
.g3-page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.g3-title-block { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.g3-title-block h2 { margin: 0; font-size: 20px; color: #303133; }
.g3-history-list { display: flex; flex-direction: column; gap: 8px; width: 100%; }
.g3-history-list :deep(.el-radio) { width: 100%; height: auto; margin-right: 0; padding: 8px 12px; align-items: flex-start; }
.g3-history-list :deep(.el-radio__label) { display: flex; flex-direction: column; gap: 2px; white-space: normal; }
.g3-history-label { display: flex; align-items: center; gap: 6px; font-weight: 600; color: #303133; }
.g3-head-filter { display: flex; align-items: center; gap: 8px; font-size: 13px; color: #606266; }
.g3-stats { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; margin: 14px 0 10px; }
.g3-stat { background: #f5f7fa; border-radius: 6px; padding: 10px 12px; display: flex; flex-direction: column; gap: 2px; }
.g3-stat small { font-size: 12px; color: #909399; }
.g3-stat strong { font-size: 20px; color: #303133; }
.g3-progress { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.g3-progress-bar { flex: 1; max-width: 420px; }
.g3-gap { margin-bottom: 12px; }
.g3-timeline-panel { border-radius: 10px; }
.g3-panel-head { display: flex; align-items: center; gap: 12px; }
.g3-panel-title { font-size: 16px; font-weight: 600; color: #303133; }
.timeline { max-height: 760px; overflow-y: auto; padding-right: 4px; }
.tl-item { display: grid; grid-template-columns: 158px 16px 1fr; gap: 10px; margin-bottom: 12px; }
.tl-time { text-align: right; padding-top: 8px; color: #606266; }
.tl-time strong { display: block; font-size: 14px; }
.tl-time span { font-size: 12px; color: #909399; }
.tl-remaining { height: 18px; line-height: 18px; margin: 0; font-size: 12px; color: #909399; text-align: right; white-space: nowrap; }
.tl-remaining.urgent { color: #f56c6c; }
.tl-dot { width: 10px; height: 10px; margin-top: 12px; border-radius: 50%; justify-self: center; background: #c0c4cc; }
.tl-dot.tone-blue { background: #409eff; }
.tl-dot.tone-teal { background: #13c2c2; }
.tl-dot.tone-purple { background: #8b5cf6; }
.tl-card { display: grid; grid-template-columns: minmax(0, 1fr) 220px; column-gap: 16px; align-items: start; border: 1px solid #ebeef5; border-left: 4px solid #c0c4cc; border-radius: 8px; padding: 14px 16px; background: #fff; cursor: pointer; transition: box-shadow .2s, border-color .2s; }
.tl-main { grid-column: 1; min-width: 0; }
.tl-side { grid-column: 2; display: flex; flex-direction: column; align-items: stretch; gap: 8px; min-width: 0; }
.tl-card:hover { box-shadow: 0 2px 10px rgba(0, 0, 0, .08); }
.tl-card.active { border-color: #409eff; background: #f5f9ff; }
.tl-card.tone-blue { border-left-color: #409eff; }
.tl-card.tone-teal { border-left-color: #13c2c2; }
.tl-card.tone-purple { border-left-color: #8b5cf6; }
.tl-card.locked { background: #fafafa; }
.tl-card-head { display: flex; align-items: center; gap: 8px; flex-wrap: nowrap; overflow: hidden; height: 24px; }
.tl-card-head > * { flex: 0 0 auto; }
.tl-chapter { max-width: 45%; }
.tl-chapter :deep(.el-tag__content) { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tl-seq { font-size: 13px; color: #606266; }
.tl-seq.muted { color: #c0c4cc; }
.tl-title { margin-top: 8px; font-size: 16px; font-weight: 600; line-height: 24px; color: #303133; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.tl-subtitle { margin-top: 4px; height: 18px; line-height: 18px; font-size: 13px; color: #909399; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tl-ideology { display: flex; align-items: center; gap: 6px; height: 24px; flex-wrap: nowrap; overflow: hidden; }
.tl-ideology-label { font-size: 12px; color: #909399; }
.tl-more { flex: 0 0 auto; font-size: 12px; color: #909399; }
.tl-actions { display: flex; align-items: center; gap: 10px; flex-wrap: nowrap; min-height: 24px; }
@media (max-width: 900px) {
  .tl-card { grid-template-columns: minmax(0, 1fr); }
  .tl-main { grid-column: 1; }
  .tl-side { grid-column: 1; flex-direction: row; align-items: center; gap: 12px; }
  .tl-remaining { margin-left: auto; }
}
.g3-layout { display: block; }
.g3-tl-main,
.g3-tl-detail { min-width: 0; }
.g3-detail-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.g3-kind { font-size: 14px; font-weight: 600; color: #14b8a6; }
.g3-detail-body { min-height: 160px; }
.g3-detail-title { margin: 0 0 6px; font-size: 16px; color: #303133; }
.g3-detail-time { margin: 0 0 12px; }
.g3-question { border: 1px solid #ebeef5; border-radius: 6px; padding: 12px; margin-bottom: 12px; }
.g3-question-stem { display: flex; align-items: flex-start; gap: 6px; font-size: 14px; color: #303133; line-height: 1.6; }
.g3-q-no { flex: none; width: 20px; height: 20px; border-radius: 50%; background: #e8f4ff; color: #409eff; font-size: 12px; display: inline-flex; align-items: center; justify-content: center; margin-top: 2px; }
.g3-options { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; margin-top: 10px; }
.g3-option { margin-right: 0; }
.g3-feedback { margin-top: 10px; padding: 8px 10px; background: #f0f9eb; border-radius: 4px; font-size: 13px; color: #529b2e; line-height: 1.7; }
.g3-submit { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin-top: 6px; }
.g3-submitted { margin-top: 12px; }
.g3-resource-links { display: flex; flex-wrap: wrap; gap: 8px; }
.g3-hint { font-size: 12px; color: #909399; }
@media (max-width: 1100px) {
  .g3-layout { grid-template-columns: minmax(0, 1fr); }
  .g3-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
.g3-enter-study { margin-left: auto; }
.g3-study-drawer .el-drawer__body { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
.g3-independent-head {
  display: flex; align-items: center; gap: 10px; padding: 10px 16px;
  background: #f5f7fa; border-bottom: 1px solid #ebeef5; flex-shrink: 0;
}
.g3-independent-title {
  flex: 1; font-size: 15px; font-weight: 600; color: #303133;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap; min-width: 0;
}
.g3-independent-body { flex: 1; overflow-y: auto; padding: 16px 24px 32px; }
.g3-material-body { min-height: 120px; }
.g3-material-meta { margin: 0 0 10px; }
.g3-material-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
.g3-material-video video { width: 100%; max-height: 60vh; background: #000; border-radius: 6px; }
.g3-material-pages { display: flex; flex-direction: column; gap: 10px; max-height: 60vh; overflow-y: auto; }
.g3-material-pages img { width: 100%; border: 1px solid #ebeef5; border-radius: 4px; }
.g3-ideology-block {
  margin: 10px 0;
  padding: 10px 14px;
  background: #fffaf0;
  border: 1px solid #f5dab1;
  border-radius: 6px;
}
.g3-ideology-head { font-size: 13px; font-weight: 600; color: #b45309; margin-bottom: 6px; }
.g3-ideology-row { display: flex; align-items: baseline; gap: 8px; font-size: 13px; line-height: 1.7; color: #4b5563; padding: 2px 0; }
</style>
