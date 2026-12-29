<template>
  <div class="container login-wrap">
    <div class="card login-box">
      <div style="display:flex;justify-content:center;margin-bottom:6px">
        <BrandLogo :size="68" />
      </div>
      <h2>爪爪星球</h2>
      <p class="muted" style="margin: 4px 0 20px; font-size: 13px">让每一份相遇，都成为温暖的开始。</p>

      <div class="mode-tabs">
        <button type="button" class="mtab" :class="{ active: mode === 'login' }" @click="switchMode('login')">登录</button>
        <button type="button" class="mtab" :class="{ active: mode === 'register' }" @click="switchMode('register')">注册</button>
      </div>

      <form @submit.prevent="onSubmit">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" class="input" placeholder="3-20 位字母、数字或下划线" autocomplete="username" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>名称（可选）</label>
          <input v-model="form.nickname" class="input" placeholder="例如：温暖铲屎官" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" class="input" placeholder="至少 6 位密码" :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>确认密码</label>
          <input v-model="form.confirmPassword" type="password" class="input" placeholder="请再次输入密码" autocomplete="new-password" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>图片验证码</label>
          <div class="cap-row">
            <input v-model="form.captchaCode" class="input" maxlength="4" placeholder="输入右侧字符" />
            <img
              v-if="captchaImg"
              :src="captchaImg"
              class="cap-img"
              title="点击刷新验证码"
              alt="验证码"
              @click="loadCaptcha"
            />
            <button v-else type="button" class="btn btn-soft btn-sm" @click="loadCaptcha">加载</button>
          </div>
        </div>

        <button type="submit" class="btn btn-primary" style="width:100%;margin-top:8px" :disabled="loading">
          {{ loading ? '提交中...' : mode === 'login' ? '立即登录' : '注册并登录' }}
        </button>
      </form>

      <div v-if="showDemo" class="demo">
        <div class="muted" style="font-size:12px;margin-bottom:8px">演示普通用户（密码统一 <code>123456</code>）</div>
        <button class="btn btn-outline btn-sm" @click="fill('xiaonuan')">爪爪小暖：xiaonuan</button>
        <button class="btn btn-outline btn-sm" @click="fill('ajie')">阿杰：ajie</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BrandLogo from '@/components/BrandLogo.vue'
import { useUserStore } from '@/stores/user'
import http, { toast } from '@/api/http'
import { syncCityFromUser } from '@/utils/city'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const mode = ref('login')
const loading = ref(false)
const captchaImg = ref('')
const showDemo = import.meta.env.DEV || import.meta.env.VITE_ENABLE_DEMO === 'true'
const form = reactive({
  username: showDemo ? 'xiaonuan' : '',
  password: '',
  confirmPassword: '',
  nickname: '',
  captchaId: '',
  captchaCode: '',
})

async function loadCaptcha() {
  const data = await http.get('/api/auth/captcha')
  form.captchaId = data.captchaId
  captchaImg.value = data.imageBase64
  form.captchaCode = ''
}

function switchMode(m) {
  mode.value = m
  form.password = ''
  form.confirmPassword = ''
  if (m === 'register') {
    if (form.username === 'xiaonuan') form.username = ''
    loadCaptcha()
  }
}

function fill(u) { mode.value = 'login'; form.username = u; form.password = '123456' }

async function onSubmit() {
  if (!form.username.trim() || !form.password) return toast('请填写用户名和密码')
  if (mode.value === 'register') {
    if (form.password !== form.confirmPassword) return toast('两次输入的密码不一致')
    if (!form.captchaCode.trim()) return toast('请输入图片验证码')
  }
  loading.value = true
  try {
    const url = mode.value === 'login' ? '/api/auth/login-password' : '/api/auth/register'
    const data = await http.post(url, form)
    userStore.token = data.token
    userStore.user = data
    localStorage.setItem('zz_web_token', data.token)
    localStorage.setItem('zz_web_user', JSON.stringify(data))
    await userStore.fetchMe()
    syncCityFromUser(userStore.user)
    toast(mode.value === 'login' ? '欢迎回到爪爪星球！' : '注册成功！')
    const redir = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/') && !route.query.redirect.startsWith('//')
      ? route.query.redirect : '/'
    router.push(redir)
  } catch {
    if (mode.value === 'register') loadCaptcha()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap { display: flex; justify-content: center; padding: 48px 20px; }
.login-box { width: 100%; max-width: 420px; padding: 32px; text-align: center; }
h2 { margin: 0; font-size: 22px; }
.mode-tabs {
  display: grid; grid-template-columns: 1fr 1fr; background: var(--color-bg-subtle);
  border-radius: 999px; padding: 3px; margin-bottom: 18px;
}
.mtab {
  border: none; background: transparent; padding: 8px 0; border-radius: 999px;
  font-size: 13px; color: var(--color-text-secondary); cursor: pointer; font-weight: 600;
}
.mtab.active { background: #fff; color: var(--color-primary); box-shadow: var(--shadow-xs); }
.field { text-align: left; margin-bottom: 13px; }
.field label { display: block; font-size: 13px; color: var(--color-text-secondary); margin-bottom: 5px; }
.cap-row { display: flex; align-items: center; gap: 10px; }
.cap-img {
  width: 120px; height: 40px; border-radius: 8px; border: 1px solid var(--color-border-strong);
  cursor: pointer; flex-shrink: 0;
}
.demo { margin-top: 20px; padding-top: 14px; border-top: 1px dashed var(--color-border-default); display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; }
.demo code { background: var(--color-bg-subtle); padding: 1px 6px; border-radius: 4px; color: var(--color-text-primary); }
</style>
