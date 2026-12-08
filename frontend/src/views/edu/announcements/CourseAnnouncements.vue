<template>
  <section class="course-announcements">
    <header>
      <h3>课程公告</h3>
      <el-button v-if="editable" type="primary" @click="edit()">新建公告</el-button>
    </header>
    <el-alert v-if="failed" title="公告暂时无法加载" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <el-table v-loading="loading" :data="announcements" empty-text="暂无公告" row-key="id">
      <el-table-column label="标题" min-width="180"><template #default="{ row }">
        <el-button link type="primary" @click="inspect(row)">{{ row.title }}</el-button>
        <el-tag v-if="row.pinned" size="small">置顶</el-tag>
      </template></el-table-column>
      <el-table-column label="最近发布版本" width="119"><template #default="{ row }">
        {{ row.releaseNumber ? '第 ' + row.releaseNumber + ' 版' : '草稿' }}
      </template></el-table-column>
      <el-table-column label="更新时间" min-width="154"><template #default="{ row }">{{ showDate(row.updateTime) }}</template></el-table-column>
      <el-table-column label="操作" min-width="238"><template #default="{ row }">
        <el-button v-if="editable" link type="primary" @click="edit(row)">编辑</el-button>
        <el-button v-if="canPublish" link type="primary" @click="openAudience(row, false)">发布</el-button>
        <el-button v-if="canPublish && row.releaseNumber" link @click="openAudience(row, true)">撤回</el-button>
        <el-button v-if="canStats && row.releaseNumber" link type="primary" @click="openStats(row)">阅读情况</el-button>
      </template></el-table-column>
    </el-table>
    <Pagination v-if="total > page.pageSize" :total="total" v-model:page="page.pageNo" v-model:limit="page.pageSize" @pagination="load" />
  </section>

  <Dialog v-model="draftDialog" :title="editing ? '编辑公告' : '新建公告'" width="min(620px,94vw)">
    <el-form label-position="top" @submit.prevent="save">
      <el-form-item label="公告标题" required>
        <el-input v-model.trim="draft.title" maxlength="140" placeholder="输入公告标题" />
      </el-form-item>
      <el-form-item label="正文" required>
        <el-input v-model.trim="draft.body" type="textarea" :rows="6" maxlength="8000" placeholder="输入公告正文" show-word-limit />
      </el-form-item>
      <el-checkbox v-model="draft.pinned">置顶显示</el-checkbox>
      <p v-if="editing" class="notice-muted">修改已发布公告后，重新发布到指定教学班才会更新学生端。</p>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="busy" :disabled="!draft.title || !draft.body" @click="save">保存草稿</el-button>
    </template>
  </Dialog>
  <Dialog v-model="detailDialog" :title="selected?.title || '公告详情'" width="min(620px,94vw)" scroll>
    <p v-if="selected" class="notice-text">{{ selected.body }}</p>
  </Dialog>
  <Dialog v-model="audienceDialog" :title="withdrawing ? '撤回公告' : '发布公告'" width="min(520px,94vw)">
    <el-form label-position="top">
      <el-form-item label="目标教学班" required>
        <el-select v-model="chosen" multiple filterable placeholder="选择教学班">
          <el-option v-for="row in classes" :key="row.id" :value="row.id" :label="`${row.name} · ${row.offering}`" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!withdrawing" label="发布时间">
        <el-date-picker v-model="publishAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="立即发布" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :disabled="!chosen.length" :loading="busy" @click="submitAudience">
        {{ withdrawing ? '确认撤回' : '确认发布' }}
      </el-button>
    </template>
  </Dialog>
  <Dialog v-model="statsDialog" title="公告阅读情况" width="min(540px,94vw)">
    <el-select v-model="statsClass" filterable placeholder="选择教学班" @change="loadStats">
      <el-option v-for="row in classes" :key="row.id" :value="row.id" :label="`${row.name} · ${row.offering}`" />
    </el-select>
    <div v-loading="statsLoading" class="notice-stat">
      <el-descriptions v-if="stats" :column="1" border>
        <el-descriptions-item label="发布版本">{{ stats.version }}</el-descriptions-item>
        <el-descriptions-item label="发布时间">{{ showDate(stats.publishAt) }}</el-descriptions-item>
        <el-descriptions-item label="已读 / 当前在班">{{ stats.readers }} / {{ stats.audience }} 人</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else-if="statsClass && !statsLoading" :image-size="65" description="该班暂无有效公告版本" />
    </div>
  </Dialog>
</template>

<script setup lang="ts">
import {
  announcementClasses, announcementStats, listAnnouncements, publishAnnouncement, saveAnnouncement, withdrawAnnouncement,
  type Announcement, type AnnouncementDraft, type AnnouncementReceipt
} from '@/api/edu/announcements'
import type { ChapterClassOption } from '@/api/edu/chapters'
import { formatDate } from '@/utils/formatTime'

const props = defineProps<{ courseId: number; editable: boolean; canPublish: boolean; canStats: boolean }>()
const message = useMessage()
const announcements = ref<Announcement[]>([])
const page = reactive({ pageNo: 1, pageSize: 15 })
const total = ref(0)
const loading = ref(false)
const failed = ref(false)
const busy = ref(false)
const draft = reactive<AnnouncementDraft>({ title: '', body: '', pinned: false })
const editing = ref<number>()
const draftDialog = ref(false)
const detailDialog = ref(false)
const audienceDialog = ref(false)
const statsDialog = ref(false)
const selected = ref<Announcement>()
const classes = ref<ChapterClassOption[]>([])
const chosen = ref<number[]>([])
const publishAt = ref<string>()
const withdrawing = ref(false)
const stats = ref<AnnouncementReceipt | null>(null)
const statsClass = ref<number>()
const statsLoading = ref(false)
const showDate = (value: number | string) => formatDate(new Date(value))
let statsRequest = 0

async function load() {
  loading.value = true
  failed.value = false
  try {
    const result = await listAnnouncements(props.courseId, page)
    announcements.value = result.list
    total.value = result.total
  } catch { failed.value = true }
  finally { loading.value = false }
}
function edit(row?: Announcement) {
  editing.value = row?.id
  Object.assign(draft, { title: row?.title || '', body: row?.body || '', pinned: row?.pinned || false })
  draftDialog.value = true
}
function inspect(row: Announcement) {
  selected.value = row
  detailDialog.value = true
}
async function save() {
  if (!draft.title || !draft.body || busy.value) return
  busy.value = true
  try {
    await saveAnnouncement(props.courseId, editing.value, draft)
    draftDialog.value = false
    message.success('草稿已保存')
    await load()
  } finally { busy.value = false }
}
async function openAudience(row: Announcement, withdraw: boolean) {
  classes.value = await announcementClasses(props.courseId, false)
  selected.value = row
  chosen.value = []
  publishAt.value = undefined
  withdrawing.value = withdraw
  audienceDialog.value = true
}
async function submitAudience() {
  if (!chosen.value.length || !selected.value || busy.value) return
  busy.value = true
  try {
    const id = selected.value.id
    if (withdrawing.value) await withdrawAnnouncement(props.courseId, id, chosen.value)
    else await publishAnnouncement(props.courseId, id, chosen.value, publishAt.value)
    message.success(withdrawing.value ? '公告已撤回' : publishAt.value ? '已保存定时发布' : '公告已发布')
    audienceDialog.value = false
    await load()
  } finally { busy.value = false }
}
async function openStats(row: Announcement) {
  statsRequest++
  classes.value = await announcementClasses(props.courseId, true)
  stats.value = null
  statsClass.value = undefined
  selected.value = row
  statsDialog.value = true
}
async function loadStats() {
  if (!selected.value || !statsClass.value) return
  const request = ++statsRequest
  stats.value = null
  statsLoading.value = true
  try {
    const value = await announcementStats(props.courseId, selected.value.id, statsClass.value)
    if (statsRequest === request) stats.value = value
  } finally { if (statsRequest === request) statsLoading.value = false }
}
onMounted(load)
</script>

<style scoped>
.course-announcements header { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 12px; }
.course-announcements h3 { margin: 0; font-size: 16px; }
.notice-muted { color: var(--el-text-color-secondary); }
.notice-text { white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.65; }
.notice-stat { min-height: 40px; margin-top: 12px; }
</style>
