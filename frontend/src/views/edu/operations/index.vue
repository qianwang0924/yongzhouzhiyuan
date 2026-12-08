<template>
  <main class="edu-page operations">
    <header>
      <h1 class="edu-page-heading">教学运行统计</h1>
      <p class="edu-page-intro">统计已发布开课。专业按课程归属划分，在册人数按学生去重。</p>
    </header>
    <el-form class="edu-surface report-filters" label-position="top" @submit.prevent="load">
      <el-form-item label="学期">
        <el-select v-model="filter.semesterId" clearable filterable placeholder="全部学期">
          <el-option v-for="[id, name] in semesters" :key="id" :value="id" :label="name" />
        </el-select>
      </el-form-item>
      <el-form-item label="学院">
        <el-select v-model="filter.collegeId" clearable filterable placeholder="全部学院" @change="filter.majorId = undefined">
          <el-option v-for="[id, name] in colleges" :key="id" :value="id" :label="name" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业">
        <el-select v-model="filter.majorId" clearable filterable placeholder="全部专业">
          <el-option v-for="[id, name] in majors" :key="id" :value="id" :label="name" />
        </el-select>
      </el-form-item>
      <div class="filter-actions">
        <el-button native-type="submit" type="primary" :loading="loading">查询</el-button>
        <el-button :disabled="loading" @click="reset">重置</el-button>
      </div>
    </el-form>
    <el-alert v-if="failed" title="暂时无法加载教学运行统计" type="error" show-icon :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <div v-loading="loading" class="report-results">
      <template v-if="report">
        <dl class="edu-measures">
          <div v-for="metric in metrics" :key="metric.key" class="edu-measure">
            <dt>{{ metric.label }}</dt>
            <dd><strong>{{ format(report.totals[metric.key]) }}</strong></dd>
          </div>
        </dl>
        <section class="edu-surface">
          <h2>学院、专业与学期开课</h2>
          <el-table :data="report.groups" empty-text="该范围内暂无已发布开课">
            <el-table-column prop="semesterName" label="学期" min-width="130" />
            <el-table-column prop="collegeName" label="学院" min-width="125" />
            <el-table-column label="专业" min-width="125">
              <template #default="{row}">{{ row.majorName || '未指定' }}</template>
            </el-table-column>
            <el-table-column v-for="metric in metrics" :key="metric.key" :prop="metric.key"
              :label="metric.label" width="94" align="right" />
          </el-table>
        </section>
        <div class="report-detail">
          <section class="edu-surface">
            <h2>教师授课</h2>
            <p class="edu-page-intro">按主讲教学班数量排列，最多显示 20 位。</p>
            <el-table :data="report.teachers" empty-text="该范围内暂无授课记录">
              <el-table-column label="主讲教师" min-width="125">
                <template #default="{row}">{{ row.name || '历史账号' }}</template>
              </el-table-column>
              <el-table-column prop="offerings" label="开课" width="74" align="right" />
              <el-table-column prop="classes" label="教学班" width="80" align="right" />
            </el-table>
          </section>
          <section class="edu-surface">
            <h2>教学班人数分布</h2>
            <p class="edu-page-intro">按各班当前在册的学生人数分组。</p>
            <ul class="size-chart">
              <li v-for="(label, bucket) in buckets" :key="label">
                <span>{{ label }}</span>
                <meter :value="size(bucket)" :max="largestBucket" :aria-label="label" />
                <strong>{{ format(size(bucket)) }} 班</strong>
              </li>
            </ul>
          </section>
        </div>
      </template>
    </div>
  </main>
</template>

<script setup lang="ts">
import { getOperations, type OperationsFilter, type OperationsReport, type OperationsTotals } from '@/api/edu/operations'
import '@/styles/edu.css'

defineOptions({ name: 'EduOperations' })
const route = useRoute()
const initialSemester = Number(route.query.semesterId)
const filter = reactive<OperationsFilter>({ semesterId: initialSemester > 0 ? initialSemester : undefined })
const options = ref<OperationsReport['groups']>([])
const report = ref<OperationsReport>()
const loading = ref(false)
const failed = ref(false)
const metrics: { key: keyof OperationsTotals; label: string }[] = [
  { key: 'courses', label: '课程' }, { key: 'offerings', label: '开课' },
  { key: 'classes', label: '教学班' }, { key: 'teachers', label: '主讲教师' },
  { key: 'students', label: '在册学生' }, { key: 'enrollments', label: '在册人次' }
]
const semesters = computed(() => new Map(options.value.map(row => [row.semesterId, row.semesterName])))
const colleges = computed(() => new Map(options.value.map(row => [row.collegeId, row.collegeName])))
const majors = computed(() => new Map(options.value.flatMap(row =>
  row.majorId && row.majorName && (!filter.collegeId || row.collegeId === filter.collegeId)
    ? [[row.majorId, row.majorName] as const] : []
)))
const buckets = ['0 人', '1–30 人', '31–60 人', '61 人以上']
const largestBucket = computed(() => Math.max(1, ...(report.value?.sizes.map(row => row.classes) || [])))
const format = new Intl.NumberFormat('zh-CN').format
const size = (bucket: number) => report.value?.sizes.find(row => row.bucket === bucket)?.classes || 0
let loadedOptions = false

async function load() {
  if (loading.value) return
  loading.value = true
  failed.value = false
  try {
    if (!loadedOptions) {
      const baseline = await getOperations({})
      options.value = baseline.groups
      loadedOptions = true
      if (!filter.semesterId && !filter.collegeId && !filter.majorId) {
        report.value = baseline
        return
      }
    }
    report.value = await getOperations({ ...filter })
  } catch {
    report.value = undefined
    failed.value = true
  } finally {
    loading.value = false
  }
}

function reset() {
  Object.assign(filter, { semesterId: undefined, collegeId: undefined, majorId: undefined })
  void load()
}
onMounted(load)
</script>

<style scoped>
.operations, .report-results { display: grid; gap: var(--edu-space-lg); }
.report-filters { display: flex; flex-wrap: wrap; align-items: end; gap: 10px 16px; }
.report-filters :deep(.el-form-item) { width: min(100%, 190px); margin: 0; }
.filter-actions { display: flex; }
.edu-measures, .edu-measure dd { margin: 0; }
.report-detail { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 325px), 1fr)); gap: var(--edu-space-md); }
h2 { margin: 0 0 8px; color: var(--el-text-color-primary); font-size: 17px; font-weight: 650; }
.size-chart { display: grid; gap: 13px; margin: 16px 0 0; padding: 0; list-style: none; }
.size-chart li { display: grid; grid-template-columns: 86px minmax(80px, 1fr) 72px; align-items: center; gap: 8px; }
.size-chart strong { text-align: end; font-variant-numeric: tabular-nums; }
meter { width: 100%; height: 12px; }
meter::-webkit-meter-bar { border: 0; background: var(--el-fill-color-light); }
meter::-webkit-meter-optimum-value { background: var(--edu-accent); }
</style>
