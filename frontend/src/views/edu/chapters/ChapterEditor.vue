<template>
  <div class="chapter-editor">
    <aside class="editor-outline" aria-label="章节目录">
      <header><h3>章节目录</h3><el-button v-if="editable" link type="primary" @click="start()">新建章节</el-button></header>
      <el-tree :key="treeEpoch" :data="tree" node-key="id" highlight-current :current-node-key="currentId"
        :draggable="editable" :expand-on-click-node="false" default-expand-all empty-text="暂无章节"
        @node-click="node => open(node.id)" @node-drop="drop">
        <template #default="{ data }"><span class="outline-label" :title="data.title">{{ data.title }}</span></template>
      </el-tree>
    </aside>
    <section v-loading="loading" class="editor-document">
      <el-alert v-if="failed" title="章节无法加载" type="error" :closable="false">
        <el-button link type="primary" @click="reload">重试</el-button>
      </el-alert>
      <div v-if="canProgress" class="progress-entry">
        <el-button @click="openProgress">学习记录</el-button>
      </div>
      <template v-if="selected">
        <header class="editor-heading">
          <div><h3>{{ currentId ? '章节内容' : '新建章节' }}</h3><el-tag v-if="node?.published" size="small" type="success">已发布</el-tag></div>
          <div class="editor-actions">
            <el-button v-if="currentId && editable" @click="start(currentId)">新增子章节</el-button>
            <el-button v-if="currentId && editable" :loading="saving" @click="duplicate">复制章节</el-button>
            <el-button v-if="currentId && !dirty" @click="preview = true">学生视角预览</el-button>
          </div>
        </header>
        <el-form label-position="top" @submit.prevent="save">
          <el-form-item label="章节标题" required>
            <el-input v-model.trim="draft.title" :readonly="!editable" maxlength="140" placeholder="请输入章节标题" />
          </el-form-item>
          <section v-for="(block, index) in draft.blocks" :key="block.key" class="editor-block">
            <header>
              <span>{{ kindLabels[block.kind] }}</span>
              <div v-if="editable" class="editor-actions">
                <el-button size="small" :disabled="index === 0" @click="shift(index, -1)">上移</el-button>
                <el-button size="small" :disabled="index === draft.blocks.length - 1" @click="shift(index, 1)">下移</el-button>
                <el-button size="small" type="danger" plain @click="draft.blocks.splice(index, 1)">移除内容块</el-button>
              </div>
            </header>
            <el-input v-model.trim="block.label" :readonly="!editable" maxlength="120" placeholder="内容标题（选填）" class="block-label" />
            <Editor v-if="block.kind === 'RICH_TEXT'" :editor-id="`chapter-block-${block.key}`" v-model="block.content"
              :height="150" :readonly="!editable" :toolbar-config="toolbar" :upload-image="usePrivateResource" :upload-video="usePrivateResource" />
            <el-input v-else-if="block.kind === 'CODE'" v-model="block.content" type="textarea" :rows="5"
              :readonly="!editable" maxlength="16000" placeholder="输入代码或命令" />
            <el-input v-else-if="block.kind === 'LINK'" v-model.trim="block.content" :readonly="!editable" placeholder="https://" />
            <el-select v-else v-model="block.resourceId" :disabled="!editable" filterable remote
              :remote-method="findResources" placeholder="按名称搜索课程资源" @change="id => fillFile(block, id)">
              <el-option v-for="entry in fileOptions" :key="entry.id" :value="entry.id" :label="entry.name" />
            </el-select>
          </section>
          <div v-if="editable" class="editor-actions add-block">
            <el-select v-model="nextKind" placeholder="内容块类型">
              <el-option v-for="(label, kind) in kindLabels" :key="kind" :label="label" :value="kind" />
            </el-select>
            <el-button :disabled="draft.blocks.length >= 20" @click="addBlock">添加内容块</el-button>
          </div>
          <footer class="editor-actions">
            <el-button v-if="editable" type="primary" native-type="submit" :loading="saving" :disabled="!draft.title">保存草稿</el-button>
            <el-button v-if="canPublish && currentId && !dirty" :disabled="!draft.blocks.length" @click="openAudience(false)">发布</el-button>
            <el-button v-if="canPublish && currentId && node?.published && !dirty" @click="openAudience(true)">撤回</el-button>
            <el-button v-if="editable && currentId && !node?.published" type="danger" link @click="remove">删除章节</el-button>
          </footer>
        </el-form>
      </template>
      <el-empty v-else-if="!loading && !failed" :image-size="84" description="选择章节查看，或新建课程章节" />
    </section>
  </div>
  <Dialog v-model="audienceDialog" :title="withdrawing ? '撤回章节' : '发布章节'" width="min(580px,94vw)">
    <el-form label-position="top">
      <el-form-item label="开放教学班" required>
        <el-select v-model="audience.classIds" multiple filterable placeholder="选择教学班">
          <el-option v-for="item in classes" :key="item.id" :value="item.id" :label="`${item.name} · ${item.offering}`" />
        </el-select>
      </el-form-item>
      <template v-if="!withdrawing">
        <el-form-item label="开放时间">
          <el-date-picker v-model="audience.opensAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="立即开放" />
        </el-form-item>
        <el-form-item label="关闭时间">
          <el-date-picker v-model="audience.closesAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="不设关闭时间" />
        </el-form-item>
      </template>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!audience.classIds.length" @click="submitAudience">
        {{ withdrawing ? '确认撤回' : '确认发布' }}
      </el-button>
    </template>
  </Dialog>
  <Dialog v-model="preview" title="学生视角预览" width="min(820px,94vw)" scroll>
    <h2>{{ draft.title }}</h2>
    <ChapterContent :blocks="draft.blocks" :load-file="(id, inline) => resourceContent(courseId, id, inline)" />
  </Dialog>
  <Dialog v-model="progressDialog" title="教学班学习记录" width="min(860px,94vw)" scroll>
    <el-select v-model="progressClass" class="chapter-progress-selector" aria-label="学习记录教学班"
      filterable placeholder="选择教学班" @change="searchProgress">
      <el-option v-for="item in progressClasses" :key="item.id" :value="item.id" :label="`${item.name} · ${item.offering}`" />
    </el-select>
    <el-table :data="progressRows" empty-text="暂无学习记录" v-loading="progressLoading">
      <el-table-column prop="name" label="学生" min-width="110" />
      <el-table-column prop="chapter" label="章节" min-width="130" />
      <el-table-column prop="version" label="发布版本" width="90" />
      <el-table-column label="最近打开" min-width="145"><template #default="{ row }">{{ showDate(row.lastOpenedAt) }}</template></el-table-column>
      <el-table-column label="完成时间" min-width="145"><template #default="{ row }">{{ showDate(row.completedAt) }}</template></el-table-column>
    </el-table>
    <Pagination v-if="progressTotal > progressPage.pageSize" :total="progressTotal" v-model:page="progressPage.pageNo"
      v-model:limit="progressPage.pageSize" @pagination="loadProgress" />
  </Dialog>
</template>

<script setup lang="ts">
import { Editor } from '@/components/Editor'
import { formatDate } from '@/utils/formatTime'
import { getResources, resourceContent } from '@/api/edu/resources'
import {
  chapterClasses, chapterDetail, chapterProgress, copyChapter, deleteChapter, listChapters, moveChapter, publishChapter,
  saveChapter, withdrawChapter, type BlockKind, type ChapterAudience, type ChapterBlock, type ChapterClassOption,
  type ChapterNode, type ChapterProgress
} from '@/api/edu/chapters'
import { composeChapterTree } from './chapterTree'
import ChapterContent from './ChapterContent.vue'

const props = defineProps<{ courseId: number; editable: boolean; canPublish: boolean; canProgress: boolean }>()
const message = useMessage()
type EditableBlock = ChapterBlock & { key: number }
const kindLabels: Record<BlockKind, string> = { RICH_TEXT: '富文本', CODE: '代码', LINK: '外部链接', FILE: '课程文件' }
const toolbar = { toolbarKeys: ['headerSelect', 'bold', 'italic', 'underline', 'bulletedList', 'numberedList', 'blockquote', 'insertTable', 'undo', 'redo'] }
const nodes = ref<ChapterNode[]>([])
const currentId = ref<number>()
const tree = computed(() => composeChapterTree(nodes.value))
const treeEpoch = ref(0)
const node = computed(() => nodes.value.find(row => row.id === currentId.value))
const draft = reactive<{ title: string; parentId?: number; blocks: EditableBlock[] }>({ title: '', blocks: [] })
const selected = ref(false)
const loading = ref(false)
const failed = ref(false)
const saving = ref(false)
const baseline = ref('')
const dirty = computed(() => selected.value && JSON.stringify(draft) !== baseline.value)
const nextKind = ref<BlockKind>('RICH_TEXT')
const fileOptions = ref<{ id: number; name: string; mediaType?: string }[]>([])
const preview = ref(false)
const withdrawing = ref(false)
const audienceDialog = ref(false)
const audience = reactive<ChapterAudience>({ classIds: [] })
const classes = ref<ChapterClassOption[]>([])
const progressDialog = ref(false)
const progressClasses = ref<ChapterClassOption[]>([])
const progressRows = ref<ChapterProgress[]>([])
const progressClass = ref<number>()
const progressPage = reactive({ pageNo: 1, pageSize: 20 })
const progressTotal = ref(0)
const progressLoading = ref(false)
const showDate = (value?: string | number) => value ? formatDate(new Date(value)) : '未完成'
let blockKey = 0
let detailRequest = 0
let resourceRequest = 0
let progressRequest = 0

async function reload() {
  failed.value = false
  try { nodes.value = await listChapters(props.courseId) }
  catch { failed.value = true }
}
async function leave() {
  if (!dirty.value) return true
  try { await message.confirm('放弃尚未保存的草稿修改？'); return true }
  catch { return false }
}
async function start(parentId?: number) {
  if (!await leave()) return
  detailRequest++
  selected.value = true
  currentId.value = undefined
  Object.assign(draft, { title: '', parentId, blocks: [] })
  baseline.value = JSON.stringify(draft)
  loading.value = false
}
async function open(id: number, discard = false) {
  if (!discard && !await leave()) { treeEpoch.value++; return }
  const request = ++detailRequest
  loading.value = true
  try {
    const result = await chapterDetail(props.courseId, id)
    if (request !== detailRequest) return
    currentId.value = id
    selected.value = true
    Object.assign(draft, { title: result.title, parentId: result.parentId,
      blocks: result.blocks.map(block => ({ ...block, key: ++blockKey })) })
    fileOptions.value = result.blocks.flatMap(block => block.resourceId
      ? [{ id: block.resourceId, name: block.resourceName || '课程资源', mediaType: block.mediaType }] : [])
    baseline.value = JSON.stringify(draft)
  } finally { if (request === detailRequest) loading.value = false }
}
async function usePrivateResource(): Promise<string> {
  throw new Error('请在课程资源库上传文件，再添加课程文件内容块')
}
function addBlock() { draft.blocks.push({ kind: nextKind.value, content: '', key: ++blockKey }) }
function shift(index: number, offset: number) {
  const item = draft.blocks.splice(index, 1)[0]
  draft.blocks.splice(index + offset, 0, item)
}
async function findResources(keyword: string) {
  if (!keyword.trim()) return
  const request = ++resourceRequest
  const result = await getResources(props.courseId, { pageNo: 1, pageSize: 30, keyword })
  if (request === resourceRequest) {
    const matched = result.entries.list.filter(row => !row.folder)
    const chosen = new Set(draft.blocks.map(block => block.resourceId))
    const merged = new Map(fileOptions.value.filter(row => chosen.has(row.id)).map(row => [row.id, row]))
    matched.forEach(row => merged.set(row.id, { id: row.id, name: row.name, mediaType: row.mediaType }))
    fileOptions.value = [...merged.values()]
  }
}
function fillFile(block: EditableBlock, id: number) {
  const item = fileOptions.value.find(row => row.id === id)
  block.resourceName = item?.name
  block.mediaType = item?.mediaType
}
async function save() {
  if (!draft.title || saving.value) return
  saving.value = true
  try {
    const id = await saveChapter(props.courseId, currentId.value, {
      title: draft.title, parentId: draft.parentId,
      blocks: draft.blocks.map(({ key, ...block }) => block)
    })
    await reload()
    await open(id, true)
    message.success('草稿已保存')
  } finally { saving.value = false }
}
async function duplicate() {
  if (!currentId.value || saving.value || !await leave()) return
  saving.value = true
  try {
    const id = await copyChapter(props.courseId, currentId.value)
    await reload()
    await open(id, true)
    message.success('新章节副本已建立')
  } finally { saving.value = false }
}
async function remove() {
  if (!currentId.value || saving.value) return
  try { await message.confirm('删除该章节草稿？已有子章节需先移出。') } catch { return }
  saving.value = true
  try {
    await deleteChapter(props.courseId, currentId.value)
    selected.value = false
    currentId.value = undefined
    await reload()
    message.success('章节已删除')
  } finally { saving.value = false }
}
async function drop(source: { data: ChapterNode }, target: { data: ChapterNode }, type: 'before' | 'after' | 'inner') {
  try {
    if (!await leave()) return
    const placement = { before: 'BEFORE', after: 'AFTER', inner: 'INSIDE' } as const
    await moveChapter(props.courseId, source.data.id, target.data.id, placement[type])
    if (currentId.value) await open(currentId.value, true)
  } finally {
    await reload()
    treeEpoch.value++
  }
}
async function openAudience(withdraw: boolean) {
  classes.value = await chapterClasses(props.courseId)
  Object.assign(audience, { classIds: [], opensAt: undefined, closesAt: undefined })
  withdrawing.value = withdraw
  audienceDialog.value = true
}
async function submitAudience() {
  if (!currentId.value || !audience.classIds.length || saving.value) return
  saving.value = true
  try {
    if (withdrawing.value) await withdrawChapter(props.courseId, currentId.value, audience.classIds)
    else await publishChapter(props.courseId, currentId.value, audience)
    message.success(withdrawing.value ? '章节已撤回' : '章节已发布')
    audienceDialog.value = false
    await reload()
  } finally { saving.value = false }
}
async function openProgress() {
  progressClasses.value = await chapterClasses(props.courseId, true)
  progressClass.value = undefined
  progressRows.value = []
  progressTotal.value = 0
  progressDialog.value = true
}
function searchProgress() { progressPage.pageNo = 1; void loadProgress() }
async function loadProgress() {
  if (!progressClass.value) return
  const request = ++progressRequest
  progressLoading.value = true
  try {
    const result = await chapterProgress(props.courseId, progressClass.value, progressPage)
    if (request === progressRequest) {
      progressRows.value = result.list
      progressTotal.value = result.total
    }
  } finally { if (request === progressRequest) progressLoading.value = false }
}
onMounted(reload)
</script>

<style scoped>
.chapter-editor { display: grid; grid-template-columns: minmax(160px, 230px) minmax(0, 1fr); gap: 16px; min-height: 315px; }
.editor-outline, .editor-document { min-width: 0; padding: 14px; border: 1px solid var(--el-border-color-light); border-radius: 10px; }
.editor-outline header, .editor-heading, .editor-heading > div, .editor-block header, .editor-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.editor-outline header, .editor-heading, .editor-block header { justify-content: space-between; margin-bottom: 10px; }
.editor-outline h3, .editor-heading h3 { margin: 0; font-size: 16px; }
.outline-label { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.editor-actions :deep(.el-button) { margin-left: 0; }
.editor-block { padding: 12px; margin-bottom: 12px; border: 1px solid var(--el-border-color-light); border-radius: 8px; }
.block-label { margin-bottom: 8px; }
.add-block, .progress-entry { margin-bottom: 12px; }
.add-block :deep(.el-select) { width: 145px; }
.progress-entry { text-align: end; }
@media (width <= 730px) {
  .chapter-editor { grid-template-columns: minmax(0, 1fr); }
  .editor-outline { max-height: 200px; overflow: auto; }
}
</style>
