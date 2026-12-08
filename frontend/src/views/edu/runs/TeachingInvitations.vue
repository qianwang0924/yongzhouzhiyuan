<template>
  <Dialog v-model="visible" :title="`${active?.name || ''} · 邀请与审批`" width="min(780px, 94vw)" scroll :max-height="'69vh'">
    <el-tabs v-model="tab" @tab-change="load">
      <el-tab-pane v-if="active?.invitationsVisible" name="codes" label="邀请码" />
      <el-tab-pane v-if="active?.approvable" name="queue" label="加入申请" />
    </el-tabs>
    <template v-if="tab === 'codes'">
      <el-form v-if="active?.invitationsEditable" :inline="true" class="mt-8px">
        <el-form-item label="有效小时"><el-input-number v-model="form.hours" :min="1" :max="720" class="!w-116px" /></el-form-item>
        <el-form-item label="使用上限"><el-input-number v-model="form.useLimit" :min="1" :max="10000" class="!w-116px" /></el-form-item>
        <el-form-item><el-checkbox v-model="form.approvalRequired">需要审批</el-checkbox></el-form-item>
        <el-form-item><el-button type="primary" :loading="busy" @click="issue()">生成邀请码</el-button></el-form-item>
      </el-form>
      <el-alert v-if="createdCode" title="邀请码仅在生成时显示，请复制发送给学生。" :closable="false" type="success" show-icon class="mb-12px">
        <div class="flex flex-wrap items-center gap-8px"><code class="text-17px select-all">{{ createdCode }}</code>
          <el-button link type="primary" @click="copy">复制邀请码</el-button></div>
      </el-alert>
      <el-table v-loading="loading" :data="codes" row-key="id" empty-text="暂无邀请码">
        <el-table-column label="到期时间" min-width="153"><template #default="{row}">{{ showDate(row.expiresAt) }}</template></el-table-column>
        <el-table-column label="用量" min-width="86"><template #default="{row}">{{ row.usedCount }} / {{ row.useLimit }}</template></el-table-column>
        <el-table-column label="审批" min-width="90"><template #default="{row}">{{ row.approvalRequired ? '需要' : '无需' }}</template></el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{row}">{{ row.status === 1 ? '已停用' : row.usedCount >= row.useLimit ? '已用完' : new Date(row.expiresAt).getTime() <= Date.now() ? '已到期' : '可用' }}</template>
        </el-table-column>
        <el-table-column v-if="active?.invitationsEditable" label="操作" min-width="150">
          <template #default="{row}">
            <el-button v-if="row.status === 0" link type="danger" @click="disable(row)">停用</el-button>
            <el-button link type="primary" @click="issue(row.id)">重新生成</el-button>
          </template>
        </el-table-column>
      </el-table>
      <Pagination :total="total" v-model:page="codePage.pageNo" v-model:limit="codePage.pageSize" @pagination="load" />
    </template>
    <template v-else>
      <el-table v-loading="loading" :data="queue" row-key="id" empty-text="暂无加入申请">
        <el-table-column prop="studentName" label="学生" />
        <el-table-column label="申请时间" min-width="155"><template #default="{row}">{{ showDate(row.createTime) }}</template></el-table-column>
        <el-table-column label="状态" min-width="100"><template #default="{row}">{{ states[row.status as 0 | 1 | 2] }}</template></el-table-column>
        <el-table-column label="操作" min-width="158">
          <template #default="{row}">
            <template v-if="row.status === 0">
              <el-button link type="primary" :disabled="busy" @click="decide(row, true)">通过</el-button>
              <el-button link type="danger" :disabled="busy" @click="decide(row, false)">拒绝</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <Pagination :total="total" v-model:page="queuePage.pageNo" v-model:limit="queuePage.pageSize" @pagination="load" />
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import { decideInviteApplication, disableInvitation, getInviteQueue, issueInvitation, listInvitations,
  type Application, type Invitation, type InviteForm } from '@/api/edu/invitations'
import type { TeachingClass } from '@/api/edu/runs'
import { formatDate } from '@/utils/formatTime'
const message = useMessage()
const emit = defineEmits<{ changed: [] }>()
const visible = ref(false)
const active = ref<TeachingClass>()
const tab = ref('codes')
const codes = ref<Invitation[]>([])
const queue = ref<Application[]>([])
const createdCode = ref('')
const busy = ref(false)
const loading = ref(false)
const total = ref(0)
const codePage = reactive({ pageNo: 1, pageSize: 10 })
const queuePage = reactive({ pageNo: 1, pageSize: 10 })
const form = reactive<InviteForm>({ hours: 24, useLimit: 60, approvalRequired: false })
const states = ['待审批', '已通过', '已拒绝']
const showDate = (value: string | number) => formatDate(new Date(value))
let request = 0
async function open(row: TeachingClass) {
  active.value = row
  tab.value = row.invitationsVisible ? 'codes' : 'queue'
  createdCode.value = ''
  codes.value = []; queue.value = []; total.value = 0; codePage.pageNo = 1; queuePage.pageNo = 1
  form.useLimit = row.capacity
  visible.value = true
  await load()
}
async function load() {
  if (!active.value) return
  const id = active.value.id
  const current = ++request
  loading.value = true
  try {
    if (tab.value === 'codes') {
      const result = await listInvitations(id, { ...codePage })
      if (current === request) { codes.value = result.list; total.value = result.total }
    } else {
      const result = await getInviteQueue(id, { ...queuePage })
      if (current === request) { queue.value = result.list; total.value = result.total }
    }
  } finally { if (current === request) loading.value = false }
}
async function issue(replaces?: number) {
  if (!active.value || busy.value) return
  if (replaces) { try { await message.confirm('确认停用原邀请码并生成新邀请码？') } catch { return } }
  busy.value = true
  try {
    const result = await issueInvitation(active.value.id, { ...form }, replaces)
    createdCode.value = result.code || ''
    await load()
  } finally { busy.value = false }
}
async function copy() {
  try { await navigator.clipboard.writeText(createdCode.value); message.success('邀请码已复制') }
  catch { message.warning('请选中并手动复制邀请码') }
}
async function disable(row: Invitation) {
  if (!active.value) return
  await disableInvitation(active.value.id, row.id)
  await load()
}
async function decide(row: Application, approve: boolean) {
  if (!active.value || busy.value) return
  busy.value = true
  try {
    await decideInviteApplication(active.value.id, row.id, approve)
    await load()
    emit('changed')
  } finally { busy.value = false }
}
defineExpose({ open })
</script>
