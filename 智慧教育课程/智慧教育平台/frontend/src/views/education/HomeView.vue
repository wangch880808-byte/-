<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { canOpen, session } from '@/education/session.js'
import { pages } from '@/education/ui-pages.js'
import { context, prepareContext } from '@/education/workspace.js'
import { getActiveSession } from '@/api/education/classroom'
import { statusText, statusType } from '@/utils/classroom'

const router = useRouter()
const available = computed(() => pages.filter(canOpen))
const role = computed(() => session.role)
const loadingClassroom = ref(false)
const classroomItems = ref([])

const bindings = computed(() => {
  const rows = []
  for (const course of context.courses || []) {
    for (const item of course.classes || []) {
      if (!item.bindingId) continue
      rows.push({
        courseSpaceId: course.courseSpaceId,
        courseTitle: course.title,
        classId: item.classId,
        className: item.className,
        bindingId: String(item.bindingId)
      })
    }
  }
  return rows
})

async function refreshClassroomEntries() {
  if (!['teacher', 'student'].includes(role.value)) {
    classroomItems.value = []
    return
  }
  loadingClassroom.value = true
  try {
    await prepareContext(false)
    const list = await Promise.all(bindings.value.map(async row => {
      try {
        const active = await getActiveSession(row.bindingId)
        return {
          ...row,
          sessionId: active?.sessionId || null,
          status: active?.status || 'PLANNED',
          pageNo: active?.pageNo || null
        }
      } catch {
        return { ...row, sessionId: null, status: 'PLANNED', pageNo: null }
      }
    }))
    classroomItems.value = list
  } finally {
    loadingClassroom.value = false
  }
}

function classroomLink(item) {
  return {
    path: `/${role.value}/courses/${item.courseSpaceId}`,
    query: {
      bindingId: item.bindingId,
      courseSpaceId: item.courseSpaceId,
      classId: item.classId,
      tab: 'classroom'
    }
  }
}

function openClassroom(item) {
  router.push(classroomLink(item))
}

const teacherEntries = computed(() => classroomItems.value)
const studentLiveEntries = computed(() =>
  classroomItems.value.filter(item => item.status === 'RUNNING' || item.status === 'PAUSED')
)

onMounted(refreshClassroomEntries)
watch(() => [role.value, context.courses.length], () => {
  refreshClassroomEntries()
})
</script>

<template>
  <div class="panel home-panel">
    <h2>{{ session.user?.nickName || session.user?.userName }}，欢迎回来</h2>

    <section v-if="role === 'teacher'" class="classroom-section">
      <div class="section-head">
        <h3>今日课程 / 快捷上课</h3>
        <button class="ui-btn" type="button" :disabled="loadingClassroom" @click="refreshClassroomEntries">
          {{ loadingClassroom ? '刷新中…' : '刷新' }}
        </button>
      </div>
      <p class="section-tip">进入课堂教学控制台开始上课、翻页或打开投影。</p>
      <div v-if="loadingClassroom && !teacherEntries.length" class="state" role="status">正在加载课堂…</div>
      <div v-else-if="!teacherEntries.length" class="state" role="status">暂无可上课的教学班，请先绑定课程与班级。</div>
      <div v-else class="classroom-grid">
        <article v-for="item in teacherEntries" :key="item.bindingId" class="classroom-card">
          <div class="card-main">
            <strong>{{ item.courseTitle }}</strong>
            <span>{{ item.className }}</span>
            <span class="status-pill" :data-type="statusType(item.status)">{{ statusText(item.status) }}</span>
          </div>
          <div class="card-actions">
            <button class="ui-btn" type="button" @click="openClassroom(item)">
              {{ item.sessionId ? '进入课堂教学' : '快捷上课' }}
            </button>
          </div>
        </article>
      </div>
    </section>

    <section v-else-if="role === 'student'" class="classroom-section">
      <div class="section-head">
        <h3>正在上课 / 一键加入</h3>
        <button class="ui-btn" type="button" :disabled="loadingClassroom" @click="refreshClassroomEntries">
          {{ loadingClassroom ? '刷新中…' : '刷新' }}
        </button>
      </div>
      <p class="section-tip">仅展示进行中或已暂停的课堂，点进去即可跟页、签到与作答。</p>
      <div v-if="loadingClassroom && !studentLiveEntries.length" class="state" role="status">正在查找课堂…</div>
      <div v-else-if="!studentLiveEntries.length" class="state" role="status">当前没有正在进行的课堂。</div>
      <div v-else class="classroom-grid">
        <article v-for="item in studentLiveEntries" :key="item.bindingId" class="classroom-card">
          <div class="card-main">
            <strong>{{ item.courseTitle }}</strong>
            <span>{{ item.className }}</span>
            <span class="status-pill" :data-type="statusType(item.status)">{{ statusText(item.status) }}</span>
            <span v-if="item.pageNo" class="muted">第 {{ item.pageNo }} 页</span>
          </div>
          <div class="card-actions">
            <button class="ui-btn" type="button" @click="openClassroom(item)">一键加入</button>
          </div>
        </article>
      </div>
    </section>

    <div v-if="available.length" class="workspace-shortcuts">
      <router-link
        v-for="page in available"
        :key="page.id"
        class="ui-btn"
        :to="'/' + session.role + '/' + page.path"
      >{{ page.title }}</router-link>
    </div>
    <p v-else-if="role === 'admin'" class="state" role="status">当前暂无可用功能，已授权功能开放后会显示在这里。</p>
  </div>
</template>

<style scoped>
.home-panel { display: flex; flex-direction: column; gap: 20px; }
.classroom-section { display: flex; flex-direction: column; gap: 10px; }
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.section-head h3 { margin: 0; font-size: 18px; }
.section-tip { margin: 0; color: #6b7280; font-size: 13px; }
.classroom-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 12px;
}
.classroom-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
}
.card-main {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}
.card-main strong { font-size: 15px; }
.card-main span { color: #4b5563; font-size: 13px; }
.card-main .muted { color: #9ca3af; }
.status-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  background: #e5e7eb;
  color: #374151;
}
.status-pill[data-type="success"] { background: #dcfce7; color: #166534; }
.status-pill[data-type="warning"] { background: #fef3c7; color: #92400e; }
.status-pill[data-type="info"] { background: #e0e7ff; color: #3730a3; }
.card-actions { display: flex; gap: 8px; }
</style>
