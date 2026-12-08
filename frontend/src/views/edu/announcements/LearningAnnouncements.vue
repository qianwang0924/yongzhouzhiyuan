<template>
  <Dialog v-model="visible" :title="course?.courseName ? course.courseName + ' · 公告' : '课程公告'"
    width="min(610px,94vw)" scroll max-height="66vh">
    <el-alert v-if="failed" title="无法加载公告" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <div v-loading="loading" class="notice-area">
      <template v-if="detail">
        <el-button link type="primary" @click="detail = undefined">返回公告列表</el-button>
        <h2>{{ detail.title }}</h2><time>{{ showDate(detail.publishAt) }}</time>
        <p class="notice-body">{{ detail.body }}</p>
      </template>
      <template v-else>
        <ul class="notice-list">
          <li v-for="item in rows" :key="item.id">
            <button type="button" @click="read(item.id)">
              <span><strong>{{ item.title }}</strong><time>{{ showDate(item.publishAt) }}</time></span>
              <el-tag v-if="item.pinned" size="small">置顶</el-tag>
              <el-tag v-if="!item.read" size="small" type="warning">未读</el-tag>
            </button>
          </li>
        </ul>
        <el-empty v-if="!rows.length && !loading && !failed" :image-size="80" description="暂无已发布公告" />
        <Pagination v-if="total > page.pageSize" :total="total" v-model:page="page.pageNo"
          v-model:limit="page.pageSize" layout="prev, pager, next" @pagination="load" />
      </template>
    </div>
  </Dialog>
</template>
<script setup lang="ts">
import { listStudentNotices, readNotice, type StudentNotice } from '@/api/edu/announcements'
import type { LearningCourse } from '@/api/edu/invitations'
import { formatDate } from '@/utils/formatTime'

const visible = ref(false)
const course = ref<LearningCourse>()
const loading = ref(false)
const failed = ref(false)
const detail = ref<StudentNotice>()
const rows = ref<StudentNotice[]>([])
const total = ref(0)
const page = reactive({ pageNo: 1, pageSize: 14 })
const showDate = (value: number | string) => formatDate(new Date(value), 'YYYY-MM-DD HH:mm')
let request = 0

function open(selected: LearningCourse) {
  course.value = selected
  page.pageNo = 1
  rows.value = []
  total.value = 0
  detail.value = undefined
  visible.value = true
  void load()
}
async function load() {
  if (!course.value) return
  const token = ++request
  loading.value = true
  failed.value = false
  try {
    const result = await listStudentNotices(course.value.classId, page)
    if (request === token) {
      rows.value = result.list
      total.value = result.total
    }
  } catch { if (request === token) failed.value = true }
  finally { if (request === token) loading.value = false }
}
async function read(id: number) {
  if (!course.value) return
  const token = ++request
  loading.value = true
  try {
    const notice = await readNotice(course.value.classId, id)
    if (request === token) {
      detail.value = notice
      const item = rows.value.find(row => row.id === id)
      if (item) item.read = true
    }
  } finally { if (request === token) loading.value = false }
}
defineExpose({ open })
</script>
<style scoped>
.notice-area { min-height: 145px; }
.notice-area h2 { font-size: 20px; margin: 12px 0 6px; overflow-wrap: anywhere; }
.notice-list { list-style: none; margin: 0; padding: 0; }
.notice-list button {
  width: 100%; display: flex; gap: 8px; align-items: center; text-align: start; cursor: pointer;
  padding: 12px 0; color: var(--el-text-color-primary); background: none;
  border: 0; border-bottom: 1px solid var(--el-border-color-light);
}
.notice-list button > span:first-child { display: grid; gap: 4px; flex: 1; min-width: 0; overflow-wrap: anywhere; }
.notice-list button:hover strong { color: var(--el-color-primary); }
time { color: var(--el-text-color-secondary); font-size: 12px; }
.notice-body { white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.7; }
</style>
