<template>
  <section class="course-catalog">
    <div class="catalog-heading">
      <div><h1>{{ portal ? '我的课程' : '课程监管' }}</h1>
        <p>{{ portal ? '查看负责的课程和参与建设的课程。' : '管理当前授权范围内的课程基础信息与团队。' }}</p>
      </div>
      <el-button v-if="can('add')" type="primary" @click="editor?.open()">创建课程</el-button>
    </div>
    <el-tabs v-model="query.view" @tab-change="search">
      <el-tab-pane v-if="!portal" name="ALL" label="全部课程" />
      <el-tab-pane name="MINE" label="我的课程" />
      <el-tab-pane name="OWNER" label="我负责的课程" />
      <el-tab-pane name="TEAM" label="我参与的课程" />
      <el-tab-pane v-if="can('favorite')" name="FAVORITE" label="收藏" />
    </el-tabs>
    <el-form :inline="true" @submit.prevent="search">
      <el-form-item label="课程">
        <el-input v-model.trim="query.keyword" placeholder="搜索课程名称或编号" clearable maxlength="120" />
      </el-form-item>
      <el-form-item label="分类">
        <el-input v-model.trim="query.category" placeholder="输入分类名称" clearable maxlength="40" />
      </el-form-item>
      <el-form-item label="学院">
        <el-select v-model="query.collegeId" clearable filterable placeholder="全部学院" class="!w-154px" @change="changeCollege">
          <el-option v-for="(name,id) in filters.colleges" :key="id" :value="Number(id)" :label="name" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业">
        <el-select v-model="query.majorId" clearable filterable placeholder="全部专业" class="!w-154px">
          <el-option v-for="(name,id) in filters.majors" :key="id" :value="Number(id)" :label="name" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部状态" class="!w-124px">
          <el-option v-for="status in [0, 1, 2]" :key="status" :value="status" :label="statusName(status)" />
        </el-select>
      </el-form-item>
      <el-form-item><el-button type="primary" native-type="submit">查询</el-button></el-form-item>
      <el-form-item><el-button @click="reset">重置</el-button></el-form-item>
    </el-form>
    <el-alert v-if="failed" title="课程加载失败，请重新查询。" :closable="false" type="error" />
    <template v-else-if="portal">
      <div v-loading="loading" class="course-grid">
        <article v-for="course in courses" :key="course.id" class="course-card">
          <div class="course-cover">
            <img v-if="course.coverUrl" :src="course.coverUrl" alt="" loading="lazy" />
            <Icon v-else icon="ep:reading" :size="52" />
            <el-tag :type="course.status === 0 ? 'success' : 'info'">{{ statusName(course.status) }}</el-tag>
          </div>
          <div class="course-content">
            <div class="course-category">{{ course.category || course.collegeName }}</div>
            <h2>{{ course.name }}</h2>
            <p>{{ course.code }} · {{ course.ownerName }}</p>
            <CourseActions :course="course" @select="run(course, $event)" />
          </div>
        </article>
      </div>
      <el-empty v-if="!courses.length && !loading" description="当前筛选范围内暂无课程" />
    </template>
    <el-table v-else v-loading="loading" :data="courses" row-key="id" empty-text="当前筛选范围内暂无课程">
      <el-table-column prop="code" label="课程编号" min-width="128" />
      <el-table-column prop="name" label="课程名称" min-width="180" />
      <el-table-column prop="collegeName" label="所属学院" min-width="135" />
      <el-table-column prop="category" label="分类" min-width="105" />
      <el-table-column prop="ownerName" label="负责人" min-width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }"><el-tag :type="row.status === 0 ? 'success' : 'info'">{{ statusName(row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" min-width="230">
        <template #default="{ row }"><CourseActions :course="row" @select="run(row, $event)" /></template>
      </el-table-column>
    </el-table>
    <Pagination v-model:page="query.pageNo" v-model:limit="query.pageSize" :total="total" @pagination="load" />
    <CourseEditor ref="editor" @saved="load" />
    <CourseDetails ref="details" @saved="load" />
  </section>
</template>

<script setup lang="ts">
import { getCourses, getCourseFilters, saveCourseFavorite, updateCourseState, type Course, type CourseAction, type CourseFilter } from '@/api/edu/courses'
import { useUserStore } from '@/store/modules/user'
import CourseActions from './CourseActions.vue'
import CourseEditor from './CourseEditor.vue'
import CourseDetails from './CourseDetails.vue'

const props = defineProps<{ portal?: boolean }>()
const message = useMessage()
const query = reactive<CourseFilter>({ pageNo: 1, pageSize: 12, view: props.portal ? 'MINE' : 'ALL' })
const total = ref(0)
const courses = ref<Course[]>([])
const failed = ref(false)
const loading = ref(false)
const filters = ref({ colleges: {} as Record<string,string>, majors: {} as Record<string,string> })
const editor = ref<InstanceType<typeof CourseEditor>>()
const details = ref<InstanceType<typeof CourseDetails>>()
const statusName = (status: number) => ['可用', '停用', '已归档'][status] || '未知'
const can = (action: string) => {
  const permissions = useUserStore().getPermissions
  return permissions.has('*:*:*') || permissions.has(`edu:course:${action}`)
}
let request = 0
let filterRequest = 0
onMounted(() => { void load(); void loadFilters() })

async function loadFilters() {
  const current = ++filterRequest
  try {
    const result = await getCourseFilters(query.collegeId)
    if (filterRequest === current) filters.value = result
  } catch {
    if (filterRequest === current) filters.value = { colleges: {}, majors: {} }
  }
}
function changeCollege() { query.majorId = undefined; void loadFilters() }

async function load() {
  const id = ++request
  loading.value = true
  failed.value = false
  try {
    const result = await getCourses({ ...query })
    if (request === id) {
      courses.value = result.list
      total.value = result.total
    }
  } catch {
    if (request === id) {
      courses.value = []
      total.value = 0
      failed.value = true
    }
  } finally {
    if (request === id) loading.value = false
  }
}

function search() { query.pageNo = 1; void load() }
function reset() {
  query.keyword = undefined
  query.category = undefined
  query.collegeId = undefined
  changeCollege()
  query.status = undefined
  search()
}

async function run(course: Course, action: CourseAction | 'state') {
  if (action === 'query' || action === 'team') return details.value?.open(course.id)
  if (action === 'edit' || action === 'copy') return editor.value?.open(course, action === 'copy')
  if (action === 'favorite') {
    await saveCourseFavorite(course.id, !course.favorite)
    return load()
  }
  const next = action === 'archive' ? 2 : course.status === 0 ? 1 : 0
  try {
    await message.confirm(next === 2 ? '确认归档该课程？归档后保留课程与团队记录。' : '确认变更课程状态？')
  } catch { return }
  await updateCourseState(course.id, next)
  message.success('课程状态已更新')
  await load()
}
</script>

<style scoped>
.course-catalog { padding: clamp(16px, 2.5vw, 30px); min-height: 100%; background: var(--el-bg-color); }
.catalog-heading { display: flex; align-items: center; justify-content: space-between; gap: 14px; margin-bottom: 12px; }
.catalog-heading h1 { margin: 0; font-size: clamp(22px, 3.2vw, 30px); }
.catalog-heading p { margin: 8px 0 0; color: var(--el-text-color-secondary); }
.course-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 260px), 1fr)); gap: 18px; }
.course-card { overflow: hidden; border: 1px solid var(--el-border-color-light); border-radius: 15px; min-width: 0; }
.course-cover { position: relative; display: grid; place-items: center; aspect-ratio: 16 / 8; overflow: hidden; color: white;
  background: linear-gradient(120deg, color-mix(in srgb, var(--edu-primary, #2457b7) 80%, #10213d), #2b8298); }
.course-cover img { display: block; width: 100%; height: 100%; object-fit: cover; }
.course-cover .el-tag { position: absolute; top: 12px; right: 12px; }
.course-content { padding: 17px; }
.course-content h2 { font-size: 18px; margin: 5px 0; overflow-wrap: anywhere; }
.course-content p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.course-category { color: var(--el-color-primary); font-size: 13px; }
@media (width <= 600px) { .catalog-heading { align-items: start; } }
</style>
