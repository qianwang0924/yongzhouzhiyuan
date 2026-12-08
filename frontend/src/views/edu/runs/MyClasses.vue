<template>
  <ContentWrap>
    <header class="flex items-center flex-wrap justify-between gap-12px mb-16px">
      <h1 class="m-0 text-24px">我的教学班</h1>
    </header>
    <el-alert v-if="failed" title="教学班加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <el-table v-loading="loading" :data="rows" row-key="id" empty-text="当前学期范围内暂无教学班">
      <el-table-column prop="name" label="教学班" min-width="130" />
      <el-table-column prop="courseName" label="课程" min-width="150" />
      <el-table-column prop="offeringName" label="开课" min-width="120" />
      <el-table-column prop="semesterName" label="学期" min-width="120" />
      <el-table-column label="人数 / 容量" width="112">
        <template #default="{row}">{{ row.studentCount }} / {{ row.capacity }}</template>
      </el-table-column>
      <el-table-column label="教学班状态" width="100">
        <template #default="{row}">{{ status[row.status as number] }}</template>
      </el-table-column>
      <el-table-column label="操作" min-width="100">
        <template #default="{row}">
          <el-button v-if="row.rosterVisible" link type="primary" @click="roster?.open(row)">学生名单</el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination v-model:page="query.pageNo" v-model:limit="query.pageSize" :total="total" @pagination="load" />
    <TeachingRoster ref="roster" @changed="load" />
  </ContentWrap>
</template>
<script setup lang="ts">
import { listMyTeachingClasses, type MyTeachingClass } from '@/api/edu/runs'
import TeachingRoster from './TeachingRoster.vue'

const props = defineProps<{ semesterId: number }>()
const rows = ref<MyTeachingClass[]>([])
const query = reactive<PageParam>({ pageNo: 1, pageSize: 10 })
const status = ['可用', '停用', '已归档']
const total = ref(0)
const failed = ref(false)
const loading = ref(false)
const roster = ref<InstanceType<typeof TeachingRoster>>()
let request = 0

async function load() {
  const current = ++request
  loading.value = true
  failed.value = false
  try {
    const result = await listMyTeachingClasses({ ...query, semesterId: props.semesterId })
    if (current === request) { rows.value = result.list; total.value = result.total }
  } catch {
    if (current === request) { rows.value = []; total.value = 0; failed.value = true }
  } finally {
    if (current === request) loading.value = false
  }
}
onMounted(load)
</script>
