<template>
  <div class="edu-portal">
    <WorkspaceHeader kind="teaching" />
    <main class="edu-page portal-main">
      <header class="teaching-heading">
        <h1 class="edu-page-heading">教学工作台</h1>
        <SemesterSelect v-if="canSeeClasses && (tab === 'assigned' || tab === 'classes')" v-model="semesterId" :options="semesters" />
      </header>
      <el-alert v-if="termsFailed" title="学期加载失败" show-icon type="error" :closable="false">
        <el-button link type="primary" @click="loadTerms">重试</el-button>
      </el-alert>
      <el-tabs v-if="canSeeClasses || canSeeResources" v-model="tab" class="workspace-tabs">
        <el-tab-pane v-if="canSeeClasses" label="我的授课" name="assigned" />
        <el-tab-pane v-if="canSeeClasses" label="我的教学班" name="classes" />
        <el-tab-pane label="个人课程库" name="courses" />
        <el-tab-pane v-if="canSeeResources" label="个人资源库" name="resources" />
      </el-tabs>
      <CourseCatalog v-if="tab === 'courses'" portal />
      <ResourceLibrary v-else-if="tab === 'resources'" />
      <AssignedOfferings v-else-if="tab === 'assigned' && semesterId" :key="semesterId" :semester-id="semesterId" />
      <MyClasses v-else-if="tab === 'classes' && semesterId" :key="semesterId" :semester-id="semesterId" />
      <el-empty v-else-if="!termsLoading && !termsFailed" description="暂无课程对应的学期" />
    </main>
    <Footer />
  </div>
</template>
<script setup lang="ts">
import WorkspaceHeader from '../workspace/WorkspaceHeader.vue'
import { Footer } from '@/layout/components/Footer'
import CourseCatalog from '../courses/CourseCatalog.vue'
import MyClasses from '../runs/MyClasses.vue'
import ResourceLibrary from '../resources/ResourceLibrary.vue'
import SemesterSelect from '../workspace/SemesterSelect.vue'
import AssignedOfferings from '../runs/AssignedOfferings.vue'
import { listMyTeachingSemesters, type Semester } from '@/api/edu/runs'
import { useUserStore } from '@/store/modules/user'

defineOptions({ name: 'EduTeaching' })
const rights = useUserStore()
const canSeeClasses = computed(() => rights.getPermissions.has('edu:class:list') || rights.getPermissions.has('*:*:*'))
const canSeeResources = computed(() => rights.getPermissions.has('edu:resource:personal') || rights.getPermissions.has('*:*:*'))
const tab = ref(canSeeClasses.value ? 'assigned' : 'courses')
const semesters = ref<Semester[]>([])
const semesterId = ref<number>()
const termsLoading = ref(false)
const termsFailed = ref(false)
async function loadTerms() {
  if (!canSeeClasses.value) return
  termsLoading.value = true
  termsFailed.value = false
  try {
    semesters.value = await listMyTeachingSemesters()
    semesterId.value = semesters.value.find(term => term.currentFlag)?.id ?? semesters.value[0]?.id
  } catch { termsFailed.value = true }
  finally { termsLoading.value = false }
}
onMounted(loadTerms)
</script>

<style scoped>
.edu-portal { height: 100%; overflow: auto; background: var(--el-bg-color-page); }
.portal-header { min-height: 70px; display: flex; justify-content: space-between; align-items: center; gap: 12px;
  padding: 10px clamp(14px, 4vw, 60px); background: var(--el-bg-color); border-bottom: 1px solid var(--el-border-color-light); }
.portal-brand { display: flex; align-items: center; gap: 10px; min-width: 0; }
.portal-brand img { width: 39px; height: 39px; object-fit: contain; border-radius: 10px; }
.portal-brand strong { display: block; color: var(--el-text-color-primary); }
.portal-brand span { display: block; color: var(--el-text-color-secondary); font-size: 13px; }
.portal-header nav { display: flex; align-items: center; gap: 15px; white-space: nowrap; }
.portal-header nav a { color: var(--el-color-primary); text-decoration: none; }
.portal-main { min-height: calc(100vh - 114px); }
.portal-main :deep(.course-catalog) { border-radius: var(--edu-radius); border: 1px solid var(--el-border-color-extra-light); }
.workspace-tabs { margin-bottom: 8px; }
.teaching-heading { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px; margin-bottom: 14px; }
</style>
