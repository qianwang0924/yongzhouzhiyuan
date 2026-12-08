<template>
  <main class="edu-page">
    <section class="edu-banner">
      <div>
        <div v-if="brand.school" class="edu-school">{{ brand.school }}</div>
        <h1>管理首页</h1>
        <p v-if="data?.calendar">当前学期 · {{ data.calendar.name }}</p>
        <p v-else-if="data && 'calendar' in data">当前范围内暂无已启用的当前学期</p>
      </div>
    </section>
    <section v-if="data?.operations" class="edu-section edu-surface">
      <div class="operations-heading">
        <h2>{{ data.operations.semesterName ? `${data.operations.semesterName}教学运行` : '累计教学运行' }}</h2>
        <router-link v-if="router.hasRoute('EduOperations')"
          :to="{path:'/operations',query:{semesterId:data.operations.semesterId}}">查看运行统计</router-link>
      </div>
      <dl class="edu-measures">
        <div v-for="metric in operationMetrics" :key="metric.key" class="edu-measure">
          <dt>{{ metric.label }}</dt><dd><strong>{{ formatNumber(data.operations.totals[metric.key]) }}</strong></dd>
        </div>
      </dl>
    </section>
    <section v-if="data?.offerings?.recent.length" class="edu-section">
      <h2>最近开课</h2>
      <div class="edu-actions">
        <router-link v-for="run in data.offerings.recent" :key="run.id" :to="{path:'/courses/operations',query:{courseId:run.courseId}}">
          <Icon icon="ep:calendar" /><span>{{ run.name }}</span>
          <el-tag>{{ ['进行中', '草稿', '已结束', '已归档'][run.status] }}</el-tag>
        </router-link>
      </div>
    </section>
    <el-alert v-if="failed" title="无法加载教学概览" type="error" :closable="false" show-icon>
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <section v-if="loading || cards.length" v-loading="loading" class="edu-section">
      <h2>教学概览</h2>
      <div class="edu-cards">
        <component v-for="card in cards" :key="card.label" :is="card.to && router.hasRoute(card.route) ? 'RouterLink' : 'div'"
          :to="card.to" class="edu-card">
          <span class="edu-icon"><Icon :icon="card.icon" :size="20" /></span>
          <span>{{ card.label }}</span>
          <strong>{{ new Intl.NumberFormat('zh-CN').format(card.value) }}</strong>
        </component>
      </div>
    </section>
    <section v-if="actions.length" class="edu-section">
      <h2>快捷管理</h2>
      <div class="edu-actions">
        <router-link v-for="action in actions" :key="action.to" :to="action.to">
          <Icon :icon="action.icon" :size="20" />
          <span>{{ action.label }}</span>
          <Icon icon="ep:arrow-right" />
        </router-link>
      </div>
    </section>
    <el-empty v-if="data && !cards.length && !actions.length" description="当前账号暂无可用的教学管理数据" />
  </main>
</template>

<script setup lang="ts">
import { getManagementOverview, type ManagementOverview } from '@/api/edu/platform'
import { usePlatformBrandStore } from '@/store/modules/platformBrand'
import '@/styles/edu.css'

defineOptions({ name: 'Index' })
const brand = usePlatformBrandStore()
const router = useRouter()
const data = ref<ManagementOverview>()
const loading = ref(true)
const failed = ref(false)
const formatNumber = new Intl.NumberFormat('zh-CN').format
const operationMetrics = [
  { label: '已发布开课', key: 'offerings' },
  { label: '教学班', key: 'classes' },
  { label: '主讲教师', key: 'teachers' },
  { label: '在册学生', key: 'students' }
] as const
const visibility = [
  { label: '学年学期', route: 'EduCalendar', to: '/education/calendar', icon: 'ep:calendar' },
  { label: '教学组织', route: 'EduOrganization', to: '/education/org', icon: 'ep:office-building' },
  { label: '师生导入导出', route: 'EduBatches', to: '/education/batches', icon: 'ep:upload' },
  { label: '角色管理', route: 'SystemRole', to: '/system/role', icon: 'ep:user' },
  { label: '数据授权', route: 'EduScopes', to: '/education/scopes', icon: 'ep:lock' },
  { label: '课程监管', route: 'EduCourseAdmin', to: '/courses/manage', icon: 'ep:collection' },
  { label: '开课与教学班', route: 'EduRuns', to: '/courses/operations', icon: 'ep:calendar' },
  { label: '教学工作台', route: 'EduTeaching', to: '/teaching', icon: 'ep:reading' },
  { label: '学习工作台', route: 'EduLearning', to: '/learning', icon: 'ep:school' }
]
const actions = computed(() => visibility.filter(action => router.hasRoute(action.route)))
const cards = computed(() => {
  const overview = data.value
  return [
    { label: '学院', value: overview?.organizations?.COLLEGE, icon: 'ep:office-building', route: 'EduOrganization', to: '/education/org' },
    { label: '专业', value: overview?.organizations?.MAJOR, icon: 'ep:collection', route: 'EduOrganization', to: '/education/org' },
    { label: '行政班', value: overview?.organizations?.ADMIN_CLASS, icon: 'ep:school', route: 'EduOrganization', to: '/education/org' },
    { label: '教师档案', value: overview?.profiles?.TEACHER, icon: 'ep:user', route: 'EduProfiles', to: '/education/profiles' },
    { label: '学生档案', value: overview?.profiles?.STUDENT, icon: 'ep:postcard', route: 'EduProfiles', to: '/education/profiles' },
    { label: '课程', value: overview?.courses?.total, icon: 'ep:reading', route: 'EduCourseAdmin', to: '/courses/manage' },
    { label: '开课实例', value: overview?.offerings?.total, icon: 'ep:calendar', route: 'EduRuns', to: '/courses/operations' },
    { label: '教学班', value: overview?.classCount, icon: 'ep:school', route: 'EduRuns', to: '/courses/operations' }
  ].flatMap(card => card.value === undefined ? [] : [{ ...card, value: card.value }])
})

async function load() {
  loading.value = true
  failed.value = false
  try {
    data.value = await getManagementOverview()
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.edu-banner { padding: 12px 0 2px; }
.edu-school { color: var(--edu-accent); font-size: 14px; margin-bottom: 6px; }
.edu-banner h1 { font-size: clamp(25px, 4vw, 34px); margin: 0; font-weight: 650; }
.edu-banner p { margin: 8px 0 0; color: var(--edu-text-muted); }
.operations-heading { display: flex; align-items: baseline; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.operations-heading a { color: var(--edu-accent); }
.edu-measures, .edu-measure dd { margin: 0; }
.edu-section { margin: 22px 0 28px; }
.edu-section h2 { font-size: 19px; margin: 0 0 14px; color: var(--el-text-color-primary); }
.edu-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(155px, 1fr)); gap: 14px; }
.edu-card { min-height: 134px; display: flex; flex-direction: column; align-items: start; gap: 9px; padding: 17px;
  color: var(--el-text-color-secondary); text-decoration: none; background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-extra-light); border-radius: 13px; }
.edu-card strong { color: var(--el-text-color-primary); font-size: 27px; font-variant-numeric: tabular-nums; }
.edu-icon { display: grid; place-items: center; width: 35px; height: 35px; border-radius: 10px;
  background: var(--el-color-primary-light-9); color: var(--el-color-primary); }
.edu-actions { display: grid; grid-template-columns: repeat(auto-fit, minmax(178px, 1fr)); gap: 10px; }
.edu-actions a { display: grid; align-items: center; grid-template-columns: auto 1fr auto; gap: 9px; padding: 14px;
  border: 1px solid var(--el-border-color-extra-light); border-radius: 11px; background: var(--el-bg-color);
  color: var(--el-text-color-primary); text-decoration: none; }
.edu-actions a:hover, a.edu-card:hover { border-color: var(--el-color-primary); color: var(--el-color-primary); }
@media (width <= 520px) { .edu-cards { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
