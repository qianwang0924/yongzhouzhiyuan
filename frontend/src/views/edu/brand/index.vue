<template>
  <ContentWrap v-loading="loading">
    <header class="brand-heading">
      <img :src="brand.logo" alt="" />
      <div><h1>平台品牌</h1><p>设置各工作台共用的名称、标识和主题。</p></div>
    </header>
    <el-alert v-if="failed" title="无法读取品牌配置，请刷新后重试。" :closable="false" type="error" />
    <el-form v-else :model="form" label-position="top" class="max-w-560px" @submit.prevent="save">
      <el-form-item label="平台名称" required>
        <el-input v-model.trim="form.name" maxlength="60" />
      </el-form-item>
      <el-form-item label="学校名称">
        <el-input v-model.trim="form.school" maxlength="80" placeholder="填写经确认的学校名称" />
      </el-form-item>
      <el-form-item label="Logo 图片地址">
        <el-input v-model.trim="form.logo" maxlength="500" placeholder="站内绝对路径或 HTTPS 地址" />
      </el-form-item>
      <el-form-item label="主题色" required>
        <el-color-picker v-model="form.color" />
        <el-input v-model.trim="form.color" maxlength="7" class="!w-124px ml-12px" />
      </el-form-item>
      <el-form-item label="租户入口">
        <el-switch v-model="form.showTenants" active-text="在管理菜单中显示" />
      </el-form-item>
      <el-button v-hasPermi="['infra:config:update']" native-type="submit" type="primary" :loading="saving">
        保存品牌
      </el-button>
    </el-form>
  </ContentWrap>
</template>

<script setup lang="ts">
import { getPlatformBrand, savePlatformBrand, type PlatformBrand } from '@/api/edu/platform'
import { usePlatformBrandStore } from '@/store/modules/platformBrand'
import { useUserStore } from '@/store/modules/user'

defineOptions({ name: 'EduBrand' })
const brand = usePlatformBrandStore()
const message = useMessage()
const loading = ref(true)
const saving = ref(false)
const failed = ref(false)
const form = reactive<PlatformBrand>({ name: '', school: '', logo: '', color: '#2457B7', showTenants: false })

onMounted(async () => {
  try {
    const result = await getPlatformBrand()
    Object.assign(form, { ...result, name: result.name || brand.name, color: result.color || brand.color })
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
})

async function save() {
  if (!useUserStore().getPermissions.has('infra:config:update') && !useUserStore().getPermissions.has('*:*:*')) return
  if (saving.value) return
  if (!form.name || !/^#[0-9a-f]{6}$/i.test(form.color || '')) {
    message.warning('请填写平台名称和六位十六进制主题色')
    return
  }
  const refreshNavigation = form.showTenants !== brand.showTenants
  saving.value = true
  try {
    await savePlatformBrand({ ...form })
    await brand.refresh()
    if (refreshNavigation) window.location.reload()
    else message.success('平台品牌已更新')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.brand-heading { display: flex; align-items: center; gap: 16px; margin-bottom: 26px; }
.brand-heading img { width: 52px; height: 52px; border-radius: 12px; }
.brand-heading h1 { margin: 0; font-size: 24px; }
.brand-heading p { margin: 6px 0 0; color: var(--el-text-color-secondary); }
</style>
