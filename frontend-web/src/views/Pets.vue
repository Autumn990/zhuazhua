<template>
  <div class="container">
    <div class="page-intro" style="display:flex;align-items:flex-end;justify-content:space-between;gap:12px;flex-wrap:wrap">
      <div>
        <h1>宠物领养大厅</h1>
        <p class="muted">共 {{ total }} 只毛孩子，期待给它们一个温暖的家</p>
      </div>
      <router-link to="/pets/publish" class="btn btn-primary">＋ 发布送养</router-link>
    </div>

    <div class="card filter-card">
      <div class="filter-row">
        <span class="f-label">范围</span>
        <button class="pill" :class="{ active: q.city === currentCity }" @click="setFilter('city', currentCity)">{{ currentCity }}</button>
        <button class="pill" :class="{ active: !q.city }" @click="setFilter('city', '')">全国</button>
      </div>
      <div class="filter-row">
        <span class="f-label">物种</span>
        <button v-for="v in ['', '猫', '狗', '其他']" :key="v" class="pill" :class="{ active: q.species === v }" @click="setFilter('species', v)">
          {{ v || '全部' }}
        </button>
      </div>
      <div class="filter-row">
        <span class="f-label">性别</span>
        <button v-for="o in [{ v: undefined, l: '全部' }, { v: 1, l: '男生' }, { v: 2, l: '女生' }]" :key="String(o.v)" class="pill" :class="{ active: q.gender === o.v }" @click="setFilter('gender', o.v)">
          {{ o.l }}
        </button>
      </div>
      <div class="filter-row">
        <span class="f-label">免疫</span>
        <button v-for="o in [{ v: undefined, l: '全部' }, { v: 1, l: '已免疫' }, { v: 0, l: '未免疫' }]" :key="String(o.v)" class="pill" :class="{ active: q.vaccinated === o.v }" @click="setFilter('vaccinated', o.v)">
          {{ o.l }}
        </button>
      </div>
      <div class="filter-row">
        <span class="f-label">绝育</span>
        <button v-for="o in [{ v: undefined, l: '全部' }, { v: 1, l: '已绝育' }, { v: 0, l: '未绝育' }]" :key="String(o.v)" class="pill" :class="{ active: q.neutered === o.v }" @click="setFilter('neutered', o.v)">
          {{ o.l }}
        </button>
        <input v-model="q.keyword" class="input" placeholder="按名字搜索..." style="width:190px;margin-left:auto" @keyup.enter="load(1)" />
        <button class="btn btn-primary btn-sm" @click="load(1)">搜索</button>
      </div>
    </div>

    <div v-if="loading" class="empty-box">正在加载待领养毛孩子...</div>
    <div v-else-if="loadError" class="empty-box">
      <div style="margin-bottom:10px">{{ loadError }}</div>
      <button class="btn btn-primary btn-sm" @click="load(q.page)">重新加载</button>
    </div>
    <div v-else-if="list.length" class="pet-grid">
      <router-link v-for="p in list" :key="p.id" :to="`/pets/${p.id}`" class="card pet-card">
        <div class="pet-cover">
          <span class="status-tag" :class="stClass(p.status)">{{ stText(p.status) }}</span>
          <img :src="p.cover || '/static/pet/orange.jpg'" :alt="p.name" class="cover-img" loading="lazy" @error="onImgErr" />
        </div>
        <div class="pet-body">
          <div class="name-row">
            <strong>{{ p.name }}</strong>
            <span class="muted" style="font-size:12px">{{ p.ageMonth ?? '-' }}月 · {{ p.gender === 1 ? '公' : p.gender === 2 ? '母' : '未知' }}</span>
          </div>
          <div class="tags">
            <span v-if="p.neutered" class="tag tag-green">已绝育</span>
            <span v-if="p.vaccinated" class="tag tag-orange">已免疫</span>
            <span class="tag">{{ p.size || '中' }}体型</span>
          </div>
          <div class="btn btn-soft btn-sm" style="width:100%">查看详情</div>
        </div>
      </router-link>
    </div>
    <div v-else class="empty-box">未找到符合条件的宠物</div>

    <div v-if="total > q.pageSize" class="pager">
      <button class="btn btn-outline btn-sm" :disabled="q.page <= 1" @click="load(q.page - 1)">上一页</button>
      <span class="muted" style="font-size:13px">第 {{ q.page }} / {{ Math.ceil(total / q.pageSize) }} 页 · 共 {{ total }} 只</span>
      <button class="btn btn-outline btn-sm" :disabled="q.page >= Math.ceil(total / q.pageSize)" @click="load(q.page + 1)">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '@/api/http'
import { currentCity } from '@/utils/city'

const route = useRoute()
const router = useRouter()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const loadError = ref('')
const numOrUndef = (v) => (v !== undefined && v !== '' && Number.isFinite(Number(v)) ? Number(v) : undefined)
const q = reactive({
  city: typeof route.query.city === 'string' ? route.query.city : '',
  species: typeof route.query.species === 'string' ? route.query.species : '',
  gender: numOrUndef(route.query.gender),
  neutered: numOrUndef(route.query.neutered),
  vaccinated: numOrUndef(route.query.vaccinated),
  keyword: typeof route.query.keyword === 'string' ? route.query.keyword : '',
  page: Math.max(1, Number(route.query.page) || 1),
  pageSize: 12,
})

const stText = (s) => ({ 0: '待领养', 1: '审核中', 2: '已领养' }[s] || '待领养')
const stClass = (s) => ({ 0: 'green', 1: 'orange', 2: 'gray' }[s] || 'green')

function onImgErr(e) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = '/static/pet/orange.jpg'
  }
}

function syncUrl() {
  const query = {}
  if (q.city) query.city = q.city
  if (q.species) query.species = q.species
  if (q.gender !== undefined) query.gender = String(q.gender)
  if (q.neutered !== undefined) query.neutered = String(q.neutered)
  if (q.vaccinated !== undefined) query.vaccinated = String(q.vaccinated)
  if (q.keyword) query.keyword = q.keyword
  if (q.page > 1) query.page = String(q.page)
  router.replace({ query })
}

async function load(p = 1) {
  q.page = p
  q.keyword = (q.keyword || '').trim()
  syncUrl()
  loading.value = true
  loadError.value = ''
  try {
    const res = await http.get('/api/pets', {
      params: {
        ...q,
        city: q.city || undefined,
        species: q.species || undefined,
        keyword: q.keyword || undefined,
      },
    })
    list.value = res.list || []
    total.value = res.total || 0
  } catch (err) {
    list.value = []
    total.value = 0
    loadError.value = err?.message || '加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function setFilter(k, v) {
  q[k] = v
  load(1)
}

watch(() => route.query.keyword, (v) => {
  const next = typeof v === 'string' ? v : ''
  if (next !== q.keyword) { q.keyword = next; load(1) }
})
watch(currentCity, (c) => {
  if (q.city) { q.city = c; load(1) }
})
onMounted(() => load(q.page))
</script>

<style scoped>
.page-intro h1 { margin: 8px 0 4px; font-size: 26px; }
.filter-card { padding: 16px 20px; margin: 16px 0 22px; display: flex; flex-direction: column; gap: 12px; }
.filter-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.f-label { width: 48px; font-size: 13px; color: var(--color-text-secondary); }
.pill {
  padding: 5px 14px; border-radius: var(--radius-pill); border: 1px solid transparent;
  background: transparent; cursor: pointer; font-size: 13px; color: var(--color-text-secondary);
}
.pill.active { background: var(--color-primary); color: #fff; font-weight: 600; }
.pet-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.pet-card { overflow: hidden; transition: transform var(--transition-fast); }
.pet-card:hover { transform: translateY(-3px); box-shadow: var(--shadow-md); }
.pet-cover { position: relative; height: 175px; overflow: hidden; }
.cover-img { width: 100%; height: 100%; object-fit: cover; object-position: center 22%; display: block; }
.status-tag {
  position: absolute; top: 10px; left: 10px; font-size: 11px; padding: 2px 9px; border-radius: 999px; color: #fff;
}
.status-tag.green { background: var(--color-brand-green); }
.status-tag.orange { background: var(--color-primary); }
.status-tag.gray { background: var(--color-text-muted); }
.pet-body { padding: 12px; display: flex; flex-direction: column; gap: 10px; }
.name-row { display: flex; justify-content: space-between; align-items: baseline; }
.tags { display: flex; gap: 5px; flex-wrap: wrap; }
.pager { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 22px; }
@media (max-width: 960px) { .pet-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
