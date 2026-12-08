<template>
  <main class="school-login">
    <section class="school-brand" :aria-label="brand.school || brand.name">
      <img v-if="brand.schoolImage" :src="brand.schoolImage" :alt="brand.school || '学校标识'" />
      <template v-else>
        <img class="platform-logo" :src="brand.logo" alt="" />
        <strong>{{ brand.school || brand.name }}</strong>
      </template>
    </section>
    <section class="login-panel">
      <div class="login-card">
        <h1>{{ brand.name }}</h1>
        <SchoolLoginForm />
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { usePlatformBrandStore } from '@/store/modules/platformBrand'
import SchoolLoginForm from './components/SchoolLoginForm.vue'

defineOptions({ name: 'Login' })
const brand = usePlatformBrandStore()
</script>

<style scoped>
.school-login { min-height: 100%; display: grid; grid-template-columns: minmax(300px, 44%) minmax(0, 1fr); background: var(--el-bg-color-page); }
.school-brand { display: flex; align-items: center; justify-content: center; flex-wrap: wrap; gap: 14px;
  padding: clamp(20px, 5vw, 76px); background: color-mix(in srgb, var(--el-color-primary) 40%, #102039); color: white; }
.school-brand img { display: block; width: min(100%, 430px); height: auto; object-fit: contain; }
.school-brand .platform-logo { width: 45px; height: 45px; }
.login-panel { display: grid; place-items: center; padding: clamp(20px, 5vw, 64px); }
.login-card { width: min(100%, 405px); box-sizing: border-box; padding: clamp(24px, 4vw, 42px);
  border: 1px solid var(--el-border-color-light); border-radius: 12px; background: var(--el-bg-color);
  color: var(--el-text-color-primary); }
.login-card h1 { margin: 0 0 24px; font-size: clamp(22px, 2.5vw, 28px); line-height: 1.32; font-weight: 650; }
@media (width <= 700px) {
  .school-login { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto 1fr; }
  .school-brand { min-height: 128px; }
  .school-brand img { width: min(100%, 330px); }
  .login-panel { align-items: start; padding-top: 30px; }
}
</style>
