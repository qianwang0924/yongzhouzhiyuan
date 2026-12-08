<template>
  <div class="chapter-content">
    <section v-for="(block, index) in blocks" :key="index">
      <h3 v-if="block.label">{{ block.label }}</h3>
      <div v-if="block.kind === 'RICH_TEXT'" v-dompurify-html="block.content || ''" />
      <pre v-else-if="block.kind === 'CODE'"><code>{{ block.content }}</code></pre>
      <a v-else-if="block.kind === 'LINK'" :href="block.content" target="_blank" rel="noopener noreferrer">{{ block.content }}</a>
      <div v-else-if="block.resourceId" class="chapter-file">
        <span>{{ block.resourceName || '课程文件' }}</span>
        <el-button v-if="previewable(block)" link type="primary" @click="show(block)">预览</el-button>
        <el-button link type="primary" @click="save(block)">下载</el-button>
      </div>
    </section>
    <el-empty v-if="!blocks.length" :image-size="72" description="本章暂无内容" />
    <Dialog v-model="visible" :title="active?.resourceName || '附件预览'" width="min(760px,94vw)" @closed="reset">
      <div v-loading="loading" class="chapter-preview">
        <img v-if="url && active?.mediaType?.startsWith('image/')" :src="url" :alt="active.resourceName" />
        <video v-else-if="url && active?.mediaType?.startsWith('video/')" controls :src="url" />
        <audio v-else-if="url && active?.mediaType?.startsWith('audio/')" controls :src="url" />
        <iframe v-else-if="url && active?.mediaType === 'application/pdf'" :src="url" title="PDF 预览" />
        <pre v-else-if="text !== undefined">{{ text }}</pre>
        <el-empty v-else-if="!loading" :image-size="68" description="预览不可用，请尝试下载" />
      </div>
      <template #footer><el-button v-if="active" @click="save(active)">下载附件</el-button></template>
    </Dialog>
  </div>
</template>

<script setup lang="ts">
import type { ChapterBlock } from '@/api/edu/chapters'
import download from '@/utils/download'

const props = defineProps<{ blocks: ChapterBlock[]; loadFile: (id: number, preview: boolean) => Promise<Blob> }>()
const active = ref<ChapterBlock>()
const visible = ref(false)
const loading = ref(false)
const text = ref<string>()
const url = ref('')
let request = 0
const previewable = (block: ChapterBlock) => block.mediaType && block.mediaType !== 'application/octet-stream'

function reset() {
  request++
  if (url.value) URL.revokeObjectURL(url.value)
  url.value = ''
  text.value = undefined
  loading.value = false
}
async function show(block: ChapterBlock) {
  if (!block.resourceId) return
  reset()
  const current = request
  active.value = block
  visible.value = loading.value = true
  try {
    const bytes = await props.loadFile(block.resourceId, true)
    if (request !== current) return
    if (block.mediaType === 'text/plain') {
      const result = await bytes.slice(0, 256 * 1024).text()
      if (request === current) text.value = result
    } else {
      if (block.mediaType === 'application/pdf' && bytes.type !== 'application/pdf') throw new Error('PDF 内容类型不匹配')
      url.value = URL.createObjectURL(bytes)
    }
  } finally {
    if (request === current) loading.value = false
  }
}
async function save(block: ChapterBlock) {
  if (!block.resourceId) return
  download.file(await props.loadFile(block.resourceId, false), block.resourceName || '课程附件')
}
onBeforeUnmount(reset)
</script>

<style scoped>
.chapter-content { display: grid; gap: 16px; line-height: 1.68; overflow-wrap: anywhere; }
.chapter-content h3 { font-size: 17px; margin: 0 0 8px; }
.chapter-content pre { overflow: auto; max-height: 48vh; margin: 0; padding: 14px; border-radius: 8px; background: var(--el-fill-color-light); }
.chapter-file { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding: 10px 14px; border: 1px solid var(--el-border-color-light); border-radius: 8px; }
.chapter-preview { min-height: 120px; }
.chapter-preview img, .chapter-preview video, .chapter-preview audio { display: block; max-width: 100%; max-height: 52vh; margin: auto; }
.chapter-preview iframe { width: 100%; height: 54vh; border: 0; }
</style>
