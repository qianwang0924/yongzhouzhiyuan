<template>
  <Dialog v-model="visible" :title="`${active?.name || ''} · 学生名单`" width="min(870px, 94vw)" scroll :max-height="'68vh'">
    <div class="flex flex-wrap items-center gap-8px mb-12px">
      <el-input v-model.trim="keyword" placeholder="搜索姓名或学号" class="!w-180px" clearable @keyup.enter="search" />
      <el-button @click="search">查询</el-button>
      <el-button v-if="active?.rosterEditable" type="primary" @click="openImport">从行政班导入</el-button>
      <el-button v-if="active?.rosterEditable" :disabled="!selected.length" type="danger" plain @click="remove">移除所选</el-button>
      <el-button v-if="active?.transferable" :disabled="!selected.length" @click="openAdjustment(false)">转班所选</el-button>
      <el-button v-if="active?.mergeable" @click="openAdjustment(true)">合并教学班</el-button>
      <el-button v-if="active?.rosterExportable" @click="exportData">导出名单</el-button>
      <el-button @click="showHistory">成员变更记录</el-button>
    </div>
    <el-table v-loading="loading" :data="rows" row-key="id" empty-text="该教学班暂无学生" @selection-change="selectMembers">
      <el-table-column v-if="active?.rosterEditable || active?.transferable" type="selection" width="46"
        :selectable="(row: RosterMember) => row.status === 0" />
      <el-table-column prop="studentCode" label="学号" min-width="123" />
      <el-table-column prop="name" label="姓名" min-width="104" />
      <el-table-column prop="adminClassName" label="行政班" min-width="125" />
      <el-table-column label="加入时间" min-width="155">
        <template #default="{row}">{{ showDate(row.joinedAt) }}</template>
      </el-table-column>
      <el-table-column label="加入方式" min-width="100">
        <template #default="{row}">{{ method[row.joinMethod as keyof typeof method] || '—' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="92"><template #default="{row}">{{ row.status === 0 ? '在班' : '已移除' }}</template></el-table-column>
    </el-table>
    <Pagination :total="total" v-model:page="page.pageNo" v-model:limit="page.pageSize" @pagination="load" />
  </Dialog>
  <Dialog v-model="importDialog" title="从行政班导入学生" width="min(740px, 94vw)" scroll>
    <div class="flex flex-wrap items-center gap-10px mb-10px">
      <el-select v-model="source" placeholder="选择行政班" filterable class="!w-250px" @change="searchCandidates">
        <el-option v-for="(name,id) in adminClasses" :key="id" :label="name" :value="Number(id)" />
      </el-select>
      <el-input v-model.trim="candidateKeyword" placeholder="筛选姓名或学号" class="!w-180px" clearable @keyup.enter="searchCandidates" />
      <el-button @click="searchCandidates">查询</el-button>
    </div>
    <el-table :data="candidates" row-key="studentId" @selection-change="selectCandidates">
      <el-table-column type="selection" width="46" />
      <el-table-column prop="studentCode" label="学号" min-width="130" />
      <el-table-column prop="name" label="姓名" min-width="132" />
    </el-table>
    <Pagination :total="candidateTotal" v-model:page="candidatePage.pageNo" v-model:limit="candidatePage.pageSize" @pagination="loadCandidates" />
    <template #footer>
      <el-button :disabled="!source || !candidateTotal" :loading="saving" @click="importStudents(true)">导入整个行政班</el-button>
      <el-button type="primary" :disabled="!source || !picked.length" :loading="saving" @click="importStudents(false)">导入所选</el-button>
    </template>
  </Dialog>
  <Dialog v-model="adjustmentDialog" :title="merge ? '合并教学班' : '所选学生转班'" width="min(530px,94vw)">
    <p class="mt-0 text-[var(--el-text-color-secondary)]">
      {{ merge
        ? '全部在班学生将转入目标班，当前班随后归档。两班的原有教学记录继续保留。'
        : `将 ${selected.length} 名学生转入同一次开课的其他教学班，转出班的历史记录继续保留。` }}
    </p>
    <el-form label-position="top" @submit.prevent="submitAdjustment">
      <el-form-item label="目标教学班" required>
        <el-select v-model="targetClass" filterable placeholder="选择目标教学班" :no-data-text="'暂无可调整的教学班'">
          <el-option v-for="(name,id) in targets" :key="id" :label="name" :value="Number(id)" />
        </el-select>
      </el-form-item>
      <el-form-item label="调整原因" required>
        <el-input v-model.trim="reason" type="textarea" :rows="3" maxlength="240" show-word-limit />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="adjustmentDialog = false">取消</el-button>
      <el-button :type="merge ? 'danger' : 'primary'" :loading="saving" :disabled="!targetClass || !reason"
        @click="submitAdjustment">{{ merge ? '确认合并并归档' : '确认转班' }}</el-button>
    </template>
  </Dialog>
  <Dialog v-model="historyDialog" title="成员变更记录" width="min(850px,94vw)" scroll>
    <el-tabs>
      <el-tab-pane label="成员明细">
        <el-table :data="history" row-key="id" empty-text="暂无成员变更记录">
          <el-table-column prop="userId" label="账号编号" />
          <el-table-column label="变更"><template #default="{row}">{{ eventNames[row.action as RosterEvent['action']] }}</template></el-table-column>
          <el-table-column label="来源"><template #default="{row}">{{ method[row.method as keyof typeof method] || '—' }}</template></el-table-column>
          <el-table-column label="时间" min-width="150"><template #default="{row}">{{ showDate(row.createTime) }}</template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="转班与合班">
        <el-table :data="adjustments" row-key="id" empty-text="暂无可查看的转班与合班记录">
          <el-table-column label="类型" width="76"><template #default="{row}">{{ row.operation === 'MERGE' ? '合班' : '转班' }}</template></el-table-column>
          <el-table-column prop="sourceName" label="转出班" min-width="100" />
          <el-table-column prop="targetName" label="转入班" min-width="100" />
          <el-table-column prop="movedCount" label="调整人数" width="88" />
          <el-table-column prop="duplicateCount" label="已在目标班" width="106" />
          <el-table-column prop="reason" label="原因" min-width="120" />
          <el-table-column label="时间" min-width="156"><template #default="{row}">{{ showDate(row.createTime) }}</template></el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </Dialog>
</template>
<script setup lang="ts">
import { addRoster, adjustClass, exportRoster, getAdjustmentHistory, getAdjustmentTargets,
  getRoster, getRosterCandidates, getRosterHistory, getRosterSources, removeRoster,
  type ClassAdjustment, type RosterEvent, type RosterMember, type TeachingClass } from '@/api/edu/runs'
import download from '@/utils/download'
import { formatDate } from '@/utils/formatTime'

const emit = defineEmits<{ changed: [] }>()
const message = useMessage()
type RosterClass = Pick<TeachingClass, 'id' | 'name' | 'rosterEditable' | 'rosterExportable' | 'transferable' | 'mergeable'>
const active = ref<RosterClass>()
const visible = ref(false)
const importDialog = ref(false)
const historyDialog = ref(false)
const adjustmentDialog = ref(false)
const merge = ref(false)
const targetClass = ref<number>()
const reason = ref('')
const targets = ref<Record<string, string>>({})
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const candidateKeyword = ref('')
const page = reactive({ pageNo: 1, pageSize: 10 })
const candidatePage = reactive({ pageNo: 1, pageSize: 10 })
const rows = ref<RosterMember[]>([])
const candidates = ref<RosterMember[]>([])
const total = ref(0)
const candidateTotal = ref(0)
const selected = ref<number[]>([])
const picked = ref<number[]>([])
const source = ref<number>()
const adminClasses = ref<Record<string,string>>({})
const history = ref<RosterEvent[]>([])
const adjustments = ref<ClassAdjustment[]>([])
const method = { ADMIN_CLASS: '行政班', MANUAL: '指定学生', INVITE: '邀请码' }
const eventNames = { JOIN: '加入', REMOVE: '移除', MOVE_IN: '转入', MOVE_OUT: '转出', MERGE_IN: '合班转入', MERGE_OUT: '合班转出' }
const showDate = (value?: string | number) => value ? formatDate(new Date(value)) : '—'
let request = 0
let candidateRequest = 0

async function open(row: RosterClass) {
  request++
  candidateRequest++
  active.value = row
  keyword.value = ''
  page.pageNo = 1
  rows.value = []
  total.value = 0
  selected.value = []
  visible.value = true
  await load()
}
async function load() {
  if (!active.value) return
  const id = ++request
  loading.value = true
  try {
    const result = await getRoster(active.value.id, { ...page, keyword: keyword.value })
    if (request === id) { rows.value = result.list; total.value = result.total }
  } finally { if (request === id) loading.value = false }
}
const selectMembers = (items: RosterMember[]) => { selected.value = items.map(row => row.id) }
const selectCandidates = (items: RosterMember[]) => { picked.value = items.map(row => row.studentId) }
function search() { page.pageNo = 1; void load() }
function searchCandidates() { candidatePage.pageNo = 1; picked.value = []; void loadCandidates() }
async function loadCandidates() {
  const id = ++candidateRequest
  if (!active.value || !source.value) return
  const result = await getRosterCandidates(active.value.id, {
    ...candidatePage, adminClassId: source.value, keyword: candidateKeyword.value
  })
  if (candidateRequest === id) { candidates.value = result.list; candidateTotal.value = result.total }
}
async function openImport() {
  if (!active.value) return
  source.value = undefined
  candidateKeyword.value = ''
  candidates.value = []
  candidateTotal.value = 0
  adminClasses.value = await getRosterSources(active.value.id)
  importDialog.value = true
}
async function importStudents(whole: boolean) {
  if (!active.value || !source.value || saving.value || (!whole && !picked.value.length)) return
  if (whole) {
    try { await message.confirm('确认导入此行政班的全部在读学生？') } catch { return }
  }
  saving.value = true
  try {
    const count = await addRoster(active.value.id, source.value, whole ? undefined : picked.value)
    message.success(`已新增 ${count} 名学生`)
    importDialog.value = false
    await load()
    emit('changed')
  } finally { saving.value = false }
}
async function remove() {
  if (!active.value || !selected.value.length) return
  try { await message.confirm('确认移除所选学生？历史加入记录将继续保留。') } catch { return }
  await removeRoster(active.value.id, selected.value)
  await load()
  emit('changed')
}
async function exportData() {
  if (!active.value) return
  download.excel(await exportRoster(active.value.id, keyword.value), '教学班学生名单.xlsx')
}
async function showHistory() {
  if (!active.value) return
  const classId = active.value.id
  const result = await Promise.all([getRosterHistory(classId), getAdjustmentHistory(classId)])
  if (active.value?.id !== classId) return
  history.value = result[0]
  adjustments.value = result[1]
  historyDialog.value = true
}
async function openAdjustment(mergeClasses: boolean) {
  if (!active.value) return
  const classId = active.value.id
  const options = await getAdjustmentTargets(classId, mergeClasses)
  if (active.value?.id !== classId) return
  targets.value = options
  merge.value = mergeClasses
  targetClass.value = undefined
  reason.value = ''
  adjustmentDialog.value = true
}
async function submitAdjustment() {
  if (!active.value || !targetClass.value || !reason.value || saving.value) return
  saving.value = true
  try {
    const result = await adjustClass(active.value.id, merge.value, targetClass.value, reason.value,
      merge.value ? undefined : selected.value)
    message.success(`已调整 ${result.movedCount} 人，其中 ${result.duplicateCount} 人已在目标班`)
    adjustmentDialog.value = false
    if (merge.value) visible.value = false
    else await load()
    emit('changed')
  } finally { saving.value = false }
}
defineExpose({ open })
</script>
