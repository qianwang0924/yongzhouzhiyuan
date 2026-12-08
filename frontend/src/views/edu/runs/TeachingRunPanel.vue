<template>
  <section v-loading="loading">
    <header class="run-bar">
      <h3>开课实例</h3>
      <el-button v-if="has('edu:offering:edit')" type="primary" @click="openRun()">新建开课</el-button>
    </header>
    <el-alert v-if="failed" title="无法加载开课记录" type="error" :closable="false" />
    <el-table v-else :data="runs" row-key="id" highlight-current-row empty-text="该课程暂无开课" @row-click="showClasses">
      <el-table-column prop="name" label="开课名称" min-width="155" />
      <el-table-column prop="semesterName" label="学期" min-width="120" />
      <el-table-column prop="ownerName" label="负责人" min-width="100" />
      <el-table-column label="日期" min-width="180"><template #default="{row}">{{ row.startsAt }} 至 {{ row.endsAt }}</template></el-table-column>
      <el-table-column label="状态" width="86"><template #default="{row}">{{ offeringStatus[row.status] }}</template></el-table-column>
      <el-table-column label="操作" min-width="175">
        <template #default="{row}">
          <el-button v-if="row.canViewClasses" link type="primary" @click.stop="showClasses(row)">教学班</el-button>
          <el-button v-if="row.editable" link type="primary" @click.stop="openRun(row)">编辑</el-button>
          <el-button v-if="row.canChangeState" link type="primary" @click.stop="moveRun(row)">
            {{ row.status === 1 ? '发布' : row.status === 0 ? '结束' : '归档' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <section v-if="selected" class="mt-16px">
      <header class="run-bar">
        <h3>{{ selected.name }} · 教学班</h3>
        <el-button v-if="selected.canCreateClass" type="primary" @click="openClass()">新建教学班</el-button>
      </header>
      <el-table v-loading="classLoading" :data="classes" row-key="id" empty-text="该开课暂无可见教学班">
        <el-table-column prop="code" label="编号" width="125" />
        <el-table-column prop="name" label="教学班" min-width="150" />
        <el-table-column prop="teacherName" label="授课教师" min-width="104" />
        <el-table-column prop="assistantName" label="助教" min-width="85" />
        <el-table-column label="人数 / 容量" width="120"><template #default="{row}">{{ row.studentCount }} / {{ row.capacity }}</template></el-table-column>
        <el-table-column label="状态" width="84"><template #default="{row}">{{ classStatus[row.status] }}</template></el-table-column>
        <el-table-column label="操作" min-width="195">
          <template #default="{row}">
            <el-button v-if="row.rosterVisible" link type="primary" @click="roster?.open(row)">学生名单</el-button>
            <el-button v-if="row.invitationsVisible || row.approvable" link type="primary" @click="invites?.open(row)">邀请与审批</el-button>
            <el-button v-if="row.editable" link type="primary" @click="openClass(row)">编辑</el-button>
            <el-dropdown v-if="row.editable" trigger="click" @command="(value: number) => moveClass(row, value)">
              <el-button link type="primary">状态</el-button>
              <template #dropdown><el-dropdown-menu>
                <el-dropdown-item :command="row.status === 0 ? 1 : 0">{{ row.status === 0 ? '停用' : '启用' }}</el-dropdown-item>
                <el-dropdown-item :command="2">归档</el-dropdown-item>
              </el-dropdown-menu></template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <Dialog v-model="runDialog" :title="runId ? '编辑开课' : '新建开课'" width="min(580px, 94vw)" scroll>
      <el-form label-position="top">
        <el-form-item label="学期" required>
          <el-select v-model="run.semesterId" placeholder="选择学期" filterable @change="fillDates">
            <el-option v-for="semester in semesters" :key="semester.id" :label="semester.name" :value="semester.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="开课名称" required><el-input v-model.trim="run.name" maxlength="120" placeholder="输入开课名称" /></el-form-item>
        <el-form-item label="开课负责人">
          <el-select v-model="run.ownerId" placeholder="默认课程负责人" clearable>
            <el-option v-for="(name,id) in staff" :key="id" :label="name" :value="Number(id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始日期"><el-date-picker v-model="run.startsAt" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="结束日期"><el-date-picker v-model="run.endsAt" value-format="YYYY-MM-DD" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="runDialog=false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRun">保存开课</el-button></template>
    </Dialog>
    <Dialog v-model="classDialog" :title="classId ? '编辑教学班' : '新建教学班'" width="min(550px, 94vw)" scroll>
      <el-form label-position="top">
        <el-form-item label="教学班名称" required><el-input v-model.trim="klass.name" maxlength="120" placeholder="输入教学班名称" /></el-form-item>
        <el-form-item label="授课教师">
          <el-select v-model="klass.teacherId" placeholder="默认开课负责人" clearable>
            <el-option v-for="(name,id) in staff" :key="id" :label="name" :value="Number(id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="教学班助教">
          <el-select v-model="klass.assistantId" placeholder="选择课程团队成员" clearable>
            <el-option v-for="(name,id) in staff" :key="id" :label="name" :value="Number(id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="容量"><el-input-number v-model="klass.capacity" :min="1" :max="10000" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="classDialog=false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitClass">保存教学班</el-button></template>
    </Dialog>
    <TeachingRoster ref="roster" @changed="refreshClasses" />
    <TeachingInvitations ref="invites" @changed="refreshClasses" />
  </section>
</template>
<script setup lang="ts">
import { changeOffering, changeTeachingClass, listOfferings, listRunSemesters, listRunStaff, listTeachingClasses,
  saveOffering, saveTeachingClass, teachingDate, type Offering, type OfferingForm, type Semester,
  type TeachingClass, type TeachingClassForm } from '@/api/edu/runs'
import { useUserStore } from '@/store/modules/user'
import TeachingRoster from './TeachingRoster.vue'
import TeachingInvitations from './TeachingInvitations.vue'

const props = defineProps<{ courseId: number; semesterId?: number }>()
const message = useMessage()
const runs = ref<Offering[]>([])
const classes = ref<TeachingClass[]>([])
const staff = ref<Record<string, string>>({})
const semesters = ref<Semester[]>([])
const selected = ref<Offering>()
const roster = ref<InstanceType<typeof TeachingRoster>>()
const invites = ref<InstanceType<typeof TeachingInvitations>>()
const run = reactive<OfferingForm>({ name: '', startsAt: '', endsAt: '' })
const klass = reactive<TeachingClassForm>({ name: '', capacity: 60 })
const loading = ref(false)
const classLoading = ref(false)
const saving = ref(false)
const failed = ref(false)
const runDialog = ref(false)
const classDialog = ref(false)
const runId = ref<number>()
const classId = ref<number>()
const offeringStatus = ['进行中', '草稿', '已结束', '已归档']
const classStatus = ['可用', '停用', '已归档']
const has = (permission: string) => {
  const perms = useUserStore().getPermissions
  return perms.has(permission) || perms.has('*:*:*')
}
let classRequest = 0
onMounted(load)

async function load() {
  loading.value = true
  failed.value = false
  try {
    runs.value = await listOfferings(props.courseId, props.semesterId)
    if (selected.value) selected.value = runs.value.find(row => row.id === selected.value?.id)
  } catch { failed.value = true }
  finally { loading.value = false }
}
async function showClasses(row: Offering) {
  if (!row.canViewClasses) return
  if (selected.value?.id !== row.id) classes.value = []
  selected.value = row
  await refreshClasses()
}
async function refreshClasses() {
  if (!selected.value) return
  const request = ++classRequest
  classLoading.value = true
  try {
    const result = await listTeachingClasses(selected.value.id)
    if (request === classRequest) classes.value = result
  } finally {
    if (request === classRequest) classLoading.value = false
  }
}
async function openRun(row?: Offering) {
  runId.value = row?.id
  Object.assign(run, { name: row?.name || '', semesterId: row?.semesterId ?? props.semesterId,
    startsAt: row ? teachingDate(row.startsAt) : '', endsAt: row ? teachingDate(row.endsAt) : '', ownerId: row?.ownerId })
  ;[semesters.value, staff.value] = await Promise.all([listRunSemesters(props.courseId), listRunStaff(props.courseId)])
  if (props.semesterId) semesters.value = semesters.value.filter(item => item.id === props.semesterId)
  if (!row && run.semesterId) fillDates(run.semesterId)
  runDialog.value = true
}
function fillDates(id: number) {
  const semester = semesters.value.find(item => item.id === id)
  if (semester) { run.startsAt = teachingDate(semester.startsAt); run.endsAt = teachingDate(semester.endsAt) }
}
async function submitRun() {
  if (!run.name || !run.semesterId || !run.startsAt || !run.endsAt) { message.warning('请填写开课及学期信息'); return }
  saving.value = true
  try {
    await saveOffering(props.courseId, { ...run }, runId.value)
    runDialog.value = false
    await load()
  } finally { saving.value = false }
}
async function moveRun(row: Offering) {
  const status = row.status === 1 ? 0 : row.status === 0 ? 2 : 3
  try { await message.confirm(`确认将开课状态变更为「${offeringStatus[status]}」？`) } catch { return }
  await changeOffering(row.id, status)
  await load()
  await refreshClasses()
}
async function openClass(row?: TeachingClass) {
  if (!selected.value) return
  classId.value = row?.id
  Object.assign(klass, { name: row?.name || '', capacity: row?.capacity || 60,
    teacherId: row?.teacherId, assistantId: row?.assistantId })
  staff.value = await listRunStaff(props.courseId, selected.value.id)
  classDialog.value = true
}
async function submitClass() {
  if (!selected.value || !klass.name || !klass.capacity) { message.warning('请填写教学班信息'); return }
  saving.value = true
  try {
    await saveTeachingClass(selected.value.id, { ...klass }, classId.value)
    classDialog.value = false
    await refreshClasses()
  } finally { saving.value = false }
}
async function moveClass(row: TeachingClass, status: number) {
  try { await message.confirm(`确认将教学班状态变更为「${classStatus[status]}」？`) } catch { return }
  await changeTeachingClass(row.id, status)
  await refreshClasses()
}
</script>
<style scoped>
.run-bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin: 10px 0; }
.run-bar h3 { margin: 0; font-size: 17px; }
</style>
