<template>
  <div class="mp-page">
    <label class="av-center" style="cursor:pointer">
      <input type="file" accept="image/*" hidden @change="onPickAvatar" />
      <div class="av-big">
        <img v-if="form.avatar" :src="form.avatar" alt="" style="width:100%;height:100%;object-fit:cover;border-radius:50%" />
        <span v-else>{{ (form.nickname || '爪').slice(0, 1) }}</span>
        <span class="cam-dot">📷</span>
      </div>
      <div class="muted" style="font-size:12px;margin-top:8px">点击更换头像</div>
    </label>

    <div class="mp-card form-card">
      <div class="f-row"><span>昵称</span><input v-model="form.nickname" class="f-in" /></div>
      <div class="f-row">
        <span>所在城市</span>
        <select v-model="form.city" class="f-in f-sel" aria-label="选择所在城市">
          <option value="">请选择城市</option>
          <option v-if="form.city && !ALL_CITIES.includes(form.city)" :value="form.city">{{ form.city }}</option>
          <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
            <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
          </optgroup>
        </select>
      </div>
      <div class="f-row"><span>个人简介</span><input v-model="form.bio" class="f-in" placeholder="介绍一下自己" /></div>
      <div class="f-row" style="border-bottom:none">
        <span>联系方式</span>
        <span class="muted" style="font-size:13px">{{ phone || '未绑定' }} <span class="mp-tag green" style="margin-left:4px">已保护</span></span>
      </div>
    </div>

    <button class="mp-btn mp-btn-primary" style="margin-top:16px" :disabled="saving" @click="save">
      {{ saving ? '保存中...' : '保存修改' }}
    </button>

    <div class="mp-card form-card" style="margin-top:16px">
      <div class="f-row" style="font-weight:700"><span>修改登录密码</span></div>
      <div class="f-row"><span>原密码</span><input v-model="pwdForm.oldPassword" type="password" class="f-in" placeholder="请输入原密码" /></div>
      <div class="f-row"><span>新密码</span><input v-model="pwdForm.newPassword" type="password" class="f-in" placeholder="6~32 位" /></div>
      <div class="f-row" style="border-bottom:none"><span>确认密码</span><input v-model="pwdForm.confirmPassword" type="password" class="f-in" placeholder="再次输入新密码" /></div>
    </div>
    <button class="mp-btn mp-btn-outline" style="margin-top:12px" :disabled="pwdSaving" @click="changePwd">
      {{ pwdSaving ? '提交中...' : '修改密码并重新登录' }}
    </button>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { clearAuth, getUser, toast } from '@/utils/request'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'
import { syncCityFromUser } from '@/utils/city'
import { resetUnread } from '@/utils/unread'

const router = useRouter()
const phone = ref('')
const saving = ref(false)
const pwdSaving = ref(false)
const form = reactive({ nickname: '', avatar: '', city: '', bio: '' })
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

onMounted(async () => {
  const me = await http.get('/api/user/me')
  phone.value = me.phone || ''
  Object.assign(form, { nickname: me.nickname || '', avatar: me.avatar || '', city: normalizeCity(me.city) || '', bio: me.bio || '' })
})
async function onPickAvatar(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.size > 5 * 1024 * 1024) return toast('头像不能超过 5MB')
  const fd = new FormData()
  fd.append('file', file)
  form.avatar = await http.post('/api/upload', fd)
  toast('头像已上传，请点击保存修改')
}
async function save() {
  if (saving.value) return
  if (!form.nickname.trim()) return toast('昵称不能为空')
  saving.value = true
  try {
    await http.put('/api/user/me', form)
    const u = getUser()
    if (u) {
      u.nickname = form.nickname.trim()
      u.avatar = form.avatar
      u.city = form.city
      localStorage.setItem('zz_mp_user', JSON.stringify(u))
    }
    syncCityFromUser({ city: form.city })
    toast('资料已保存')
    router.back()
  } finally {
    saving.value = false
  }
}
async function changePwd() {
  if (pwdSaving.value) return
  if (!pwdForm.oldPassword || !pwdForm.newPassword || !pwdForm.confirmPassword) {
    return toast('请完整填写密码信息')
  }
  if (pwdForm.newPassword.length < 6 || pwdForm.newPassword.length > 32) {
    return toast('新密码长度需在 6~32 位之间')
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    return toast('两次输入的新密码不一致')
  }
  pwdSaving.value = true
  try {
    await http.post('/api/user/password', pwdForm)
    clearAuth()
    resetUnread()
    toast('密码已修改，请重新登录')
    router.replace('/pages/user/login')
  } finally {
    pwdSaving.value = false
  }
}
</script>

<style scoped>
.av-center { display: flex; flex-direction: column; align-items: center; padding: 18px 0 22px; }
.av-big {
  position: relative; width: 84px; height: 84px; border-radius: 50%; background: #fff; border: 3px solid #fff;
  box-shadow: var(--shadow-md); display: flex; align-items: center; justify-content: center;
  font-size: 32px; font-weight: 700; color: var(--color-primary-active);
}
.cam-dot {
  position: absolute; right: -2px; bottom: 0; width: 26px; height: 26px; border-radius: 50%;
  background: var(--color-primary); color: #fff; font-size: 13px; display: flex; align-items: center; justify-content: center; border: 2px solid #fff;
}
.form-card { padding: 4px 14px; }
.f-row { display: flex; align-items: center; justify-content: space-between; padding: 14px 0; border-bottom: 1px solid var(--color-border-default); gap: 12px; font-size: 14px; }
.f-in { flex: 1; border: none; outline: none; text-align: right; color: var(--color-text-secondary); background: transparent; font-size: 14px; }
.f-sel { text-align: right; text-align-last: right; min-width: 0; }
</style>
