<template>
  <div class="term-select">
    <label :for="id">学期</label>
    <el-select v-model="semester" :id="id" aria-label="学期" :disabled="!options.length" filterable placeholder="暂无可选学期">
      <el-option v-for="term in options" :key="term.id" :value="term.id"
        :label="term.currentFlag ? term.name + '（当前）' : term.name" />
    </el-select>
  </div>
</template>
<script setup lang="ts">
import { useId } from 'vue'
import type { Semester } from '@/api/edu/runs'
defineProps<{ options: Semester[] }>()
const semester = defineModel<number>()
const id = useId()
</script>
<style scoped>
.term-select { display: flex; align-items: center; gap: 8px; font-size: 14px; }
.term-select :deep(.el-select) { width: min(70vw, 255px); }
</style>
