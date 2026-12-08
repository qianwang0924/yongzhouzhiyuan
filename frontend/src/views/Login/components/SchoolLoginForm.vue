<template>
  <el-form label-position="top" class="school-form" @submit.prevent="submit()">
    <el-form-item label="账号">
      <el-input v-model.trim="account" aria-label="账号" autocomplete="username" maxlength="32"
        placeholder="账号、工号或学号" />
    </el-form-item>
    <el-form-item label="密码">
      <el-input v-model="password" aria-label="密码" autocomplete="current-password" maxlength="16"
        placeholder="请输入密码" type="password" show-password />
    </el-form-item>
    <p v-if="error" class="login-error" role="alert">{{ error }}</p>
    <el-button class="school-submit" native-type="submit" type="primary" :loading="pending">登录</el-button>
    <Verify v-if="showChallenge" ref="challenge" captcha-type="blockPuzzle" mode="pop"
      :img-size="{ width: '310px', height: '155px' }" @success="onVerified" />
  </el-form>
</template>

<script setup lang="ts">
import { getSchoolTenantId } from '@/api/edu/platform'
import { schoolLogin } from '@/api/login'
import { Verify } from '@/components/Verifition'
import { SilentRequestError } from '@/config/axios/service'
import { clearVisitTenantId, getLoginForm, removeLoginForm, setTenantId, setToken } from '@/utils/auth'
import { resolveLoginRedirect } from './useLogin'

const router = useRouter()
const route = useRoute()
// Reading the legacy form uses the existing credential-cache migration before removing it.
getLoginForm()
removeLoginForm()
const account = ref('')
const password = ref('')
const error = ref('')
const pending = ref(false)
const showChallenge = ref(false)
const challenge = ref<InstanceType<typeof Verify>>()

async function submit(captchaVerification?: string) {
  if (pending.value) return
  if (!account.value || !password.value) {
    error.value = '请输入账号和密码'
    return
  }
  pending.value = true
  error.value = ''
  try {
    const tenantId = await getSchoolTenantId()
    if (!tenantId) throw new Error('学校登录配置暂不可用')
    setTenantId(tenantId)
    clearVisitTenantId()
    const result = await schoolLogin({ username: account.value, password: password.value, captchaVerification })
    setToken(result)
    password.value = ''
    await router.push(resolveLoginRedirect(typeof route.query.redirect === 'string' ? route.query.redirect : '/'))
  } catch (failure) {
    if (failure instanceof SilentRequestError && [1002000011, 1002000004].includes(failure.code || 0)) {
      showChallenge.value = true
      await nextTick()
      challenge.value?.show()
    } else {
      error.value = failure instanceof Error ? failure.message : '暂时无法登录，请重试'
    }
  } finally {
    pending.value = false
  }
}
function onVerified(result: { captchaVerification: string }) {
  void submit(result.captchaVerification)
}
</script>

<style scoped>
.school-form :deep(.el-form-item__label) { font-weight: 600; }
.school-form :deep(.el-input__wrapper) { min-height: 44px; }
.school-submit { width: 100%; min-height: 43px; }
.login-error { margin: 2px 0 12px; color: var(--el-color-danger); font-size: 14px; }
</style>
