<template>
  <ContentWrap>
    <el-tabs v-model="tab">
      <el-tab-pane v-if="has('validate')" label="导入档案" name="import" />
      <el-tab-pane v-if="has('export')" label="导出基础数据" name="export" />
      <el-tab-pane label="我的批次" name="history" />
    </el-tabs>

    <el-form v-if="tab === 'import'" label-position="top" class="max-w-560px" @submit.prevent="preview">
      <el-form-item label="档案类型">
        <el-radio-group v-model="kind" @change="resetImport">
          <el-radio-button value="TEACHER">教师</el-radio-button>
          <el-radio-button value="STUDENT">学生</el-radio-button>
        </el-radio-group>
        <el-button link type="primary" class="ml-12px" @click="template">下载 XLSX 模板</el-button>
      </el-form-item>
      <el-form-item label="目标学院" required>
        <el-select v-model="target.collegeId" placeholder="请选择目标学院" filterable remote
          :remote-method="(keyword: string) => loadColleges('validate', keyword)" @change="changeCollege"
          class="w-full">
          <el-option v-for="item in importColleges" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item :label="kind === 'STUDENT' ? '行政班' : '教研室'" :required="kind === 'STUDENT'">
        <el-select v-model="target.unitId" :placeholder="kind === 'STUDENT' ? '请选择行政班' : '选择教研室（可选）'"
          :disabled="!target.collegeId" filterable remote clearable :remote-method="loadUnits" class="w-full">
          <el-option v-for="item in units" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="kind === 'STUDENT' && target.collegeId && covers('account', target.collegeId)">
        <el-checkbox v-model="target.createAccounts">为缺少账号的学生创建系统账号</el-checkbox>
        <div class="text-13px color-[var(--el-text-color-secondary)]">
          请在模板中填写新账号姓名。导入后通过系统用户管理重置初始密码并按需分配角色。
        </div>
      </el-form-item>
      <el-form-item label="XLSX 文件" required>
        <input :key="fileKey" aria-label="XLSX 文件" type="file" accept=".xlsx" @change="selectFile" />
        <span class="w-full text-13px color-[var(--el-text-color-secondary)]">
          最多 200 条、2 MB。批次整批提交，重复账号或工号、学号标为错误。
        </span>
      </el-form-item>
      <el-button type="primary" native-type="submit" :loading="busy">上传并预检</el-button>
    </el-form>

    <el-form v-else-if="tab === 'export'" label-position="top" class="max-w-560px" @submit.prevent="runExport">
      <el-form-item label="数据类型">
        <el-select v-model="source" aria-label="导出数据类型" @change="resetExport">
          <el-option v-for="item in sources" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="source !== 'GRADE'" label="学院">
        <el-select v-model="filter.collegeId" placeholder="全部授权学院" filterable remote clearable
          :remote-method="(keyword: string) => loadColleges('export', keyword)">
          <el-option v-for="item in exportColleges" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="检索">
        <el-input v-model.trim="filter.keyword" :placeholder="exportProfile ? '输入工号或学号' : '输入编号或名称'"
          :maxlength="exportProfile ? 32 : 80" clearable />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="filter.status" placeholder="全部状态" clearable>
          <el-option :label="source === 'STUDENT' ? '在读' : '启用'" :value="0" />
          <el-option :label="source === 'STUDENT' ? '已毕业归档' : '停用'" :value="source === 'STUDENT' ? 2 : 1" />
        </el-select>
      </el-form-item>
      <el-button type="primary" native-type="submit" :loading="busy">导出 XLSX</el-button>
    </el-form>

    <template v-else>
      <el-alert v-if="historyFailed" type="error" title="批次加载失败" :closable="false" class="mb-12px" />
      <el-button class="mb-12px" :loading="historyLoading" @click="loadHistory">刷新</el-button>
      <el-table v-loading="historyLoading" :data="records" row-key="id" empty-text="暂无可见批次">
        <el-table-column label="批次号" prop="id" min-width="110" />
        <el-table-column label="类型" min-width="110">
          <template #default="{ row }">{{ row.kind === 'TEACHER' ? '教师档案' : '学生档案' }}</template>
        </el-table-column>
        <el-table-column label="行数" prop="rowCount" min-width="100" />
        <el-table-column label="提交状态" min-width="135">
          <template #default="{ row }">{{ statusLabel[row.status as BatchStatus] }}</template>
        </el-table-column>
        <el-table-column label="预检时间" min-width="180">
          <template #default="{ row }">{{ row.createTime ? formatDate(new Date(row.createTime)) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="110">
          <template #default="{ row }"><el-button link type="primary" @click="openBatch(row.id)">查看结果</el-button></template>
        </el-table-column>
      </el-table>
      <Pagination v-model:page="page.pageNo" v-model:limit="page.pageSize" :total="total" @pagination="loadHistory" />
    </template>
  </ContentWrap>

  <Dialog v-model="dialog" title="导入批次结果" width="min(680px, 94vw)" scroll>
    <template v-if="current">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="批次号">{{ current.id }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusLabel[current.status] }}</el-descriptions-item>
        <el-descriptions-item label="预检行数">{{ current.rowCount }}</el-descriptions-item>
        <el-descriptions-item v-if="current.status === 'APPLIED' && current.createAccounts" label="新账号数">
          {{ current.createdAccounts }}
        </el-descriptions-item>
        <el-descriptions-item v-if="current.status === 'READY'" label="确认截止">
          {{ formatDate(new Date(current.expiresAt)) }}
        </el-descriptions-item>
      </el-descriptions>
      <el-table v-if="current.issues?.length" :data="current.issues" class="mt-12px" max-height="300">
        <el-table-column prop="line" label="Excel 行号" width="115" />
        <el-table-column prop="error" label="错误详情" />
      </el-table>
    </template>
    <template #footer>
      <el-button @click="dialog = false">关闭</el-button>
      <el-button v-if="current?.status === 'READY' && covers('commit', current.collegeId)" type="primary" :loading="busy"
        @click="confirmImport">确认整批导入</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import type { NamedOption } from '@/api/edu/organization'
import type { Placement, ProfileKind } from '@/api/edu/profiles'
import {
  commitBatch, downloadBatchTemplate, exportBatchData, getBatch, getBatchCapabilities,
  getBatchColleges, getBatches, getBatchUnits, previewBatch
} from '@/api/edu/batches'
import type { Batch, BatchAction, BatchCapabilities, BatchFilter, BatchStatus, ExportSource } from '@/api/edu/batches'
import download from '@/utils/download'
import { formatDate } from '@/utils/formatTime'

defineOptions({ name: 'EduBatches' })

const message = useMessage()
const tab = ref('history')
const kind = ref<ProfileKind>('TEACHER')
const source = ref<ExportSource>('TEACHER')
const capabilities = ref<BatchCapabilities>({})
const target = reactive<Placement & { createAccounts: boolean }>({ createAccounts: false })
const filter = reactive<BatchFilter>({})
const importColleges = ref<NamedOption[]>([])
const exportColleges = ref<NamedOption[]>([])
const units = ref<NamedOption[]>([])
const file = shallowRef<File>()
const fileKey = ref(0)
const current = ref<Batch>()
const dialog = ref(false)
const busy = ref(false)
const historyLoading = ref(false)
const historyFailed = ref(false)
const records = ref<Batch[]>([])
const total = ref(0)
const page = reactive({ pageNo: 1, pageSize: 10 })
const exportProfile = computed(() => source.value === 'TEACHER' || source.value === 'STUDENT')
let unitsRequest = 0
let importCollegeRequest = 0
let exportCollegeRequest = 0
let historyRequest = 0

const sources: { label: string; value: ExportSource }[] = [
  { label: '教师档案', value: 'TEACHER' }, { label: '学生档案', value: 'STUDENT' },
  { label: '学院', value: 'COLLEGE' }, { label: '教研室', value: 'OFFICE' },
  { label: '专业', value: 'MAJOR' }, { label: '年级', value: 'GRADE' }, { label: '行政班', value: 'ADMIN_CLASS' }
]
const statusLabel: Record<BatchStatus, string> = {
  READY: '预检通过', INVALID: '预检失败', APPLIED: '已导入', EXPIRED: '已过期'
}
const has = (action: BatchAction) => {
  const scope = capabilities.value[`edu:batch:${action}`]
  return Boolean(scope?.tenantWide || scope?.collegeIds.length)
}
const covers = (action: BatchAction, id: number) => {
  const scope = capabilities.value[`edu:batch:${action}`]
  return Boolean(scope?.tenantWide || scope?.collegeIds.includes(id))
}

async function loadColleges(action: 'validate' | 'export', keyword = '') {
  const isImport = action === 'validate'
  const request = isImport ? ++importCollegeRequest : ++exportCollegeRequest
  try {
    const options = await getBatchColleges(action, keyword)
    if (isImport && request === importCollegeRequest) importColleges.value = options
    if (!isImport && request === exportCollegeRequest) exportColleges.value = options
  } catch {
    if (isImport && request === importCollegeRequest) importColleges.value = []
    if (!isImport && request === exportCollegeRequest) exportColleges.value = []
  }
}

async function loadUnits(keyword = '') {
  const request = ++unitsRequest
  if (!target.collegeId) return
  try {
    const options = await getBatchUnits(kind.value, target.collegeId, keyword)
    if (request === unitsRequest) units.value = options
  } catch {
    if (request === unitsRequest) units.value = []
  }
}

function changeCollege() {
  target.unitId = undefined
  target.createAccounts = false
  units.value = []
  void loadUnits()
}

function resetImport() {
  target.collegeId = undefined
  changeCollege()
  file.value = undefined
  fileKey.value++
}

function resetExport() {
  filter.keyword = undefined
  filter.collegeId = undefined
  filter.status = undefined
}

function selectFile(event: Event) {
  file.value = (event.target as HTMLInputElement).files?.[0]
}

async function template() {
  const label = kind.value === 'TEACHER' ? '教师' : '学生'
  download.excel(await downloadBatchTemplate(kind.value), `${label}档案导入模板.xlsx`)
}

async function preview() {
  if (busy.value) return
  if (!target.collegeId || (kind.value === 'STUDENT' && !target.unitId)) {
    message.warning('请先选择完整的目标组织')
    return
  }
  if (!file.value || !file.value.name.toLowerCase().endsWith('.xlsx') || file.value.size > 2 * 1024 * 1024) {
    message.warning('请选择 2 MB 以内的 XLSX 文件')
    return
  }
  busy.value = true
  try {
    current.value = await previewBatch(kind.value, { ...target }, file.value)
    dialog.value = true
  } finally {
    busy.value = false
  }
}

async function confirmImport() {
  if (busy.value || !current.value) return
  busy.value = true
  try {
    current.value = await commitBatch(current.value.id)
    message.success('档案已整批导入')
    if (tab.value === 'history') void loadHistory()
  } finally {
    busy.value = false
  }
}

async function runExport() {
  if (busy.value) return
  busy.value = true
  try {
    const label = sources.find(item => item.value === source.value)?.label
    download.excel(await exportBatchData(source.value, { ...filter }), `${label}.xlsx`)
  } finally {
    busy.value = false
  }
}

async function loadHistory() {
  const request = ++historyRequest
  historyLoading.value = true
  historyFailed.value = false
  try {
    const result = await getBatches({ ...page })
    if (request === historyRequest) {
      records.value = result.list
      total.value = result.total
    }
  } catch {
    if (request === historyRequest) {
      records.value = []
      total.value = 0
      historyFailed.value = true
    }
  } finally {
    if (request === historyRequest) historyLoading.value = false
  }
}

async function openBatch(id: number) {
  current.value = await getBatch(id)
  dialog.value = true
}

watch(tab, value => {
  if (value === 'history') void loadHistory()
  if (value === 'import') void loadColleges('validate')
  if (value === 'export') void loadColleges('export')
})

onMounted(async () => {
  try {
    capabilities.value = await getBatchCapabilities()
  } finally {
    if (has('validate')) tab.value = 'import'
    else if (has('export')) tab.value = 'export'
    else void loadHistory()
  }
})
</script>
