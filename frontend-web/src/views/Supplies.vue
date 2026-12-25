<template>
  <div class="container">
    <div class="sup-banner">
      <div>
        <span class="tag tag-green">宠物用品 · 爱心商城</span>
        <h1 style="margin:10px 0 6px">给毛孩子的日常，也为流浪动物添一份口粮</h1>
        <p class="secondary" style="margin:0 0 12px">各救助站直发 · 正品保障 · 售出所得用于流浪动物救助</p>
        <router-link to="/supplies/orders" class="btn btn-outline btn-sm">📋 我的用品订单</router-link>
      </div>
      <img src="/static/hero-pets.jpg" class="sb-img" alt="" />
    </div>

    <div class="tool-bar">
      <div class="cat-bar">
        <button
          v-for="c in cats"
          :key="c"
          class="cat-pill"
          :class="{ active: cat === c }"
          @click="cat = c; load(1)"
        >{{ c }}</button>
      </div>
      <div class="search-wrap">
        <input
          v-model="keyword"
          class="input"
          placeholder="搜索宠物粮、驱虫药、保暖窝..."
          @keyup.enter="load(1)"
        />
        <button class="btn btn-primary btn-sm" @click="load(1)">搜索</button>
      </div>
    </div>

    <div v-if="cityFallback" class="city-tip">📍 {{ currentCity }} 暂无在售用品，已为你展示其他救助站的商品</div>

    <div v-if="list.length" class="sup-grid">
      <router-link v-for="p in list" :key="p.id" :to="`/supplies/${p.id}`" class="card sup-card">
        <div class="sup-cover">
          <img :src="p.cover || '/static/prod/food.jpg'" :alt="p.name" class="cover-img" />
          <span class="sup-cat">{{ p.category }}</span>
          <span v-if="p.stock <= 0" class="soldout-mask">已售罄</span>
        </div>
        <div class="sup-body">
          <strong class="sup-name">{{ p.name }}</strong>
          <div class="muted" style="font-size:12px">📍 {{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }}</div>
          <div class="price-row">
            <span class="sup-price num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
            <span class="muted num" style="font-size:12px">已售 {{ p.sales || 0 }} · 库存 {{ p.stock }}</span>
          </div>
          <span class="btn btn-sm" :class="p.stock > 0 ? 'btn-primary' : 'btn-disabled'" style="width:100%">
            {{ p.stock > 0 ? '立即购买' : '已售罄' }}
          </span>
        </div>
      </router-link>
    </div>
    <div v-else-if="!loading" class="empty-box">暂无在售宠物用品</div>

    <div v-if="total > size" class="pager">
      <button class="btn btn-outline btn-sm" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
      <span class="muted" style="font-size:13px">第 {{ page }} / {{ Math.ceil(total / size) }} 页 · 共 {{ total }} 件</span>
      <button class="btn btn-outline btn-sm" :disabled="page >= Math.ceil(total / size)" @click="load(page + 1)">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import http from '@/api/http'
import { currentCity } from '@/utils/city'

const cats = ref(['全部', '宠物粮', '驱虫药', '保暖窝', '其他'])
const cat = ref('全部')
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 12
const loading = ref(false)
const cityFallback = ref(false)

async function fetchPage(p, withCity) {
  const params = {
    page: p,
    size,
    category: cat.value === '全部' ? undefined : cat.value,
    keyword: keyword.value.trim() || undefined,
  }
  if (withCity) params.city = currentCity.value
  return http.get('/api/mall/supplies', { params })
}

async function load(p = 1) {
  loading.value = true
  try {
    const useCity = p === 1 ? true : !cityFallback.value
    let res = await fetchPage(p, useCity)
    if (p === 1) {
      // 当前城市无在售商品时回退展示全部城市
      if (!res.total && currentCity.value) {
        cityFallback.value = true
        res = await fetchPage(1, false)
      } else {
        cityFallback.value = false
      }
    }
    page.value = p
    total.value = res.total || 0
    list.value = res.list || []
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    loading.value = false
  }
}

watch(currentCity, () => load(1))
onMounted(async () => {
  try {
    const dynamicCats = await http.get('/api/mall/supplies/categories')
    if (Array.isArray(dynamicCats) && dynamicCats.length) {
      cats.value = ['全部', ...dynamicCats]
    }
  } catch { /* ignore */ }
  load(1)
})
</script>

<style scoped>
.sup-banner {
  display: grid; grid-template-columns: 1.5fr 1fr; gap: 20px; align-items: center;
  padding: 24px 32px; border-radius: var(--radius-lg);
  background: linear-gradient(120deg, #FCE9D7 0%, #FFF4E8 100%); border: 1px solid #f4d6b8; margin-bottom: 18px;
}
.sup-banner h1 { font-size: 24px; }
.sb-img { width: 100%; height: 150px; object-fit: cover; border-radius: 14px; }
.tool-bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 14px; flex-wrap: wrap; }
.cat-bar { display: flex; gap: 8px; flex-wrap: wrap; }
.cat-pill {
  padding: 6px 16px; border-radius: 999px; border: 1px solid var(--color-border-default);
  background: #fff; cursor: pointer; font-size: 13px; color: var(--color-text-secondary);
}
.cat-pill.active { background: var(--color-brand-green); color: #fff; border-color: var(--color-brand-green); font-weight: 600; }
.search-wrap { display: flex; gap: 8px; align-items: center; }
.search-wrap .input { width: 240px; }
.city-tip {
  font-size: 13px; color: #A66524; background: #FFF8EE; border: 1px solid #f4d9b8;
  border-radius: 10px; padding: 9px 14px; margin-bottom: 14px;
}
.sup-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.sup-card { overflow: hidden; display: flex; flex-direction: column; transition: transform var(--transition-fast); }
.sup-card:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
.sup-cover { position: relative; height: 165px; overflow: hidden; }
.cover-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.sup-cat {
  position: absolute; top: 10px; left: 10px; padding: 2px 9px; border-radius: 999px;
  background: rgba(255, 255, 255, 0.92); color: var(--color-brand-green); font-size: 11px; font-weight: 600;
}
.soldout-mask {
  position: absolute; inset: 0; background: rgba(30, 30, 30, 0.45); color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 15px; font-weight: 700;
}
.sup-body { padding: 14px; display: flex; flex-direction: column; gap: 8px; flex: 1; }
.sup-name {
  display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden;
}
.price-row { display: flex; align-items: baseline; justify-content: space-between; margin-top: auto; }
.sup-price { font-size: 18px; font-weight: 800; color: var(--color-primary); }
.btn-disabled { background: #E9E9E7; color: #9FA39E; pointer-events: none; }
.pager { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 22px; }
@media (max-width: 1024px) { .sup-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 760px) { .sup-banner { grid-template-columns: 1fr; } }
</style>
