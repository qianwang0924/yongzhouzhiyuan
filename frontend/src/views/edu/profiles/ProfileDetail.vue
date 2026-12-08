<template>
  <Dialog v-model="visible" title="档案详情" width="min(780px, 94vw)">
    <el-alert v-if="failed" title="档案详情加载失败。" type="error" :closable="false" />
    <div v-loading="loading" class="min-h-100px">
      <template v-if="row">
        <el-descriptions :column="1" border>
          <el-descriptions-item :label="kind === 'TEACHER' ? '工号' : '学号'">{{ row.code }}</el-descriptions-item>
          <el-descriptions-item label="关联账号">{{ accountLabel(row) }}</el-descriptions-item>
          <el-descriptions-item label="学院">{{ row.collegeName }}</el-descriptions-item>
          <el-descriptions-item :label="kind === 'TEACHER' ? '教研室' : '行政班'">{{ row.unitName || '—' }}</el-descriptions-item>
          <el-descriptions-item v-if="kind === 'TEACHER'" label="职称">{{ row.title || '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ profileStatusLabel(kind, row.status) }}</el-descriptions-item>
        </el-descriptions>
        <h3 class="mt-20px mb-8px">变更历史</h3>
        <el-alert v-if="historyFailed" title="变更历史加载失败。" type="error" :closable="false" />
        <el-table v-loading="historyLoading" :data="history" :empty-text="historyFailed ? '暂时无法加载' : '暂无可见历史'">
          <el-table-column label="时间" min-width="150">
            <template #default="{ row: event }">{{ formatDate(new Date(event.effectiveAt)) }}</template>
          </el-table-column>
          <el-table-column label="动作" width="100">
            <template #default="{ row: event }">{{ eventLabel[event.event] }}</template>
          </el-table-column>
          <el-table-column label="原归属" prop="orgBefore" min-width="120" show-overflow-tooltip />
          <el-table-column label="变更后归属" prop="orgAfter" min-width="120" show-overflow-tooltip />
          <el-table-column label="原因" prop="reason" min-width="130" show-overflow-tooltip />
        </el-table>
        <Pagination v-model:page="page.pageNo" v-model:limit="page.pageSize" :total="total" @pagination="loadHistory" />
      </template>
    </div>
  </Dialog>
</template>

<script setup lang="ts">
import { getProfile, getProfileHistory } from '@/api/edu/profiles'
import type { Profile, ProfileHistory, ProfileKind } from '@/api/edu/profiles'
import { formatDate } from '@/utils/formatTime'
import { accountLabel, profileStatusLabel } from './profileLabels'

const visible = ref(false)
const loading = ref(false)
const failed = ref(false)
const historyLoading = ref(false)
const historyFailed = ref(false)
const kind = ref<ProfileKind>('TEACHER')
const row = ref<Profile>()
const history = ref<ProfileHistory[]>([])
const page = reactive({ pageNo: 1, pageSize: 10 })
const total = ref(0)
let request = 0
let historyRequest = 0
const eventLabel: Record<ProfileHistory['event'], string> = {
  CREATE: '建档', TRANSFER: '归属变更', ENABLE: '启用', DISABLE: '停用', ARCHIVE: '毕业归档'
}

async function open(nextKind: ProfileKind, id: number) {
  const current = ++request
  ++historyRequest
  kind.value = nextKind
  row.value = undefined
  history.value = []
  total.value = 0
  page.pageNo = 1
  failed.value = false
  loading.value = true
  visible.value = true
  try {
    const result = await getProfile(nextKind, id)
    if (current !== request) return
    row.value = result
    void loadHistory()
  } catch {
    if (current === request) failed.value = true
  } finally {
    if (current === request) loading.value = false
  }
}

async function loadHistory() {
  if (!row.value) return
  const current = ++historyRequest
  historyLoading.value = true
  historyFailed.value = false
  try {
    const result = await getProfileHistory(kind.value, row.value.id, { ...page })
    if (current !== historyRequest) return
    history.value = result.list
    total.value = result.total
  } catch {
    if (current !== historyRequest) return
    history.value = []
    total.value = 0
    historyFailed.value = true
  } finally {
    if (current === historyRequest) historyLoading.value = false
  }
}

defineExpose({ open })
</script>
