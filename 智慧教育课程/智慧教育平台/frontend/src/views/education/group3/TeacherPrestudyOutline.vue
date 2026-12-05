<template>
  <el-dialog
    v-model="visible"
    title="预习大纲"
    width="980px"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading" class="po-layout">
      <div class="po-left">
        <div class="po-left-title">课程大纲</div>
        <el-empty v-if="!chapters.length" description="课程大纲暂无章节" :image-size="70" />
        <div v-for="chapter in chapters" :key="chapter.unitId" class="po-chapter">
          <div class="po-chapter-title">{{ chapter.title }}</div>
          <button
            v-for="section in chapter.sections"
            :key="section.unitId"
            type="button"
            class="po-section"
            :class="{ active: Number(selectedUnitId) === Number(section.unitId) }"
            @click="selectSection(section.unitId)"
          >
            <span>{{ section.title }}</span>
            <el-tag size="small" type="info">{{ section.stages.length }}</el-tag>
          </button>
        </div>
      </div>

      <div class="po-right">
        <div class="po-form">
          <el-select v-model="createKind" style="width: 120px">
            <el-option label="题目" value="QUIZ" />
            <el-option label="资料" value="RESOURCE" />
            <el-option label="讨论" value="DISCUSSION" />
          </el-select>
          <el-select
            v-if="createKind === 'QUIZ'"
            v-model="createRefId"
            filterable
            placeholder="选择题目"
            style="width: 280px"
          >
            <el-option
              v-for="item in questionVersions"
              :key="item.versionId"
              :label="item.title || item.stem || `题目 ${item.versionId}`"
              :value="Number(item.versionId)"
            />
          </el-select>
          <el-select
            v-else-if="createKind === 'RESOURCE'"
            v-model="createRefId"
            filterable
            placeholder="选择资料版本"
            style="width: 280px"
          >
            <el-option
              v-for="item in materialVersions"
              :key="item.versionId"
              :label="`${item.title || '未命名资料'} · V${item.versionNo || 1}`"
              :value="Number(item.versionId)"
            />
          </el-select>
          <template v-else>
            <el-input v-model="createTitle" placeholder="讨论标题" style="width: 200px" />
            <el-input v-model="createContent" placeholder="讨论正文" style="width: 280px" />
          </template>
          <el-button type="primary" :loading="saving" @click="addStage">添加到当前小节</el-button>
        </div>

        <div class="po-stage-head">
          <span>当前小节环节</span>
          <span class="po-hint">勾选未发布环节后可按课次发布</span>
        </div>
        <el-empty v-if="!currentStages.length" description="当前小节还没有预习环节" :image-size="60" />
        <div v-else class="po-stages">
          <div v-for="stage in currentStages" :key="stage.stageId" class="po-stage">
            <el-checkbox
              :model-value="selectedStageIds.includes(stage.stageId)"
              :disabled="stage.publishId != null"
              @change="toggleStage(stage)"
            />
            <span class="po-kind">{{ kindLabel(stage.stageKind) }}</span>
            <span class="po-title">{{ stage.title }}</span>
            <el-tag v-if="stage.publishId" size="small" type="success">已发布</el-tag>
            <el-tag v-else size="small" type="info">未发布</el-tag>
            <span v-if="stage.publishId" class="po-hint">{{ lessonTitle(stage.publishedLessonId) }}</span>
            <el-button
              v-if="stage.publishId"
              link
              type="warning"
              @click="withdrawStage(stage)"
            >撤回</el-button>
            <el-button v-else link type="danger" @click="removeStage(stage)">删除</el-button>
          </div>
        </div>

        <el-divider content-position="left">按课次发布</el-divider>
        <div class="po-form">
          <el-select v-model="publishLessonId" placeholder="选择课次" style="width: 260px">
            <el-option
              v-for="item in lessons"
              :key="item.lessonId"
              :label="`${item.title || '未命名课次'}${item.scheduledAt ? ' · ' + formatTime(item.scheduledAt) : ''}`"
              :value="Number(item.lessonId)"
            />
          </el-select>
          <el-date-picker
            v-model="publishRange"
            type="datetimerange"
            start-placeholder="开放时间"
            end-placeholder="截止时间"
            style="width: 340px"
          />
          <el-button type="primary" :loading="publishing" @click="publishSelected">发布所选环节</el-button>
        </div>
        <div class="po-hint">发布后学生端可在大纲中点击查看；未发布或未到开放时间会提示“该环节未开放”。</div>
      </div>
    </div>
  </el-dialog>
</template>

<script setup name="TeacherPrestudyOutline">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createPrestudyStage,
  deletePrestudyStage,
  getPrepareOutline,
  publishPrestudyStages,
  withdrawPrestudyStages
} from '@/api/education/group3'

const props = defineProps({
  bindingId: { type: [String, Number], default: '' },
  lessons: { type: Array, default: () => [] },
  questionVersions: { type: Array, default: () => [] },
  materialVersions: { type: Array, default: () => [] }
})

const KIND_LABELS = { QUIZ: '题目', RESOURCE: '资料', DISCUSSION: '讨论' }

const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const units = ref([])
const stages = ref([])
const selectedUnitId = ref('')
const createKind = ref('QUIZ')
const createRefId = ref(null)
const createTitle = ref('')
const createContent = ref('')
const selectedStageIds = ref([])
const publishLessonId = ref(null)
const publishRange = ref([])

const chapters = computed(() => {
  const byId = new Map()
  units.value.forEach(unit => byId.set(String(unit.unitId), { ...unit, sections: [] }))
  const roots = []
  units.value.forEach(unit => {
    const node = byId.get(String(unit.unitId))
    const parentId = unit.parentUnitId ? String(unit.parentUnitId) : ''
    if (parentId && byId.has(parentId)) {
      byId.get(parentId).sections.push(node)
    } else {
      roots.push(node)
    }
  })
  return roots.map(root => {
    const sections = String(root.unitKind || '').toUpperCase() === 'SECTION'
      ? [root]
      : root.sections
    return {
      unitId: root.unitId,
      title: root.title,
      sections: sections.map(section => ({
        ...section,
        stages: stages.value.filter(stage => Number(stage.unitId) === Number(section.unitId))
      }))
    }
  })
})

const currentStages = computed(() =>
  stages.value.filter(stage => Number(stage.unitId) === Number(selectedUnitId.value)))

function kindLabel(kind) {
  return KIND_LABELS[kind] || '环节'
}

function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return `${date.getMonth() + 1}-${date.getDate()} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

function lessonTitle(lessonId) {
  const lesson = props.lessons.find(item => Number(item.lessonId) === Number(lessonId))
  return lesson ? lesson.title || '' : ''
}

function resetForms() {
  createKind.value = 'QUIZ'
  createRefId.value = null
  createTitle.value = ''
  createContent.value = ''
  selectedStageIds.value = []
  publishLessonId.value = null
  const start = new Date()
  start.setMinutes(0, 0, 0)
  publishRange.value = [start, new Date(start.getTime() + 48 * 3600 * 1000)]
}

async function load() {
  if (!props.bindingId) return
  loading.value = true
  try {
    const res = await getPrepareOutline(props.bindingId)
    const data = (res && res.data) || {}
    units.value = Array.isArray(data.units) ? data.units : []
    stages.value = Array.isArray(data.stages) ? data.stages : []
    if (!selectedUnitId.value) {
      const firstSection = units.value.find(unit => String(unit.unitKind).toUpperCase() === 'SECTION')
      selectedUnitId.value = firstSection ? firstSection.unitId : ''
    }
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '预习大纲加载失败')
  } finally {
    loading.value = false
  }
}

async function open() {
  visible.value = true
  selectedUnitId.value = ''
  resetForms()
  await load()
}

function selectSection(unitId) {
  if (String(selectedUnitId.value) === String(unitId)) return
  selectedUnitId.value = unitId
  selectedStageIds.value = []
}

async function addStage() {
  if (!props.bindingId) return
  if (!selectedUnitId.value) {
    ElMessage.warning('请先选择小节')
    return
  }
  const payload = {
    bindingId: Number(props.bindingId),
    unitId: Number(selectedUnitId.value),
    stageKind: createKind.value
  }
  if (createKind.value === 'QUIZ' || createKind.value === 'RESOURCE') {
    if (!createRefId.value) {
      ElMessage.warning(createKind.value === 'QUIZ' ? '请选择题目' : '请选择资料')
      return
    }
    payload.refId = Number(createRefId.value)
  } else {
    if (!createTitle.value.trim() || !createContent.value.trim()) {
      ElMessage.warning('请填写讨论标题和正文')
      return
    }
    payload.title = createTitle.value.trim()
    payload.content = createContent.value.trim()
  }
  saving.value = true
  try {
    await createPrestudyStage(payload)
    ElMessage.success('预习环节已添加')
    createRefId.value = null
    createTitle.value = ''
    createContent.value = ''
    await load()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '添加失败')
  } finally {
    saving.value = false
  }
}

function toggleStage(stage) {
  const index = selectedStageIds.value.indexOf(stage.stageId)
  if (index >= 0) {
    selectedStageIds.value.splice(index, 1)
  } else {
    selectedStageIds.value.push(stage.stageId)
  }
}

async function publishSelected() {
  if (!selectedStageIds.value.length) {
    ElMessage.warning('请勾选要发布的环节')
    return
  }
  if (!publishLessonId.value) {
    ElMessage.warning('请选择课次')
    return
  }
  if (!publishRange.value || publishRange.value.length < 2) {
    ElMessage.warning('请选择开放与截止时间')
    return
  }
  publishing.value = true
  try {
    await publishPrestudyStages(publishLessonId.value, {
      bindingId: Number(props.bindingId),
      stageIds: selectedStageIds.value,
      opensAt: new Date(publishRange.value[0]).toISOString(),
      closesAt: new Date(publishRange.value[1]).toISOString()
    })
    ElMessage.success('预习环节已发布')
    selectedStageIds.value = []
    await load()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '发布失败')
  } finally {
    publishing.value = false
  }
}

async function withdrawStage(stage) {
  try {
    await ElMessageBox.confirm(`确认撤回环节「${stage.title}」？撤回后学生端立即变为未开放。`, '撤回预习环节', {
      type: 'warning'
    })
  } catch (err) {
    return
  }
  try {
    await withdrawPrestudyStages(stage.publishedLessonId, {
      bindingId: Number(props.bindingId),
      stageIds: [stage.stageId]
    })
    ElMessage.success('已撤回')
    await load()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '撤回失败')
  }
}

async function removeStage(stage) {
  try {
    await ElMessageBox.confirm(`确认删除环节「${stage.title}」？`, '删除预习环节', { type: 'warning' })
  } catch (err) {
    return
  }
  try {
    await deletePrestudyStage(stage.stageId, Number(props.bindingId))
    ElMessage.success('已删除')
    await load()
  } catch (err) {
    ElMessage.error(err && err.message ? err.message : '删除失败')
  }
}

defineExpose({ open })
</script>

<style scoped>
.po-layout { display: grid; grid-template-columns: 280px minmax(0, 1fr); gap: 16px; }
.po-left { border: 1px solid #ebeef5; border-radius: 8px; padding: 12px; max-height: 520px; overflow: auto; }
.po-left-title { font-size: 14px; font-weight: 600; color: #303133; margin-bottom: 10px; }
.po-chapter { margin-bottom: 12px; }
.po-chapter-title { font-size: 13px; font-weight: 600; color: #606266; margin-bottom: 6px; }
.po-section { display: flex; align-items: center; justify-content: space-between; gap: 8px; width: 100%; padding: 6px 8px; margin-bottom: 4px; border: 1px solid transparent; border-radius: 6px; background: #fafafa; color: #303133; font-size: 13px; cursor: pointer; }
.po-section:hover { border-color: #14b8a6; }
.po-section.active { border-color: #14b8a6; background: #f0fdfa; }
.po-right { min-width: 0; }
.po-form { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.po-stage-head { display: flex; align-items: center; justify-content: space-between; margin: 16px 0 8px; font-size: 14px; font-weight: 600; color: #303133; }
.po-stages { display: flex; flex-direction: column; gap: 8px; }
.po-stage { display: flex; align-items: center; gap: 8px; padding: 8px 10px; border: 1px solid #ebeef5; border-radius: 6px; }
.po-kind { flex: 0 0 auto; font-size: 12px; color: #14b8a6; border: 1px solid #99f6e4; background: #f0fdfa; border-radius: 4px; padding: 1px 6px; }
.po-title { flex: 1; min-width: 0; font-size: 13px; color: #303133; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.po-hint { font-size: 12px; color: #909399; }
</style>
