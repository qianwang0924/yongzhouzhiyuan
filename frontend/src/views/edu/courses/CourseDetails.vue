<template>
  <Dialog v-model="visible" :title="course?.name || '课程详情'"
    :width="['resources', 'chapters'].includes(tab) ? 'min(1120px, 94vw)' : 'min(780px, 94vw)'"
    :max-height="tab === 'chapters' ? '70vh' : '400px'" scroll>
    <div v-loading="loading">
      <el-alert v-if="failed" title="课程详情加载失败" type="error" :closable="false" />
      <template v-if="course">
        <el-tabs v-if="canSeeRuns || canSeeResources || canSeeChapters || canSeeAnnouncements" v-model="tab">
          <el-tab-pane label="课程概览" name="details" />
          <el-tab-pane v-if="canSeeRuns" label="开课与教学班" name="runs" />
          <el-tab-pane v-if="canSeeResources" label="课程资源" name="resources" />
          <el-tab-pane v-if="canSeeChapters" label="课程章节" name="chapters" />
          <el-tab-pane v-if="canSeeAnnouncements" label="课程公告" name="announcements" />
        </el-tabs>
        <TeachingRunPanel v-if="canSeeRuns && tab === 'runs'" :course-id="course.id" :semester-id="semesterId" :key="course.id" />
        <ResourceLibrary v-else-if="tab === 'resources'" :course-id="course.id" :key="course.id" />
        <ChapterEditor v-else-if="tab === 'chapters'" :course-id="course.id" :key="course.id"
          :editable="course.status === 0 && course.actions.includes('edu:chapter:edit')"
          :can-publish="course.status === 0 && course.actions.includes('edu:chapter:publish')"
          :can-progress="course.actions.includes('edu:chapter:progress')" />
        <CourseAnnouncements v-else-if="tab === 'announcements'" :key="course.id" :course-id="course.id"
          :editable="course.status === 0 && course.actions.includes('edu:announcement:edit')"
          :can-publish="course.status === 0 && course.actions.includes('edu:announcement:publish')"
          :can-stats="course.actions.includes('edu:announcement:stats')" />
        <template v-else>
        <img v-if="course.coverUrl" :src="course.coverUrl" alt="课程封面" class="detail-cover" />
        <el-descriptions :column="2" border>
          <el-descriptions-item label="课程编号">{{ course.code }}</el-descriptions-item>
          <el-descriptions-item label="负责人">{{ course.ownerName }}</el-descriptions-item>
          <el-descriptions-item label="学院">{{ course.collegeName }}</el-descriptions-item>
          <el-descriptions-item label="专业">{{ course.majorName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="学分">{{ course.credits ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="学时">{{ course.hours ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="分类">{{ course.category || '—' }}</el-descriptions-item>
          <el-descriptions-item label="标签">{{ course.tags || '—' }}</el-descriptions-item>
          <el-descriptions-item label="简介" :span="2">{{ course.description || '暂无简介' }}</el-descriptions-item>
        </el-descriptions>
        <h3 class="my-16px">课程团队</h3>
        <div v-if="canManage" class="flex flex-wrap items-center gap-8px mb-12px">
          <el-select v-model="account" class="!w-210px" filterable remote clearable
            placeholder="输入用户名查找账号" :remote-method="searchAccounts">
            <el-option v-for="(name,id) in options" :key="id" :value="Number(id)" :label="name" />
          </el-select>
          <el-select v-model="identity" class="!w-132px" placeholder="选择业务身份">
            <el-option v-for="key in identities" :key="key" :value="key" :label="label[key]" />
          </el-select>
          <el-button type="primary" :disabled="!account" :loading="saving" @click="add">保存成员</el-button>
          <el-button :disabled="!account" :loading="saving" @click="makeOwner">转移负责人</el-button>
        </div>
        <el-table :data="team" row-key="userId" empty-text="暂无团队成员">
          <el-table-column prop="name" label="成员" />
          <el-table-column label="身份"><template #default="{ row }">{{ label[row.identity as CourseMember['identity']] }}</template></el-table-column>
          <el-table-column v-if="canManage" label="操作" width="162">
            <template #default="{ row }">
              <template v-if="row.identity !== 'OWNER'">
                <el-button link type="primary" @click="pick(row)">修改身份</el-button>
                <el-button link type="danger" :disabled="saving" @click="remove(row)">移除</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
        </template>
      </template>
    </div>
  </Dialog>
</template>

<script setup lang="ts">
import { getCourse, getCourseAccounts, getCourseTeam, removeCourseMember, saveCourseMember, transferCourse,
  type Course, type CourseIdentity, type CourseMember } from '@/api/edu/courses'
import TeachingRunPanel from '../runs/TeachingRunPanel.vue'
import ResourceLibrary from '../resources/ResourceLibrary.vue'
import ChapterEditor from '../chapters/ChapterEditor.vue'
import CourseAnnouncements from '../announcements/CourseAnnouncements.vue'
const emit = defineEmits<{ saved: [] }>()
const message = useMessage()
const visible = ref(false)
const loading = ref(false)
const failed = ref(false)
const saving = ref(false)
const course = ref<Course>()
const tab = ref('details')
const team = ref<CourseMember[]>([])
const options = ref<Record<string, string>>({})
const account = ref<number>()
const identity = ref<CourseIdentity>('CONTRIBUTOR')
const identities: CourseIdentity[] = ['CONTRIBUTOR', 'INSTRUCTOR', 'ASSISTANT']
const label: Record<CourseMember['identity'], string> = { OWNER: '负责人', CONTRIBUTOR: '建设成员', INSTRUCTOR: '协作教师', ASSISTANT: '助教' }
const canManage = computed(() => !!course.value?.actions.includes('edu:course:team'))
const canSeeRuns = computed(() => !!course.value?.actions.includes('edu:offering:list'))
const canSeeResources = computed(() => !!course.value?.actions.includes('edu:course:resources'))
const canSeeChapters = computed(() => !!course.value?.actions.includes('edu:chapter:query'))
const canSeeAnnouncements = computed(() => !!course.value?.actions.includes('edu:announcement:query'))
let detailRequest = 0
let accountRequest = 0
const semesterId = ref<number>()
async function open(id: number, term?: number) {
  semesterId.value = term
  tab.value = term ? 'runs' : 'details'
  course.value = undefined
  options.value = {}
  account.value = undefined
  accountRequest++
  visible.value = true
  await load(id)
}
async function load(id: number) {
  const request = ++detailRequest
  loading.value = true
  failed.value = false
  try {
    const [current, members] = await Promise.all([getCourse(id), getCourseTeam(id)])
    if (request === detailRequest) { course.value = current; team.value = members }
  } catch {
    if (request === detailRequest) failed.value = true
  } finally {
    if (request === detailRequest) loading.value = false
  }
}
async function searchAccounts(keyword: string) {
  if (!course.value || !keyword.trim()) return
  const request = ++accountRequest
  const selected = account.value
  const former = selected ? options.value[selected] : undefined
  const result = await getCourseAccounts(course.value.id, undefined, keyword.trim())
  if (request === accountRequest) {
    if (selected && former && !result[selected]) result[selected] = former
    options.value = result
  }
}
function pick(row: CourseMember) {
  if (row.identity === 'OWNER') return
  options.value[row.userId] = row.name
  account.value = row.userId
  identity.value = row.identity
}
async function mutate(action: (id: number) => Promise<boolean>) {
  if (!course.value || saving.value) return
  const id = course.value.id
  saving.value = true
  try {
    await action(id)
    await load(id)
    emit('saved')
    account.value = undefined
  } finally { saving.value = false }
}
function add() {
  const user = account.value
  if (user) return mutate(id => saveCourseMember(id, user, identity.value))
}
async function makeOwner() {
  const user = account.value
  if (!user) return
  try { await message.confirm('确认将课程负责人转移给所选账号？') } catch { return }
  await mutate(id => transferCourse(id, user))
}
async function remove(row: CourseMember) {
  try { await message.confirm(`确认移除${row.name}？`) } catch { return }
  await mutate(id => removeCourseMember(id, row.userId))
}
defineExpose({ open })
</script>

<style scoped>
.detail-cover { display: block; max-width: 260px; width: 100%; aspect-ratio: 16 / 8; object-fit: cover; border-radius: 10px; margin-bottom: 14px; }
</style>
