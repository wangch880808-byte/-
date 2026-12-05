<template>
  <div class="g3-student-page g3-discussion-page">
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
      <div class="disc-toolbar">
        <div class="disc-toolbar-left">
          <el-button :loading="listLoading" @click="loadTopics">
            <el-icon><Refresh /></el-icon>
            <span>刷新话题</span>
          </el-button>
          <el-button type="primary" @click="openCreate">
            <el-icon><Plus /></el-icon>
            <span>新建话题</span>
          </el-button>
        </div>
        <div class="disc-toolbar-right">
          <div class="disc-search-pill">
            <el-dropdown trigger="click" placement="bottom-start" popper-class="disc-search-menu" @command="handleSearchType">
              <span class="disc-search-type">
                {{ searchTypeLabel }}
                <el-icon class="disc-search-caret"><CaretBottom /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="opt in searchTypeOptions"
                    :key="opt.value"
                    :command="opt.value"
                    :class="{ 'is-active': searchType === opt.value }"
                  >
                    {{ opt.label }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <span class="disc-search-divider"></span>
            <input
              v-model="keyword"
              class="disc-search-input"
              type="text"
              placeholder="搜索"
              @keyup.enter="loadTopics"
            />
            <el-icon class="disc-search-icon" @click="loadTopics"><Search /></el-icon>
          </div>
        </div>
      </div>

      <div class="disc-filter">
        <span v-if="current" class="disc-class">{{ current.className }}</span>
        <el-select v-model="sort" class="disc-filter-select" @change="loadTopics">
          <el-option label="最新发布" value="created" />
          <el-option label="最热讨论" value="hot" />
          <el-option label="回复最多" value="replies" />
        </el-select>
      </div>

      <div class="disc-tabs">
        <span
          v-for="tab in scopeTabs"
          :key="tab.value"
          class="disc-tab"
          :class="{ active: scope === tab.value }"
          @click="switchScope(tab.value)"
        >
          {{ tab.label }}
        </span>
      </div>

      <div class="disc-subhead">
        <span>{{ scopeLabel }}</span>
        <span class="disc-count">共 {{ topics.length }} 条话题</span>
      </div>

      <el-alert v-if="listError" :title="listError" type="error" show-icon :closable="false" class="disc-gap">
        <el-button size="small" @click="loadTopics">重试</el-button>
      </el-alert>

      <div v-loading="listLoading" class="disc-list">
        <div
          v-for="item in topics"
          :key="item.topicId"
          class="disc-item"
          :class="{ active: String(item.topicId) === String(activeTopicId) }"
          role="button"
          tabindex="0"
          @click="openTopic(item.topicId)"
          @keyup.enter="openTopic(item.topicId)"
        >
          <div class="disc-item-head">
            <el-avatar :size="38" :src="avatarOf(item)" class="disc-avatar">{{ initialOf(item.authorName) }}</el-avatar>
            <div class="disc-item-meta">
              <div class="disc-item-line">
                <span class="disc-author">{{ item.authorName || '教师' }}</span>
                <el-tag v-if="item.pinned" size="small" type="danger" effect="plain">置顶</el-tag>
                <el-tag v-if="item.featured" size="small" type="warning" effect="plain">精华</el-tag>
                <span class="disc-time">{{ formatTime(item.opensAt || item.createdAt) }}</span>
                <el-tag v-if="Number(item.replyCount || 0) > 0" size="small" type="info" class="disc-replied">
                  已回复
                </el-tag>
                <span v-if="current" class="disc-class-name">{{ current.className }}</span>
              </div>
              <div class="disc-cat-row">
                <el-tag size="small" class="disc-cat" effect="plain">{{ item.category || '讨论' }}</el-tag>
                <el-tag v-if="scopeTagOf(item)" size="small" type="info" effect="plain">{{ scopeTagOf(item) }}</el-tag>
                <span class="disc-state" :class="stateTone(item.state)">{{ stateLabel(item.state) }}</span>
              </div>
            </div>
            <div class="disc-item-more" @click.stop>
              <el-dropdown trigger="click" placement="bottom-end" @command="command => handleTopicCommand(command, item)">
                <span class="disc-more-btn" title="更多">
                  <el-icon><MoreFilled /></el-icon>
                </span>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="forward">转发</el-dropdown-item>
                    <el-dropdown-item v-if="isOwnTopic(item)" command="delete">删除</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </div>

          <div class="disc-item-body">
            <h3 class="disc-title">{{ item.title || '讨论话题' }}</h3>
            <p v-if="item.content" class="disc-snippet">{{ snippetOf(item.content) }}</p>
          </div>

          <div class="disc-item-foot">
            <span class="disc-metric">
              <el-icon><Star /></el-icon>
              {{ Number(item.likeCount || 0) }}
            </span>
            <span class="disc-metric">
              <el-icon><ChatDotRound /></el-icon>
              {{ Number(item.replyCount || 0) }}
            </span>
          </div>
        </div>
        <el-empty v-if="!listLoading && !topics.length" description="还没有讨论话题" :image-size="80" />
      </div>

      <el-dialog v-model="createVisible" title="新建话题" width="640px" append-to-body>
        <el-form label-width="88px" class="disc-create-form">
          <el-form-item label="标题" required>
            <el-input v-model="createForm.title" maxlength="200" show-word-limit placeholder="请输入话题标题" />
          </el-form-item>
          <el-form-item label="正文" required>
            <el-input
              v-model="createForm.content"
              type="textarea"
              :rows="4"
              maxlength="20000"
              show-word-limit
              placeholder="请输入话题正文"
            />
          </el-form-item>
          <el-form-item label="分类">
            <el-input v-model="createForm.category" maxlength="40" placeholder="选填，如：主题讨论" />
          </el-form-item>
          <el-form-item label="开放范围">
            <el-radio-group v-model="createForm.publishScope">
              <el-radio value="PRIVATE">私有（仅自己可见）</el-radio>
              <el-radio value="CLASS">公开（全班可见）</el-radio>
              <el-radio value="CUSTOM">指定人</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="createForm.publishScope === 'CUSTOM'" label="指定学生" required>
            <el-select
              v-model="createForm.publishUserIds"
              multiple
              filterable
              style="width: 100%"
              :loading="membersLoading"
              placeholder="选择班级中的一名或多名学生"
            >
              <el-option v-for="member in members" :key="member.userId" :label="member.name" :value="member.userId" />
            </el-select>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="createVisible = false">取消</el-button>
          <el-button type="primary" :loading="createSubmitting" @click="submitCreate">发布</el-button>
        </template>
      </el-dialog>

      <el-dialog
        v-model="detailVisible"
        width="min(920px, 94vw)"
        top="6vh"
        append-to-body
        class="g3-detail-dialog"
        title="讨论详情"
      >
        <el-alert v-if="topicError" :title="topicError" type="error" show-icon :closable="false" class="disc-gap">
          <el-button size="small" @click="loadTopic(activeTopicId)">重试</el-button>
        </el-alert>

        <div v-loading="topicLoading" class="disc-detail-body">
          <template v-if="topic">
            <div class="g3-detail-head">
              <span class="g3-kind">讨论话题</span>
              <el-tag size="small" :type="stateTagType(topic.state)">{{ stateLabel(topic.state) }}</el-tag>
              <el-tag v-if="topic.pinned" size="small" type="danger" effect="plain">置顶</el-tag>
              <el-tag v-if="topic.featured" size="small" type="warning" effect="plain">精华</el-tag>
              <el-button
                class="g3-like"
                size="small"
                :type="topic.myLiked ? 'primary' : ''"
                :loading="likeLoading"
                @click="toggleTopicLike"
              >
                {{ topic.myLiked ? '已点赞' : '点赞' }} · {{ Number(topic.likeCount || 0) }}
              </el-button>
            </div>

            <h3 class="g3-detail-title">{{ topic.title }}</h3>
            <p class="g3-topic-body">{{ topic.content || '教师暂未填写正文' }}</p>

            <div v-if="ideologyPoints.length" class="g3-ideology-block">
              <div class="g3-ideology-head">思政融入</div>
              <div v-for="point in ideologyPoints" :key="point.categoryId" class="g3-ideology-row">
                <el-tag size="small" type="warning" effect="plain">{{ point.categoryName }}</el-tag>
                <span v-if="point.note">{{ point.note }}</span>
              </div>
            </div>

            <div class="g3-topic-tags">
              <el-tag size="small" type="info" effect="plain">{{ topic.category || '未分类' }}</el-tag>
              <el-tag v-if="topic.knowledgePoint" size="small" effect="plain">{{ topic.knowledgePoint }}</el-tag>
              <el-tag v-if="topic.folderName" size="small" effect="plain">{{ topic.folderName }}</el-tag>
              <el-tag v-if="topic.scoreEnabled" size="small" type="success" effect="plain">
                评分满分 {{ Number(topic.scoreMax || 0) }}
              </el-tag>
            </div>

            <el-descriptions :column="2" size="small" border class="g3-topic-desc">
              <el-descriptions-item label="发布人">{{ topic.authorName || '教师' }}</el-descriptions-item>
              <el-descriptions-item label="开放时间">{{ formatTime(topic.opensAt) }}</el-descriptions-item>
              <el-descriptions-item label="截止时间">{{ topic.closesAt ? formatTime(topic.closesAt) : '长期开放' }}</el-descriptions-item>
              <el-descriptions-item label="互动设置">
                {{ topic.allowAnonymous ? '可匿名' : '实名' }} · {{ topic.allowReply ? '可回复' : '仅浏览' }}
              </el-descriptions-item>
            </el-descriptions>

            <el-alert v-if="readonly" :title="readonlyHint" type="info" show-icon :closable="false" class="disc-gap" />

            <el-divider content-position="left">讨论区（{{ totalPosts }} 条）</el-divider>

            <div class="g3-post-list">
              <el-empty
                v-if="!topicLoading && !posts.length"
                description="还没有人发言，来说说你的看法"
                :image-size="80"
              />

              <div v-for="post in posts" :key="post.postId" class="g3-post">
                <div class="g3-post-head">
                  <strong>{{ authorOf(post) }}</strong>
                  <span class="g3-hint">{{ formatTime(post.createdAt) }}</span>
                  <el-tag v-if="post.myScore !== null && post.myScore !== undefined" size="small" type="success">
                    得分 {{ post.myScore }}
                  </el-tag>
                </div>
                <p class="g3-post-body">{{ post.content }}</p>
                <div v-if="post.attachmentUrl" class="g3-post-attach">
                  <el-link type="primary" :href="post.attachmentUrl" target="_blank" rel="noopener noreferrer">
                    {{ post.attachmentName || '附件' }}
                  </el-link>
                </div>
                <div class="g3-post-actions">
                  <el-button link type="primary" :disabled="!canReply" @click="startReply(post)">回复</el-button>
                  <el-button link :type="post.myLiked ? 'primary' : ''" @click="togglePostLike(post)">
                    {{ post.myLiked ? '已赞' : '点赞' }} {{ Number(post.likeCount || 0) }}
                  </el-button>
                </div>

                <div v-if="post.replies && post.replies.length" class="g3-replies">
                  <div v-for="reply in post.replies" :key="reply.postId" class="g3-reply">
                    <div class="g3-post-head">
                      <strong>{{ authorOf(reply) }}</strong>
                      <span class="g3-hint">{{ formatTime(reply.createdAt) }}</span>
                    </div>
                    <p class="g3-post-body">{{ reply.content }}</p>
                  </div>
                </div>

                <div v-if="replyTo && String(replyTo.postId) === String(post.postId)" class="g3-reply-box">
                  <el-input
                    v-model="replyContent"
                    type="textarea"
                    :rows="2"
                    maxlength="1000"
                    show-word-limit
                    :placeholder="`回复 ${authorOf(post)}`"
                    :disabled="!canReply"
                  />
                  <div class="g3-composer-actions">
                    <el-checkbox v-if="topic.allowAnonymous" v-model="replyAnonymous" :disabled="!canReply">匿名回复</el-checkbox>
                    <el-button size="small" @click="cancelReply">取消</el-button>
                    <el-button size="small" type="primary" :loading="posting" :disabled="!canReply" @click="submitReply(post)">
                      回复
                    </el-button>
                  </div>
                </div>
              </div>
            </div>

            <div class="g3-composer">
              <el-input
                v-model="postContent"
                type="textarea"
                :rows="3"
                maxlength="2000"
                show-word-limit
                :placeholder="canPost ? '写下你的观点' : postDisabledHint"
                :disabled="!canPost"
              />
              <div class="g3-composer-actions">
                <span v-if="!canPost" class="g3-hint">{{ postDisabledHint }}</span>
                <el-checkbox v-if="topic.allowAnonymous" v-model="postAnonymous" :disabled="!canPost">匿名发布</el-checkbox>
                <el-button type="primary" size="small" :loading="posting" :disabled="!canPost" @click="submitPost">
                  发布
                </el-button>
              </div>
            </div>
          </template>
          <el-empty v-else description="暂无可查看的讨论详情" :image-size="90" />
        </div>
      </el-dialog>
    </template>
  </div>
</template>

<script setup name="StudentDiscussion">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CaretBottom, ChatDotRound, MoreFilled, Plus, Refresh, Search, Star } from '@element-plus/icons-vue'
import defAva from '@/assets/images/profile.jpg'
import useUserStore from '@/store/modules/user'
import {
  createDiscussion,
  createDiscussionPost,
  deleteDiscussion,
  discussionAction,
  getDiscussion,
  getStageIdeologyPoints,
  listDiscussionMembers,
  listDiscussions
} from '@/api/education/group3'
import Group3ContextBar from './Group3ContextBar.vue'
import { useGroup3Binding } from './useGroup3Binding.js'

const props = defineProps({ contextBindingId: { type: String, default: '' } })
const route = useRoute()
const userStore = useUserStore()
const { list, bindingId, loading, error, current, load, select } = useGroup3Binding(
  () => props.contextBindingId || String(route.query.bindingId || '')
)

const STATE_LABELS = {
  DRAFT: '待发布',
  UPCOMING: '未开放',
  OPEN: '进行中',
  CLOSED: '已截止',
  ARCHIVED: '已归档'
}

const scopeTabs = [
  { label: '全部', value: 'all' },
  { label: '我的', value: 'mine' }
]

const searchTypeOptions = [
  { label: '全部', value: 'ALL' },
  { label: '发帖人', value: 'AUTHOR' },
  { label: '回复人', value: 'REPLIER' },
  { label: '标题', value: 'TITLE' }
]

const topics = ref([])
const listLoading = ref(false)
const listError = ref('')
const keyword = ref('')
const searchType = ref('ALL')
const scope = ref('all')
const sort = ref('created')
const activeTopicId = ref(route.query.topicId ? String(route.query.topicId) : '')
const autoOpenedTopicId = ref('')
const detailVisible = ref(false)
const topic = ref(null)
const topicLoading = ref(false)
const topicError = ref('')
const postContent = ref('')
const postAnonymous = ref(false)
const replyTo = ref(null)
const replyContent = ref('')
const replyAnonymous = ref(false)
const posting = ref(false)
const likeLoading = ref(false)
const ideologyPoints = ref([])
const createVisible = ref(false)
const createSubmitting = ref(false)
const membersLoading = ref(false)
const members = ref([])
const createForm = ref({
  title: '',
  content: '',
  category: '',
  publishScope: 'CLASS',
  publishUserIds: []
})
const BASE_API = import.meta.env.VITE_APP_BASE_API || ''

let listToken = 0
let topicToken = 0

function listRows(data) {
  if (Array.isArray(data)) return data
  return data && Array.isArray(data.rows) ? data.rows : []
}

const scopeLabel = computed(() => (scope.value === 'mine' ? '我的话题' : '全部话题'))

const searchTypeLabel = computed(() => {
  const hit = searchTypeOptions.find(opt => opt.value === searchType.value)
  return hit ? hit.label : '全部'
})

function handleSearchType(value) {
  if (searchType.value === value) return
  searchType.value = value
  loadTopics()
}

function postStamp(post) {
  const value = new Date((post && post.createdAt) || 0).getTime()
  return Number.isFinite(value) ? value : 0
}

const posts = computed(() => ((topic.value && topic.value.posts) || []).slice()
  .sort((a, b) => postStamp(a) - postStamp(b))
  .map(post => Object.assign({}, post, {
    replies: (post.replies || []).slice().sort((a, b) => postStamp(a) - postStamp(b))
  })))

const totalPosts = computed(() => posts.value.reduce(
  (total, post) => total + 1 + ((post.replies && post.replies.length) || 0),
  0
))

const readonly = computed(() => {
  const state = String((topic.value && topic.value.state) || '').toUpperCase()
  return state === 'UPCOMING' || state === 'CLOSED' || state === 'ARCHIVED' || state === 'DRAFT'
})

const readonlyHint = computed(() => {
  const state = String((topic.value && topic.value.state) || '').toUpperCase()
  if (state === 'ARCHIVED') return '该讨论已归档，仅可浏览。'
  if (state === 'CLOSED') return '该讨论已截止，仅可浏览。'
  return '该讨论尚未开放，暂不可发言。'
})

const canReply = computed(() => !readonly.value && (!topic.value || topic.value.allowReply !== false))
const canPost = computed(() => canReply.value && !!topic.value && topic.value.allowStudentTopic !== false)
const postDisabledHint = computed(() => {
  if (readonly.value) return readonlyHint.value
  if (!canReply.value) return '教师已关闭该话题的回复，仅可浏览。'
  return '教师未开放学生发起新发言，可在帖子下回复。'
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

function initialOf(name) {
  const text = String(name || '师').trim()
  return text ? text.slice(0, 1) : '师'
}

function avatarOf(item) {
  const path = item && item.authorAvatar
  if (!path) return defAva
  if (/^(https?:|data:|blob:)/i.test(path)) return path
  return `${BASE_API}${path}`
}

function isOwnTopic(item) {
  return !!item && item.createdByUserId != null && String(item.createdByUserId) === String(userStore.id)
}

function scopeTagOf(item) {
  const scope = String((item && item.publishScope) || '').toUpperCase()
  if (scope === 'PRIVATE') return '私有'
  if (scope === 'CUSTOM') return '指定人'
  return ''
}

function snippetOf(content) {
  const text = String(content || '').replace(/\s+/g, ' ').trim()
  return text.length > 80 ? `${text.slice(0, 80)}…` : text
}

function stateLabel(state) {
  return STATE_LABELS[String(state || '').toUpperCase()] || state || '未知'
}

function stateTagType(state) {
  const value = String(state || '').toUpperCase()
  if (value === 'OPEN') return 'success'
  if (value === 'UPCOMING' || value === 'DRAFT') return 'warning'
  return 'info'
}

function stateTone(state) {
  return `is-${String(state || '').toLowerCase() || 'unknown'}`
}

function authorOf(post) {
  return post && post.anonymous ? '匿名同学' : ((post && post.authorName) || '同学')
}

function listParams() {
  return {
    keyword: keyword.value.trim() || undefined,
    searchType: keyword.value.trim() ? searchType.value : undefined,
    sort: sort.value,
    scope: scope.value
  }
}

function switchScope(value) {
  if (scope.value === value) return
  scope.value = value
  loadTopics()
}

async function refreshTopicList() {
  if (!bindingId.value) return
  try {
    const res = await listDiscussions(bindingId.value, listParams())
    topics.value = listRows(res.data)
  } catch (_) {
    /* 计数刷新失败不打断当前阅读 */
  }
}

async function loadTopics() {
  if (!bindingId.value) return
  const token = ++listToken
  listLoading.value = true
  listError.value = ''
  try {
    const res = await listDiscussions(bindingId.value, listParams())
    if (token !== listToken) return
    topics.value = listRows(res.data)
    const hit = topics.value.find(item => String(item.topicId) === String(activeTopicId.value))
    if (hit) {
      activeTopicId.value = String(hit.topicId)
      const requested = String(route.query.topicId || '')
      if (requested && requested === String(hit.topicId)
          && autoOpenedTopicId.value !== requested) {
        autoOpenedTopicId.value = requested
        openTopic(hit.topicId)
      }
    } else if (!detailVisible.value) {
      activeTopicId.value = ''
      topic.value = null
    }
  } catch (err) {
    if (token !== listToken) return
    listError.value = err && err.message ? err.message : '讨论列表加载失败'
  } finally {
    if (token === listToken) listLoading.value = false
  }
}

async function loadTopic(topicId) {
  if (!topicId || !bindingId.value) return
  const token = ++topicToken
  topicLoading.value = true
  topicError.value = ''
  try {
    const res = await getDiscussion(topicId, bindingId.value)
    if (token !== topicToken) return
    topic.value = res.data || null
    replyTo.value = null
    replyContent.value = ''
    replyAnonymous.value = false
    postAnonymous.value = false
    loadIdeologyPoints(stageIdForTopic(topicId))
  } catch (err) {
    if (token !== topicToken) return
    topicError.value = err && err.message ? err.message : '讨论详情加载失败'
  } finally {
    if (token === topicToken) topicLoading.value = false
  }
}

/** 只有从课前学习带入的当前话题才带环节 ID，直接点列表话题时不展示思政。 */
function stageIdForTopic(topicId) {
  const queryStageId = route.query.stageId
  if (!queryStageId) return ''
  return String(route.query.topicId || '') === String(topicId) ? String(queryStageId) : ''
}

async function loadIdeologyPoints(stageId) {
  ideologyPoints.value = []
  if (!stageId || !bindingId.value) return
  try {
    const res = await getStageIdeologyPoints({
      bindingId: bindingId.value,
      stageKind: 'DISCUSSION',
      stageId
    })
    ideologyPoints.value = Array.isArray(res.data) ? res.data : []
  } catch (err) {
    ideologyPoints.value = []
  }
}

function openTopic(topicId) {
  const value = String(topicId)
  activeTopicId.value = value
  detailVisible.value = true
  loadTopic(topicId)
}

async function loadMembers() {
  if (!bindingId.value || membersLoading.value) return
  membersLoading.value = true
  try {
    const res = await listDiscussionMembers(bindingId.value)
    members.value = listRows(res.data)
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '学生名单加载失败')
  } finally {
    membersLoading.value = false
  }
}

function openCreate() {
  createForm.value = {
    title: '',
    content: '',
    category: '',
    publishScope: 'CLASS',
    publishUserIds: []
  }
  createVisible.value = true
  if (!members.value.length) loadMembers()
}

async function submitCreate() {
  const form = createForm.value
  const title = form.title.trim()
  const content = form.content.trim()
  if (!title) {
    ElMessage.warning('请输入话题标题')
    return
  }
  if (!content) {
    ElMessage.warning('请输入话题正文')
    return
  }
  if (form.publishScope === 'CUSTOM' && !form.publishUserIds.length) {
    ElMessage.warning('请选择至少一名学生')
    return
  }
  createSubmitting.value = true
  try {
    await createDiscussion({
      bindingId: Number(bindingId.value),
      title,
      content,
      category: form.category.trim() || null,
      publishScope: form.publishScope,
      publishUserIds: form.publishScope === 'CUSTOM' ? form.publishUserIds : null,
      allowReply: true,
      allowStudentTopic: true,
      allowAnonymous: false,
      allowAttachment: false
    })
    createVisible.value = false
    ElMessage.success('话题已发布')
    await loadTopics()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '发布失败')
  } finally {
    createSubmitting.value = false
  }
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
  } catch (_) {
    const input = document.createElement('textarea')
    input.value = text
    document.body.appendChild(input)
    input.select()
    document.execCommand('copy')
    document.body.removeChild(input)
  }
}

async function forwardTopic(item) {
  const base = `${window.location.origin}${window.location.pathname}#${route.path}`
  await copyText(`${base}?tab=discuss&topicId=${item.topicId}`)
  ElMessage.success('话题链接已复制，可转发给同学')
}

async function removeTopic(item) {
  try {
    await ElMessageBox.confirm(
      `确定删除话题「${item.title || '讨论话题'}」吗？删除后不可恢复。`,
      '删除话题',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch (_) {
    return
  }
  try {
    await deleteDiscussion(item.topicId, bindingId.value)
    ElMessage.success('话题已删除')
    if (String(activeTopicId.value) === String(item.topicId)) {
      detailVisible.value = false
      activeTopicId.value = ''
      topic.value = null
    }
    await loadTopics()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '删除失败')
  }
}

function handleTopicCommand(command, item) {
  if (command === 'forward') {
    forwardTopic(item)
  } else if (command === 'delete') {
    removeTopic(item)
  }
}

async function toggleTopicLike() {
  if (!topic.value || likeLoading.value) return
  likeLoading.value = true
  try {
    await discussionAction({
      bindingId: Number(bindingId.value),
      topicId: Number(topic.value.topicId),
      postId: null,
      action: 'like',
      value: !topic.value.myLiked
    })
    await loadTopic(topic.value.topicId)
    await refreshTopicList()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '点赞失败')
  } finally {
    likeLoading.value = false
  }
}

async function togglePostLike(post) {
  if (!topic.value) return
  try {
    await discussionAction({
      bindingId: Number(bindingId.value),
      topicId: Number(topic.value.topicId),
      postId: Number(post.postId),
      action: 'like',
      value: !post.myLiked
    })
    await loadTopic(topic.value.topicId)
    await refreshTopicList()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '点赞失败')
  }
}

function startReply(post) {
  if (!canReply.value) return
  replyTo.value = post
  replyContent.value = ''
  replyAnonymous.value = false
}

function cancelReply() {
  replyTo.value = null
  replyContent.value = ''
  replyAnonymous.value = false
}

async function submitPost() {
  if (!topic.value || !canPost.value) return
  const content = postContent.value.trim()
  if (!content) {
    ElMessage.warning('请输入讨论内容')
    return
  }
  posting.value = true
  try {
    await createDiscussionPost(topic.value.topicId, {
      bindingId: Number(bindingId.value),
      topicId: Number(topic.value.topicId),
      parentPostId: null,
      content,
      anonymous: Boolean(topic.value.allowAnonymous && postAnonymous.value),
      attachmentName: null,
      attachmentUrl: null
    })
    postContent.value = ''
    postAnonymous.value = false
    ElMessage.success('发布成功')
    await loadTopic(topic.value.topicId)
    await refreshTopicList()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '发布失败')
  } finally {
    posting.value = false
  }
}

async function submitReply(post) {
  if (!topic.value || !canReply.value) return
  const content = replyContent.value.trim()
  if (!content) {
    ElMessage.warning('请输入回复内容')
    return
  }
  posting.value = true
  try {
    await createDiscussionPost(topic.value.topicId, {
      bindingId: Number(bindingId.value),
      topicId: Number(topic.value.topicId),
      parentPostId: Number(post.postId),
      content,
      anonymous: Boolean(topic.value.allowAnonymous && replyAnonymous.value),
      attachmentName: null,
      attachmentUrl: null
    })
    cancelReply()
    ElMessage.success('回复成功')
    await loadTopic(topic.value.topicId)
    await refreshTopicList()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '回复失败')
  } finally {
    posting.value = false
  }
}

async function handleSelect(value) {
  select(value)
  await loadTopics()
}

async function refresh() {
  await load()
  await loadTopics()
}

watch(bindingId, value => {
  if (value) loadTopics()
})

watch(() => route.query.topicId, value => {
  autoOpenedTopicId.value = ''
  if (!value) return
  activeTopicId.value = String(value)
  if (topics.value.some(item => String(item.topicId) === String(value))) {
    openTopic(value)
    autoOpenedTopicId.value = String(value)
  } else if (bindingId.value) {
    loadTopics()
  }
})

onMounted(async () => {
  await load()
  if (bindingId.value) await loadTopics()
})
</script>

<style scoped>
.g3-discussion-page {
  padding-bottom: 24px;
}
.disc-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.disc-toolbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
}
.disc-toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}
.disc-search-pill {
  display: flex;
  align-items: center;
  width: 320px;
  height: 40px;
  padding: 0 14px 0 18px;
  background: #fff;
  border: 1px solid #dcdfe6;
  border-radius: 999px;
  transition: border-color 0.2s;
}
.disc-search-pill:hover,
.disc-search-pill:focus-within {
  border-color: #409eff;
}
.disc-search-type {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: none;
  font-size: 14px;
  color: #606266;
  cursor: pointer;
  outline: none;
}
.disc-search-caret {
  font-size: 12px;
  color: #909399;
}
.disc-search-divider {
  flex: none;
  width: 1px;
  height: 16px;
  margin: 0 12px;
  background: #e4e7ed;
}
.disc-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 14px;
  color: #303133;
}
.disc-search-input::placeholder {
  color: #a8abb2;
}
.disc-search-icon {
  flex: none;
  margin-left: 8px;
  font-size: 18px;
  color: #a8abb2;
  cursor: pointer;
}
.disc-search-icon:hover {
  color: #409eff;
}
.disc-filter {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 14px;
  border-bottom: 1px solid #f0f2f5;
}
.disc-class {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
  margin-right: 4px;
}
.disc-filter-select {
  width: 170px;
}
.disc-tabs {
  display: flex;
  align-items: center;
  gap: 28px;
  border-bottom: 1px solid #f0f2f5;
  margin-bottom: 12px;
}
.disc-tab {
  position: relative;
  padding: 12px 2px;
  font-size: 16px;
  color: #909399;
  cursor: pointer;
  transition: color 0.2s;
}
.disc-tab:hover {
  color: #409eff;
}
.disc-tab.active {
  color: #303133;
  font-weight: 600;
}
.disc-tab.active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 3px;
  border-radius: 2px;
  background: #3b82f6;
}
.disc-subhead {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 0;
  font-size: 14px;
  color: #303133;
}
.disc-count {
  font-size: 13px;
  color: #909399;
}
.disc-gap {
  margin-bottom: 12px;
}
.disc-list {
  min-height: 160px;
}
.disc-item {
  padding: 18px 4px;
  border-bottom: 1px solid #ebeef5;
  cursor: pointer;
  transition: background 0.2s;
}
.disc-item:hover {
  background: #fafcff;
}
.disc-item.active {
  background: #f5f9ff;
}
.disc-item-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.disc-avatar {
  flex: none;
  background: #e8f0fe;
  color: #3b82f6;
  font-size: 15px;
  font-weight: 600;
}
.disc-item-meta {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.disc-item-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #909399;
}
.disc-author {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}
.disc-time {
  color: #909399;
}
.disc-replied {
  background: #f2f3f5;
  border-color: #e4e7ed;
  color: #909399;
}
.disc-class-name {
  color: #c0c4cc;
}
.disc-item-more {
  flex: none;
  margin-left: auto;
  padding-left: 8px;
}
.disc-more-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  color: #3b82f6;
  cursor: pointer;
  transition: background 0.2s;
}
.disc-more-btn:hover {
  background: #eef5ff;
}
.disc-more-btn .el-icon {
  font-size: 18px;
  transform: rotate(90deg);
}
.disc-cat-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.disc-cat {
  background: #f5f1ff;
  border-color: #e5dcff;
  color: #8b5cf6;
}
.disc-state {
  font-size: 12px;
  color: #409eff;
}
.disc-state.is-open {
  color: #67c23a;
}
.disc-state.is-closed,
.disc-state.is-archived {
  color: #909399;
}
.disc-state.is-upcoming {
  color: #e6a23c;
}
.disc-item-body {
  margin: 10px 0 0 50px;
}
.disc-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.disc-snippet {
  margin: 6px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: #606266;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.disc-item-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 24px;
  margin-top: 10px;
  padding-right: 4px;
  font-size: 13px;
  color: #909399;
}
.disc-metric {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.disc-metric .el-icon {
  font-size: 16px;
  color: #3b82f6;
}
.disc-detail-body {
  min-height: 120px;
}
.disc-create-form {
  padding-right: 8px;
}
.g3-detail-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.g3-kind { font-size: 14px; font-weight: 600; color: #8b5cf6; }
.g3-like { margin-left: auto; }
.g3-detail-title { margin: 12px 0 8px; font-size: 16px; color: #303133; }
.g3-topic-body { margin: 0 0 10px; font-size: 13px; line-height: 1.8; color: #606266; white-space: pre-wrap; word-break: break-word; }
.g3-topic-tags { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; margin-bottom: 10px; }
.g3-topic-desc { margin-bottom: 12px; }
.g3-post-list { min-height: 100px; }
.g3-post { padding: 10px 0; border-bottom: 1px dashed #ebeef5; }
.g3-post:last-child { border-bottom: none; }
.g3-post-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.g3-post-head strong { font-size: 13px; color: #303133; }
.g3-hint { font-size: 12px; color: #909399; }
.g3-post-body { margin: 6px 0 0; font-size: 13px; line-height: 1.7; color: #606266; white-space: pre-wrap; word-break: break-word; }
.g3-post-attach { margin-top: 4px; font-size: 13px; }
.g3-post-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 4px; }
.g3-replies { margin: 8px 0 0 14px; padding-left: 10px; border-left: 2px solid #ebeef5; }
.g3-reply { padding: 4px 0; }
.g3-reply-box { margin-top: 8px; padding: 8px; background: #fafafa; border-radius: 6px; }
.g3-composer { margin-top: 12px; padding: 10px; border: 1px solid #ebeef5; border-radius: 6px; background: #fafafa; }
.g3-composer-actions { display: flex; align-items: center; justify-content: flex-end; gap: 10px; flex-wrap: wrap; margin-top: 8px; }
.g3-ideology-block {
  margin: 10px 0;
  padding: 10px 14px;
  background: #fffaf0;
  border: 1px solid #f5dab1;
  border-radius: 6px;
}
.g3-ideology-head { font-size: 13px; font-weight: 600; color: #b45309; margin-bottom: 6px; }
.g3-ideology-row { display: flex; align-items: baseline; gap: 8px; font-size: 13px; line-height: 1.7; color: #4b5563; padding: 2px 0; }
@media (max-width: 768px) {
  .disc-search-pill { width: 100%; }
  .disc-toolbar-right { width: 100%; }
  .disc-filter-select { width: 100%; }
  .disc-item-body { margin-left: 0; }
  .disc-title { white-space: normal; }
}
</style>

<style>
.disc-search-menu .el-dropdown-menu__item.is-active {
  color: #409eff;
  font-weight: 600;
}
</style>
