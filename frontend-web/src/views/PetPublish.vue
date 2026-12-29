<template>
  <div class="container">
    <div class="muted crumb">
      <router-link to="/pets">宠物领养</router-link> / <router-link to="/my-pets">我的发布</router-link> / <strong>{{ isEdit ? '编辑送养' : '发布送养' }}</strong>
    </div>

    <div class="publish-grid">
      <div class="card form-card">
        <h2 style="margin:0 0 4px">{{ isEdit ? '编辑送养信息' : '发布宠物送养' }}</h2>
        <p class="muted" style="font-size:13px;margin:0 0 16px">提交后由管理员审核，审核通过后才会在宠物领养大厅公开展示。</p>

        <div v-if="rejectReason" class="reject-box">⚠️ 上次审核未通过：{{ rejectReason }}。修改保存后将重新提交审核。</div>

        <div class="f-grid">
          <label>宠物昵称 *
            <input v-model="form.name" class="input" maxlength="32" placeholder="例如：橘子" />
          </label>
          <label>物种 *
            <select v-model="form.species" class="select">
              <option value="猫">猫</option>
              <option value="狗">狗</option>
              <option value="其他">其他</option>
            </select>
          </label>
          <label>品种
            <input v-model="form.breed" class="input" maxlength="32" placeholder="例如：中华田园猫" />
          </label>
          <label>性别
            <select v-model.number="form.gender" class="select">
              <option :value="1">公</option>
              <option :value="2">母</option>
              <option :value="0">未知</option>
            </select>
          </label>
          <label>月龄
            <input v-model.number="form.ageMonth" type="number" class="input" min="0" max="360" placeholder="如 6" />
          </label>
          <label>体型
            <select v-model="form.size" class="select">
              <option value="小">小</option>
              <option value="中">中</option>
              <option value="大">大</option>
            </select>
          </label>
          <label>归属救助站 *
            <select v-model.number="form.shelterId" class="select" :disabled="isEdit && submissionStatus !== 2 && !!form.shelterId">
              <option :value="null" disabled>请选择负责审核的救助站</option>
              <option v-for="s in shelters" :key="s.id" :value="s.id">{{ s.name }}（{{ s.address || '地址未填' }}）</option>
            </select>
          </label>
          <label>所在城市
            <select v-model="form.city" class="select">
              <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
                <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
              </optgroup>
            </select>
          </label>
          <div class="chk-field">
            <span>医疗情况</span>
            <div class="chk-row">
              <label class="chk"><input v-model="form.vaccinated" type="checkbox" :true-value="1" :false-value="0" /> 已免疫</label>
              <label class="chk"><input v-model="form.neutered" type="checkbox" :true-value="1" :false-value="0" /> 已绝育</label>
              <label class="chk"><input v-model="form.dewormed" type="checkbox" :true-value="1" :false-value="0" /> 已驱虫</label>
            </div>
          </div>
          <label>健康描述
            <input v-model="form.health" class="input" maxlength="200" placeholder="例如：健康，已驱虫" />
          </label>
          <label>性格特点
            <input v-model="form.personality" class="input" maxlength="200" placeholder="例如：亲人、爱撒娇" />
          </label>
        </div>

        <div class="field-block">
          <span class="f-label">宠物照片 <small class="muted">最多 6 张，第一张作为封面</small></span>
          <div class="pub-imgs">
            <div v-for="(img, i) in form.images" :key="img" class="pub-img" :class="{ cover: i === 0 }">
              <img :src="img" alt="" />
              <span class="pub-del" @click="removeImage(i)">×</span>
              <span class="pub-cover">{{ i === 0 ? '封面' : '' }}</span>
            </div>
            <label v-if="form.images.length < 6" class="add-pic-slot" :class="{ disabled: uploading }">
              <input type="file" accept="image/*" multiple hidden :disabled="uploading" @change="onPickImages" />
              <span class="add-ic">＋</span>
              <small>{{ uploading ? '上传中…' : '添加照片' }}</small>
            </label>
          </div>
        </div>

        <div class="field-block">
          <span class="f-label">送养故事</span>
          <textarea v-model="form.story" class="textarea" rows="4" maxlength="2000" placeholder="介绍一下它的经历、生活习惯和送养原因"></textarea>
        </div>

        <div class="form-actions">
          <router-link to="/my-pets" class="btn btn-outline">取消</router-link>
          <button class="btn btn-primary" :disabled="submitting || uploading" @click="submit">
            {{ submitting ? '提交中...' : (isEdit ? '保存并重新提交审核' : '提交送养申请') }}
          </button>
        </div>
      </div>

      <aside class="card tips-card">
        <h3 style="margin-top:0">审核流程</h3>
        <ol class="tips-list">
          <li>填写宠物信息并提交，状态变为「待审核」。</li>
          <li>管理员在后台审核，通过后会正式发布到宠物领养大厅，并归属到对应救助站。</li>
          <li>若被驳回，会收到站内信说明原因，可按原因修改后重新提交。</li>
          <li>审核通过后，领养人提交的领养申请由归属救助站处理。</li>
        </ol>
        <div class="tips-note">提示：信息真实、照片清晰、送养原因明确，审核通过更快。</div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { CITY_GROUPS } from '@/utils/cities'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isEdit = !!route.query.id
const uploading = ref(false)
const submitting = ref(false)
const submissionStatus = ref(null)
const rejectReason = ref('')
const shelters = ref([])
const savedSnapshot = ref('')
const savedDone = ref(false)

const form = reactive({
  name: '', species: '猫', breed: '', gender: 1, ageMonth: null, size: '中',
  city: '上海', shelterId: null, vaccinated: 1, neutered: 0, dewormed: 1,
  health: '', personality: '', story: '', images: [],
})

onMounted(async () => {
  try {
    shelters.value = await http.get('/api/shelters') || []
    const city = (userStore.user?.city || '').replace(/市$/, '')
    form.shelterId = shelters.value.find((s) => (s.address || '').replace(/市/g, '').includes(city))?.id || shelters.value[0]?.id || null
  } catch { /* ignore */ }
  if (!userStore.isLoggedIn) {
    toast('请先登录后再发布')
    router.replace(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
    return
  }
  if (!isEdit) {
    const city = (userStore.user?.city || '').replace(/市$/, '')
    if (city) form.city = city
    savedSnapshot.value = JSON.stringify(form)
    return
  }
  try {
    const d = await http.get(`/api/pet-submissions/${route.query.id}`)
    if (d.status !== 0 && d.status !== 2) {
      toast('该申请当前不可修改')
      router.replace('/my-pets')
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
    savedSnapshot.value = JSON.stringify(form)
  } catch (e) {
    router.replace('/my-pets')
  }
})

onBeforeRouteLeave(() => {
  if (savedDone.value || !savedSnapshot.value) return true
  if (JSON.stringify(form) === savedSnapshot.value) return true
  return window.confirm('当前有未保存的送养信息，确定要离开吗？')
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
    savedDone.value = true
    router.replace('/my-pets')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.crumb { font-size: 13px; margin: 14px 0; }
.publish-grid { display: grid; grid-template-columns: 1.5fr 1fr; gap: 20px; align-items: start; margin-bottom: 30px; }
.form-card { padding: 24px; }
.tips-card { padding: 22px; position: sticky; top: 88px; }
.tips-list { margin: 0; padding-left: 18px; font-size: 13px; line-height: 1.9; color: var(--color-text-secondary); }
.tips-note { margin-top: 14px; padding: 10px 12px; border-radius: 10px; background: var(--color-primary-soft); color: #8a5a20; font-size: 12px; line-height: 1.6; }
.reject-box { margin-bottom: 14px; padding: 10px 12px; border-radius: 10px; background: #FDECEC; color: #B23B35; font-size: 13px; line-height: 1.6; }
.f-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.f-grid label, .chk-field { display: flex; flex-direction: column; gap: 5px; font-size: 13px; color: var(--color-text-secondary); }
.chk-field > span { font-size: 13px; color: var(--color-text-secondary); }
.chk-row { display: flex; gap: 14px; align-items: center; height: 40px; }
.chk { display: flex !important; flex-direction: row !important; align-items: center; gap: 5px; font-size: 13px; color: var(--color-text-primary); }
.field-block { margin-top: 16px; display: flex; flex-direction: column; gap: 6px; }
.f-label { font-size: 13px; color: var(--color-text-secondary); }
.f-label small { font-size: 11px; margin-left: 4px; }
.pub-imgs { display: flex; flex-wrap: wrap; gap: 10px; }
.pub-img { position: relative; width: 92px; height: 92px; border-radius: 12px; overflow: hidden; border: 2px solid transparent; }
.pub-img.cover { border-color: var(--color-primary); }
.pub-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pub-del { position: absolute; top: 3px; right: 3px; width: 20px; height: 20px; line-height: 18px; text-align: center; border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff; cursor: pointer; font-size: 14px; }
.pub-cover { position: absolute; left: 0; right: 0; bottom: 0; padding: 2px 0; text-align: center; background: var(--color-primary); color: #fff; font-size: 10px; font-weight: 700; }
.pub-cover:empty { display: none; }
.add-pic-slot { width: 92px; height: 92px; border-radius: 12px; border: 1.5px dashed #f4cfa9; background: #FFF8F0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; cursor: pointer; color: var(--color-primary); font-size: 12px; }
.add-pic-slot.disabled { opacity: .6; }
.add-ic { font-size: 22px; line-height: 1; }
.form-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 20px; }
@media (max-width: 960px) { .publish-grid { grid-template-columns: 1fr; } .f-grid { grid-template-columns: 1fr; } .tips-card { position: static; } }
</style>
