<template>
  <div class="mp-page">
    <div v-if="rejectReason" class="reject-box">⚠️ 上次审核未通过：{{ rejectReason }}。修改后将重新提交审核。</div>

    <div class="mp-card">
      <div class="sec-t">宠物照片 <span class="muted">最多 6 张，第一张为封面</span></div>
      <div class="pub-imgs">
        <div v-for="(img, i) in form.images" :key="img" class="pub-img" :class="{ cover: i === 0 }">
          <img :src="img" alt="" />
          <span class="pub-del" @click="removeImage(i)">×</span>
          <span class="pub-cover">{{ i === 0 ? '封面' : '' }}</span>
        </div>
        <label v-if="form.images.length < 6" class="add-pic-slot" :class="{ disabled: uploading }">
          <input type="file" accept="image/*" multiple hidden :disabled="uploading" @change="onPickImages" />
          <span style="font-size:22px;color:var(--color-primary)">📷</span>
          <small style="color:var(--color-primary);font-size:11px">{{ uploading ? '上传中…' : '+ 添加照片' }}</small>
        </label>
      </div>
      <div class="muted" style="font-size:11px;margin-top:6px">已选 {{ form.images.length }}/6 张</div>
    </div>

    <div class="mp-card">
      <div class="f-item"><label>宠物昵称 *</label><input v-model="form.name" class="mp-input" maxlength="32" placeholder="例如：橘子" /></div>
      <div class="f-row">
        <div class="f-item"><label>物种 *</label>
          <select v-model="form.species" class="mp-select">
            <option value="猫">猫</option>
            <option value="狗">狗</option>
            <option value="其他">其他</option>
          </select>
        </div>
        <div class="f-item"><label>性别</label>
          <select v-model.number="form.gender" class="mp-select">
            <option :value="1">公</option>
            <option :value="2">母</option>
            <option :value="0">未知</option>
          </select>
        </div>
      </div>
      <div class="f-row">
        <div class="f-item"><label>品种</label><input v-model="form.breed" class="mp-input" maxlength="32" placeholder="例如：中华田园猫" /></div>
        <div class="f-item"><label>月龄</label><input v-model.number="form.ageMonth" type="number" class="mp-input" min="0" max="360" placeholder="如 6" /></div>
      </div>
      <div class="f-row">
        <div class="f-item"><label>体型</label>
          <select v-model="form.size" class="mp-select">
            <option value="小">小</option>
            <option value="中">中</option>
            <option value="大">大</option>
          </select>
        </div>
        <div class="f-item"><label>所在城市</label>
          <select v-model="form.city" class="mp-select" aria-label="选择所在城市">
            <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
              <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
            </optgroup>
          </select>
        </div>
      </div>
      <div class="f-item"><label>归属救助站 *</label>
        <select v-model.number="form.shelterId" class="mp-select" :disabled="isEdit && submissionStatus !== 2 && !!form.shelterId">
          <option :value="null" disabled>请选择负责审核的救助站</option>
          <option v-for="s in shelters" :key="s.id" :value="s.id">{{ s.name }}（{{ s.address || '地址未填' }}）</option>
        </select>
      </div>
      <div class="f-item"><label>医疗情况</label>
        <div class="chk-row">
          <label class="chk"><input v-model="form.vaccinated" type="checkbox" :true-value="1" :false-value="0" /> 已免疫</label>
          <label class="chk"><input v-model="form.neutered" type="checkbox" :true-value="1" :false-value="0" /> 已绝育</label>
          <label class="chk"><input v-model="form.dewormed" type="checkbox" :true-value="1" :false-value="0" /> 已驱虫</label>
        </div>
      </div>
      <div class="f-item"><label>健康描述</label><input v-model="form.health" class="mp-input" maxlength="200" placeholder="例如：健康，已驱虫" /></div>
      <div class="f-item"><label>性格特点</label><input v-model="form.personality" class="mp-input" maxlength="200" placeholder="例如：亲人、爱撒娇" /></div>
      <div class="f-item"><label>送养故事</label><textarea v-model="form.story" class="mp-textarea" rows="4" maxlength="2000" placeholder="介绍一下它的经历、生活习惯和送养原因"></textarea></div>
    </div>

    <div class="pub-note">提交后需管理员审核，审核通过后才会在宠物领养大厅公开展示；你可以在「我的发布」查看审核进度。</div>
    <button class="mp-btn mp-btn-primary" :disabled="submitting || uploading" @click="submit">
      {{ submitting ? '提交中...' : (isEdit ? '保存并重新提交审核' : '提交送养申请') }}
    </button>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'

const route = useRoute()
const router = useRouter()
const isEdit = !!route.query.id
const uploading = ref(false)
const submitting = ref(false)
const submissionStatus = ref(null)
const rejectReason = ref('')
const shelters = ref([])

const userCity = normalizeCity(getUser()?.city)
const form = reactive({
  name: '', species: '猫', breed: '', gender: 1, ageMonth: null, size: '中',
  city: ALL_CITIES.includes(userCity) ? userCity : '上海', shelterId: null,
  vaccinated: 1, neutered: 0, dewormed: 1,
  health: '', personality: '', story: '', images: [],
})

onMounted(async () => {
  try {
    shelters.value = await http.get('/api/shelters') || []
    form.shelterId = shelters.value.find((s) => (s.address || '').replace(/市/g, '').includes(userCity))?.id || shelters.value[0]?.id || null
  } catch { /* ignore */ }
  if (!getToken()) {
    toast('请先登录后再发布')
    router.replace('/pages/user/login')
    return
  }
  if (!isEdit) return
  try {
    const d = await http.get(`/api/pet-submissions/${route.query.id}`)
    if (d.status !== 0 && d.status !== 2) {
      toast('该申请当前不可修改')
      router.replace('/pages/user/my-pets')
      return
    }
    submissionStatus.value = d.status
    Object.assign(form, {
      name: d.name, shelterId: d.shelterId ?? null, species: d.species || '猫', breed: d.breed || '', gender: d.gender ?? 0,
      ageMonth: d.ageMonth ?? null, size: d.size || '中', city: d.city || form.city,
      vaccinated: d.vaccinated ? 1 : 0, neutered: d.neutered ? 1 : 0, dewormed: d.dewormed ? 1 : 0,
      health: d.health || '', personality: d.personality || '', story: d.story || '',
      images: d.images && d.images.length ? [...d.images] : (d.cover ? [d.cover] : []),
    })
    rejectReason.value = d.status === 2 ? (d.rejectReason || '') : ''
  } catch (e) {
    router.replace('/pages/user/my-pets')
  }
})

async function onPickImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  const remain = 6 - form.images.length
  if (remain <= 0) return toast('最多上传 6 张图片')
  if (files.length > remain) toast(`最多上传 6 张图片，已为你选取前 ${remain} 张`)
  uploading.value = true
  try {
    for (const file of files.slice(0, remain)) {
      if (file.type && !file.type.startsWith('image/')) { toast('仅支持图片文件'); continue }
      if (file.size > 5 * 1024 * 1024) { toast('单张图片不能超过 5MB'); continue }
      const fd = new FormData()
      fd.append('file', file)
      const url = await http.post('/api/upload', fd)
      form.images.push(url)
    }
  } finally {
    uploading.value = false
  }
}

function removeImage(i) {
  form.images.splice(i, 1)
}

async function submit() {
  const name = (form.name || '').trim()
  if (!name) return toast('请填写宠物昵称')
  if (!form.species) return toast('请选择宠物物种')
  if (!isEdit && !form.shelterId) return toast('请选择负责审核的救助站')
  if (form.ageMonth !== null && form.ageMonth !== '' && (Number(form.ageMonth) < 0 || Number(form.ageMonth) > 360)) {
    return toast('月龄需在 0–360 之间')
  }
  if (uploading.value) return toast('图片上传中，请稍候')
  submitting.value = true
  try {
    const payload = {
      ...form,
      name,
      ageMonth: form.ageMonth === '' || form.ageMonth === null ? null : Number(form.ageMonth),
      images: form.images,
      cover: form.images[0] || '',
    }
    if (isEdit) {
      await http.put(`/api/pet-submissions/${route.query.id}`, payload)
      toast('已保存并重新提交审核')
    } else {
      await http.post('/api/pet-submissions', payload)
      toast('已提交，等待管理员审核')
    }
    router.replace('/pages/user/my-pets')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.reject-box {
  margin-bottom: 12px; padding: 10px 12px; border-radius: 12px; font-size: 12px; line-height: 1.6;
  background: #FDECEC; color: #B23B35; border: 1px solid #f5c9c6;
}
.sec-t { font-size: 13px; font-weight: 700; margin-bottom: 8px; }
.sec-t .muted { font-weight: 400; font-size: 11px; margin-left: 4px; }
.pub-imgs { display: flex; flex-wrap: wrap; gap: 8px; }
.pub-img { position: relative; width: 82px; height: 82px; border-radius: 12px; overflow: hidden; border: 2px solid transparent; }
.pub-img.cover { border-color: var(--color-primary); }
.pub-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pub-del {
  position: absolute; top: 2px; right: 2px; width: 20px; height: 20px; line-height: 18px; text-align: center;
  border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff; font-size: 14px;
}
.pub-cover {
  position: absolute; left: 0; right: 0; bottom: 0; padding: 2px 0; text-align: center;
  background: var(--color-primary); color: #fff; font-size: 10px; font-weight: 700;
}
.pub-cover:empty { display: none; }
.add-pic-slot {
  width: 82px; height: 82px; border-radius: 12px; border: 1.5px dashed #f4cfa9; background: #FFF8F0;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px;
}
.add-pic-slot.disabled { opacity: .6; }
.f-item { margin-bottom: 10px; }
.f-item label { display: block; font-size: 12px; color: var(--color-text-secondary); margin-bottom: 4px; }
.f-row { display: flex; gap: 10px; }
.f-row .f-item { flex: 1; min-width: 0; }
.chk-row { display: flex; gap: 16px; padding: 4px 0; }
.chk { display: flex !important; align-items: center; gap: 5px; font-size: 13px !important; color: var(--color-text-primary) !important; margin: 0 !important; }
.pub-note { font-size: 11px; color: var(--color-text-muted); line-height: 1.6; margin: 2px 4px 10px; }
</style>
