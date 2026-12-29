<template>
  <div class="mp-page">
    <div class="search-top">
      <div class="s-pill">
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#9FA39E" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/></svg>
        <input v-model="kw" placeholder="搜索宠物、救助站、物资..." @keyup.enter="doSearch" />
        <span v-if="kw" class="s-clear" @click="kw = ''; searched = false">×</span>
      </div>
      <span class="s-go" @click="doSearch">搜索</span>
    </div>

    <div v-if="!searched">
      <div class="blk">
        <div class="row-between"><strong>搜索历史</strong><span class="muted" style="font-size:12px;cursor:pointer" @click="clearHistory">清空</span></div>
        <div class="chip-wrap">
          <span v-for="h in history" :key="h" class="s-chip" @click="kw = h; doSearch()">{{ h }}</span>
        </div>
      </div>
      <div class="blk">
        <strong>🔥 热门搜索</strong>
        <div class="chip-wrap">
          <span v-for="(h, i) in hots" :key="h" class="s-chip" :class="{ hot: i === 0 }" @click="kw = h; doSearch()">
            {{ h }} <em v-if="i === 0" class="hot-badge">热</em>
          </span>
        </div>
      </div>
    </div>

    <template v-else>
      <div class="tab-bar">
        <button v-for="t in [{ k: 'pet', l: '宠物' }, { k: 'prod', l: '用品物资' }, { k: 'post', l: '动态' }]" :key="t.k" class="t-item" :class="{ active: tab === t.k }" @click="tab = t.k">
          {{ t.l }}
        </button>
      </div>

      <template v-if="tab === 'pet'">
        <div class="muted" style="font-size:12px;margin-bottom:10px">共找到 {{ pets.length }} 只匹配的“{{ kw }}”</div>
        <router-link v-for="p in pets" :key="p.id" :to="`/pages/pet/detail?id=${p.id}`" class="mp-card h-card" style="display:flex">
          <img :src="p.cover || '/static/pet/orange.jpg'" class="h-pic" :alt="p.name" />
          <div class="h-body">
            <div style="display:flex;gap:5px;margin-bottom:4px">
              <span class="mp-tag orange">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[p.status] }}</span>
              <span v-if="p.vaccinated" class="mp-tag green">已免疫</span>
            </div>
            <div style="font-weight:700;font-size:15px">{{ p.name }} <span :style="{ color: p.gender === 1 ? '#4A7FA8' : '#E06C9F' }">{{ p.gender === 1 ? '♂' : '♀' }}</span></div>
            <div class="muted" style="font-size:11px;margin:2px 0">{{ p.ageMonth }}月 · {{ p.breed || p.species }} · {{ p.shelterName || '公益救助站' }}</div>
            <div class="row-between" style="margin-top:6px">
              <span class="muted" style="font-size:11px">{{ p.personality || '亲人粘人' }}</span>
              <span class="apply-pill">申请领养</span>
            </div>
          </div>
        </router-link>
        <div v-if="!pets.length" class="empty">未找到匹配的宠物</div>
      </template>

      <template v-else-if="tab === 'prod'">
        <router-link v-for="g in products" :key="g.id" :to="`/pages/supply/detail?id=${g.id}`" class="mp-card h-card" style="display:flex">
          <img :src="g.cover || '/static/prod/food.jpg'" class="h-pic" :alt="g.name" />
          <div class="h-body">
            <span class="mp-tag green">{{ g.category }}</span>
            <div style="font-weight:700;margin:6px 0">{{ g.name }}</div>
            <div class="num" style="color:var(--color-primary);font-weight:800">¥{{ Number(g.price || 0).toFixed(2) }}</div>
          </div>
        </router-link>
        <div v-if="!products.length" class="empty">未找到匹配的用品物资</div>
      </template>

      <template v-else>
        <router-link v-for="po in posts" :key="po.id" :to="`/pages/community/detail?id=${po.id}`" class="mp-card h-card" style="display:flex">
          <img v-if="po.cover || (po.images && po.images.length)" :src="po.cover || po.images[0]" class="h-pic" alt="" />
          <div class="h-body">
            <span v-if="po.topic" class="mp-tag orange"># {{ po.topic }}</span>
            <div style="font-size:13px;margin:6px 0">{{ (po.content || '').slice(0, 50) }}</div>
            <div class="muted" style="font-size:11px">{{ po.nickname || '爪友' }} · ❤️ {{ po.likeCount }}</div>
          </div>
        </router-link>
        <div v-if="!posts.length" class="empty">未找到匹配的动态</div>
      </template>
    </template>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import http from '@/utils/request'

const kw = ref('')
const tab = ref('pet')
const searched = ref(false)
const pets = ref([])
const products = ref([])
const posts = ref([])
let reqSeq = 0

function loadHistory() {
  try {
    const parsed = JSON.parse(localStorage.getItem('zz_search_hist') || '["橘子","奶糖","宠物粮"]')
    return Array.isArray(parsed) ? parsed : ['橘子', '奶糖', '宠物粮']
  } catch {
    return ['橘子', '奶糖', '宠物粮']
  }
}
const history = ref(loadHistory())
const hots = ['橘子', '阳光救助站', '幼猫领养', '豆包', '驱虫药', '保暖窝']

function clearHistory() { history.value = []; localStorage.removeItem('zz_search_hist') }

async function doSearch() {
  if (!kw.value.trim()) return
  const k = kw.value.trim()
  const seq = ++reqSeq
  history.value = [k, ...history.value.filter((x) => x !== k)].slice(0, 6)
  localStorage.setItem('zz_search_hist', JSON.stringify(history.value))
  const res = await http.get('/api/search', { params: { keyword: k } })
  if (seq !== reqSeq) return
  pets.value = res.pets || []
  products.value = res.products || []
  posts.value = res.posts || []
  searched.value = true
}
</script>

<style scoped>
.search-top { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; }
.s-pill {
  flex: 1; display: flex; align-items: center; gap: 8px; height: 38px; padding: 0 12px;
  border-radius: 999px; background: #fff; border: 1px solid var(--color-border-default);
}
.s-pill input { flex: 1; border: none; outline: none; background: transparent; font-size: 13px; }
.s-clear { width: 18px; height: 18px; border-radius: 50%; background: #D9D5CF; color: #fff; font-size: 12px; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; }
.s-go { color: var(--color-primary); font-weight: 700; font-size: 14px; cursor: pointer; }
.blk { margin-bottom: 18px; }
.chip-wrap { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
.s-chip {
  padding: 5px 14px; border-radius: 999px; background: #fff; border: 1px solid var(--color-border-default);
  font-size: 12px; color: var(--color-text-secondary); cursor: pointer;
}
.s-chip.hot { background: #FCE9D7; border-color: #f4cfa9; color: #C97024; font-weight: 600; }
.hot-badge { font-style: normal; background: var(--color-primary); color: #fff; font-size: 10px; padding: 0 4px; border-radius: 4px; margin-left: 3px; }
.tab-bar { display: flex; border-bottom: 1px solid var(--color-border-default); margin-bottom: 12px; gap: 24px; }
.t-item { border: none; background: transparent; padding: 8px 4px; font-size: 14px; color: var(--color-text-secondary); border-bottom: 2.5px solid transparent; cursor: pointer; }
.t-item.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.h-card { gap: 12px; align-items: center; padding: 12px; }
.h-pic { width: 88px; height: 88px; border-radius: 14px; object-fit: cover; object-position: center 22%; flex-shrink: 0; }
.h-body { flex: 1; min-width: 0; }
.apply-pill { padding: 4px 12px; border-radius: 999px; background: var(--color-primary); color: #fff; font-size: 11px; font-weight: 600; }
</style>
