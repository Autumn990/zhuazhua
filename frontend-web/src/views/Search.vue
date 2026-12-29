<template>
  <div class="container" style="max-width: 960px">
    <div class="search-head card">
      <div class="sh-row">
        <span class="sh-ic">🔍</span>
        <input v-model="kw" class="sh-input" placeholder="搜索宠物、救助站、物资..." @keyup.enter="doSearch()" />
        <button v-if="kw" class="sh-clear" aria-label="清空" @click="clearKw">✕</button>
        <button class="btn btn-primary" @click="doSearch()">搜索</button>
      </div>
    </div>

    <div v-if="loading" class="empty-box">正在搜索...</div>
    <template v-else-if="!searched">
      <div class="card blk">
        <div class="row-between">
          <strong>搜索历史</strong>
          <button v-if="history.length" class="link-btn" @click="clearHistory">清空</button>
        </div>
        <div v-if="history.length" class="chip-wrap">
          <button v-for="h in history" :key="h" class="chip" @click="quick(h)">{{ h }}</button>
        </div>
        <div v-else class="muted" style="font-size:13px;margin-top:10px">暂无搜索历史</div>
      </div>
      <div class="card blk">
        <strong>🔥 热门搜索</strong>
        <div class="chip-wrap">
          <button v-for="(h, i) in hots" :key="h" class="chip" :class="{ hot: i === 0 }" @click="quick(h)">
            {{ h }} <em v-if="i === 0" class="hot-badge">热</em>
          </button>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="res-tabs">
        <button class="rtab" :class="{ active: tab === 'pet' }" @click="tab = 'pet'">宠物 <span class="cnt">{{ pets.length }}</span></button>
        <button class="rtab" :class="{ active: tab === 'prod' }" @click="tab = 'prod'">用品物资 <span class="cnt">{{ products.length }}</span></button>
        <button class="rtab" :class="{ active: tab === 'post' }" @click="tab = 'post'">社区动态 <span class="cnt">{{ posts.length }}</span></button>
      </div>

      <template v-if="tab === 'pet'">
        <div class="muted" style="font-size:13px;margin-bottom:12px">共找到 {{ pets.length }} 只匹配“{{ lastKw }}”的待领养宠物</div>
        <div v-if="pets.length" class="h-grid">
          <router-link v-for="p in pets" :key="p.id" :to="`/pets/${p.id}`" class="card h-card">
            <img :src="p.cover || '/static/pet/orange.jpg'" class="h-pic" :alt="p.name" />
            <div class="h-body">
              <div class="tag-row">
                <span class="tag" :class="p.status === 0 ? 'tag-orange' : 'tag-green'">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[p.status] || '待领养' }}</span>
                <span v-if="p.vaccinated" class="tag tag-green">已免疫</span>
                <span v-if="p.neutered" class="tag tag-green">已绝育</span>
              </div>
              <div class="h-name">
                {{ p.name }}
                <span :style="{ color: p.gender === 1 ? '#4A7FA8' : '#E06C9F' }">{{ p.gender === 1 ? '♂' : '♀' }}</span>
              </div>
              <div class="muted" style="font-size:12px">{{ p.ageMonth }}月 · {{ p.breed || p.species }} · {{ p.shelterName || '公益救助站' }}</div>
              <div class="h-foot">
                <span class="muted" style="font-size:12px">{{ p.personality || '亲人粘人' }}</span>
                <span class="apply-pill">申请领养</span>
              </div>
            </div>
          </router-link>
        </div>
        <div v-else class="empty-box">未找到匹配的宠物，换个关键词试试</div>
      </template>

      <template v-else-if="tab === 'prod'">
        <div class="muted" style="font-size:13px;margin-bottom:12px">共找到 {{ products.length }} 件匹配“{{ lastKw }}”的商品</div>
        <div v-if="products.length" class="h-grid">
          <router-link v-for="g in products" :key="g.id" :to="`/supplies/${g.id}`" class="card h-card">
            <img :src="g.cover || '/static/prod/food.jpg'" class="h-pic" :alt="g.name" />
            <div class="h-body">
              <span class="tag tag-green">{{ g.category }}</span>
              <div class="h-name" style="margin-top:6px">{{ g.name }}</div>
              <div class="h-foot" style="margin-top:8px">
                <span class="num" style="color:var(--color-primary);font-weight:800">¥{{ Number(g.price || 0).toFixed(2) }}</span>
                <span class="muted" style="font-size:12px">查看商品 ›</span>
              </div>
            </div>
          </router-link>
        </div>
        <div v-else class="empty-box">未找到匹配的用品物资，换个关键词试试</div>
      </template>

      <template v-else>
        <div class="muted" style="font-size:13px;margin-bottom:12px">共找到 {{ posts.length }} 条匹配“{{ lastKw }}”的动态</div>
        <div v-if="posts.length" class="h-grid">
          <router-link v-for="po in posts" :key="po.id" :to="`/community/${po.id}`" class="card h-card">
            <img v-if="po.cover || (po.images && po.images.length)" :src="po.cover || po.images[0]" class="h-pic" alt="" />
            <div class="h-body">
              <span v-if="po.topic" class="tag tag-orange"># {{ po.topic }}</span>
              <div class="muted" style="font-size:13px;margin-top:6px;line-height:1.5">{{ (po.content || '').slice(0, 60) }}</div>
              <div class="h-foot" style="margin-top:8px">
                <span class="muted" style="font-size:12px">{{ po.nickname || '爪友' }}</span>
                <span class="muted" style="font-size:12px">❤️ {{ po.likeCount }} · 💬 {{ po.commentCount }}</span>
              </div>
            </div>
          </router-link>
        </div>
        <div v-else class="empty-box">未找到匹配的动态，换个关键词试试</div>
      </template>
    </template>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/api/http'

const route = useRoute()
const kw = ref('')
const lastKw = ref('')
const tab = ref('pet')
const searched = ref(false)
const loading = ref(false)
let reqSeq = 0
const pets = ref([])
const products = ref([])
const posts = ref([])

function loadHistory() {
  try {
    const parsed = JSON.parse(localStorage.getItem('zz_web_search_hist') || '["橘子","奶糖","宠物粮"]')
    return Array.isArray(parsed) ? parsed : ['橘子', '奶糖', '宠物粮']
  } catch {
    return ['橘子', '奶糖', '宠物粮']
  }
}
const history = ref(loadHistory())
const hots = ['橘子', '阳光救助站', '幼猫领养', '豆包', '驱虫药', '保暖窝']

function clearHistory() { history.value = []; localStorage.removeItem('zz_web_search_hist') }
function clearKw() { kw.value = ''; searched.value = false; lastKw.value = '' }

function quick(k) {
  kw.value = k
  doSearch(k)
}

async function doSearch(keyword) {
  const k = String(keyword ?? kw.value).trim()
  if (!k) return
  const seq = ++reqSeq
  kw.value = k
  lastKw.value = k
  history.value = [k, ...history.value.filter((x) => x !== k)].slice(0, 8)
  localStorage.setItem('zz_web_search_hist', JSON.stringify(history.value))
  loading.value = true
  try {
    const res = await http.get('/api/search', { params: { keyword: k } })
    if (seq !== reqSeq) return
    pets.value = res.pets || []
    products.value = res.products || []
    posts.value = res.posts || []
    searched.value = true
  } finally {
    if (seq === reqSeq) loading.value = false
  }
}

watch(() => route.query.keyword, (v) => {
  if (v) { kw.value = String(v); doSearch(String(v)) } else { clearKw() }
}, { immediate: true })
</script>

<style scoped>
.search-head { padding: 16px; margin-bottom: 16px; }
.sh-row { display: flex; align-items: center; gap: 10px; }
.sh-ic { font-size: 16px; }
.sh-input { flex: 1; border: none; outline: none; font-size: 15px; background: transparent; color: var(--color-text-primary); }
.sh-clear { width: 22px; height: 22px; border-radius: 50%; border: none; background: #D9D5CF; color: #fff; font-size: 12px; cursor: pointer; }
.blk { padding: 18px 20px; margin-bottom: 14px; }
.row-between { display: flex; align-items: center; justify-content: space-between; }
.link-btn { border: none; background: transparent; color: var(--color-text-muted); font-size: 12px; cursor: pointer; }
.chip-wrap { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.chip {
  padding: 5px 14px; border-radius: var(--radius-pill); border: 1px solid var(--color-border-default);
  background: #fff; font-size: 13px; color: var(--color-text-secondary); cursor: pointer;
}
.chip:hover { border-color: var(--color-primary); color: var(--color-primary); }
.chip.hot { background: #FCE9D7; border-color: #f4cfa9; color: #C97024; font-weight: 600; }
.hot-badge { font-style: normal; background: var(--color-primary); color: #fff; font-size: 10px; padding: 0 4px; border-radius: 4px; margin-left: 3px; }
.res-tabs { display: flex; gap: 26px; border-bottom: 1px solid var(--color-border-default); margin-bottom: 14px; }
.rtab {
  border: none; background: transparent; padding: 10px 2px; font-size: 15px; color: var(--color-text-secondary);
  border-bottom: 2.5px solid transparent; cursor: pointer; margin-bottom: -1px;
}
.rtab.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.cnt { font-size: 12px; color: var(--color-text-muted); margin-left: 2px; }
.h-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.h-card { display: flex; gap: 14px; padding: 14px; align-items: center; transition: transform var(--transition-fast); }
.h-card:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
.h-pic { width: 96px; height: 96px; border-radius: 14px; object-fit: cover; object-position: center 22%; flex-shrink: 0; }
.h-body { flex: 1; min-width: 0; }
.tag-row { display: flex; gap: 5px; flex-wrap: wrap; margin-bottom: 4px; }
.h-name { font-weight: 700; font-size: 16px; }
.h-foot { display: flex; justify-content: space-between; align-items: center; margin-top: 6px; }
.apply-pill { padding: 4px 12px; border-radius: var(--radius-pill); background: var(--color-primary); color: #fff; font-size: 12px; font-weight: 600; }
@media (max-width: 760px) { .h-grid { grid-template-columns: 1fr; } }
</style>
