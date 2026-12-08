<template>
  <div class="learning-shell">
    <WorkspaceHeader kind="learning" />
    <ChapterReader v-if="studying" :key="studying.classId" :course="studying" @close="studying = undefined" />
    <main v-else class="edu-page learning-main">
      <section class="learning-intro">
        <h1 class="edu-page-heading">我的学习</h1>
        <SemesterSelect v-model="semesterId" :options="semesters" />
        <el-button v-if="canJoin" type="primary" @click="openJoin">用邀请码加入课程</el-button>
      </section>
      <el-tabs v-model="tab" @tab-change="refresh">
        <el-tab-pane label="学期课程" name="current" />
        <el-tab-pane v-if="canJoin" label="加入申请" name="applications" />
      </el-tabs>
      <el-alert v-if="failed" title="无法加载学习记录" type="error" :closable="false">
        <el-button type="primary" link @click="load">重试</el-button>
      </el-alert>
      <el-table v-else-if="tab === 'applications'" v-loading="loading" :data="applications" row-key="id" empty-text="暂无加入申请">
        <el-table-column prop="courseName" label="课程" min-width="145" />
        <el-table-column prop="className" label="教学班" min-width="115" />
        <el-table-column label="申请时间" min-width="155"><template #default="{row}">{{ formatDate(new Date(row.createTime)) }}</template></el-table-column>
        <el-table-column label="进度" min-width="100"><template #default="{row}">{{ applicationStatus[row.status as 0 | 1 | 2] }}</template></el-table-column>
      </el-table>
      <template v-else>
        <div v-loading="loading" class="learning-cards">
          <article v-for="course in courses" :key="course.classId" class="learning-card">
            <div class="card-image">
              <img v-if="course.coverUrl" :src="course.coverUrl" alt="" />
              <Icon v-else icon="ep:school" :size="51" />
            </div>
            <div class="card-text">
              <span>{{ course.semesterName }}</span>
              <h2>{{ course.courseName }}</h2>
              <p>{{ course.className }}<template v-if="course.teacherName"> · {{ course.teacherName }}</template></p>
              <div class="learning-card-actions">
                <el-button v-if="canStudy" type="primary" @click="studying = course">进入学习</el-button>
                <el-button :type="canStudy ? 'default' : 'primary'" plain @click="openCourse(course.classId)">课程详情</el-button>
                <el-button v-if="canReadNotices" link type="primary" @click="notices?.open(course)">课程公告</el-button>
              </div>
            </div>
          </article>
        </div>
        <el-empty v-if="!courses.length && !loading" description="暂无此类课程" />
      </template>
      <Pagination v-if="total > page.pageSize" v-model:page="page.pageNo" v-model:limit="page.pageSize"
        :total="total" layout="prev, pager, next" class="learning-pagination" @pagination="load" />
    </main>
    <Footer />

    <Dialog v-model="joinDialog" title="加入课程" width="min(525px, 94vw)">
      <el-form label-position="top" @submit.prevent="preview">
        <el-form-item label="邀请码">
          <el-input v-model.trim="code" maxlength="22" placeholder="输入教师分享的邀请码" clearable @input="previewed=undefined" />
        </el-form-item>
        <el-button native-type="submit" :loading="busy">查看课程</el-button>
      </el-form>
      <el-descriptions v-if="previewed" :column="1" border class="mt-12px">
        <el-descriptions-item label="课程">{{ previewed.courseName }}</el-descriptions-item>
        <el-descriptions-item label="教学班">{{ previewed.className }}</el-descriptions-item>
        <el-descriptions-item label="学期">{{ previewed.semesterName }}</el-descriptions-item>
        <el-descriptions-item label="加入方式">{{ previewed.approvalRequired ? '教师审批' : '直接加入' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer><el-button @click="joinDialog=false">取消</el-button>
        <el-button v-if="previewed" type="primary" :loading="busy" @click="join">
          {{ previewed.approvalRequired ? '提交申请' : '确认加入' }}
        </el-button></template>
    </Dialog>

    <Dialog v-model="detailDialog" :title="detail?.courseName || '课程详情'" width="min(625px, 94vw)">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="课程编号">{{ detail.courseCode }}</el-descriptions-item>
        <el-descriptions-item label="开课">{{ detail.offeringName }}</el-descriptions-item>
        <el-descriptions-item label="学期">{{ detail.semesterName }}</el-descriptions-item>
        <el-descriptions-item label="教学班">{{ detail.className }}</el-descriptions-item>
        <el-descriptions-item label="授课教师">{{ detail.teacherName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="简介">{{ detail.description || '暂无简介' }}</el-descriptions-item>
      </el-descriptions>
    </Dialog>
    <LearningAnnouncements ref="notices" />
  </div>
</template>
<script setup lang="ts">
import '@/styles/edu.css'
import { formatDate } from '@/utils/formatTime'
import WorkspaceHeader from '../workspace/WorkspaceHeader.vue'
import ChapterReader from '../chapters/ChapterReader.vue'
import LearningAnnouncements from '../announcements/LearningAnnouncements.vue'
import SemesterSelect from '../workspace/SemesterSelect.vue'
import type { Semester } from '@/api/edu/runs'
import { Footer } from '@/layout/components/Footer'
import { getLearningCourse, joinWithInvitation, listLearningCourses, listLearningSemesters, listMyApplications, previewInvitation,
  type Application, type LearningCourse } from '@/api/edu/invitations'
import { useUserStore } from '@/store/modules/user'

defineOptions({ name: 'EduLearning' })
const user = useUserStore()
const canJoin = computed(() => user.getPermissions.has('edu:invite:join') || user.getPermissions.has('*:*:*'))
const canStudy = computed(() => user.getPermissions.has('edu:chapter:learn') || user.getPermissions.has('*:*:*'))
const canReadNotices = computed(() => user.getPermissions.has('edu:announcement:read') || user.getPermissions.has('*:*:*'))
const notices = ref<InstanceType<typeof LearningAnnouncements>>()
const message = useMessage()
const tab = ref('current')
const semesters = ref<Semester[]>([])
const semesterId = ref<number>()
const termError = ref(false)
const page = reactive({ pageNo: 1, pageSize: 12 })
const total = ref(0)
const courses = ref<LearningCourse[]>([])
const applications = ref<Application[]>([])
const detail = ref<LearningCourse>()
const studying = ref<LearningCourse>()
const previewed = ref<LearningCourse>()
const code = ref('')
const busy = ref(false)
const loading = ref(false)
const failed = ref(false)
const joinDialog = ref(false)
const detailDialog = ref(false)
const applicationStatus = ['待审批', '已通过', '已拒绝']
let request = 0
onMounted(() => loadTerms())
watch(semesterId, refresh)

async function loadTerms(preferred?: number) {
  termError.value = false
  try {
    semesters.value = await listLearningSemesters()
    const next = semesters.value.find(term => term.id === preferred)?.id
      ?? semesters.value.find(term => term.currentFlag)?.id ?? semesters.value[0]?.id
    if (next === semesterId.value) await load()
    else semesterId.value = next
  } catch { termError.value = failed.value = true }
}

async function load() {
  if (termError.value) { await loadTerms(); return }
  if (!semesterId.value) return
  const id = ++request
  loading.value = true
  failed.value = false
  try {
    if (tab.value === 'applications') {
      const result = await listMyApplications({ ...page, semesterId: semesterId.value })
      if (request === id) { applications.value = result.list; total.value = result.total }
    } else {
      const result = await listLearningCourses({ ...page, semesterId: semesterId.value })
      if (request === id) { courses.value = result.list; total.value = result.total }
    }
  } catch { if (request === id) failed.value = true }
  finally { if (request === id) loading.value = false }
}
function refresh() { page.pageNo = 1; courses.value = []; applications.value = []; total.value = 0; void load() }
function openJoin() { code.value = ''; previewed.value = undefined; joinDialog.value = true }
async function preview() {
  if (!/^[a-zA-Z0-9_-]{22}$/.test(code.value)) { message.warning('请输入完整邀请码'); return }
  const submitted = code.value
  busy.value = true
  try {
    const result = await previewInvitation(submitted)
    if (submitted === code.value) previewed.value = result
  } finally { busy.value = false }
}
async function join() {
  if (!previewed.value || busy.value) return
  busy.value = true
  try {
    const term = previewed.value.semesterId
    const result = await joinWithInvitation(code.value)
    joinDialog.value = false
    tab.value = result === 'PENDING' ? 'applications' : 'current'
    message.success(result === 'PENDING' ? '已提交加入申请' : '已加入课程')
    await loadTerms(term)
  } finally { busy.value = false }
}
async function openCourse(classId: number) {
  detail.value = await getLearningCourse(classId)
  detailDialog.value = true
}
</script>
<style scoped>
.learning-shell { height: 100%; overflow: auto; background: var(--el-bg-color-page); }
.learning-main { max-width: 1320px; min-height: calc(100vh - 110px); }
.learning-intro { display: flex; align-items: center; justify-content: space-between; gap: 14px;
  padding: 6px 0 16px; }
.learning-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 260px), 1fr)); gap: 16px; }
.learning-card { background: var(--edu-surface); border: 1px solid var(--edu-line); border-radius: var(--edu-radius); overflow: hidden; }
.card-image { aspect-ratio: 16 / 7; display: grid; place-items: center; background: var(--el-color-primary-light-9); color: var(--edu-accent); }
.card-image img { width: 100%; height: 100%; object-fit: cover; }
.card-text { padding: 16px; }
.card-text span { font-size: 13px; color: var(--el-color-primary); }
.card-text h2 { font-size: 20px; overflow-wrap: anywhere; margin: 6px 0; }
.card-text p { color: var(--el-text-color-secondary); }
.learning-card-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.learning-card-actions :deep(.el-button) { margin-left: 0; }
.learning-pagination { float: none; justify-content: center; }
@media (width <= 560px) {
  .learning-intro { flex-wrap: wrap; gap: 8px; }
  .card-image { aspect-ratio: 16 / 6; }
}
</style>
