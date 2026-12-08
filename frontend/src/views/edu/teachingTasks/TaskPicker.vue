<template>
  <el-select
    v-model="model"
    filterable remote clearable
    :multiple="multiple"
    :multiple-limit="multiple ? 20 : 0"
    :remote-method="search"
    :loading="loading"
    :placeholder="label"
    :aria-label="label"
    @visible-change="visible => visible && search('')"
    @change="emit('change')"
  >
    <el-option v-for="option in choices" :key="option.id" :value="option.id" :label="option.label" />
  </el-select>
</template>
<script setup lang="ts" generic="T extends number | number[] | undefined">
import { listTaskOptions, type TaskOption, type TaskOptionKind } from '@/api/edu/teachingTasks'

const props = defineProps<{
  kind: TaskOptionKind
  label: string
  edit?: boolean
  unitId?: number
  multiple?: boolean
  initial?: TaskOption[]
}>()
const model = defineModel<T>({ required: true })
const emit = defineEmits<{ change: [] }>()
const options = ref<TaskOption[]>([])
const loading = ref(false)
const choices = computed(() => [...new Map([...(props.initial || []), ...options.value]
  .map(option => [option.id, option])).values()])
let sequence = 0

async function search(keyword: string) {
  const current = ++sequence
  loading.value = true
  try {
    const result = await listTaskOptions(props.kind, keyword, props.edit, props.unitId)
    if (current === sequence) {
      const value: number | number[] | undefined = model.value
      const selected: (number | undefined)[] = Array.isArray(value) ? value : [value]
      options.value = [...new Map([...options.value.filter(item => selected.includes(item.id)), ...result]
        .map(option => [option.id, option])).values()]
    }
  } finally {
    if (current === sequence) loading.value = false
  }
}

watch(() => props.unitId, () => {
  sequence++
  options.value = []
  loading.value = false
})
</script>
