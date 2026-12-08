<template>
  <main class="edu-page">
    <header class="standard-heading">
      <h1 class="edu-page-heading">学校标准课程</h1>
      <el-button v-if="editable" type="primary" @click="open()">新增标准课程</el-button>
    </header>
    <section class="edu-surface">
      <el-form class="standard-filter" inline @submit.prevent="search">
        <el-form-item label="课程">
          <el-input v-model.trim="filter.keyword" maxlength="120" placeholder="按名称或编号查询" clearable />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" class="!w-125px" placeholder="全部状态" clearable>
            <el-option label="启用" :value="0" /><el-option label="停用" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button native-type="submit">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="failed" title="标准课程加载失败" type="error" :closable="false">
        <el-button link type="primary" @click="load">重试</el-button>
      </el-alert>
      <el-table v-loading="loading" :data="rows" row-key="id" empty-text="暂无符合条件的标准课程">
        <el-table-column prop="code" label="课程编号" min-width="165" show-overflow-tooltip />
        <el-table-column prop="name" label="课程名称" min-width="170" />
        <el-table-column prop="category" label="课程类别" width="132" />
        <el-table-column prop="credits" label="学分" width="76" />
        <el-table-column prop="referenceHours" label="参考总课时" width="116" />
        <el-table-column label="状态" width="88">
          <template #default="{ row }"><el-tag :type="row.status ? 'info' : 'success'">{{ row.status ? '已停用' : '已启用' }}</el-tag></template>
        </el-table-column>
        <el-table-column v-if="editable" label="操作" width="122">
          <template #default="{ row }">
            <el-button link type="primary" @click="open(row)">编辑</el-button>
            <el-button link :type="row.status ? 'primary' : 'danger'" @click="changeState(row)">{{ row.status ? '启用' : '停用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <Pagination v-if="total > filter.pageSize" v-model:page="filter.pageNo" v-model:limit="filter.pageSize"
        :total="total" @pagination="load" />
    </section>
  </main>
  <Dialog v-model="editing" :title="currentId ? '编辑标准课程' : '新增标准课程'" width="min(560px,94vw)">
    <el-form label-position="top" @submit.prevent="save">
      <el-form-item label="课程名称" required>
        <el-input v-model.trim="draft.name" maxlength="120" placeholder="填写标准课程名称" />
      </el-form-item>
      <el-form-item label="课程类别">
        <el-input v-model.trim="draft.category" maxlength="60" />
      </el-form-item>
      <div class="course-numbers">
        <el-form-item label="学分"><el-input-number v-model="draft.credits" :min="0" :max="999.9" :precision="1" /></el-form-item>
        <el-form-item label="参考总课时"><el-input-number v-model="draft.referenceHours" :min="0" :max="9999" :precision="0" /></el-form-item>
      </div>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!draft.name" @click="save">保存</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import { changeStandardCourseStatus, getStandardCourses, saveStandardCourse,
  type StandardCourse, type StandardCourseFilter, type StandardCourseForm } from '@/api/edu/standardCourses'
import { useUserStore } from '@/store/modules/user'
import '@/styles/edu.css'

defineOptions({ name: 'EduStandardCourse' })
const user = useUserStore()
const editable = computed(() => user.getPermissions.has('edu:standard-course:edit') || user.getPermissions.has('*:*:*'))
const message = useMessage()
const filter = reactive<StandardCourseFilter & { pageNo: number; pageSize: number }>({ pageNo: 1, pageSize: 20 })
const draft = reactive<StandardCourseForm>({ name: '' })
const rows = ref<StandardCourse[]>([])
const total = ref(0)
const currentId = ref<number>()
const editing = ref(false)
const loading = ref(false)
const saving = ref(false)
const failed = ref(false)
let request = 0

async function load() {
  const current = ++request
  loading.value = true
  failed.value = false
  try {
    const result = await getStandardCourses({ ...filter })
    if (current === request) { rows.value = result.list; total.value = result.total }
  } catch { if (current === request) failed.value = true }
  finally { if (current === request) loading.value = false }
}
function search() { filter.pageNo = 1; void load() }
function open(row?: StandardCourse) {
  currentId.value = row?.id
  Object.assign(draft, { name: row?.name || '', category: row?.category, credits: row?.credits, referenceHours: row?.referenceHours })
  editing.value = true
}
async function save() {
  if (!draft.name || saving.value) return
  saving.value = true
  try {
    await saveStandardCourse(draft, currentId.value)
    editing.value = false
    message.success('标准课程已保存')
    await load()
  } finally { saving.value = false }
}
async function changeState(row: StandardCourse) {
  try { await message.confirm(`确认${row.status ? '启用' : '停用'}「${row.name}」？`) } catch { return }
  await changeStandardCourseStatus(row.id, row.status ? 0 : 1)
  await load()
}
onMounted(load)
</script>
<style scoped>
.standard-heading, .course-numbers { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px; }
.standard-heading { margin-bottom: 18px; }
.standard-filter { display: flex; flex-wrap: wrap; }
</style>
