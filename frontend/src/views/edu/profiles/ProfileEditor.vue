<template>
  <Dialog v-model="visible" :title="title" width="min(560px, 94vw)">
    <el-form ref="formRef" :model="form" label-position="top" @submit.prevent="save">
      <el-form-item v-if="action === 'state'" label="档案">
        <span>{{ record?.code }} · {{ record?.collegeName }}</span>
      </el-form-item>
      <el-form-item v-if="placement" label="目标学院" prop="collegeId"
        :rules="[{ required: true, message: '请选择目标学院', trigger: 'change' }]">
        <el-select v-model="form.collegeId" placeholder="请选择目标学院" filterable remote
          :remote-method="searchColleges" :loading="collegeLoading" class="w-full" @change="changeCollege">
          <el-option v-for="item in colleges" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="placement" :label="teacher ? '教研室' : '行政班'" prop="unitId"
        :rules="teacher ? [] : [{ required: true, message: '请选择行政班', trigger: 'change' }]">
        <el-select v-model="form.unitId" :placeholder="teacher ? '选择教研室（可选）' : '请选择行政班'"
          :disabled="!form.collegeId" filterable remote :remote-method="searchUnits" :loading="unitLoading" clearable
          class="w-full">
          <el-option v-for="item in units" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="action === 'add' && !fixedAccount" label="关联账号" prop="userId"
        :rules="[{ required: true, message: '请选择已有系统账号', trigger: 'change' }]">
        <el-select v-model="form.userId" :disabled="!form.collegeId" placeholder="输入已有账号的用户名" filterable remote
          :remote-method="searchAccounts" :loading="accountLoading" class="w-full">
          <el-option v-for="item in accounts" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="fields && teacher" label="工号">
        <el-input v-model.trim="form.code" maxlength="32" placeholder="自动生成，可填写已有工号" />
      </el-form-item>
      <el-form-item v-if="fields && teacher" label="职称" prop="title">
        <el-input v-model.trim="form.title" placeholder="输入职称（可选）" maxlength="80" />
      </el-form-item>
      <el-alert v-if="action === 'state' && state === 'ARCHIVE'" title="毕业归档后会保留档案及变更历史。" type="warning"
        :closable="false" class="mb-12px" />
      <el-form-item v-if="action === 'transfer' || action === 'state'" label="变更原因" prop="reason"
        :rules="[{ required: true, whitespace: true, message: '请输入变更原因', trigger: 'blur' }]">
        <el-input v-model.trim="form.reason" type="textarea" placeholder="输入变更原因" maxlength="300" show-word-limit />
      </el-form-item>
      <el-alert v-if="optionError" title="选项加载失败，请重新输入关键词或重新打开表单。" type="error" :closable="false" />
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import type { FormInstance } from 'element-plus'
import type { NamedOption } from '@/api/edu/organization'
import {
  changeProfileState,
  createProfile,
  getProfileAccounts,
  getProfileColleges,
  getProfileUnits,
  transferProfile,
  updateProfile
} from '@/api/edu/profiles'
import type { Placement, PlacementAction, Profile, ProfileFields, ProfileKind, ProfileState } from '@/api/edu/profiles'

type EditorAction = PlacementAction | 'edit' | 'state'
const emit = defineEmits<{ saved: [] }>()
const message = useMessage()
const visible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const kind = ref<ProfileKind>('TEACHER')
const action = ref<EditorAction>('add')
const record = ref<Profile>()
const teacher = computed(() => kind.value === 'TEACHER')
const form = reactive<ProfileFields & Placement & { userId?: number; reason: string }>({ reason: '' })
const placement = computed(() => action.value === 'add' || action.value === 'transfer')
const fields = computed(() => action.value === 'add' || action.value === 'edit')
const state = computed<ProfileState>(() => !teacher.value ? 'ARCHIVE' : record.value?.status === 1 ? 'ENABLE' : 'DISABLE')
const title = computed(() => {
  if (action.value === 'state') return { ENABLE: '启用教师档案', DISABLE: '停用教师档案', ARCHIVE: '毕业归档' }[state.value]
  if (action.value === 'transfer') return teacher.value ? '教师调动' : '学生转班'
  return (action.value === 'add' ? '新增' : '修改') + (teacher.value ? '教师' : '学生') + '档案'
})
const colleges = ref<NamedOption[]>([])
const units = ref<NamedOption[]>([])
const accounts = ref<NamedOption[]>([])
const collegeLoading = ref(false)
const unitLoading = ref(false)
const accountLoading = ref(false)
const optionError = ref(false)
let collegeRequest = 0
let unitRequest = 0
let accountRequest = 0

const fixedAccount = ref<{ id: number; name: string }>()
function open(nextKind: ProfileKind, nextAction: EditorAction, row?: Profile, account?: { id: number; name: string }) {
  fixedAccount.value = account
  kind.value = nextKind
  action.value = nextAction
  record.value = row
  collegeRequest++
  unitRequest++
  accountRequest++
  colleges.value = []
  units.value = []
  accounts.value = []
  collegeLoading.value = false
  unitLoading.value = false
  accountLoading.value = false
  optionError.value = false
  Object.assign(form, { code: row?.code, title: row?.title || '', collegeId: undefined,
    unitId: undefined, userId: account?.id, reason: '' })
  visible.value = true
  void nextTick(() => formRef.value?.clearValidate())
  if (placement.value) void searchColleges()
}

async function searchColleges(keyword = '') {
  if (action.value !== 'add' && action.value !== 'transfer') return
  const current = ++collegeRequest
  collegeLoading.value = true
  try {
    const options = await getProfileColleges(action.value, keyword)
    if (current === collegeRequest) colleges.value = options
  } catch {
    if (current === collegeRequest) optionError.value = true
  } finally {
    if (current === collegeRequest) collegeLoading.value = false
  }
}

async function searchUnits(keyword = '') {
  if (form.collegeId === undefined || (action.value !== 'add' && action.value !== 'transfer')) return
  const current = ++unitRequest
  unitLoading.value = true
  try {
    const options = await getProfileUnits(kind.value, action.value, form.collegeId, keyword)
    if (current === unitRequest) units.value = options
  } catch {
    if (current === unitRequest) optionError.value = true
  } finally {
    if (current === unitRequest) unitLoading.value = false
  }
}

async function searchAccounts(username: string) {
  const current = ++accountRequest
  const keyword = username.trim()
  accountLoading.value = false
  if (!keyword || form.collegeId === undefined) return
  accountLoading.value = true
  try {
    const options = await getProfileAccounts(form.collegeId, keyword)
    if (current === accountRequest) accounts.value = options
  } catch {
    if (current === accountRequest) optionError.value = true
  } finally {
    if (current === accountRequest) accountLoading.value = false
  }
}

function changeCollege() {
  unitRequest++
  accountRequest++
  unitLoading.value = false
  accountLoading.value = false
  form.unitId = undefined
  form.userId = fixedAccount.value?.id
  units.value = []
  accounts.value = []
  void searchUnits()
}

async function save() {
  if (saving.value || !formRef.value || !(await formRef.value.validate().catch(() => false))) return
  saving.value = true
  const data = { code: teacher.value ? form.code : undefined, title: teacher.value ? form.title : undefined }
  const target = { collegeId: form.collegeId, unitId: form.unitId || undefined }
  try {
    if (action.value === 'add') {
      await createProfile(kind.value, { ...data, ...target, userId: form.userId })
    } else if (record.value) {
      const id = record.value.id
      if (action.value === 'edit') await updateProfile(kind.value, id, data)
      if (action.value === 'transfer') await transferProfile(kind.value, id, { ...target, reason: form.reason })
      if (action.value === 'state') await changeProfileState(kind.value, id, state.value, form.reason)
    }
    message.success('档案已保存')
    visible.value = false
    emit('saved')
  } finally {
    saving.value = false
  }
}

defineExpose({ open })
</script>
