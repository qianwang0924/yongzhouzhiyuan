<template>
  <ContentWrap>
    <div v-hasPermi="['edu:org:stats']">
      <el-button link type="primary" :loading="statsLoading" @click="loadStats">查询范围统计</el-button>
      <el-descriptions v-if="counts" :column="3" size="small" border class="mb-3">
        <el-descriptions-item v-for="item in kinds" :key="item.value" :label="item.label">
          {{ counts[item.value] }}
        </el-descriptions-item>
      </el-descriptions>
    </div>
    <el-tabs v-model="kind" @tab-change="switchKind">
      <el-tab-pane v-for="item in kinds" :key="item.value" :label="item.label" :name="item.value" />
    </el-tabs>
    <el-form inline @submit.prevent="search">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="搜索名称或编号" />
      </el-form-item>
      <el-form-item v-if="relatedToCollege" label="所属学院">
        <el-select v-model="query.collegeId" clearable filterable remote :remote-method="loadColleges"
          placeholder="全部可见学院" style="width: 190px">
          <el-option v-for="college in colleges" :key="college.id" :label="college.name" :value="college.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部状态" style="width: 120px">
          <el-option label="启用" :value="0" /><el-option label="停用" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" type="primary">查询</el-button>
        <el-button @click="resetSearch">重置</el-button>
        <el-button v-if="mayCreate" v-hasPermi="['edu:org:add']" type="primary" plain @click="open()">
          新增{{ label }}
        </el-button>
      </el-form-item>
    </el-form>

    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon class="mb-3" />
    <el-table v-loading="loading" :data="rows" row-key="id" empty-text="暂无符合条件的记录">
      <el-table-column v-if="kind !== 'GRADE'" prop="code" label="编号" min-width="105" />
      <el-table-column v-else prop="entryYear" label="入学年份" min-width="110" />
      <el-table-column prop="name" label="名称" min-width="150" />
      <el-table-column v-if="relatedToCollege" prop="collegeName" label="所属学院" min-width="130" />
      <el-table-column v-if="usesDepartment" label="系统部门" min-width="130">
        <template #default="{ row }">{{ row.deptName || row.deptId }}</template>
      </el-table-column>
      <template v-if="kind === 'ADMIN_CLASS'">
        <el-table-column prop="majorName" label="所属专业" min-width="130" />
        <el-table-column prop="gradeName" label="入学年级" min-width="120" />
      </template>
      <el-table-column label="状态" width="90">
        <template #default="{ row }"><el-tag :type="row.status === 0 ? 'success' : 'info'">
          {{ row.status === 0 ? '启用' : '停用' }}
        </el-tag></template>
      </el-table-column>
      <el-table-column label="操作" min-width="190">
        <template #default="{ row }">
          <el-button v-if="allows('query', row)" v-hasPermi="['edu:org:query']" link type="primary" @click="showDetails(row)">详情</el-button>
          <el-button v-if="allows('edit', row)" v-hasPermi="['edu:org:edit']" link type="primary" @click="open(row)">修改</el-button>
          <el-button v-if="allows('disable', row)" v-hasPermi="['edu:org:disable']" link
            :type="row.status === 0 ? 'danger' : 'success'" :disabled="changing" @click="changeState(row)">
            {{ row.status === 0 ? '停用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination :total="total" v-model:page="query.pageNo" v-model:limit="query.pageSize" @pagination="load" />
  </ContentWrap>

  <Dialog v-model="dialog" :title="`${editing === undefined ? '新增' : '修改'}${label}`" width="min(95vw, 540px)">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="92px" @submit.prevent="save">
      <el-form-item v-if="!usesDepartment" label="名称" prop="name"><el-input v-model.trim="form.name" maxlength="80" placeholder="输入名称" /></el-form-item>
      <el-form-item v-if="relatedToCollege && editing === undefined" label="所属学院" prop="collegeId">
        <el-select v-model="form.collegeId" filterable remote :remote-method="loadColleges"
          placeholder="选择学院" style="width: 100%" @change="pickCollege">
          <el-option v-for="college in creationColleges" :key="college.id" :label="college.name" :value="college.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="usesDepartment && editing === undefined" label="系统部门" prop="deptId">
        <el-select v-model="form.deptId" filterable :disabled="kind === 'OFFICE' && !form.collegeId"
          placeholder="选择未绑定的系统部门" style="width: 100%">
          <el-option v-for="dept in departments" :key="dept.id" :label="dept.name" :value="dept.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="kind === 'GRADE' && editing === undefined" label="入学年份" prop="entryYear">
        <el-input-number v-model="form.entryYear" :min="1900" :max="9999" :precision="0" />
      </el-form-item>
      <template v-if="kind === 'ADMIN_CLASS' && editing === undefined">
        <el-form-item label="所属专业" prop="majorId">
          <el-select v-model="form.majorId" filterable remote :remote-method="loadMajors"
            :disabled="!form.collegeId" placeholder="选择本学院专业" style="width: 100%">
            <el-option v-for="major in majors" :key="major.id" :label="major.name" :value="major.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="入学年级" prop="gradeLevelId">
          <el-select v-model="form.gradeLevelId" filterable remote :remote-method="loadGrades"
            placeholder="选择年级" style="width: 100%">
            <el-option v-for="grade in grades" :key="grade.id" :label="grade.name" :value="grade.id" />
          </el-select>
        </el-form-item>
      </template>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="dialog = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </Dialog>

  <Dialog v-model="detailsOpen" title="教学组织详情" width="min(95vw, 540px)">
    <el-descriptions v-if="detail" :column="1" border>
      <el-descriptions-item label="名称">{{ detail.name }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.code" label="编号">{{ detail.code }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.entryYear" label="入学年份">{{ detail.entryYear }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.collegeName" label="所属学院">{{ detail.collegeName }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.deptId" label="系统部门">{{ detail.deptName || detail.deptId }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.majorName" label="所属专业">{{ detail.majorName }}</el-descriptions-item>
      <el-descriptions-item v-if="detail.gradeName" label="入学年级">{{ detail.gradeName }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ detail.status === 0 ? '启用' : '停用' }}</el-descriptions-item>
    </el-descriptions>
  </Dialog>
</template>

<script setup lang="ts">
import type { FormInstance, FormRules } from 'element-plus'
import {
  getOrganization, getOrganizationPage, getOrganizationCapabilities, getOrganizationStatistics,
  getDepartmentOptions, saveOrganization, setOrganizationEnabled
} from '@/api/edu/organization'
import type {
  NamedOption, OrgCapabilities, OrganizationAction, OrganizationForm, OrganizationKind,
  OrganizationQuery, OrganizationRecord
} from '@/api/edu/organization'

defineOptions({ name: 'EduOrganization' })
const message = useMessage()
const props = defineProps<{ extensions?: boolean }>()
const kinds: { label: string; value: OrganizationKind }[] = props.extensions ? [
  { label: '学院关联', value: 'COLLEGE' }, { label: '教研室关联', value: 'OFFICE' }
] : [
  { label: '专业', value: 'MAJOR' },
  { label: '年级', value: 'GRADE' },
  { label: '行政班', value: 'ADMIN_CLASS' }
]
const kind = ref<OrganizationKind>(props.extensions ? 'COLLEGE' : 'MAJOR')
const label = computed(() => kinds.find(item => item.value === kind.value)?.label)
const relatedToCollege = computed(() => ['OFFICE', 'MAJOR', 'ADMIN_CLASS'].includes(kind.value))
const usesDepartment = computed(() => kind.value === 'COLLEGE' || kind.value === 'OFFICE')
const query = reactive<OrganizationQuery>({ pageNo: 1, pageSize: 10 })
const rows = ref<OrganizationRecord[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
const statsLoading = ref(false)
const counts = ref<Record<OrganizationKind, number>>()
const caps = ref<OrgCapabilities>({})
const colleges = ref<OrganizationRecord[]>([])
const majors = ref<OrganizationRecord[]>([])
const grades = ref<OrganizationRecord[]>([])
const departments = ref<NamedOption[]>([])
const form = ref<OrganizationForm>({ name: props.extensions ? '部门教学关联' : '' })
const formRef = ref<FormInstance>()
const editing = ref<number>()
const dialog = ref(false)
const saving = ref(false)
const changing = ref(false)
const detailsOpen = ref(false)
const detail = ref<OrganizationRecord>()
let queryVersion = 0
const optionVersion = { college: 0, major: 0, grade: 0, department: 0 }
const scope = (action: OrganizationAction) => caps.value[`edu:org:${action}`]
const covers = (action: OrganizationAction, collegeId?: number) => Boolean(scope(action)?.tenantWide
  || (collegeId !== undefined && scope(action)?.collegeIds.includes(collegeId)))
const allows = (action: OrganizationAction, row: OrganizationRecord) =>
  (action === 'query' && kind.value === 'GRADE' && Boolean(scope(action)?.collegeIds.length))
  || covers(action, kind.value === 'COLLEGE' ? row.id : row.collegeId)
const mayCreate = computed(() => Boolean(scope('add')?.tenantWide
  || (relatedToCollege.value && scope('add')?.collegeIds.length)))
const creationColleges = computed(() => colleges.value.filter(college => college.status === 0 && covers('add', college.id)))
const rules: FormRules<OrganizationForm> = {
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  deptId: [{ required: true, message: '请选择系统部门', trigger: 'change' }],
  collegeId: [{ required: true, message: '请选择学院', trigger: 'change' }],
  majorId: [{ required: true, message: '请选择专业', trigger: 'change' }],
  gradeLevelId: [{ required: true, message: '请选择入学年级', trigger: 'change' }],
  entryYear: [{ required: true, message: '请输入入学年份', trigger: 'change' }]
}

async function load() {
  const version = ++queryVersion
  loading.value = true
  error.value = ''
  try {
    const result = await getOrganizationPage(kind.value, { ...query })
    if (version === queryVersion) {
      rows.value = result.list
      total.value = result.total
    }
  } catch {
    if (version === queryVersion) {
      rows.value = []
      total.value = 0
      error.value = '教学组织加载失败，请检查权限或重试。'
    }
  } finally {
    if (version === queryVersion) loading.value = false
  }
}

function search() {
  query.pageNo = 1
  return load()
}
function switchKind() {
  query.collegeId = undefined
  rows.value = []
  if (relatedToCollege.value) loadColleges()
  search()
}
function resetSearch() {
  query.keyword = undefined
  query.status = undefined
  query.collegeId = undefined
  search()
}
async function loadStats() {
  statsLoading.value = true
  try {
    counts.value = await getOrganizationStatistics()
  } catch {
    counts.value = undefined
  } finally {
    statsLoading.value = false
  }
}
async function loadColleges(keyword = '') {
  const version = ++optionVersion.college
  try {
    const result = await getOrganizationPage('COLLEGE', { pageNo: 1, pageSize: 50, keyword })
    if (version === optionVersion.college) colleges.value = result.list
  } catch {
    if (version === optionVersion.college) colleges.value = []
  }
}
async function loadMajors(keyword = '') {
  const collegeId = form.value.collegeId
  const version = ++optionVersion.major
  if (!collegeId) return
  try {
    const result = await getOrganizationPage('MAJOR', { pageNo: 1, pageSize: 50, collegeId, keyword, status: 0 })
    if (version === optionVersion.major) majors.value = result.list
  } catch {
    if (version === optionVersion.major) majors.value = []
  }
}
async function loadGrades(keyword = '') {
  const version = ++optionVersion.grade
  try {
    const result = await getOrganizationPage('GRADE', { pageNo: 1, pageSize: 50, keyword, status: 0 })
    if (version === optionVersion.grade) grades.value = result.list
  } catch {
    if (version === optionVersion.grade) grades.value = []
  }
}
async function loadDepartments(collegeId?: number) {
  const version = ++optionVersion.department
  try {
    const result = await getDepartmentOptions(collegeId)
    if (version === optionVersion.department) departments.value = result
  } catch {
    if (version === optionVersion.department) departments.value = []
  }
}
function pickCollege() {
  form.value.majorId = undefined
  form.value.deptId = undefined
  majors.value = []
  departments.value = []
  if (kind.value === 'OFFICE') loadDepartments(form.value.collegeId)
  if (kind.value === 'ADMIN_CLASS') loadMajors()
}
function open(row?: OrganizationRecord) {
  editing.value = row?.id
  form.value = { name: row?.name || (props.extensions ? '部门教学关联' : '') }
  dialog.value = true
  if (!row) {
    if (relatedToCollege.value) loadColleges()
    if (kind.value === 'COLLEGE') loadDepartments()
    if (kind.value === 'ADMIN_CLASS') loadGrades()
  }
  nextTick(() => formRef.value?.clearValidate())
}
async function showDetails(row: OrganizationRecord) {
  try {
    detail.value = await getOrganization(kind.value, row.id)
    detailsOpen.value = true
  } catch {
    // 请求层展示拒绝或加载失败。
  }
}
async function save() {
  if (saving.value || !formRef.value) return
  saving.value = true
  try {
    if (!await formRef.value.validate().catch(() => false)) return
    const data = { ...form.value }
    if (kind.value === 'ADMIN_CLASS') delete data.collegeId
    await saveOrganization(kind.value, data, editing.value)
    message.success('已保存')
    dialog.value = false
    await load()
    if (counts.value) await loadStats()
  } catch {
    // 请求层展示业务校验错误。
  } finally {
    saving.value = false
  }
}
async function changeState(row: OrganizationRecord) {
  if (changing.value) return
  changing.value = true
  try {
    const enabled = row.status !== 0
    await message.confirm(`确认${enabled ? '启用' : '停用'}「${row.name}」？`)
    await setOrganizationEnabled(kind.value, row.id, enabled)
    message.success('状态已更新')
    await load()
  } catch {
    // 取消确认或服务端拒绝时保留当前列表。
  } finally {
    changing.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), getOrganizationCapabilities().then(value => caps.value = value).catch(() => {})])
})
</script>
