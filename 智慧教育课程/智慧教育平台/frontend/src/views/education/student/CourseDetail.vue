<template>
  <div class="app-container group2-page">
    <el-result v-if="fatal" icon="warning" :title="fatalTitle" :sub-title="fatalText">
      <template #extra>
        <el-button type="primary" @click="$router.push('/student/courses')">返回</el-button>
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
            <el-tag type="success">在修</el-tag>
            <h2>{{ course.name || '课程' }}</h2>
          </div>
          <div class="edu-hero-meta">
            <span>{{ course.teacherName || '教师' }}</span>
            <span>{{ course.className || '本班' }}</span>
            <span v-if="totalUnits">已学 {{ learnedCount }}/{{ totalUnits }}</span>
          </div>
        </div>
      </div>

      <el-tabs v-model="activeTab" class="edu-tabs">
        <el-tab-pane label="目录" name="outline">
          <course-outline :course="course" readonly />
        </el-tab-pane>
        <el-tab-pane label="课程资料" name="material" lazy>
          <group3-course-section v-if="course.id && activeTab === 'material'" :course-id="courseId" v-slot="{ bindingId }">
            <student-materials :key="bindingId" :context-binding-id="bindingId" />
          </group3-course-section>
        </el-tab-pane>
        <el-tab-pane label="课前学习" name="prepare" lazy>
          <group3-course-section v-if="course.id && activeTab === 'prepare'" :course-id="courseId" v-slot="{ bindingId }">
            <student-prestudy :key="bindingId" :context-binding-id="bindingId" />
          </group3-course-section>
        </el-tab-pane>
        <el-tab-pane label="讨论" name="discuss" lazy>
          <group3-course-section v-if="course.id && activeTab === 'discuss'" :course-id="courseId" v-slot="{ bindingId }">
            <student-discussion :key="bindingId" :context-binding-id="bindingId" />
          </group3-course-section>
        </el-tab-pane>
        <el-tab-pane label="同步课堂" name="classroom" lazy>
          <student-classroom v-if="bindingId" :key="'classroom-' + bindingId" :context-binding-id="bindingId" />
          <el-card v-else shadow="never">
            <el-empty
              description="未找到本课教学班绑定。请先在顶部课程上下文中选择课程与教学班，或确认你已在该班名单中。"
              :image-size="80"
            />
          </el-card>
        </el-tab-pane>
        <el-tab-pane label="课后学习" name="homework">
          <el-empty :description="placeholder('homework')" :image-size="80" />
        </el-tab-pane>
      </el-tabs>
    </template>
  </div>
</template>

<script setup name="EduStudentCourseDetail">
import { ref, computed, defineAsyncComponent, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCourse } from '@/api/education/course'
import { eduErrorText } from '@/api/education/http'
import CourseOutline from '@/components/education/CourseOutline.vue'
import Group3CourseSection from '../group3/Group3CourseSection.vue'
import { context } from '@/education/context'

const StudentMaterials = defineAsyncComponent(() => import('../group3/StudentMaterials.vue'))
const StudentPrestudy = defineAsyncComponent(() => import('../group3/StudentPrestudy.vue'))
const StudentDiscussion = defineAsyncComponent(() => import('../group3/StudentDiscussion.vue'))
const StudentClassroom = defineAsyncComponent(() => import('../group4/StudentClassroom.vue'))

const route = useRoute()
const router = useRouter()
const courseId = computed(() => route.params.courseId)

const loading = ref(false)
const errorText = ref('')
const fatal = ref(false)
const fatalText = ref('')
const fatalTitle = ref('无法打开课程')
const course = ref({})
const tabs = ['outline', 'material', 'prepare', 'discuss', 'classroom', 'homework']
const activeTab = computed({
  get() { return tabs.includes(route.query.tab) ? route.query.tab : 'outline' },
  set(tab) {
    const { topicId, assignmentId, resourceId, ...query } = route.query
    router.replace({ query: { ...query, tab } })
  }
})

const bindingId = computed(() => {
  const courseSpaceId = String(course.value.id || '')
  const selected = context.current
  const sameCourse = selected?.courseSpaceId && String(selected.courseSpaceId) === courseSpaceId
  const fromContextList = (context.courses || []).find(
    item => String(item.courseSpaceId || item.id || '') === courseSpaceId && item.bindingId
  )
  const fromClasses = (course.value.classes || []).find(item => item.bindingId) || course.value.classes?.[0]
  return String(
    (sameCourse ? selected.bindingId : '') ||
    route.query.bindingId ||
    course.value.bindingId ||
    fromContextList?.bindingId ||
    fromClasses?.bindingId ||
    fromClasses?.id ||
    ''
  )
})

const PLACEHOLDER = {
  homework: '该功能尚未开放。'
}

const totalUnits = computed(() => (course.value.units || []).reduce((sum, unit) => sum + 1 + (unit.children || []).length, 0))
const learnedCount = computed(() => (course.value.learnedUnitIds || []).length)

function placeholder(tab) {
  return PLACEHOLDER[tab] || '该模块尚未开放。'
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
      fatalTitle.value = '没有访问权限'
      fatalText.value = '你不在本课程任意绑定班级，或课程已撤回发布。'
    } else if (e.kind === 'business' && /不存在/.test(e.message)) {
      fatal.value = true
      fatalText.value = '课程不存在，可能已被删除。'
    } else {
      errorText.value = eduErrorText(e)
    }
  } finally {
    loading.value = false
  }
}

watch(courseId, load, { immediate: true })
</script>

<style scoped>
.edu-hero {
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
  font-size: 20px;
  color: #303133;
}
.edu-hero-meta {
  margin-top: 10px;
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #606266;
}
</style>
