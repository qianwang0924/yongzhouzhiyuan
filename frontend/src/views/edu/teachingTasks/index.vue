<template>
  <main class="edu-page">
    <header class="page-header">
      <h1 class="edu-page-heading">学期教学任务</h1>
      <div class="header-actions">
        <el-button v-if="allowed('export')" :loading="exporting" @click="downloadPlan">导出 Excel</el-button>
        <el-button v-if="allowed('edit')" type="primary" @click="openEditor()">新增教学任务</el-button>
      </div>
    </header>

    <section class="edu-surface">
      <el-form class="task-filters" @submit.prevent="search">
        <TaskPicker v-model="filter.semesterId" kind="TERM" label="学期" :initial="terms" />
        <TaskPicker v-model="filter.collegeId" kind="COLLEGE" label="开课学院" />
        <TaskPicker v-model="filter.officeId" kind="OFFICE" label="负责教研室" />
        <TaskPicker v-model="filter.majorId" kind="MAJOR" label="专业" />
        <TaskPicker v-model="filter.gradeId" kind="GRADE" label="年级" />
        <TaskPicker v-model="filter.adminClassId" kind="CLASS" label="行政班" />
        <el-select v-model="filter.status" placeholder="状态" aria-label="审核状态" clearable>
          <el-option v-for="(label, index) in statuses" :key="index" :label="label" :value="index" />
        </el-select>
        <el-input v-model.trim="filter.keyword" placeholder="课程名称或任务编号" aria-label="搜索教学任务" clearable maxlength="120" />
        <div class="filter-actions">
          <el-checkbox v-model="filter.unassigned">仅未分配</el-checkbox>
          <el-button native-type="submit">查询</el-button>
        </div>
      </el-form>
      <el-alert v-if="failed" type="error" title="教学任务加载失败" :closable="false">
        <el-button type="primary" link @click="load">重试</el-button>
      </el-alert>
      <el-table :data="rows" v-loading="loading" row-key="id" empty-text="当前筛选条件下暂无教学任务">
        <el-table-column label="标准课程" min-width="195">
          <template #default="{ row }">
            <el-button link type="primary" @click="openHistory(row)">{{ row.courseName }}</el-button>
            <div class="muted field-meta">{{ row.code }}</div>
          </template>
        </el-table-column>
        <el-table-column label="学期及行政班" min-width="160">
          <template #default="{ row }">{{ row.className }}<div class="muted field-meta">{{ row.semesterName }}</div></template>
        </el-table-column>
        <el-table-column label="负责组织" min-width="130">
          <template #default="{ row }">
            {{ row.unitName }}
            <div v-if="row.collegeName !== row.unitName" class="muted field-meta">{{ row.collegeName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="任课教师" min-width="142" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.teachers.length">{{ teacherNames(row) }}</span>
            <el-tag v-else type="warning" effect="plain">未分配</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="计划课时" width="116">
          <template #default="{ row }">
            {{ row.plannedHours ? row.plannedHours + ' 课时' : '—' }}
            <div v-if="row.weeklyHours" class="muted field-meta">{{ row.weeklyHours }} 课时/周</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="96">
          <template #default="{ row }"><el-tag :type="statusTypes[row.status]" effect="plain">{{ statuses[row.status] }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="132">
          <template #default="{ row }">
            <el-button v-if="editable(row)" link type="primary" @click="openEditor(row)">编辑</el-button>
            <el-button v-if="canSubmit(row)" link type="primary" :disabled="!row.teacherIds.length" @click="review(row, 'submit')">送审</el-button>
            <el-button v-if="row.status === 1 && allowed('review')" link type="primary" @click="openHistory(row)">审核</el-button>
            <el-button v-else-if="!editable(row) && !canSubmit(row)" link type="primary" @click="openHistory(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <Pagination v-model:page="filter.pageNo" v-model:limit="filter.pageSize" :total="total" @pagination="load" />
    </section>
  </main>

  <el-drawer v-model="editing" :title="original ? '编辑教学任务' : '新增教学任务'" size="min(620px, 100%)" destroy-on-close>
    <el-form label-position="top" @submit.prevent="save">
      <div class="edit-fields">
        <el-form-item label="学期" required>
          <TaskPicker v-model="draft.semesterId" kind="TERM" label="选择学期" :initial="draftTerm" edit />
        </el-form-item>
        <el-form-item label="标准课程" required>
          <TaskPicker v-model="draft.standardCourseId" kind="COURSE" label="查找标准课程" :initial="courseChoice" edit />
        </el-form-item>
        <el-form-item label="负责组织" required>
          <TaskPicker v-model="draft.unitId" kind="UNIT" label="查找学院或教研室" :initial="unitChoice" edit @change="changeUnit" />
        </el-form-item>
        <el-form-item label="行政班" required>
          <TaskPicker v-model="draft.adminClassId" kind="CLASS" label="查找行政班" :initial="classChoice"
            :unit-id="draft.unitId" :disabled="!draft.unitId" edit />
        </el-form-item>
      </div>
      <el-form-item label="任课教师">
        <TaskPicker v-model="draft.teacherIds" kind="TEACHER" label="先选择负责组织，再按姓名或工号搜索"
          :initial="teacherChoices" :unit-id="draft.unitId" :disabled="!draft.unitId" edit multiple />
        <span class="muted">首位为主讲，可以先保存未分配教师的草稿。</span>
      </el-form-item>
      <div class="edit-fields">
        <el-form-item label="周课时"><el-input-number v-model="draft.weeklyHours" :min="1" :max="168" :precision="0" /></el-form-item>
        <el-form-item label="计划总课时"><el-input-number v-model="draft.plannedHours" :min="1" :max="9999" :precision="0" /></el-form-item>
        <el-form-item label="起始周"><el-input-number v-model="draft.startWeek" :min="1" :max="53" :precision="0" /></el-form-item>
        <el-form-item label="结束周"><el-input-number v-model="draft.endWeek" :min="draft.startWeek || 1" :max="53" :precision="0" /></el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model.trim="draft.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editing = false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="!complete" @click="save">保存</el-button>
    </template>
  </el-drawer>

  <el-drawer v-model="reading" title="教学任务详情" size="min(635px, 100%)" destroy-on-close>
    <template v-if="selected">
      <h2 class="detail-title">{{ selected.courseName }}</h2>
      <dl class="detail-grid">
        <dt>学期</dt><dd>{{ selected.semesterName }}</dd>
        <dt>行政班</dt><dd>{{ selected.className }}</dd>
        <dt>负责组织</dt><dd>{{ selected.unitName }}</dd>
        <dt>任课教师</dt><dd>{{ teacherNames(selected) || '未分配' }}</dd>
        <dt>教学周</dt><dd>{{ weeks(selected) }}</dd>
        <dt>计划课时</dt><dd>{{ hours(selected) }}</dd>
        <dt>备注</dt><dd>{{ selected.remark || '—' }}</dd>
      </dl>
      <div v-if="selected.status === 1 && allowed('review')" class="review-actions">
        <el-button type="primary" :loading="reviewing" @click="review(selected, 'approve')">通过审核</el-button>
        <el-button :loading="reviewing" @click="review(selected, 'return')">退回修改</el-button>
      </div>
      <h3 class="history-heading">变更历史</h3>
      <el-timeline v-loading="loadingHistory">
        <el-timeline-item v-for="event in historyRows" :key="event.revision" :timestamp="formatDate(event.createTime, 'YYYY-MM-DD HH:mm')">
          <strong>{{ eventLabels[event.action] }} · 第 {{ event.revision }} 版</strong>
          <p v-if="event.reason">{{ event.reason }}</p>
          <details class="task-snapshot">
            <summary>查看任务快照</summary>
            <p>{{ event.snapshot.courseName }} · {{ event.snapshot.className }} · {{ event.snapshot.unitName }}</p>
            <p>{{ teacherNames(event.snapshot) || '未分配' }} · {{ weeks(event.snapshot) }} · {{ hours(event.snapshot) }}</p>
            <p v-if="event.snapshot.remark">{{ event.snapshot.remark }}</p>
          </details>
        </el-timeline-item>
      </el-timeline>
      <Pagination v-if="historyTotal > historySize" v-model:page="historyPage" v-model:limit="historySize"
        :total="historyTotal" @pagination="loadHistory" />
    </template>
  </el-drawer>
  <Dialog v-model="returnDialog" title="退回教学任务" width="min(450px, 94vw)">
    <el-input v-model.trim="returnReason" type="textarea" maxlength="300" :rows="3" placeholder="填写退回原因" show-word-limit />
    <template #footer>
      <el-button @click="returnDialog = false">取消</el-button>
      <el-button type="primary" :loading="reviewing" :disabled="!returnReason" @click="confirmReturn">确认退回</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import TaskPicker from './TaskPicker.vue'
import { advanceTask, exportTasks, listTaskOptions, listTasks, saveTask, taskHistory,
  type TaskDecision, type TaskEvent, type TaskFilter, type TaskForm, type TaskOption, type TeachingTask } from '@/api/edu/teachingTasks'
import { useUserStore } from '@/store/modules/user'
import download from '@/utils/download'
import { formatDate } from '@/utils/formatTime'
import '@/styles/edu.css'

defineOptions({ name: 'EduTeachingTask' })
const user = useUserStore()
const notice = useMessage()
const statuses = ['草稿', '待审核', '已审核', '已退回']
const statusTypes = ['info', 'warning', 'success', 'danger'] as const
const eventLabels = { CREATE: '创建任务', EDIT: '调整任务', SUBMIT: '提交审核', APPROVE: '审核通过', RETURN: '退回修改' }
const filter = reactive<TaskFilter & { pageNo: number; pageSize: number }>({ pageNo: 1, pageSize: 20 })
const terms = ref<TaskOption[]>([])
const rows = ref<TeachingTask[]>([])
const total = ref(0)
const loading = ref(false)
const failed = ref(false)
const exporting = ref(false)
const editing = ref(false)
const saving = ref(false)
const reading = ref(false)
const reviewing = ref(false)
const loadingHistory = ref(false)
const returnDialog = ref(false)
const returnReason = ref('')
const draft = ref<TaskForm>({ teacherIds: [] })
const original = ref<TeachingTask>()
const selected = ref<TeachingTask>()
const teacherChoices = ref<TaskOption[]>([])
const historyRows = ref<TaskEvent[]>([])
const historyPage = ref(1)
const historySize = ref(10)
const historyTotal = ref(0)
let sequence = 0
let historySequence = 0

const allowed = (action: string) =>
  user.getPermissions.has('edu:teaching-task:' + action) || user.getPermissions.has('*:*:*')
const editable = (row: TeachingTask) => [0, 3].includes(row.status) && allowed('edit')
const canSubmit = (row: TeachingTask) => [0, 3].includes(row.status) && allowed('submit')
const complete = computed(() => draft.value.semesterId && draft.value.standardCourseId && draft.value.unitId && draft.value.adminClassId)
const draftTerm = computed(() => original.value
  ? [{ id: original.value.semesterId, label: original.value.semesterName }] : terms.value)
const courseChoice = computed(() => original.value
  ? [{ id: original.value.standardCourseId, label: original.value.courseName }] : [])
const unitChoice = computed(() => original.value
  ? [{ id: original.value.unitId, label: original.value.unitName }] : [])
const classChoice = computed(() => original.value && draft.value.unitId === original.value.unitId
  ? [{ id: original.value.adminClassId, label: original.value.className }] : [])
const teacherNames = (row: TeachingTask) => row.teachers.map((teacher, index) => index === 0
  ? teacher.label + '（主讲）' : teacher.label).join('、')
const weeks = (row: TeachingTask) => row.startWeek ? '第 ' + row.startWeek + '–' + row.endWeek + ' 周' : '—'
const hours = (row: TeachingTask) => [row.weeklyHours && row.weeklyHours + ' 课时/周',
  row.plannedHours && '总计 ' + row.plannedHours + ' 课时'].filter(Boolean).join('，') || '—'

async function load() {
  const current = ++sequence
  loading.value = true
  failed.value = false
  try {
    const result = await listTasks({ ...filter })
    if (current === sequence) { rows.value = result.list; total.value = result.total }
  } catch {
    if (current === sequence) { failed.value = true; rows.value = []; total.value = 0 }
  } finally {
    if (current === sequence) loading.value = false
  }
}
function search() { filter.pageNo = 1; void load() }

function openEditor(row?: TeachingTask) {
  original.value = row
  teacherChoices.value = row?.teachers || []
  draft.value = row
    ? { semesterId: row.semesterId, standardCourseId: row.standardCourseId, unitId: row.unitId,
        adminClassId: row.adminClassId, teacherIds: [...row.teacherIds], weeklyHours: row.weeklyHours,
        plannedHours: row.plannedHours, startWeek: row.startWeek, endWeek: row.endWeek, remark: row.remark,
        revision: row.revision }
    : { teacherIds: [], semesterId: filter.semesterId }
  editing.value = true
}
function changeUnit() {
  draft.value.teacherIds = []
  draft.value.adminClassId = undefined
  teacherChoices.value = []
}
async function save() {
  if (saving.value || !complete.value) return
  if (!!draft.value.startWeek !== !!draft.value.endWeek) {
    notice.warning('起始周和结束周需要同时填写')
    return
  }
  saving.value = true
  try {
    await saveTask(draft.value, original.value?.id)
    notice.success('教学任务已保存')
    editing.value = false
    await load()
  } finally { saving.value = false }
}
function openHistory(row: TeachingTask) {
  selected.value = row
  historyRows.value = []
  historyPage.value = 1
  reading.value = true
  void loadHistory()
}
async function loadHistory() {
  if (!selected.value) return
  const current = ++historySequence
  loadingHistory.value = true
  try {
    const result = await taskHistory(selected.value.id, historyPage.value, historySize.value)
    if (current === historySequence) { historyRows.value = result.list; historyTotal.value = result.total }
  } finally { if (current === historySequence) loadingHistory.value = false }
}
async function review(row: TeachingTask, action: TaskDecision) {
  if (reviewing.value) return
  if (action === 'return') {
    returnReason.value = ''
    returnDialog.value = true
    return
  }
  try { await notice.confirm(action === 'submit' ? '确认将该任务提交审核？' : '确认通过该任务？') } catch { return }
  await changeState(row, action)
}
async function confirmReturn() {
  if (selected.value && returnReason.value) await changeState(selected.value, 'return', returnReason.value)
}
async function changeState(row: TeachingTask, action: TaskDecision, reason?: string) {
  if (reviewing.value) return
  reviewing.value = true
  try {
    await advanceTask(row.id, action, row.revision, reason)
    notice.success({ submit: '任务已送审', approve: '任务审核已通过', return: '任务已退回' }[action])
    reading.value = false
    returnDialog.value = false
    await load()
  } finally { reviewing.value = false }
}
async function downloadPlan() {
  exporting.value = true
  try { download.excel(await exportTasks({ ...filter }), '学期教学任务.xlsx') }
  finally { exporting.value = false }
}
onMounted(async () => {
  try {
    terms.value = await listTaskOptions('TERM')
    filter.semesterId = terms.value[0]?.id
  } finally { await load() }
})
</script>

<style scoped>
.page-header, .header-actions { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px; }
.page-header { margin-bottom: 18px; }
.task-filters { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 8px; margin-bottom: 16px; }
.filter-actions { display: flex; align-items: center; gap: 10px; }
.edit-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.edit-fields :deep(.el-select), :deep(.el-drawer__body .el-select) { width: 100%; }
.field-meta { font-size: 12px; }
.muted { color: var(--el-text-color-secondary); }
.detail-title { margin: 0 0 16px; font-size: 22px; }
.detail-grid { display: grid; grid-template-columns: 82px minmax(0, 1fr); gap: 8px 12px; }
.detail-grid dt { color: var(--el-text-color-secondary); }
.detail-grid dd { margin: 0; overflow-wrap: anywhere; }
.history-heading { margin: 24px 0 12px; font-size: 16px; }
.task-snapshot { margin-top: 6px; color: var(--el-text-color-regular); }
.task-snapshot summary { cursor: pointer; }
.review-actions { margin-top: 16px; }
@media (max-width: 520px) { .edit-fields { grid-template-columns: 1fr; } }
</style>
