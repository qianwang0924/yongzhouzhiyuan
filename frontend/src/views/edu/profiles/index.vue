<template>
  <ContentWrap>
<h1 v-if="!userId" class="edu-page-heading mb-16px">学生管理</h1>
    <el-form :inline="true" :model="filter" @submit.prevent="search">
      <el-form-item :label="teacher ? '工号' : '学号'">
        <el-input v-model.trim="filter.code" :placeholder="teacher ? '输入工号' : '输入学号'" clearable maxlength="32" />
      </el-form-item>
      <el-form-item label="学院">
        <el-select v-model="filter.collegeId" aria-label="筛选学院" placeholder="全部学院" clearable filterable remote
          :remote-method="searchFilterColleges" style="width: 180px">
          <el-option v-for="item in filterColleges" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="filter.status" aria-label="筛选档案状态" placeholder="全部状态" clearable style="width: 125px">
          <el-option v-for="value in (teacher ? [0, 1] : [0, 2])" :key="value" :label="statusLabel(value)" :value="value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :loading="loading">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <el-button v-if="canAdd" type="primary" @click="editor?.open(kind, 'add', undefined, userId ? { id: userId, name: username || String(userId) } : undefined)">
          新增{{ teacher ? '教师' : '学生' }}档案
        </el-button>
      </el-form-item>
    </el-form>
    <el-alert v-if="failed" title="档案列表加载失败，请重新查询。" type="error" :closable="false" class="mb-12px" />
    <el-table v-loading="loading" :data="rows" row-key="id" :empty-text="failed ? '暂时无法加载数据' : '暂无符合条件的档案'">
      <el-table-column :label="teacher ? '工号' : '学号'" prop="code" min-width="140" />
      <el-table-column label="关联账号" min-width="168">
        <template #default="{ row }">{{ accountLabel(row) }}</template>
      </el-table-column>
      <el-table-column label="学院" prop="collegeName" min-width="145" show-overflow-tooltip />
      <el-table-column :label="teacher ? '教研室' : '行政班'" min-width="145" show-overflow-tooltip>
        <template #default="{ row }">{{ row.unitName || '—' }}</template>
      </el-table-column>
      <el-table-column v-if="teacher" label="职称" min-width="100">
        <template #default="{ row }">{{ row.title || '—' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="105">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'info'">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="220">
        <template #default="{ row }">
          <el-button v-if="covers('query', row)" type="primary" link @click="details?.open(kind, row.id)">详情</el-button>
          <el-button v-if="teacher && row.status === 0 && covers('edit', row)" type="primary" link
            @click="editor?.open(kind, 'edit', row)">修改</el-button>
          <el-button v-if="row.status === 0 && covers('transfer', row)" type="primary" link
            @click="editor?.open(kind, 'transfer', row)">{{ teacher ? '调动' : '转班' }}</el-button>
          <el-button v-if="row.status !== 2 && covers('state', row)" :type="row.status === 0 ? 'danger' : 'primary'"
            link @click="editor?.open(kind, 'state', row)">
            {{ teacher ? (row.status === 0 ? '停用' : '启用') : '毕业归档' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination v-model:page="filter.pageNo" v-model:limit="filter.pageSize" :total="total" @pagination="load" />
  </ContentWrap>
  <ProfileEditor ref="editor" @saved="load" />
  <ProfileDetail ref="details" />
</template>

<script setup lang="ts">
import type { NamedOption } from '@/api/edu/organization'
import { getProfileCapabilities, getProfileColleges, getProfiles } from '@/api/edu/profiles'
import type { Profile, ProfileAction, ProfileCapabilities, ProfileFilter, ProfileKind } from '@/api/edu/profiles'
import ProfileEditor from './ProfileEditor.vue'
import ProfileDetail from './ProfileDetail.vue'
import { accountLabel, profileStatusLabel } from './profileLabels'

defineOptions({ name: 'EduProfiles' })

const props = defineProps<{ userId?: number; username?: string }>()
const kind = ref<ProfileKind>(props.userId ? 'TEACHER' : 'STUDENT')
const teacher = computed(() => kind.value === 'TEACHER')
const editor = ref<InstanceType<typeof ProfileEditor>>()
const details = ref<InstanceType<typeof ProfileDetail>>()
const filter = reactive<ProfileFilter>({ pageNo: 1, pageSize: 10, userId: props.userId })
const filterColleges = ref<NamedOption[]>([])
const capabilities = ref<ProfileCapabilities>({})
const rows = ref<Profile[]>([])
const total = ref(0)
const failed = ref(false)
const loading = ref(false)
let request = 0
let collegeRequest = 0

const statusLabel = (status: number) => profileStatusLabel(kind.value, status)
const covers = (action: ProfileAction, row: Profile) => {
  const scope = capabilities.value[`edu:profile:${action}`]
  return !!(scope?.tenantWide || scope?.collegeIds.includes(row.collegeId))
}
const canAdd = computed(() => {
  const scope = capabilities.value['edu:profile:add']
  return !!(scope?.tenantWide || scope?.collegeIds.length)
})

async function load() {
  const id = ++request
  loading.value = true
  failed.value = false
  try {
    const page = await getProfiles(kind.value, { ...filter })
    if (id !== request) return
    rows.value = page.list
    total.value = page.total
  } catch {
    if (id !== request) return
    rows.value = []
    total.value = 0
    failed.value = true
  } finally {
    if (id === request) loading.value = false
  }
}

async function loadCapabilities() {
  try {
    capabilities.value = await getProfileCapabilities()
  } catch {
    capabilities.value = {}
  }
}

async function searchFilterColleges(keyword = '') {
  const id = ++collegeRequest
  try {
    const options = await getProfileColleges('list', keyword)
    if (id === collegeRequest) filterColleges.value = options
  } catch {
    if (id === collegeRequest) filterColleges.value = []
  }
}

function search() {
  filter.pageNo = 1
  void load()
  void loadCapabilities()
}

function reset() {
  filter.code = undefined
  filter.collegeId = undefined
  filter.status = undefined
  search()
  void searchFilterColleges()
}

function switchKind() {
  rows.value = []
  total.value = 0
  reset()
}

onMounted(() => {
  search()
  void searchFilterColleges()
})
</script>
