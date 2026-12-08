<template>
  <section class="resource-library" aria-label="教学资源库">
    <div class="resource-toolbar">
      <el-button-group aria-label="显示方式">
        <el-button :type="grid ? 'default' : 'primary'" :plain="!grid" @click="grid = false">列表</el-button>
        <el-button :type="grid ? 'primary' : 'default'" :plain="grid" @click="grid = true">网格</el-button>
      </el-button-group>
      <el-input v-model.trim="keyword" class="resource-search" placeholder="搜索资源名称" clearable
        @keyup.enter="search" @clear="search" />
      <el-button @click="search">搜索</el-button>
      <div v-if="editable" class="resource-primary">
        <el-button v-if="courseId && canReadPersonal" @click="openPersonal">引用个人文件</el-button>
        <el-button @click="openName()">新建文件夹</el-button>
        <el-button type="primary" :loading="busy" @click="uploader?.click()">上传文件</el-button>
        <input ref="uploader" class="resource-upload" type="file" multiple aria-label="选择教学资源文件" @change="upload" />
      </div>
    </div>
    <div class="resource-browser">
      <aside class="edu-surface resource-sidebar" aria-label="目录">
        <button class="root-folder" type="button" @click="openFolder()">
          <Icon icon="ep:folder" />{{ courseId ? '课程资源' : '个人资源' }}
        </button>
        <el-tree :data="tree" node-key="id" :current-node-key="folderId" highlight-current
          :expand-on-click-node="false" empty-text="暂无文件夹" @node-click="node => openFolder(node.id)">
          <template #default="{ node }"><span class="folder-label" :title="node.label">{{ node.label }}</span></template>
        </el-tree>
      </aside>
      <div class="edu-surface resource-body" v-loading="loading">
        <div class="resource-location">
          <nav aria-label="当前位置">
            <button type="button" @click="openFolder()">全部资源</button>
            <template v-for="item in path" :key="item.id">
              <span aria-hidden="true">/</span>
              <button type="button" @click="openFolder(item.id)">{{ item.name }}</button>
            </template>
          </nav>
          <span v-if="keywordApplied">搜索整个资源库</span>
        </div>
        <div v-if="editable && picked.size" class="resource-batch">
          <span>已选 {{ picked.size }} 项</span>
          <el-button size="small" :disabled="busy" @click="openMove">移动</el-button>
          <el-button size="small" type="danger" plain :disabled="busy" @click="remove">删除</el-button>
        </div>
        <el-alert v-if="failed" title="资源库无法加载" type="error" :closable="false">
          <el-button link type="primary" @click="load">重试</el-button>
        </el-alert>
        <ul v-else class="resource-entries" :class="{grid}">
          <li v-for="entry in entries" :key="entry.id">
            <el-checkbox v-if="editable" :model-value="picked.has(entry.id)" :aria-label="'选择 ' + entry.name"
              @change="pick(entry.id, Boolean($event))" />
            <button type="button" class="entry-name" @click="entry.folder ? openFolder(entry.id) : showPreview(entry)">
              <Icon :icon="entry.folder ? 'ep:folder' : 'ep:document'" :size="grid ? 30 : 20" />
              <span><strong>{{ entry.name }}</strong><small>{{ formatSize(entry.sizeBytes) }}</small></span>
            </button>
            <div class="entry-actions">
              <el-button v-if="!entry.folder" link type="primary" @click="downloadEntry(entry)">下载</el-button>
              <el-button v-if="editable" link type="primary" @click="openName(entry)">重命名</el-button>
            </div>
          </li>
        </ul>
        <el-empty v-if="!loading && !failed && !entries.length" :image-size="76"
          :description="keywordApplied ? '没有匹配的文件或文件夹' : '当前目录还没有资源'" />
        <Pagination v-if="total > page.pageSize" :total="total" v-model:page="page.pageNo"
          v-model:limit="page.pageSize" layout="prev, pager, next" @pagination="load" />
      </div>
    </div>
  </section>

  <Dialog v-model="nameDialog" :title="naming ? '重命名资源' : '新建文件夹'" width="min(440px,94vw)">
    <el-form label-position="top" @submit.prevent="saveName">
      <el-form-item label="名称" required><el-input v-model.trim="nameValue" maxlength="180" /></el-form-item>
    </el-form>
    <template #footer><el-button type="primary" :disabled="!nameValue" :loading="busy" @click="saveName">保存</el-button></template>
  </Dialog>
  <Dialog v-model="moveDialog" title="移动所选资源" width="min(440px,94vw)">
    <el-form label-position="top" @submit.prevent="move">
      <el-form-item label="目标目录">
        <el-tree-select v-model="moveTarget" :data="tree" node-key="id" check-strictly clearable placeholder="资源库根目录" />
      </el-form-item>
    </el-form>
    <template #footer><el-button type="primary" :loading="busy" @click="move">确认移动</el-button></template>
  </Dialog>
  <Dialog v-model="personalDialog" title="引用个人文件" width="min(620px,94vw)" @closed="personalPicked.clear()">
    <form class="resource-toolbar" @submit.prevent="searchPersonal">
      <el-input v-model.trim="personalKeyword" class="resource-search" placeholder="搜索个人文件" />
      <el-button native-type="submit">搜索</el-button>
    </form>
    <ul class="resource-entries">
      <li v-for="entry in personalEntries" :key="entry.id">
        <el-checkbox :model-value="personalPicked.has(entry.id)" :aria-label="'选择 ' + entry.name"
          @change="$event ? personalPicked.add(entry.id) : personalPicked.delete(entry.id)" />
        <span>{{ entry.name }}</span>
      </li>
    </ul>
    <el-empty v-if="!personalEntries.length" :image-size="68" description="暂无可引用的文件。输入名称可搜索下级目录。" />
    <Pagination v-if="personalTotal > personalPage.pageSize" :total="personalTotal"
      v-model:page="personalPage.pageNo" v-model:limit="personalPage.pageSize" layout="prev, pager, next" @pagination="loadPersonal" />
    <template #footer><el-button type="primary" :disabled="!personalPicked.size" :loading="busy"
      @click="copyPersonal">引用到当前目录</el-button></template>
  </Dialog>
  <Dialog v-model="previewDialog" :title="previewed?.name || '资源预览'" width="min(820px,94vw)" @closed="clearPreview">
    <div v-loading="previewLoading" class="resource-preview">
      <img v-if="previewed?.mediaType?.startsWith('image/') && previewUrl" :src="previewUrl" :alt="previewed.name" />
      <video v-else-if="previewed?.mediaType?.startsWith('video/') && previewUrl" controls :src="previewUrl" />
      <audio v-else-if="previewed?.mediaType?.startsWith('audio/') && previewUrl" controls :src="previewUrl" />
      <iframe v-else-if="previewed?.mediaType === 'application/pdf' && previewUrl" :src="previewUrl" title="PDF 预览" />
      <template v-else-if="previewText !== undefined">
        <pre>{{ previewText }}</pre>
        <p v-if="previewTruncated">预览前 256 KB，下载可查看完整内容。</p>
      </template>
      <el-empty v-else-if="!previewLoading" :image-size="68" :description="previewError || '此格式请下载后查看'" />
    </div>
    <template #footer><el-button v-if="previewed" type="primary" @click="downloadEntry(previewed)">下载文件</el-button></template>
  </Dialog>
</template>

<script setup lang="ts">
import {
  copyResources, createResourceFolder, deleteResources, getResources, moveResources,
  renameResource, resourceContent, uploadResources, type ResourceEntry
} from '@/api/edu/resources'
import { useUserStore } from '@/store/modules/user'
import download from '@/utils/download'
import '@/styles/edu.css'

const props = defineProps<{ courseId?: number }>()
const message = useMessage()
const user = useUserStore()
const canReadPersonal = computed(() => user.getPermissions.has('edu:resource:personal') || user.getPermissions.has('*:*:*'))
const page = reactive({ pageNo: 1, pageSize: 20 })
const entries = ref<ResourceEntry[]>([])
const folders = ref<ResourceEntry[]>([])
const folderId = ref<number>()
const keyword = ref('')
const keywordApplied = ref('')
const editable = ref(false)
const loading = ref(false)
const failed = ref(false)
const total = ref(0)
const grid = ref(false)
const busy = ref(false)
const picked = ref(new Set<number>())
const uploader = ref<HTMLInputElement>()
const nameDialog = ref(false)
const naming = ref<ResourceEntry>()
const nameValue = ref('')
const moveDialog = ref(false)
const moveTarget = ref<number>()
const personalDialog = ref(false)
const personalKeyword = ref('')
const personalEntries = ref<ResourceEntry[]>([])
const personalPicked = ref(new Set<number>())
const personalPage = reactive({ pageNo: 1, pageSize: 20 })
const personalTotal = ref(0)
const previewDialog = ref(false)
const previewed = ref<ResourceEntry>()
const previewLoading = ref(false)
const previewUrl = ref('')
const previewError = ref('')
const previewText = ref<string>()
const previewTruncated = ref(false)
let listingRequest = 0
let previewRequest = 0

interface FolderNode { id: number; value: number; label: string; children: FolderNode[] }
const tree = computed(() => {
  const nodes = new Map<number, FolderNode>()
  folders.value.forEach(row => nodes.set(row.id, { id: row.id, value: row.id, label: row.name, children: [] }))
  const roots: FolderNode[] = []
  folders.value.forEach(row => {
    const node = nodes.get(row.id)!
    const parent = row.parentId ? nodes.get(row.parentId) : undefined
    if (parent) parent.children.push(node)
    else roots.push(node)
  })
  return roots
})
const path = computed(() => {
  const result: ResourceEntry[] = []
  let id = folderId.value
  while (id) {
    const item = folders.value.find(row => row.id === id)
    if (!item) break
    result.unshift(item)
    id = item.parentId
  }
  return result
})

async function load() {
  const request = ++listingRequest
  loading.value = true
  failed.value = false
  picked.value.clear()
  try {
    const result = await getResources(props.courseId, { ...page, folderId: folderId.value, keyword: keywordApplied.value })
    if (request !== listingRequest) return
    folders.value = result.folders
    editable.value = result.editable
    entries.value = result.entries.list
    total.value = result.entries.total
  } catch {
    if (request !== listingRequest) return
    entries.value = []
    folders.value = []
    editable.value = false
    total.value = 0
    failed.value = true
  } finally {
    if (request === listingRequest) loading.value = false
  }
}
function openFolder(id?: number) {
  folderId.value = id
  keyword.value = keywordApplied.value = ''
  page.pageNo = 1
  void load()
}
function search() {
  keywordApplied.value = keyword.value
  page.pageNo = 1
  void load()
}
function pick(id: number, selected: boolean) {
  if (selected) picked.value.add(id)
  else picked.value.delete(id)
}
function formatSize(value?: number) {
  if (value == null) return ''
  if (value >= 1024 * 1024) return (value / (1024 * 1024)).toFixed(1) + ' MB'
  return Math.max(1, Math.round(value / 1024)) + ' KB'
}
async function mutate(action: () => Promise<unknown>, success: string, done?: () => void) {
  if (busy.value) return
  busy.value = true
  try {
    await action()
    message.success(success)
    done?.()
    await load()
  } catch {
    // The shared request client displays the business error.
  } finally {
    busy.value = false
  }
}
async function upload(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || [])
  input.value = ''
  if (!files.length) return
  const mb = 1024 * 1024
  if (files.length > 12 || files.some(file => !file.size || file.size > 12 * mb)
      || files.reduce((sum, file) => sum + file.size, 0) > 28 * mb) {
    message.warning('每批最多 12 个文件，单个最多 12 MB，合计最多 28 MB')
    return
  }
  await mutate(() => uploadResources(props.courseId, files, folderId.value), `已上传 ${files.length} 个文件`)
}
function openName(entry?: ResourceEntry) {
  naming.value = entry
  nameValue.value = entry?.name || ''
  nameDialog.value = true
}
function saveName() {
  if (!nameValue.value) return
  const id = naming.value?.id
  return mutate(() => id ? renameResource(props.courseId, id, nameValue.value)
    : createResourceFolder(props.courseId, nameValue.value, folderId.value),
  id ? '名称已更新' : '文件夹已创建', () => { nameDialog.value = false })
}
function openMove() {
  moveTarget.value = undefined
  moveDialog.value = true
}
function move() {
  return mutate(() => moveResources(props.courseId, [...picked.value], moveTarget.value), '资源已移动',
    () => { moveDialog.value = false })
}
async function remove() {
  try { await message.confirm(`删除所选 ${picked.value.size} 项资源？已有引用继续可用。`) } catch { return }
  await mutate(() => deleteResources(props.courseId, [...picked.value]), '资源已删除')
}
async function downloadEntry(entry: ResourceEntry) {
  const content = await resourceContent(props.courseId, entry.id)
  download.file(content, entry.name)
}
function clearPreview() {
  previewRequest++
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = previewError.value = ''
  previewText.value = undefined
  previewTruncated.value = false
  previewLoading.value = false
}
async function showPreview(entry: ResourceEntry) {
  clearPreview()
  previewed.value = entry
  previewDialog.value = true
  if (!entry.mediaType || entry.mediaType === 'application/octet-stream') return
  const request = previewRequest
  previewLoading.value = true
  try {
    const content = await resourceContent(props.courseId, entry.id, true)
    if (request !== previewRequest) return
    if (entry.mediaType === 'text/plain') {
      const value = await content.slice(0, 256 * 1024).text()
      if (request === previewRequest) {
        previewText.value = value
        previewTruncated.value = content.size > 256 * 1024
      }
    } else {
      if (entry.mediaType === 'application/pdf' && content.type !== 'application/pdf') throw new Error('PDF 内容类型不匹配')
      previewUrl.value = URL.createObjectURL(content)
    }
  } catch {
    if (request === previewRequest) previewError.value = '无法预览该文件'
  } finally {
    if (request === previewRequest) previewLoading.value = false
  }
}
async function loadPersonal() {
  const result = await getResources(undefined, { ...personalPage, keyword: personalKeyword.value })
  personalEntries.value = result.entries.list.filter(row => !row.folder)
  personalTotal.value = result.entries.total
}
function searchPersonal() {
  personalPage.pageNo = 1
  void loadPersonal()
}
function openPersonal() {
  personalPicked.value.clear()
  personalKeyword.value = ''
  personalDialog.value = true
  searchPersonal()
}
function copyPersonal() {
  const courseId = props.courseId
  if (!courseId) return
  return mutate(() => copyResources(courseId, [...personalPicked.value], folderId.value), '已引用到课程资源库',
    () => { personalDialog.value = false })
}
onMounted(load)
onBeforeUnmount(clearPreview)
</script>

<style scoped>
.resource-library { --edu-space-md: 16px; --edu-radius: 10px; --edu-line: var(--el-border-color-light); --edu-surface: var(--el-bg-color); }
.resource-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 12px; }
.resource-primary { display: flex; flex-wrap: wrap; gap: 8px; margin-left: auto; }
.resource-primary :deep(.el-button) { margin: 0; }
.resource-search { width: min(100%, 185px); }
.resource-upload { display: none; }
.resource-browser { display: grid; grid-template-columns: minmax(140px, 185px) minmax(0, 1fr); gap: 12px; }
.resource-sidebar, .resource-body { padding: 12px; }
.resource-body { min-height: 275px; }
.root-folder, .resource-location button, .entry-name { background: none; border: 0; color: inherit; cursor: pointer; }
.root-folder { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; font-weight: 650; }
.folder-label { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.resource-location, .resource-location nav, .resource-batch { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.resource-location { min-height: 34px; border-bottom: 1px solid var(--edu-line); font-size: 13px; color: var(--el-text-color-secondary); }
.resource-location button { padding: 4px; color: var(--el-color-primary); }
.resource-batch { margin-top: 8px; font-size: 13px; }
.resource-entries { display: grid; margin: 8px 0; padding: 0; list-style: none; }
.resource-entries li { min-width: 0; display: flex; align-items: center; gap: 8px; min-height: 46px; border-bottom: 1px solid var(--edu-line); }
.resource-entries.grid { grid-template-columns: repeat(auto-fill, minmax(min(100%, 155px), 1fr)); gap: 8px; }
.resource-entries.grid li { position: relative; display: grid; padding: 10px; border: 1px solid var(--edu-line); border-radius: 8px; }
.resource-entries.grid :deep(.el-checkbox) { position: absolute; top: 6px; right: 8px; }
.entry-name { display: flex; flex: 1; align-items: center; min-width: 0; gap: 8px; text-align: start; }
.entry-name :deep(svg) { flex: none; color: var(--el-color-primary); }
.entry-name span { min-width: 0; }
.entry-name strong, .entry-name small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.entry-name small { color: var(--el-text-color-secondary); }
.resource-entries.grid .entry-name { display: grid; max-width: 100%; }
.entry-actions { flex: none; }
.resource-preview { min-height: 145px; }
.resource-preview img, .resource-preview video, .resource-preview audio { display: block; max-width: 100%; max-height: 56vh; margin: auto; }
.resource-preview iframe { width: 100%; height: 55vh; border: 0; }
.resource-preview pre { max-height: 55vh; overflow: auto; padding: 12px; background: var(--el-fill-color-light); }
@media (width <= 640px) {
  .resource-browser { grid-template-columns: minmax(0, 1fr); }
  .resource-sidebar { max-height: 165px; overflow: auto; }
  .resource-primary { margin-left: 0; }
  .entry-actions { display: flex; flex-wrap: wrap; }
}
</style>
