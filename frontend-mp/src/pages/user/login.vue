<template>
  <div class="mp-page login-page">
    <div class="mp-card login-card">
      <div class="logo-wrap">
        <BrandLogo :size="72" />
      </div>
      <h2 class="brand-h">爪爪星球</h2>
      <p class="muted slogan">让每一份相遇，都成为温暖的开始。</p>

      <div class="mode-tabs">
        <button type="button" class="mtab" :class="{ active: mode === 'login' }" @click="switchMode('login')">登录</button>
        <button type="button" class="mtab" :class="{ active: mode === 'register' }" @click="switchMode('register')">注册</button>
      </div>

      <form @submit.prevent="submit">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" class="mp-input" placeholder="请输入用户名（3-20位字母/数字）" autocomplete="username" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>名称（可选）</label>
          <input v-model="form.nickname" class="mp-input" placeholder="例如：温暖铲屎官" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" class="mp-input" placeholder="请输入密码（至少6位）" :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>确认密码</label>
          <input v-model="form.confirmPassword" type="password" class="mp-input" placeholder="请再次输入密码" autocomplete="new-password" />
        </div>
        <div v-if="mode === 'register'" class="field">
          <label>图片验证码</label>
          <div class="cap-row">
            <input v-model="form.captchaCode" class="mp-input" maxlength="4" placeholder="输入右侧字符" />
            <img
              v-if="captchaImg"
              :src="captchaImg"
              class="cap-img"
              title="点击刷新验证码"
              alt="验证码"
              @click="loadCaptcha"
            />
            <button v-else type="button" class="mp-btn mp-btn-soft mp-btn-sm" @click="loadCaptcha">加载</button>
          </div>
          <div class="muted" style="font-size:11px;margin-top:4px">看不清？点击图片刷新验证码</div>
        </div>

        <button type="submit" class="mp-btn mp-btn-primary" style="margin-top:8px" :disabled="loading">
          {{ loading ? '提交中...' : mode === 'login' ? '立即登录' : '注册并登录' }}
        </button>
      </form>

      <div v-if="showDemo" class="demo-box">
        <span>演示账号：<code>xiaonuan</code></span>
        <span>密码：<code>123456</code></span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import BrandLogo from '@/components/BrandLogo.vue'
import http, { setAuth, toast } from '@/utils/request'
import { syncCityFromUser } from '@/utils/city'

const router = useRouter()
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
  } else if (showDemo && !form.username) {
    form.username = 'xiaonuan'
  }
}

async function submit() {
  if (!form.username.trim() || !form.password) return toast('请填写用户名和密码')
  if (mode.value === 'register') {
    if (form.password !== form.confirmPassword) return toast('两次输入的密码不一致')
    if (!form.captchaCode.trim()) return toast('请输入图片验证码')
  }
  loading.value = true
  try {
    const url = mode.value === 'login' ? '/api/auth/login-password' : '/api/auth/register'
    const data = await http.post(url, form)
    setAuth(data)
    let merged = data
    try {
      const me = await http.get('/api/user/me', { silent: true })
      if (me) {
        merged = { ...data, ...me, token: data.token, userId: me.id ?? data.userId }
        setAuth(merged)
      }
    } catch { /* ignore */ }
    syncCityFromUser(merged)
    toast(mode.value === 'login' ? '登录成功' : '注册成功，已自动登录')
    router.replace('/pages/user/profile')
  } catch {
    if (mode.value === 'register') loadCaptcha()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { padding-top: 18px; }
.login-card { padding: 24px 20px 22px; border-radius: 20px; }
.logo-wrap { display: flex; justify-content: center; margin-bottom: 6px; }
.brand-h { text-align: center; margin: 0 0 4px; font-size: 22px; font-weight: 800; color: var(--color-text-primary); }
.slogan { text-align: center; font-size: 12px; margin: 0 0 16px; }
.mode-tabs {
  display: grid; grid-template-columns: 1fr 1fr; background: var(--color-bg-subtle);
  border-radius: 999px; padding: 3px; margin-bottom: 16px;
}
.mtab {
  border: none; background: transparent; padding: 7px 0; border-radius: 999px;
  font-size: 13px; color: var(--color-text-secondary); cursor: pointer; font-weight: 600;
}
.mtab.active { background: #fff; color: var(--color-primary); box-shadow: var(--shadow-xs); }
.field { margin-bottom: 11px; }
.field label { display: block; font-size: 12px; color: var(--color-text-secondary); margin-bottom: 4px; font-weight: 500; }
.cap-row { display: flex; align-items: center; gap: 8px; }
.cap-img {
  width: 116px; height: 40px; border-radius: 8px; border: 1px solid var(--color-border-strong);
  cursor: pointer; flex-shrink: 0; background: #fff;
}
.demo-box {
  margin-top: 14px; padding-top: 12px; border-top: 1px dashed var(--color-border-default);
  display: flex; justify-content: center; gap: 16px; font-size: 12px; color: var(--color-text-muted);
}
.demo-box code { background: var(--color-bg-subtle); padding: 1px 6px; border-radius: 4px; color: var(--color-text-primary); }
</style>
