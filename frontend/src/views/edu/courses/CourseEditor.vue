<template>
  <Dialog v-model="visible" :title="copying ? '复制课程' : record ? '编辑课程' : '创建课程'" width="min(700px, 94vw)" scroll>
    <el-form v-loading="loading" label-position="top" @submit.prevent="save">
      <div class="course-fields">
        <el-form-item label="课程名称" required><el-input v-model.trim="form.name" maxlength="120" placeholder="输入课程名称" /></el-form-item>
        <template v-if="!copying">
          <el-form-item label="所属学院" required>
            <el-select v-model="form.collegeId" placeholder="选择所属学院" :disabled="!!record" filterable @change="changeCollege">
              <el-option v-for="(name,id) in options.colleges" :key="id" :label="name" :value="Number(id)" />
            </el-select>
          </el-form-item>
          <el-form-item label="适用专业">
            <el-select v-model="form.majorId" placeholder="选择专业" clearable filterable>
              <el-option v-for="(name,id) in options.majors" :key="id" :label="name" :value="Number(id)" />
            </el-select>
          </el-form-item>
          <el-form-item label="分类"><el-input v-model.trim="form.category" maxlength="40" /></el-form-item>
          <el-form-item label="标签"><el-input v-model.trim="form.tags" maxlength="150" placeholder="可用逗号分隔" /></el-form-item>
          <el-form-item label="学分"><el-input-number v-model="form.credits" :min="0" :max="999.9" :precision="1" /></el-form-item>
          <el-form-item label="学时"><el-input-number v-model="form.hours" :min="0" :max="9999" :precision="0" /></el-form-item>
        </template>
      </div>
      <el-form-item v-if="!record || copying" label="课程负责人">
        <el-select v-model="form.ownerId" placeholder="默认由当前账号负责" filterable clearable remote
          :disabled="!form.collegeId" :remote-method="searchAccounts">
          <el-option v-for="(name,id) in accounts" :key="id" :label="name" :value="Number(id)" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!copying" label="课程简介">
        <el-input v-model.trim="form.description" type="textarea" :rows="4" maxlength="4000" show-word-limit />
      </el-form-item>
      <el-form-item v-if="record && !copying" label="课程封面">
        <input ref="coverInput" type="file" accept="image/png,image/jpeg" aria-label="课程封面" />
        <span class="ml-8px text-13px color-[var(--el-text-color-secondary)]">PNG、JPEG，最多 5 MB</span>
      </el-form-item>
      <el-alert v-if="copying" title="复制课程基础信息和现有封面。新课程拥有独立编号、负责人和团队。" type="info" :closable="false" />
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="loading" @click="save">保存</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { copyCourse, getCourseAccounts, getCourseOptions, saveCourse, uploadCourseCover, type Course, type CourseForm } from '@/api/edu/courses'
const emit = defineEmits<{ saved: [] }>()
const message = useMessage()
const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const copying = ref(false)
const record = ref<Course>()
const coverInput = ref<HTMLInputElement>()
const form = reactive<CourseForm>({ name: '' })
const options = ref({ colleges: {} as Record<string, string>, majors: {} as Record<string, string> })
const accounts = ref<Record<string, string>>({})
let optionRequest = 0
let accountRequest = 0

async function open(course?: Course, copy = false) {
  record.value = course
  copying.value = copy
  Object.assign(form, {
    collegeId: course?.collegeId, majorId: course?.majorId,
    name: copy ? `${course?.name || ''}（副本）`.slice(0, 120) : course?.name || '', ownerId: undefined,
    description: course?.description, category: course?.category, credits: course?.credits, hours: course?.hours, tags: course?.tags
  })
  accounts.value = {}
  accountRequest++
  visible.value = true
  if (coverInput.value) coverInput.value.value = ''
  if (!copy) await loadOptions()
}
async function loadOptions() {
  const request = ++optionRequest
  loading.value = true
  try {
    const result = await getCourseOptions(record.value?.id, form.collegeId)
    if (request === optionRequest) options.value = result
  } finally {
    if (request === optionRequest) loading.value = false
  }
}
function changeCollege() {
  form.majorId = undefined
  form.ownerId = undefined
  accounts.value = {}
  accountRequest++
  void loadOptions()
}
async function searchAccounts(keyword: string) {
  if (!form.collegeId || !keyword.trim()) return
  const request = ++accountRequest
  const result = await getCourseAccounts(undefined, form.collegeId, keyword.trim())
  if (request === accountRequest) accounts.value = result
}
async function save() {
  if (saving.value || !visible.value) return
  if (!form.name || !form.collegeId) {
    message.warning('请填写课程名称和所属学院')
    return
  }
  const file = copying.value ? undefined : coverInput.value?.files?.[0]
  if (file && file.size > 5 * 1024 * 1024) { message.warning('封面文件不能超过 5 MB'); return }
  saving.value = true
  try {
    if (copying.value && record.value) {
      await copyCourse(record.value.id, { name: form.name, ownerId: form.ownerId })
    } else {
      await saveCourse({ ...form }, record.value?.id)
      if (file && record.value) {
        try { await uploadCourseCover(record.value.id, file) }
        catch { emit('saved'); return }
      }
    }
    visible.value = false
    message.success('课程已保存')
    emit('saved')
  } finally {
    saving.value = false
  }
}
defineExpose({ open })
</script>

<style scoped>
.course-fields { display: grid; grid-template-columns: 1fr 1fr; gap: 0 15px; }
@media (width <= 560px) { .course-fields { grid-template-columns: 1fr; } }
</style>
