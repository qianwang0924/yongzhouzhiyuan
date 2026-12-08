<template>
  <main class="edu-page study-layout">
    <header class="study-heading">
      <el-button link type="primary" @click="emit('close')">返回课程</el-button>
      <h1 class="edu-page-heading">{{ course.courseName }}</h1>
      <p class="edu-page-intro">{{ course.semesterName }} · {{ course.className }}</p>
    </header>
    <el-alert v-if="failed" title="无法加载课程内容" show-icon type="error" :closable="false">
      <el-button link type="primary" @click="start">重试</el-button>
    </el-alert>
    <div class="study-body">
      <aside class="edu-surface study-outline" aria-label="学习目录">
        <div class="outline-heading"><h2>课程目录</h2><span>{{ completed }} / {{ nodes.length }} 节</span></div>
        <el-progress :percentage="percent" :show-text="false" :aria-label="`已完成 ${completed} 节，共 ${nodes.length} 节`" />
        <el-tree :data="tree" node-key="id" highlight-current :current-node-key="chapter?.id" default-expand-all
          :expand-on-click-node="false" empty-text="暂无已开放章节" @node-click="item => open(item.id)">
          <template #default="{data}">
            <span class="study-node" :title="data.title">{{ data.title }}</span>
            <span v-if="data.completed" class="done-state">已完成</span>
          </template>
        </el-tree>
      </aside>
      <article v-loading="loading" class="edu-surface study-article">
        <template v-if="chapter">
          <header class="study-article-title">
            <h2>{{ chapter.title }}</h2>
            <el-tag v-if="chapter.completed" type="success">已完成</el-tag>
          </header>
          <ChapterContent :key="chapter.id" :blocks="chapter.blocks" :load-file="loadFile" />
          <footer class="study-controls">
            <el-button :disabled="!previous || loading" @click="previous && open(previous.id)">上一节</el-button>
            <el-button v-if="!chapter.completed && course.status === 0" type="primary" :loading="saving" :disabled="loading"
              @click="complete">标记完成</el-button>
            <el-button :disabled="!next || loading" @click="next && open(next.id)">下一节</el-button>
          </footer>
        </template>
        <el-empty v-else-if="!loading && !failed" :image-size="86" description="当前教学班暂无开放章节" />
      </article>
    </div>
  </main>
</template>

<script setup lang="ts">
import { listStudy, recordChapter, studyChapter, studyFile, type ChapterDetail, type ChapterNode } from '@/api/edu/chapters'
import type { LearningCourse } from '@/api/edu/invitations'
import ChapterContent from './ChapterContent.vue'
import { composeChapterTree, type ChapterTreeNode } from './chapterTree'

const props = defineProps<{ course: LearningCourse }>()
const emit = defineEmits<{ close: [] }>()
const message = useMessage()
const nodes = ref<ChapterNode[]>([])
const chapter = ref<ChapterDetail>()
const loading = ref(false)
const failed = ref(false)
const saving = ref(false)
const tree = computed(() => composeChapterTree(nodes.value))
const flatten = (level: ChapterTreeNode[]): ChapterTreeNode[] => level.flatMap(row => [row, ...flatten(row.children)])
const ordered = computed(() => flatten(tree.value))
const selected = computed(() => ordered.value.findIndex(row => row.id === chapter.value?.id))
const previous = computed(() => selected.value > 0 ? ordered.value[selected.value - 1] : undefined)
const next = computed(() => selected.value < 0 ? undefined : ordered.value[selected.value + 1])
const completed = computed(() => nodes.value.filter(item => item.completed).length)
const percent = computed(() => nodes.value.length ? Math.round(100 * completed.value / nodes.value.length) : 0)
let versionRequest = 0

async function start() {
  loading.value = true
  failed.value = false
  try {
    nodes.value = await listStudy(props.course.classId)
    const recent = nodes.value.filter(row => row.lastOpenedAt).sort((a, b) =>
      new Date(b.lastOpenedAt!).getTime() - new Date(a.lastOpenedAt!).getTime())[0]
    const id = recent?.id || ordered.value[0]?.id
    if (id) await open(id)
  } catch { failed.value = true }
  finally { loading.value = false }
}
async function open(id: number) {
  const request = ++versionRequest
  failed.value = false
  loading.value = true
  try {
    const result = await studyChapter(props.course.classId, id)
    if (request !== versionRequest) return
    chapter.value = result
    if (props.course.status === 0) await recordChapter(props.course.classId, id, result.version)
  } catch {
    if (request === versionRequest) { failed.value = true; chapter.value = undefined }
  } finally { if (request === versionRequest) loading.value = false }
}
async function complete() {
  if (!chapter.value || saving.value) return
  const { id, version } = chapter.value
  saving.value = true
  try {
    await recordChapter(props.course.classId, id, version, true)
    if (chapter.value?.id === id) chapter.value.completed = true
    nodes.value = await listStudy(props.course.classId)
    message.success('已记录完成')
  } finally { saving.value = false }
}
function loadFile(id: number, preview: boolean) {
  if (!chapter.value) return Promise.reject(new Error('请先打开章节'))
  return studyFile(props.course.classId, chapter.value.id, chapter.value.version, id, preview)
}
onMounted(start)
</script>

<style scoped>
.study-layout { max-width: 1320px; min-height: calc(100vh - 110px); }
.study-heading { margin-bottom: 20px; }
.study-heading h1 { margin-top: 10px; }
.study-body { display: grid; grid-template-columns: minmax(190px, 260px) minmax(0, 1fr); align-items: start; gap: 16px; }
.study-outline { position: sticky; top: 16px; max-height: 70vh; overflow: auto; }
.outline-heading, .study-article-title { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.outline-heading h2 { margin: 0 0 8px; font-size: 16px; }
.outline-heading span, .done-state { color: var(--el-text-color-secondary); font-size: 12px; }
.study-outline :deep(.el-tree) { margin-top: 12px; }
.study-node { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.done-state { margin-left: auto; padding: 0 4px; }
.study-article { padding: clamp(16px, 4vw, 40px); min-height: 320px; }
.study-article-title h2 { margin: 0 0 12px; font-size: clamp(21px, 3vw, 28px); overflow-wrap: anywhere; }
.study-controls { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8px; margin-top: 24px; border-top: 1px solid var(--edu-line); padding-top: 16px; }
.study-controls :deep(.el-button) { margin-left: 0; }
@media (width <= 670px) {
  .study-body { grid-template-columns: minmax(0, 1fr); }
  .study-outline { position: static; max-height: 170px; }
}
</style>
