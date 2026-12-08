<template>
  <div class="flex flex-wrap items-center gap-x-10px">
    <el-button v-if="allows('query')" link type="primary" @click="emit('select','query')">详情</el-button>
    <el-button v-if="allows('edit')" link type="primary" @click="emit('select','edit')">编辑</el-button>
    <el-dropdown v-if="secondary.length" trigger="click" @command="select">
      <el-button link type="primary">更多<Icon icon="ep:arrow-down" /></el-button>
      <template #dropdown><el-dropdown-menu>
        <el-dropdown-item v-for="item in secondary" :key="item.value" :command="item.value">{{ item.label }}</el-dropdown-item>
      </el-dropdown-menu></template>
    </el-dropdown>
  </div>
</template>
<script setup lang="ts">
import type { Course, CourseAction } from '@/api/edu/courses'
import { useUserStore } from '@/store/modules/user'
const props = defineProps<{ course: Course }>()
const emit = defineEmits<{ select: [action: CourseAction | 'state'] }>()
const allows = (action: CourseAction) => props.course.actions.includes(`edu:course:${action}`)
const secondary = computed(() => {
  const result: { value: CourseAction | 'state'; label: string }[] = []
  const perms = useUserStore().getPermissions
  if (allows('copy') && (perms.has('*:*:*') || perms.has('edu:course:add'))) result.push({ value: 'copy', label: '复制' })
  if (allows('edit')) result.push({ value: 'state', label: props.course.status === 0 ? '停用' : '启用' })
  if (allows('archive')) result.push({ value: 'archive', label: '归档' })
  if (allows('favorite')) result.push({ value: 'favorite', label: props.course.favorite ? '取消收藏' : '收藏' })
  return result
})
function select(value: string | number | object) {
  const action = secondary.value.find(item => item.value === value)
  if (action) emit('select', action.value)
}
</script>
