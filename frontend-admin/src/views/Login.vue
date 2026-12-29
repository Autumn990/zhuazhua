<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-head">
        <div style="display:flex;justify-content:center;margin-bottom:8px">
          <BrandLogo :size="64" />
        </div>
        <h1>爪爪星球 · 管理后台</h1>
        <p>让每一份相遇，都成为温暖的开始。</p>
      </div>

      <el-form :model="form" label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="管理员用户名">
          <el-input v-model="form.username" placeholder="请输入管理员用户名" size="large" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" size="large" />
        </el-form-item>
        <el-button type="primary" size="large" class="submit-btn" :loading="loading" native-type="submit">
          登录后台
        </el-button>
      </el-form>

      <div v-if="showDemo" class="demo-tips">
        <div class="demo-title">演示管理员账号（点击自动填入，默认密码 123456）</div>
        <div class="demo-row">
          <el-button size="small" type="warning" plain @click="fill('platform_admin')">平台超管：platform_admin</el-button>
          <el-button size="small" plain @click="fill('admin1')">上海·阳光站：admin1</el-button>
          <el-button size="small" plain @click="fill('admin2')">上海·暖心站：admin2</el-button>
          <el-button size="small" plain @click="fill('nuanzhua_bj')">北京·暖爪：nuanzhua_bj</el-button>
          <el-button size="small" plain @click="fill('zhujiang_gz')">广州·珠江：zhujiang_gz</el-button>
          <el-button size="small" plain @click="fill('rongcheng_cd')">成都·蓉城：rongcheng_cd</el-button>
          <el-button size="small" plain @click="fill('xihu_hz')">杭州·西湖：xihu_hz</el-button>
          <el-button size="small" plain @click="fill('jiangcheng_wh')">武汉·江城：jiangcheng_wh</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BrandLogo from '@/components/BrandLogo.vue'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const showDemo = import.meta.env.DEV || import.meta.env.VITE_ENABLE_DEMO === 'true'
if (showDemo) form.username = 'admin1'

function fill(u) { form.username = u; form.password = '123456' }

async function onSubmit() {
  if (!form.username || !form.password) return ElMessage.warning('请填写用户名和密码')
  loading.value = true
  try {
    const data = await http.post('/api/auth/login-password', form, { silent: true })
    if (data.role !== 'SHELTER_ADMIN' && data.role !== 'PLATFORM_ADMIN') {
      await http.post('/api/auth/logout', null, { headers: { Authorization: data.token }, silent: true }).catch(() => {})
      throw new Error('该账号不是管理员，请使用管理员账号登录')
    }
    auth.token = data.token
    auth.user = data
    localStorage.setItem('zz_admin_token', data.token)
    localStorage.setItem('zz_admin_user', JSON.stringify(data))
    await auth.fetchShelter()
    ElMessage.success('登录成功')
    router.push(data.role === 'PLATFORM_ADMIN' ? '/platform/certs' : '/dashboard')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #F6F8F7 0%, #EAF2EC 55%, #FCE9D7 100%); padding: 24px;
}
.login-card {
  width: 420px; background: #fff; border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg); padding: 36px 32px 28px; border: 1px solid var(--color-border-default);
}
.brand-head { text-align: center; margin-bottom: 24px; }
.brand-head h1 { margin: 0 0 6px; font-size: 20px; }
.brand-head p { margin: 0; color: var(--color-text-secondary); font-size: 13px; }
.submit-btn { width: 100%; margin-top: 8px; }
.demo-tips {
  margin-top: 20px; padding-top: 16px; border-top: 1px dashed var(--color-border-default); text-align: center;
}
.demo-title { font-size: 12px; color: var(--color-text-muted); margin-bottom: 10px; }
.demo-row { display: flex; flex-wrap: wrap; justify-content: center; gap: 8px; }
.demo-row .el-button { margin-left: 0; }
</style>
