<template>
  <div class="container">
    <div class="muted" style="font-size:13px;margin-bottom:14px">
      <router-link to="/">首页</router-link> / <router-link to="/pets">宠物领养</router-link> / <strong>{{ pet?.name || '详情' }}</strong>
    </div>

    <div v-if="loading" class="empty-box">正在加载宠物详情...</div>
    <div v-else-if="loadError" class="empty-box">
      <div style="margin-bottom:10px">{{ loadError }}</div>
      <button class="btn btn-primary btn-sm" @click="load">重新加载</button>
    </div>
    <div v-else-if="pet" class="detail-grid">
      <div class="card gallery-card">
        <img :src="activeImg" :alt="pet.name" class="hero-img" @error="onImgErr" />
        <div v-if="gallery.length > 1" class="thumb-row">
          <img
            v-for="(img, i) in gallery"
            :key="img + i"
            :src="img"
            class="thumb-img"
            :class="{ active: i === activeIdx }"
            :alt="`${pet.name}-${i + 1}`"
            loading="lazy"
            @click="activeIdx = i"
            @error="onImgErr"
          />
        </div>
        <div class="muted" style="font-size:12px;margin-top:10px">✓ 已认证实拍 · {{ pet.shelterName || '公益救助站' }}拍摄</div>
      </div>

      <div class="card info-card">
        <div class="title-row">
          <h1>{{ pet.name }}</h1>
          <span class="tag" :class="pet.status === 0 ? 'tag-orange' : pet.status === 2 ? 'tag-green' : ''">
            {{ { 0: '待领养', 1: '审核中', 2: '已领养' }[pet.status] }}
          </span>
          <span v-if="pet.source === 1" class="tag tag-blue">个人送养</span>
        </div>
        <div class="muted" style="font-size:13px;margin-bottom:4px">编号：P{{ pet.id }} · {{ pet.personality || '亲人粘人' }}</div>
        <div v-if="pet.source === 1" class="muted" style="font-size:12px;margin-bottom:14px">💛 由 {{ pet.publisherName || '爱心用户' }} 发布送养</div>

        <div class="attr-2x2">
          <div class="a-box">{{ pet.breed || pet.species }}</div>
          <div class="a-box">{{ pet.ageMonth }} 个月</div>
          <div class="a-box">{{ pet.gender === 1 ? '公' : pet.gender === 2 ? '母' : '未知' }}</div>
          <div class="a-box">{{ pet.size || '中' }}体型</div>
        </div>

        <div class="health-box">
          <div style="font-weight:700;font-size:13px;margin-bottom:8px">健康档案</div>
          <div class="badge-row">
            <span class="tag tag-green" v-if="pet.neutered">✓ 已绝育</span>
            <span class="tag tag-green" v-if="pet.vaccinated">✓ 已免疫</span>
            <span class="tag tag-green" v-if="pet.dewormed">✓ 已驱虫</span>
          </div>
          <div class="secondary" style="font-size:12px;margin-top:6px">{{ pet.health || '已完成基础体检，健康状态良好。' }}</div>
        </div>

        <div class="shelter-box">
          <div style="font-weight:700">{{ pet.shelterName || '公益救助站' }} <span v-if="pet.shelterCertStatus === 2" class="tag tag-green" style="margin-left:6px">官方公益认证</span></div>
          <div class="muted" style="font-size:12px;margin-top:4px">{{ pet.shelterAddress || '请联系救助站核实地址' }} · 领养完全免费</div>
        </div>

        <button class="btn btn-primary" style="width:100%;margin-top:16px" :disabled="pet.status !== 0" @click="openApply">
          {{ pet.status === 0 ? '申请领养' : pet.status === 1 ? '审核中' : '已被领养' }}
        </button>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:10px">
          <button class="btn btn-outline btn-sm" :disabled="favLoading" @click="toggleFav">{{ faved ? '❤️ 已收藏' : '♡ 收藏' }}</button>
          <button class="btn btn-outline btn-sm" @click="noticeOpen = true">📜 领养须知</button>
        </div>
      </div>
    </div>

    <div v-if="pet" class="bottom-2col">
      <div class="card pad-box">
        <h3 style="margin-top:0">性格与救助经历</h3>
        <div class="secondary" style="line-height:1.8">{{ pet.story || '等待一个温暖的家。' }}</div>
      </div>
      <div class="card pad-box">
        <h3 style="margin-top:0">领养须知要点（v{{ notice?.versionNo || 1 }}）</h3>
        <pre class="notice-pre">{{ notice?.content || '领养需年满 20 周岁，科学喂养并接受救助站回访。' }}</pre>
      </div>
    </div>

    <div v-if="noticeOpen" class="modal-mask" @click.self="noticeOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">领养须知（v{{ notice?.versionNo }}）</h3>
        <pre class="notice-pre">{{ notice?.content || '暂无须知' }}</pre>
        <div style="text-align:right;margin-top:16px"><button class="btn btn-primary btn-sm" @click="noticeOpen = false">我已阅读</button></div>
      </div>
    </div>

    <div v-if="applyOpen" class="modal-mask" @click.self="applyOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">提交领养申请 · {{ pet?.name }}</h3>
        <div class="f-grid">
          <label>真实姓名 *<input v-model="form.realName" class="input" /></label>
          <label>手机号 *<input v-model="form.phone" class="input" maxlength="11" /></label>
          <label>所在城市 *
            <select v-model="form.city" class="select">
              <option value="" disabled>请选择城市</option>
              <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
                <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
              </optgroup>
            </select>
          </label>
          <label>职业<input v-model="form.occupation" class="input" /></label>
          <label>居住情况 *
            <select v-model="form.housing" class="select">
              <option value="自有住房">自有住房</option>
              <option value="整租">整租</option>
              <option value="合租">合租</option>
            </select>
          </label>
          <label>养宠经验
            <select v-model.number="form.hasExperience" class="select">
              <option :value="1">有经验</option>
              <option :value="0">新手</option>
            </select>
          </label>
        </div>
        <label style="display:block;margin-top:12px">领养原因 *
          <textarea v-model="form.reason" class="textarea" rows="3" placeholder="请介绍您的养宠规划与家庭情况"></textarea>
        </label>
        <label style="display:flex;align-items:center;gap:8px;margin-top:12px;font-size:13px">
          <input type="checkbox" v-model="agreeFamily" /> 同住家人已同意领养，并愿意接受救助站回访
        </label>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:18px">
          <button class="btn btn-outline" @click="applyOpen = false">取消</button>
          <button class="btn btn-primary" :disabled="submitting" @click="submitApply">
            {{ submitting ? '提交中...' : '确认提交' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { CITY_GROUPS } from '@/utils/cities'
import { useModalBehavior } from '@/utils/modal'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const pet = ref(null)
const notice = ref(null)
const loading = ref(false)
const loadError = ref('')
const faved = ref(false)
const favLoading = ref(false)
const noticeOpen = ref(false)
const applyOpen = ref(false)
const submitting = ref(false)
const agreeFamily = ref(false)
const activeIdx = ref(0)
const form = reactive({ realName: '', phone: '', city: '上海', occupation: '', housing: '自有住房', hasExperience: 1, reason: '' })

useModalBehavior(noticeOpen, () => { noticeOpen.value = false })
useModalBehavior(applyOpen, () => { if (!submitting.value) applyOpen.value = false })

const gallery = computed(() => {
  const list = []
  if (pet.value?.cover) list.push(pet.value.cover)
  try {
    const raw = pet.value?.imagesJson
    const arr = Array.isArray(raw) ? raw : (raw ? JSON.parse(raw) : [])
    arr.forEach((u) => { if (u && !list.includes(u)) list.push(u) })
  } catch { /* ignore malformed json */ }
  return list.length ? list : ['/static/pet/orange.jpg']
})
const activeImg = computed(() => gallery.value[activeIdx.value] || gallery.value[0])

function onImgErr(e) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = '/static/pet/orange.jpg'
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    pet.value = await http.get(`/api/pets/${route.params.id}`)
    activeIdx.value = 0
    faved.value = !!pet.value?.favorited
    if (pet.value?.shelterId) {
      try { notice.value = await http.get(`/api/shelters/${pet.value.shelterId}/notice`) } catch { /* ignore */ }
    }
  } catch (err) {
    pet.value = null
    loadError.value = err?.message || '宠物详情加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function toggleFav() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (favLoading.value) return
  favLoading.value = true
  try {
    const res = await http.post(`/api/pets/${pet.value.id}/favorite`)
    faved.value = res.favorited
    toast(res.favorited ? '已收藏' : '已取消收藏')
  } finally {
    favLoading.value = false
  }
}

function openApply() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  form.phone = ''
  applyOpen.value = true
}

async function submitApply() {
  if (!form.realName || !form.phone || !form.city || !form.reason) return toast('请填写完整必填项')
  if (!/^1[3-9]\d{9}$/.test(form.phone.trim())) return toast('请填写正确的 11 位手机号')
  if (form.reason.trim().length > 1000) return toast('领养原因最多 1000 字')
  if (!agreeFamily.value) return toast('请确认家人同意领养')
  submitting.value = true
  try {
    await http.post('/api/adoptions', { ...form, petId: pet.value.id, familyAgree: 1 })
    toast('领养申请已提交！请在个人中心查看进度')
    applyOpen.value = false
    await load()
  } catch {
    // 错误提示已由 http 拦截器统一 toast，这里避免未捕获 Promise rejection
  } finally { submitting.value = false }
}

onMounted(load)
</script>

<style scoped>
.detail-grid { display: grid; grid-template-columns: 1.15fr 1fr; gap: 20px; }
.gallery-card { padding: 16px; }
.hero-img { width: 100%; height: 390px; border-radius: 14px; object-fit: cover; object-position: center 22%; display: block; }
.thumb-row { display: flex; gap: 8px; margin-top: 10px; overflow-x: auto; padding-bottom: 2px; }
.thumb-img { width: 64px; height: 64px; border-radius: 8px; object-fit: cover; cursor: pointer; border: 2px solid transparent; opacity: 0.72; flex-shrink: 0; }
.thumb-img.active { border-color: var(--color-primary); opacity: 1; }
.info-card { padding: 24px; }
.title-row { display: flex; align-items: center; gap: 10px; margin-bottom: 4px; }
.title-row h1 { margin: 0; font-size: 26px; }
.attr-2x2 { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 14px; }
.a-box { padding: 9px 12px; border-radius: 8px; background: var(--color-bg-subtle); font-size: 13px; color: var(--color-text-primary); }
.health-box { padding: 12px 14px; border-radius: 12px; background: var(--color-brand-green-soft); margin-bottom: 12px; }
.badge-row { display: flex; gap: 6px; flex-wrap: wrap; }
.shelter-box { padding: 12px 14px; border-radius: 12px; background: var(--color-primary-soft); border: 1px solid #f4d6b8; }
.bottom-2col { display: grid; grid-template-columns: 1.3fr 1fr; gap: 20px; margin-top: 20px; }
.pad-box { padding: 22px; }
.notice-pre { margin: 0; white-space: pre-wrap; font-family: inherit; line-height: 1.8; font-size: 13px; color: var(--color-text-secondary); }
.f-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.f-grid label { font-size: 13px; color: var(--color-text-secondary); display: flex; flex-direction: column; gap: 4px; }
@media (max-width: 860px) { .detail-grid, .bottom-2col { grid-template-columns: 1fr; } }
</style>
