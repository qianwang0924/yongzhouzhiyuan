<script lang="ts" setup>
import { usePlatformBrandStore } from '@/store/modules/platformBrand'
import { useDesign } from '@/hooks/web/useDesign'

defineOptions({ name: 'Footer' })

const { getPrefixCls } = useDesign()

const prefixCls = getPrefixCls('footer')

const brand = usePlatformBrandStore()
</script>

<template>
  <div
    :class="prefixCls"
    class="h-[var(--app-footer-height)] bg-[var(--app-content-bg-color)] text-center leading-[var(--app-footer-height)] text-[var(--el-text-color-placeholder)] overflow-hidden"
  >
    {{ [brand.school, brand.name].filter(Boolean).join(' · ') }}
  </div>
</template>
