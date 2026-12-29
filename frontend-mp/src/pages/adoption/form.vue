<template>
  <div class="mp-page">
    <div class="mp-card">
      <div style="font-weight:700;margin-bottom:10px">申请领养：{{ petName || `宠物 #${petId}` }}</div>
      <div class="f-item"><label>真实姓名</label><input v-model="form.realName" class="mp-input" /></div>
      <div class="f-item"><label>手机号</label><input v-model="form.phone" class="mp-input" maxlength="11" /></div>
      <div class="f-item"><label>职业</label><input v-model="form.occupation" class="mp-input" placeholder="如：设计师 / 学生" /></div>
      <div class="f-item"><label>所在城市</label>
        <select v-model="form.city" class="mp-select" aria-label="选择所在城市">
          <option value="" disabled>请选择城市</option>
          <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
            <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
          </optgroup>
        </select>
      </div>
      <div class="f-item"><label>居住条件</label>
        <select v-model="form.housing" class="mp-select">
          <option value="自有住房">自有住房</option>
          <option value="整租">整租</option>
          <option value="合租">合租</option>
        </select>
      </div>
      <div class="f-item"><label>养宠经验</label>
        <select v-model.number="form.hasExperience" class="mp-select">
          <option :value="1">有经验</option>
          <option :value="0">新手</option>
        </select>
      </div>
      <div class="f-item"><label>领养原因</label><textarea v-model="form.reason" class="mp-textarea" rows="4" placeholder="介绍一下您的养宠规划"></textarea></div>
      <label class="agree-row"><input v-model="form.familyAgree" type="checkbox" /> 同住家人已同意领养，并愿意接受救助站回访</label>
      <button class="mp-btn mp-btn-primary" style="margin-top:8px" :disabled="submitting" @click="submit">
        {{ submitting ? '提交中...' : '提交申请' }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getUser, toast } from '@/utils/request'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'

const route = useRoute()
const router = useRouter()
const petId = Number(route.query.petId || 0)
const petName = route.query.name || ''
const submitting = ref(false)
const userCity = normalizeCity(getUser()?.city)
const isPlainPhone = (v) => /^1[3-9]\d{9}$/.test(String(v || '').trim())
const form = reactive({
  realName: '', phone: isPlainPhone(getUser()?.phone) ? getUser().phone : '', occupation: '',
  city: ALL_CITIES.includes(userCity) ? userCity : '上海',
  housing: '自有住房', hasExperience: 1, familyAgree: false, reason: '',
})

async function submit() {
  if (submitting.value) return
  if (!form.realName || !form.phone || !form.city || !form.reason) return toast('请填写完整申请信息')
  if (!isPlainPhone(form.phone)) return toast('请填写正确的 11 位手机号')
  if (!form.familyAgree) return toast('请确认家人同意领养')
  submitting.value = true
  try {
    await http.post('/api/adoptions', { ...form, familyAgree: form.familyAgree ? 1 : 0, petId })
    toast('申请已提交')
    router.replace('/pages/adoption/progress')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.f-item { margin-bottom: 10px; }
.f-item label { display: block; font-size: 12px; color: var(--color-text-secondary); margin-bottom: 4px; }
.agree-row { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--color-text-secondary); margin: 4px 0 10px; }
</style>
