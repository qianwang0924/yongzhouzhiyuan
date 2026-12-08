<template>
  <section v-loading="loading" class="assigned-offerings">
    <h2>我的授课课程</h2>
    <el-alert v-if="failed" title="开课列表加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <div class="offering-cards">
      <article v-for="item in offerings" :key="item.id" class="edu-surface offering-card">
        <img v-if="item.coverUrl" :src="item.coverUrl" alt="" />
        <div>
          <h3>{{ item.courseName }}</h3>
          <p>{{ item.name }}</p>
          <p>{{ teachingDate(item.startsAt) }} 至 {{ teachingDate(item.endsAt) }}</p>
          <el-tag size="small">{{ statuses[item.status] }}</el-tag>
        </div>
        <el-button link type="primary" @click="details?.open(item.courseId, semesterId)">课程详情</el-button>
      </article>
    </div>
    <el-empty v-if="!loading && !failed && !offerings.length" description="此学期暂无分配给你的开课" />
    <Pagination v-if="total > page.pageSize" :total="total" v-model:page="page.pageNo" v-model:limit="page.pageSize"
      layout="prev, pager, next" @pagination="load" />
    <CourseDetails ref="details" />
  </section>
</template>
<script setup lang="ts">
import { listAssignedOfferings, teachingDate, type AssignedOffering } from '@/api/edu/runs'
import CourseDetails from '../courses/CourseDetails.vue'

const props = defineProps<{ semesterId: number }>()
const details = ref<InstanceType<typeof CourseDetails>>()
const page = reactive({ pageNo: 1, pageSize: 12 })
const offerings = ref<AssignedOffering[]>([])
const total = ref(0)
const loading = ref(false)
const failed = ref(false)
const statuses = ['进行中', '草稿', '已结束', '已归档']
async function load() {
  loading.value = true
  failed.value = false
  try {
    const result = await listAssignedOfferings({ ...page, semesterId: props.semesterId })
    offerings.value = result.list
    total.value = result.total
  } catch { failed.value = true }
  finally { loading.value = false }
}
onMounted(load)
</script>
<style scoped>
.assigned-offerings { min-height: 230px; }
.assigned-offerings h2 { font-size: 20px; }
.offering-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(260px,100%), 1fr)); gap: 12px; }
.offering-card img { width: 100%; max-height: 130px; object-fit: cover; border-radius: 8px; }
.offering-card h3 { margin: 10px 0 4px; overflow-wrap: anywhere; font-size: 18px; }
.offering-card p { margin: 7px 0; color: var(--edu-text-muted); }
.offering-card .el-button { margin-top: 10px; }
</style>
