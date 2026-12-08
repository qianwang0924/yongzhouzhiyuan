<template>
  <ContentWrap>
    <el-tabs v-model="domain" @tab-change="switchDomain">
      <el-tab-pane label="校历授权" name="calendar" />
      <el-tab-pane label="组织授权" name="org" />
    </el-tabs>
    <el-form :inline="true" @submit.prevent="search">
      <el-form-item label="角色">
        <el-select v-model="query.roleId" filterable clearable placeholder="全部角色" style="width: 200px">
          <el-option v-for="role in ordinaryRoles" :key="role.id" :value="role.id" :label="role.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="功能权限">
        <el-select v-model="query.permission" clearable placeholder="全部操作" style="width: 175px">
          <el-option v-for="option in permissions" :key="option.value" v-bind="option" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" type="primary">查询</el-button>
        <el-button v-hasPermi="['edu:scope:grant']" type="primary" plain @click="open">新增数据授权</el-button>
      </el-form-item>
    </el-form>
    <el-alert v-if="error" :title="error" class="mb-3" type="error" :closable="false" show-icon />
    <el-table v-loading="loading" :data="rows" row-key="id" empty-text="暂无教学数据授权">
      <el-table-column label="角色" min-width="140">
        <template #default="{ row }">{{ roleNames[row.roleId] || `角色 #${row.roleId}` }}</template>
      </el-table-column>
      <el-table-column label="功能权限" min-width="140">
        <template #default="{ row }">{{ permissionLabels[row.permission] || row.permission }}</template>
      </el-table-column>
      <el-table-column label="数据范围" min-width="145">
        <template #default="{ row }">{{ scopeLabel(row) }}</template>
      </el-table-column>
      <el-table-column label="生效状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.revokedAt ? 'info' : expired(row) ? 'warning' : 'success'">
            {{ row.revokedAt ? '已撤销' : expired(row) ? '已过期' : '有效' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="失效时间" min-width="170">
        <template #default="{ row }">{{ row.expiresAt ? date(row.expiresAt) : '长期' }}</template>
      </el-table-column>
      <el-table-column label="授权时间" min-width="170">
        <template #default="{ row }">{{ date(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="撤销时间" min-width="170">
        <template #default="{ row }">{{ row.revokedAt ? date(row.revokedAt) : '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button v-if="!row.revokedAt" v-hasPermi="['edu:scope:revoke']"
            type="danger" link :disabled="revoking" @click="revoke(row)">撤销</el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination :total="total" v-model:page="query.pageNo" v-model:limit="query.pageSize" @pagination="load" />
  </ContentWrap>

  <Dialog v-model="dialog" title="新增数据授权" width="min(95vw, 520px)">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="95px" @submit.prevent="save">
      <el-form-item label="普通角色" prop="roleId">
        <el-select v-model="form.roleId" placeholder="选择已启用的角色" filterable style="width: 100%">
          <el-option v-for="role in ordinaryRoles" :key="role.id" :value="role.id" :label="role.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="功能权限" prop="permission">
        <el-select v-model="form.permission" placeholder="选择已分配给角色的权限" style="width: 100%">
          <el-option v-for="option in permissions" :key="option.value" v-bind="option" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="domain === 'calendar'" label="数据范围" prop="academicYearId">
        <el-select v-model="form.academicYearId" filterable remote :remote-method="loadTargets"
          placeholder="选择当前租户或具体学年" style="width: 100%">
          <el-option :value="0" label="当前租户" />
          <el-option v-for="year in years" :key="year.id" :value="year.id" :label="year.name" />
        </el-select>
      </el-form-item>
      <el-form-item v-else label="数据范围" prop="collegeId">
        <el-select v-model="form.collegeId" filterable remote :remote-method="loadTargets"
          placeholder="选择当前租户或具体学院" style="width: 100%">
          <el-option :value="0" label="当前租户" />
          <el-option v-for="college in colleges" :key="college.id" :value="college.id" :label="college.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="有效截止日">
        <el-date-picker v-model="form.expiresOn" type="date" value-format="YYYY-MM-DD" placeholder="留空为长期有效" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="dialog = false">取消</el-button>
      <el-button :loading="saving" type="primary" @click="save">保存授权</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import type { FormInstance, FormRules } from 'element-plus'
import { getSimpleRoleList } from '@/api/system/role'
import type { RoleVO } from '@/api/system/role'
import { getCalendarPage } from '@/api/edu/calendar'
import type { CalendarRecord } from '@/api/edu/calendar'
import { getGrantPage, getScopeCollegeOptions, grantScope, revokeScope } from '@/api/edu/scopes'
import type { GrantDomain, GrantRecord, GrantRequest } from '@/api/edu/scopes'
import { formatDate } from '@/utils/formatTime'

defineOptions({ name: 'EduScopes' })
const message = useMessage()
const domain = ref<GrantDomain>('calendar')
const calendarPermissions = [
  { label: '查询列表', value: 'edu:calendar:list' },
  { label: '查阅详情', value: 'edu:calendar:query' },
  { label: '新增学年或学期', value: 'edu:calendar:add' },
  { label: '修改学年或学期', value: 'edu:calendar:edit' },
  { label: '启停或设置当前学期', value: 'edu:calendar:activate' },
  { label: '归档学年或学期', value: 'edu:calendar:archive' }
]
const organizationPermissions = [
  { label: '查询组织列表', value: 'edu:org:list' },
  { label: '查看组织详情', value: 'edu:org:query' },
  { label: '新增组织', value: 'edu:org:add' },
  { label: '修改组织', value: 'edu:org:edit' },
  { label: '启用或停用组织', value: 'edu:org:disable' },
  { label: '教学组织统计', value: 'edu:org:stats' },
  { label: '查询师生档案', value: 'edu:profile:list' },
  { label: '查看档案及历史', value: 'edu:profile:query' },
  { label: '新增师生档案', value: 'edu:profile:add' },
  { label: '修改师生档案', value: 'edu:profile:edit' },
  { label: '教师调动或学生转班', value: 'edu:profile:transfer' },
  { label: '档案状态维护', value: 'edu:profile:state' },
  { label: '查询 Excel 批次', value: 'edu:batch:list' },
  { label: '下载模板与 Excel 预检', value: 'edu:batch:validate' },
  { label: '确认 Excel 批次', value: 'edu:batch:commit' },
  { label: '导出授权数据', value: 'edu:batch:export' },
  { label: '导入时新建学生账号', value: 'edu:batch:account' },
  { label: '查询课程列表', value: 'edu:course:list' },
  { label: '查看课程详情', value: 'edu:course:query' },
  { label: '创建课程', value: 'edu:course:add' },
  { label: '编辑课程', value: 'edu:course:edit' },
  { label: '复制课程', value: 'edu:course:copy' },
  { label: '归档课程', value: 'edu:course:archive' },
  { label: '维护课程团队', value: 'edu:course:team' },
  { label: '收藏课程', value: 'edu:course:favorite' },
  { label: '查看开课', value: 'edu:offering:list' },
  { label: '维护开课', value: 'edu:offering:edit' },
  { label: '变更开课状态', value: 'edu:offering:state' },
  { label: '查询教学班', value: 'edu:class:list' },
  { label: '维护教学班', value: 'edu:class:edit' },
  { label: '查看教学班名单', value: 'edu:class:members' },
  { label: '维护教学班名单', value: 'edu:class:roster' },
  { label: '导出教学班名单', value: 'edu:class:export' },
  { label: '调整教学班学生', value: 'edu:class:transfer' },
  { label: '合并教学班', value: 'edu:class:merge' },
  { label: '教学运行统计', value: 'edu:operations:query' },
  { label: '查看课程资源库', value: 'edu:course:resources' },
  { label: '管理课程资源库', value: 'edu:course:resources-edit' },
  { label: '查看课程章节', value: 'edu:chapter:query' },
  { label: '建设课程章节', value: 'edu:chapter:edit' },
  { label: '按教学班发布章节', value: 'edu:chapter:publish' },
  { label: '查看教学班学习记录', value: 'edu:chapter:progress' },
  { label: '查看课程公告', value: 'edu:announcement:query' },
  { label: '编辑课程公告', value: 'edu:announcement:edit' },
  { label: '按教学班发布公告', value: 'edu:announcement:publish' },
  { label: '查看公告阅读情况', value: 'edu:announcement:stats' },
  { label: '查看邀请码', value: 'edu:invite:list' },
  { label: '维护邀请码', value: 'edu:invite:edit' },
  { label: '审批加入申请', value: 'edu:invite:approve' }
]
const permissions = computed(() => domain.value === 'calendar' ? calendarPermissions : organizationPermissions)
const permissionLabels = Object.fromEntries([...calendarPermissions, ...organizationPermissions].map(option => [option.value, option.label]))
const roles = ref<RoleVO[]>([])
const ordinaryRoles = computed(() => roles.value.filter(role => role.type === 2))
const roleNames = computed(() => Object.fromEntries(roles.value.map(role => [role.id, role.name])))
const years = ref<CalendarRecord[]>([])
const yearNames = reactive<Record<number, string>>({})
const colleges = ref<{ id: number; name: string }[]>([])
const collegeNames = reactive<Record<number, string>>({})
const query = reactive<PageParam & { roleId?: number; permission?: string }>({ pageNo: 1, pageSize: 10 })
const rows = ref<GrantRecord[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
const dialog = ref(false)
const saving = ref(false)
const revoking = ref(false)
const form = ref<Partial<GrantRequest>>({})
const formRef = ref<FormInstance>()
let loadId = 0
let yearLoadId = 0
let collegeLoadId = 0
const date = (value: number | string) => formatDate(new Date(value))
const expired = (row: GrantRecord) => row.expiresAt !== undefined && row.expiresAt !== null
  && new Date(row.expiresAt).getTime() <= Date.now()
const rules: FormRules = {
  roleId: [{ required: true, message: '请选择普通角色', trigger: 'change' }],
  permission: [{ required: true, message: '请选择功能权限', trigger: 'change' }],
  academicYearId: [{ required: true, message: '请选择授权范围', trigger: 'change' }],
  collegeId: [{ required: true, message: '请选择授权范围', trigger: 'change' }]
}

function scopeLabel(row: GrantRecord) {
  if (domain.value === 'calendar') {
    const id = row.academicYearId ?? 0
    return id === 0 ? '当前租户' : yearNames[id] || `学年 #${id}`
  }
  const id = row.collegeId ?? 0
  return id === 0 ? '当前租户' : collegeNames[id] || `学院 #${id}`
}

async function load() {
  const request = ++loadId
  loading.value = true
  error.value = ''
  try {
    const result = await getGrantPage({ ...query }, domain.value)
    if (request === loadId) {
      rows.value = result.list
      total.value = result.total
    }
  } catch {
    if (request === loadId) {
      rows.value = []
      total.value = 0
      error.value = '数据授权加载失败，请检查权限或重试。'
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
    years.value = result.list
    result.list.forEach(year => yearNames[year.id] = year.name)
  } catch {
    if (request === yearLoadId) years.value = []
  }
}

async function loadTargets(keyword = '') {
  if (domain.value === 'calendar') {
    await loadYears(keyword)
    return
  }
  const request = ++collegeLoadId
  try {
    const result = await getScopeCollegeOptions(keyword)
    if (request !== collegeLoadId) return
    colleges.value = result
    result.forEach(college => collegeNames[college.id] = college.name)
  } catch {
    if (request === collegeLoadId) colleges.value = []
  }
}

function switchDomain() {
  query.permission = undefined
  rows.value = []
  search()
}

function search() {
  query.pageNo = 1
  load()
}

function open() {
  form.value = {}
  dialog.value = true
  loadTargets()
  nextTick(() => formRef.value?.clearValidate())
}

async function save() {
  if (saving.value || !formRef.value) return
  saving.value = true
  try {
    if (!await formRef.value.validate().catch(() => false)) return
    await grantScope(form.value as GrantRequest, domain.value)
    message.success('授权已保存')
    dialog.value = false
    await load()
  } catch {
    // 服务端错误由通用请求层展示。
  } finally {
    saving.value = false
  }
}

async function revoke(row: GrantRecord) {
  if (revoking.value) return
  revoking.value = true
  try {
    await message.confirm('撤销后，该角色将失去这条数据授权。确认撤销？')
    await revokeScope(row.id, domain.value)
    message.success('授权已撤销')
    await load()
  } catch {
    // 保持筛选条件和当前页。
  } finally {
    revoking.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadYears(), getSimpleRoleList().then(result => roles.value = result).catch(() => {})])
})
</script>
