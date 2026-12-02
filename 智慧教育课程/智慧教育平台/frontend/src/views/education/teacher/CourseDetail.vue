<template>
  <div class="app-container group2-page">
    <el-result v-if="fatal" icon="warning" :title="fatalTitle" :sub-title="fatalText">
      <template #extra>
        <el-button type="primary" @click="$router.push('/teacher/courses')">返回</el-button>
        <el-button @click="load">重试</el-button>
      </template>
    </el-result>

    <template v-else>
      <el-alert
        v-if="errorText && !fatal"
        :title="errorText"
        type="warning"
        show-icon
        :closable="false"
        class="mb8"
      />

      <div v-loading="loading" class="edu-hero">
        <div class="edu-hero-main">
          <div class="edu-hero-title">
            <el-tag :type="statusTag(course.status)">{{ statusLabel(course.status) }}</el-tag>
            <h2>{{ course.name || '课程' }}</h2>
          </div>
          <div class="edu-hero-meta">
            <span>{{ course.teacherName || '未指定教师' }}</span>
            <span>{{ course.classCount || 0 }} 个教学班</span>
            <span>{{ course.studentCount || 0 }} 名学生</span>
          </div>
        </div>
        <div v-if="canManage || course.canManageOutline || course.canManagePoints" class="edu-hero-actions">
          <el-button v-if="canManage" @click="openEdit">编辑课程</el-button>
          <el-button v-if="(course.canManageOutline || course.canManagePoints) && course.outlineDirty && course.status !== 'ARCHIVED'" type="warning" plain
            :loading="publishing" @click="publishOutline">发布目录</el-button>
          <el-button v-if="canManage" type="info" plain @click="archiveCourse">归档课程</el-button>
          <el-button v-if="course.canManage === true" :type="isActive ? 'danger' : 'success'" plain @click="toggleStatus">
            {{ isActive ? '撤回发布' : course.status === 'ARCHIVED' ? '重新发布' : '发布课程' }}
          </el-button>
        </div>
      </div>

      <el-alert
        v-if="(course.canManageOutline || course.canManagePoints) && course.outlineDirty"
        title="目录有未发布的改动，学生看到的是上次发布的版本。点击右上角「发布目录」后生效。"
        type="warning"
        show-icon
        :closable="false"
        class="mb8"
      />

      <el-tabs v-model="activeTab" class="edu-tabs">
        <el-tab-pane label="目录" name="outline">
          <course-outline :course="course" :readonly="!canEditOutline" @saved="load" />
        </el-tab-pane>

        <el-tab-pane label="班级管理" name="classes" lazy>
          <course-classes
            v-if="course.id"
            :course-id="courseId"
            :classes="classes"
            :can-manage="canManage"
            :can-manage-students="course.canManageRoster === true && course.status !== 'ARCHIVED'"
            @changed="load"
          />
        </el-tab-pane>

        <el-tab-pane label="教师团队" name="team" lazy>
          <course-team v-if="course.id" :course-id="courseId" :can-manage="canManage" />
        </el-tab-pane>

        <el-tab-pane label="操作日志" name="log" lazy>
          <course-log v-if="course.id" :course-id="courseId" />
        </el-tab-pane>

        <el-tab-pane label="课程建设" name="material" lazy>
          <group3-course-section v-if="course.id && activeTab === 'material'" :course-id="courseId" :empty-message="group3Empty" v-slot="{ bindingId }">
            <teacher-studio :key="bindingId" :context-binding-id="bindingId" :can-manage-outline="course.canManageOutline" />
          </group3-course-section>
        </el-tab-pane>
        <el-tab-pane label="课前准备" name="prepare" lazy>
          <group3-course-section v-if="course.id && activeTab === 'prepare'" :course-id="courseId" :empty-message="group3Empty" v-slot="{ bindingId }">
            <teacher-prepare :key="bindingId" :context-binding-id="bindingId" />
          </group3-course-section>
        </el-tab-pane>
        <el-tab-pane label="课堂教学" name="classroom" lazy>
          <teacher-classroom v-if="bindingId" :key="bindingId" :context-binding-id="bindingId" />
          <el-card v-else shadow="never">
            <el-empty description="请先在顶部选择课程与教学班" :image-size="80" />
          </el-card>
        </el-tab-pane>
        <el-tab-pane label="作业" name="homework">
          <el-empty :description="placeholder('homework')" :image-size="80" />
        </el-tab-pane>
        <el-tab-pane label="统计" name="stat">
          <el-empty :description="placeholder('stat')" :image-size="80" />
        </el-tab-pane>
      </el-tabs>
    </template>

    <course-form-dialog v-model="editOpen" :course="course" @saved="load" />
  </div>
</template>

<script setup name="EduTeacherCourseDetail">
import { ref, computed, defineAsyncComponent, getCurrentInstance, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCourse, changeCourseStatus, publishCourseOutline } from '@/api/education/course'
import { eduErrorText } from '@/api/education/http'
import CourseOutline from '@/components/education/CourseOutline.vue'
import CourseFormDialog from '@/components/education/CourseFormDialog.vue'
import CourseClasses from './CourseClasses.vue'
import CourseTeam from './CourseTeam.vue'
import CourseLog from './CourseLog.vue'
import Group3CourseSection from '../group3/Group3CourseSection.vue'
import { context } from '@/education/context'

const TeacherStudio = defineAsyncComponent(() => import('../group3/TeacherStudio.vue'))
const TeacherPrepare = defineAsyncComponent(() => import('../group3/TeacherPrepare.vue'))
const TeacherClassroom = defineAsyncComponent(() => import('../group4/TeacherClassroom.vue'))

const { proxy } = getCurrentInstance()
const route = useRoute()
const router = useRouter()

const courseId = computed(() => route.params.courseId)

const loading = ref(false)
const errorText = ref('')
const fatal = ref(false)
const fatalText = ref('')
const course = ref({})
const tabs = ['outline', 'classes', 'team', 'log', 'material', 'prepare', 'classroom', 'homework', 'stat']
const activeTab = computed({
  get() {
    const tab = { studio: 'material', discuss: 'prepare' }[route.query.tab] || route.query.tab
    return tabs.includes(tab) ? tab : 'outline'
  },
  set(tab) { router.replace({ query: { ...route.query, tab } }) }
})
const group3Empty = '请先添加有效教学班，并确认你拥有该班的发布权限。'

const bindingId = computed(() => {
  const courseSpaceId = String(course.value.id || '')
  const selected = context.current
  const sameCourse = selected?.courseSpaceId && String(selected.courseSpaceId) === courseSpaceId
  const fromClasses = (course.value.classes || []).find(item => item.bindingId) || course.value.classes?.[0]
  return String(
    (sameCourse ? selected.bindingId : '') ||
    route.query.bindingId ||
    course.value.bindingId ||
    fromClasses?.bindingId ||
    fromClasses?.id ||
    ''
  )
})

const editOpen = ref(false)
const publishing = ref(false)

const STATUS = { DRAFT: '草稿', ACTIVE: '已发布', ARCHIVED: '已归档' }
const PLACEHOLDER = {
  homework: '该功能尚未开放。',
  stat: '该功能尚未开放。'
}

const canManage = computed(() => course.value.canManage === true && course.value.status !== 'ARCHIVED')
const canEditOutline = computed(() =>
  course.value.status !== 'ARCHIVED' &&
  (course.value.canManageOutline === true || course.value.canManagePoints === true)
)
const isActive = computed(() => course.value.status === 'ACTIVE')
const classes = computed(() => course.value.classes || [])

function statusLabel(value) {
  return STATUS[value] || value || '未知'
}

function statusTag(value) {
  if (value === 'ACTIVE') return 'success'
  if (value === 'ARCHIVED') return 'info'
  return 'warning'
}

function placeholder(tab) {
  return PLACEHOLDER[tab] || '该模块尚未排期。'
}

async function load() {
  loading.value = true
  errorText.value = ''
  fatal.value = false
  try {
    const res = await getCourse(courseId.value)
    course.value = res.data || {}
  } catch (e) {
    course.value = {}
    if (e.kind === 'forbidden') {
      fatal.value = true
      fatalText.value = '你没有这门课的访问权限，或教师团队关系已失效。'
    } else if (e.kind === 'business' && /不存在/.test(e.message)) {
      fatal.value = true
      fatalText.value = '课程不存在，可能已被删除或链接里的编号不对。'
    } else {
      errorText.value = eduErrorText(e)
    }
  } finally {
    loading.value = false
  }
}

const fatalTitle = computed(() => '无法打开课程')

function openEdit() {
  editOpen.value = true
}

async function publishOutline() {
  if (publishing.value) return
  try {
    await proxy.$modal.confirm('发布后，学生将看到最新的目录与章节内容。')
  } catch (e) {
    return
  }
  publishing.value = true
  try {
    await publishCourseOutline(courseId.value)
    proxy.$modal.msgSuccess('目录已发布')
    load()
  } catch (e) {
    proxy.$modal.msgError(eduErrorText(e))
  } finally {
    publishing.value = false
  }
}

async function toggleStatus() {
  const publish = !isActive.value
  const restoring = course.value.status === 'ARCHIVED'
  try {
    await proxy.$modal.confirm(
      restoring
        ? '重新发布后，本课程教学班的学生将重新看到这门课。'
        : publish
          ? '发布后，本课程教学班的学生就能看到这门课。'
          : '撤回后学生端立刻看不到这门课，已提交的作业与成绩不受影响。'
    )
  } catch (e) {
    return
  }
  try {
    await changeCourseStatus(courseId.value, publish ? 'ACTIVE' : 'DRAFT')
    proxy.$modal.msgSuccess(restoring ? '已重新发布' : publish ? '已发布' : '已撤回')
    load()
  } catch (e) {
    proxy.$modal.msgError(eduErrorText(e))
  }
}

async function archiveCourse() {
  try {
    await proxy.$modal.confirm('归档后学生端将立刻看不到这门课，课程变为只读；之后可在本页重新发布恢复。')
  } catch (e) {
    return
  }
  try {
    await changeCourseStatus(courseId.value, 'ARCHIVED')
    proxy.$modal.msgSuccess('课程已归档')
    load()
  } catch (e) {
    proxy.$modal.msgError(eduErrorText(e))
  }
}

watch(courseId, load, { immediate: true })
</script>

<style scoped>
.edu-hero {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 4px 4px 16px;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 16px;
}
.edu-tabs > :deep(.el-tabs__header) {
  display: none;
}
.edu-hero-title {
  display: flex;
  align-items: center;
  gap: 10px;
}
.edu-hero-title h2 {
  margin: 0;
  font-size: 22px;
  color: #303133;
}
.edu-hero-meta {
  margin-top: 10px;
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 14px;
  color: #606266;
}
.edu-hero-actions {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
