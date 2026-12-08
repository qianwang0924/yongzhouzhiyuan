<template>
  <main class="edu-page">
    <h1 class="edu-page-heading mb-16px">组织架构</h1>
    <el-tabs v-model="tab">
      <el-tab-pane v-if="can('system:dept:query')" label="组织架构" name="departments">
        <Departments v-if="tab === 'departments'" />
      </el-tab-pane>
      <el-tab-pane v-if="can('edu:org:list')" label="教学属性关联" name="education">
        <p class="mb-16px">选择组织架构中已有的部门，标记其学院或教研室教学属性。</p>
        <TeachingOrganizations v-if="tab === 'education'" extensions />
      </el-tab-pane>
    </el-tabs>
  </main>
</template>
<script setup lang="ts">
import Departments from '@/views/system/dept/index.vue'
import TeachingOrganizations from '@/views/edu/org/index.vue'
import { checkPermi } from '@/utils/permission'
import '@/styles/edu.css'
defineOptions({ name: 'EduOrganizationCenter' })
const can = (permission: string) => checkPermi([permission])
const tab = ref(can('system:dept:query') ? 'departments' : 'education')
</script>
