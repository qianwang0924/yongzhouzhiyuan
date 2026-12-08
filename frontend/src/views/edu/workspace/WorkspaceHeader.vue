<template>
  <header class="workspace-header">
    <div class="workspace-brand"><img :src="brand.logo" alt="" /><div><strong>{{ brand.name }}</strong><span>{{ label }}</span></div></div>
    <nav aria-label="工作台切换">
      <router-link v-if="canManage" to="/index">管理首页</router-link>
      <router-link v-if="kind !== 'teaching' && canTeach" to="/teaching">教学工作台</router-link>
      <router-link v-if="kind !== 'learning' && canLearn" to="/learning">学习工作台</router-link>
      <UserInfo />
    </nav>
  </header>
</template>
<script setup lang="ts">
import { UserInfo } from '@/layout/components/UserInfo'
import { usePlatformBrandStore } from '@/store/modules/platformBrand'
import { canUseManagement, useWorkspaceRights } from '@/utils/workspaceAccess'
const props = defineProps<{ kind: 'teaching' | 'learning' }>()
const brand = usePlatformBrandStore()
const router = useRouter()
const { canTeach, canLearn } = useWorkspaceRights()
const label = computed(() => props.kind === 'teaching' ? '教学工作台' : '学习工作台')
const canManage = computed(() => canUseManagement(router))
</script>
<style scoped>
.workspace-header { min-height: 70px; display: flex; justify-content: space-between; align-items: center; gap: 12px;
  padding: 10px clamp(14px, 4vw, 60px); background: var(--el-bg-color); border-bottom: 1px solid var(--el-border-color-light); }
.workspace-brand { display: flex; align-items: center; gap: 10px; min-width: 0; }
.workspace-brand img { width: 39px; height: 39px; object-fit: contain; border-radius: 10px; }
.workspace-brand strong { display: block; color: var(--el-text-color-primary); }
.workspace-brand span { display: block; color: var(--el-text-color-secondary); font-size: 13px; }
nav { display: flex; align-items: center; flex-wrap: wrap; justify-content: end; gap: 12px; }
nav a { color: var(--el-color-primary); text-decoration: none; font-size: 14px; white-space: nowrap; }
</style>
