<template>
  <ContentWrap>
<h1 class="edu-page-heading mb-16px">学期管理</h1>
    <el-form :inline="true" @submit.prevent="search">
      <el-form-item label="编号或名称">
        <el-input v-model="query.keyword" clearable placeholder="搜索编号或名称" />
      </el-form-item>
      <el-form-item v-if="kind === 'semesters'" label="所属学年">
        <el-select v-model="query.academicYearId" clearable filterable remote
          :remote-method="loadYears" placeholder="全部可见学年" style="width: 190px">
          <el-option v-for="year in yearOptions" :key="year.id" :label="year.name" :value="year.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部状态" style="width: 120px">
          <el-option v-for="item in statuses" :key="item.value" v-bind="item" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" type="primary">查询</el-button>
        <el-button @click="resetSearch">重置</el-button>
        <el-button v-if="mayCreate" v-hasPermi="['edu:calendar:add']" type="primary" plain @click="open()">
          新增{{ label }}
        </el-button>
      </el-form-item>
    </el-form>
    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon class="mb-3" />
    <el-table v-loading="loading" :data="rows" row-key="id" empty-text="暂无符合条件的记录">
      <el-table-column prop="code" label="编号" min-width="125" />
      <el-table-column prop="name" label="名称" min-width="150" />
      <el-table-column v-if="kind === 'semesters'" label="学年" min-width="120">
        <template #default="{ row }">{{ yearNames[row.academicYearId] || row.academicYearId }}</template>
      </el-table-column>
      <el-table-column prop="startsAt" label="开始日期" min-width="112" />
      <el-table-column prop="endsAt" label="结束日期" min-width="112" />
      <el-table-column label="状态" min-width="140">
        <template #default="{ row }">
          <dict-tag type="edu_calendar_status" :value="row.status" />
          <el-tag v-if="row.currentFlag" class="ml-2" effect="dark" type="success">当前学期</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="245">
        <template #default="{ row }">
          <el-button v-if="row.status !== 2 && allows('edit', row)" v-hasPermi="['edu:calendar:edit']"
            link type="primary" @click="open(row)">修改</el-button>
          <el-button v-if="kind === 'semesters' && row.status !== 2 && allows('activate', row)
              && (!row.currentFlag || tenantWide('activate'))" v-hasPermi="['edu:calendar:activate']"
            link type="primary" :disabled="changing"
            @click="changeState(row, row.status === 0 ? '停用' : '启用')">{{ row.status === 0 ? '停用' : '启用' }}</el-button>
          <el-button v-if="kind === 'semesters' && row.status === 0 && !row.currentFlag && tenantWide('activate')"
            v-hasPermi="['edu:calendar:activate']" link type="success" :disabled="changing"
            @click="changeState(row, '设为当前')">设为当前</el-button>
          <el-button v-if="row.status !== 2 && allows('archive', row) && (!row.currentFlag || tenantWide('archive'))"
            v-hasPermi="['edu:calendar:archive']" link type="danger" :disabled="changing"
            @click="changeState(row, '归档')">归档</el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination :total="total" v-model:page="query.pageNo" v-model:limit="query.pageSize" @pagination="load" />
  </ContentWrap>

  <Dialog v-model="dialog" :title="`${editing === undefined ? '新增' : '修改'}${label}`" width="min(95vw, 520px)">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" @submit.prevent="save">
      <el-form-item v-if="kind === 'semesters' && editing === undefined" label="学年归属">
        <el-select v-model="form.academicYearId" filterable remote :remote-method="loadYears"
          clearable placeholder="按日期自动确定，也可选择已有学年" style="width: 100%">
          <el-option v-for="year in editableYears" :key="year.id" :label="year.name" :value="year.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="名称" prop="name"><el-input v-model.trim="form.name" maxlength="80" placeholder="输入名称" /></el-form-item>
      <el-form-item label="开始日期" prop="startsAt">
        <el-date-picker v-model="form.startsAt" type="date" value-format="YYYY-MM-DD" placeholder="选择开始日期" />
      </el-form-item>
      <el-form-item label="结束日期" prop="endsAt">
        <el-date-picker v-model="form.endsAt" type="date" value-format="YYYY-MM-DD" placeholder="选择结束日期" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="dialog = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import type { FormInstance, FormRules } from 'element-plus'
import {
  archiveCalendar, getCalendarCapabilities, getCalendarPage, saveCalendar, setCurrentSemester,
  setSemesterEnabled
} from '@/api/edu/calendar'
import type { CalendarAction, CalendarCapabilities, CalendarForm, CalendarKind, CalendarQuery, CalendarRecord } from '@/api/edu/calendar'

defineOptions({ name: 'EduCalendar' })
const message = useMessage()
const kind = ref<CalendarKind>('semesters')
const label = computed(() => kind.value === 'years' ? '学年' : '学期')
const statuses = [{ label: '启用', value: 0 }, { label: '停用', value: 1 }, { label: '已归档', value: 2 }]
const query = reactive<CalendarQuery>({ pageNo: 1, pageSize: 10 })
const rows = ref<CalendarRecord[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
const caps = ref<CalendarCapabilities>({})
const yearOptions = ref<CalendarRecord[]>([])
const yearNames = reactive<Record<number, string>>({})
const dialog = ref(false)
const saving = ref(false)
const changing = ref(false)
const editing = ref<number>()
const form = ref<CalendarForm>({ name: '', startsAt: '', endsAt: '' })
const formRef = ref<FormInstance>()
let loadId = 0
let yearLoadId = 0

const tenantWide = (action: CalendarAction) => caps.value[`edu:calendar:${action}`]?.tenantWide === true
const covers = (action: CalendarAction, yearId?: number) =>
  tenantWide(action) || (yearId !== undefined && caps.value[`edu:calendar:${action}`]?.yearIds.includes(yearId) === true)
const allows = (action: CalendarAction, row: CalendarRecord) => covers(action, row.academicYearId ?? row.id)
const mayCreate = computed(() => kind.value === 'years'
  ? tenantWide('add')
  : tenantWide('add') || Boolean(caps.value['edu:calendar:add']?.yearIds.length))
const editableYears = computed(() => yearOptions.value.filter(year => year.status !== 2 && covers('add', year.id)))

const rules: FormRules<CalendarForm> = {
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  startsAt: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endsAt: [{
    required: true,
    validator: (_, value, callback) => callback(!value || value <= form.value.startsAt
      ? new Error('结束日期须晚于开始日期') : undefined),
    trigger: 'change'
  }]
}

async function load() {
  const request = ++loadId
  loading.value = true
  error.value = ''
  try {
    const result = await getCalendarPage(kind.value, { ...query })
    if (request === loadId) {
      rows.value = result.list
      total.value = result.total
    }
  } catch {
    if (request === loadId) {
      rows.value = []
      total.value = 0
      error.value = '日历加载失败，请检查权限或重试。'
    }
  } finally {
    if (request === loadId) loading.value = false
  }
}

async function loadYears(keyword = '') {
  const request = ++yearLoadId
  try {
    const result = await getCalendarPage('years', { pageNo: 1, pageSize: 100, keyword })
    if (request !== yearLoadId) return
    yearOptions.value = result.list
    result.list.forEach(year => yearNames[year.id] = year.name)
  } catch {
    if (request === yearLoadId) yearOptions.value = []
  }
}

function search() {
  query.pageNo = 1
  if (kind.value === 'years') query.academicYearId = undefined
  return load()
}

function resetSearch() {
  query.keyword = undefined
  query.status = undefined
  query.academicYearId = undefined
  search()
}

function open(row?: CalendarRecord) {
  editing.value = row?.id
  form.value = row
    ? { name: row.name, startsAt: row.startsAt, endsAt: row.endsAt }
    : { name: '', startsAt: '', endsAt: '', academicYearId: query.academicYearId }
  dialog.value = true
  if (kind.value === 'semesters' && !row) loadYears()
  nextTick(() => formRef.value?.clearValidate())
}

async function save() {
  if (saving.value || !formRef.value) return
  saving.value = true
  try {
    if (!await formRef.value.validate().catch(() => false)) return
    await saveCalendar(kind.value, form.value, editing.value)
    message.success('已保存')
    dialog.value = false
    await Promise.all([load(), loadYears()])
  } catch {
    // 服务端错误由通用请求层展示。
  } finally {
    saving.value = false
  }
}

async function changeState(row: CalendarRecord, action: '归档' | '设为当前' | '启用' | '停用') {
  if (changing.value) return
  changing.value = true
  try {
    const confirmation = action === '设为当前'
      ? `将「${row.name}」设为当前学期，并替换原有设置？`
      : `确认${action}「${row.name}」？`
    await message.confirm(confirmation).catch(() => { throw 'cancel' })
    if (action === '归档') await archiveCalendar(kind.value, row.id)
    else if (action === '设为当前') await setCurrentSemester(row.id)
    else await setSemesterEnabled(row.id, action === '启用')
    message.success('状态已更新')
    await Promise.all([load(), loadYears()])
  } catch {
    // 请求层展示服务端错误，取消确认时保留当前页。
  } finally {
    changing.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadYears(), getCalendarCapabilities().then(result => caps.value = result).catch(() => {})])
})
</script>
