<template>
  <div v-if="loading" class="empty">加载中...</div>
  <div v-else-if="loadError" class="empty">
    <div>{{ loadError }}</div>
    <button class="mp-btn mp-btn-primary mp-btn-sm" style="margin-top:10px" @click="load">重试</button>
  </div>
  <div v-else-if="pet" class="detail-wrap">
    <div class="hero-full" @click="nextImg">
      <img :src="gallery[idx]" class="hero-img" :alt="pet.name" @error="onImgErr" />
      <span class="pic-count">{{ idx + 1 }} / {{ gallery.length }}</span>
    </div>

    <div class="detail-body">
      <div class="mp-card info-top">
        <div class="row-between">
          <div style="display:flex;align-items:center;gap:8px">
            <h2 style="margin:0;font-size:22px">{{ pet.name }}</h2>
            <span class="mp-tag" :class="pet.status === 0 ? 'green' : 'orange'">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[pet.status] }}</span>
            <span v-if="pet.source === 1" class="mp-tag amber">个人送养</span>
          </div>
          <span class="muted" style="font-size:11px">ID: {{ pet.id }}</span>
        </div>

        <div class="sub-strip">🐾 {{ pet.breed || pet.species }} · {{ pet.ageMonth }}个月 · {{ pet.gender === 1 ? '公' : pet.gender === 2 ? '母' : '未知' }} · {{ pet.size }}体型</div>
        <div v-if="pet.source === 1" class="muted" style="font-size:11px;margin-top:6px">💛 由 {{ pet.publisherName || '爱心用户' }} 发布送养</div>

        <div class="attr-row">
          <span class="a-lbl">健康档案</span>
          <div class="a-vals">
            <span class="g-pill" v-if="pet.neutered">✓ 已绝育</span>
            <span class="g-pill" v-if="pet.vaccinated">✓ 已免疫</span>
            <span class="g-pill" v-if="pet.dewormed">✓ 已驱虫</span>
          </div>
        </div>
        <div v-if="pet.health" class="secondary" style="font-size:12px;margin-top:8px;line-height:1.6">{{ pet.health }}</div>
        <div class="attr-row">
          <span class="a-lbl">性格特点</span>
          <div class="a-vals">
            <span class="mp-tag orange">{{ pet.personality || '亲人粘人' }}</span>
          </div>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:15px">🧡 救助经历</strong>
        <p class="secondary" style="font-size:13px;line-height:1.75;margin:8px 0 0">{{ pet.story || '期待为它寻找一个温暖、有责任心的领养家庭。' }}</p>
      </div>

      <router-link :to="`/pages/pet/notice?shelterId=${pet.shelterId}`" class="mp-card row-between" style="display:flex">
        <div style="display:flex;align-items:center;gap:10px">
          <span class="sh-ic">🏠</span>
          <div>
            <div style="font-weight:700;font-size:14px">{{ pet.shelterName || '公益救助站' }} <span v-if="pet.shelterCertStatus === 2" class="cert-pill">已认证</span></div>
            <div class="muted" style="font-size:11px">点击查看完整领养须知与流程</div>
          </div>
        </div>
        <span class="muted">›</span>
      </router-link>
    </div>

    <div class="bottom-bar">
      <div class="b-ic" @click="toggleFav">
        <span :style="{ color: faved ? '#DF534B' : '#6E726D' }">{{ faved ? '❤️' : '♡' }}</span>
        <small>{{ faved ? '已收藏' : '收藏' }}</small>
      </div>
      <router-link v-if="pet.status === 0" :to="`/pages/adoption/form?petId=${pet.id}&name=${encodeURIComponent(pet.name)}`" class="mp-btn mp-btn-primary" style="flex:1">
        申请领养
      </router-link>
      <button v-else class="mp-btn mp-btn-primary" style="flex:1" disabled>{{ pet.status === 1 ? '审核中' : '已领养' }}</button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const pet = ref(null)
const faved = ref(false)
const favLoading = ref(false)
const loading = ref(true)
const loadError = ref('')
const idx = ref(0)

const gallery = computed(() => {
  const list = []
  if (pet.value?.cover) list.push(pet.value.cover)
  try {
    const raw = pet.value?.imagesJson
    const arr = Array.isArray(raw) ? raw : (raw ? JSON.parse(raw) : [])
    arr.forEach((u) => { if (u && !list.includes(u)) list.push(u) })
  } catch { /* ignore */ }
  return list.length ? list : ['/static/pet/orange.jpg']
})

function nextImg() {
  if (gallery.value.length > 1) idx.value = (idx.value + 1) % gallery.value.length
}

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
    pet.value = await http.get(`/api/pets/${route.query.id}`)
    idx.value = 0
    faved.value = !!pet.value?.favorited
  } catch (err) {
    pet.value = null
    loadError.value = err?.message || '宠物详情加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function toggleFav() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (favLoading.value) return
  favLoading.value = true
  try {
    const res = await http.post(`/api/pets/${pet.value.id}/favorite`)
    faved.value = res.favorited
    toast(res.favorited ? '已加入收藏' : '已取消收藏')
  } finally {
    favLoading.value = false
  }
}
</script>

<style scoped>
.detail-wrap { padding-bottom: 74px; }
.hero-full { position: relative; height: 260px; }
.hero-img { width: 100%; height: 100%; object-fit: cover; object-position: center 22%; display: block; }
.pic-count { position: absolute; right: 12px; bottom: 26px; padding: 2px 10px; border-radius: 999px; background: rgba(0,0,0,0.45); color: #fff; font-size: 11px; }
.detail-body { padding: 0 12px; margin-top: -18px; position: relative; z-index: 2; }
.info-top { border-radius: 18px; }
.sub-strip { margin: 10px 0 12px; padding: 8px 12px; border-radius: 10px; background: #FAF3EB; font-size: 12px; color: var(--color-text-secondary); }
.attr-row { display: flex; align-items: center; gap: 10px; margin-top: 8px; }
.a-lbl { width: 58px; font-size: 12px; color: var(--color-text-secondary); font-weight: 600; }
.a-vals { display: flex; gap: 6px; flex-wrap: wrap; }
.g-pill { padding: 3px 10px; border-radius: 999px; background: var(--color-brand-green); color: #fff; font-size: 11px; font-weight: 500; }
.sh-ic { width: 38px; height: 38px; border-radius: 10px; background: var(--color-brand-green-soft); display: flex; align-items: center; justify-content: center; font-size: 20px; }
.cert-pill { padding: 1px 6px; border-radius: 4px; background: var(--color-brand-green); color: #fff; font-size: 10px; margin-left: 4px; }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 10px 14px; display: flex; align-items: center; gap: 14px; z-index: 20;
}
.b-ic { display: flex; flex-direction: column; align-items: center; font-size: 11px; color: var(--color-text-secondary); cursor: pointer; min-width: 42px; }
.b-ic span { font-size: 18px; line-height: 1.1; }
</style>
