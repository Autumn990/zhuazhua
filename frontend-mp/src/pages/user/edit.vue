<template>
  <div class="mp-page">
    <div class="av-center">
      <div class="av-big">{{ (form.nickname || '爪').slice(0, 1) }}<span class="cam-dot">📷</span></div>
      <div class="muted" style="font-size:12px;margin-top:8px">点击更换头像</div>
    </div>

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

    <button class="mp-btn mp-btn-primary" style="margin-top:16px" @click="save">保存修改</button>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { getUser, toast } from '@/utils/request'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'
import { syncCityFromUser } from '@/utils/city'

const router = useRouter()
const phone = ref('')
const form = reactive({ nickname: '', city: '', bio: '' })

onMounted(async () => {
  const me = await http.get('/api/user/me')
  phone.value = me.phone || ''
  Object.assign(form, { nickname: me.nickname || '', city: normalizeCity(me.city) || '', bio: me.bio || '' })
})
async function save() {
  await http.put('/api/user/me', form)
  const u = getUser()
  if (u) {
    u.city = form.city
    localStorage.setItem('zz_mp_user', JSON.stringify(u))
  }
  syncCityFromUser({ city: form.city })
  toast('资料已保存')
  router.back()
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
