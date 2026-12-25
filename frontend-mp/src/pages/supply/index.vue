<template>
  <div class="mp-page">
    <!-- 顶部横幅 -->
    <div class="sup-banner">
      <div class="sb-title">宠物用品<span>爱心商城</span></div>
      <div class="sb-sub">每一份购买，都在为流浪动物加一份口粮</div>
      <div class="sb-foot">
        <span class="sb-chip">正品直供</span>
        <span class="sb-chip">救助站发货</span>
        <router-link to="/pages/supply/orders" class="sb-orders">我的用品订单 ›</router-link>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="sup-search">
      <input
        v-model="keyword"
        class="mp-input"
        placeholder="搜索宠物粮、驱虫药、保暖窝..."
        confirm-type="search"
        @keyup.enter="load(true)"
      />
      <button class="sup-search-btn" @click="load(true)">搜索</button>
    </div>

    <!-- 分类 -->
    <div class="cat-row">
      <button
        v-for="c in cats"
        :key="c"
        class="cat-pill"
        :class="{ active: cat === c }"
        @click="cat = c; load(true)"
      >{{ c }}</button>
    </div>

    <div v-if="cityFallback" class="city-tip">📍 {{ currentCity }} 暂无在售用品，已为你展示其他救助站的商品</div>

    <div v-if="list.length" class="sup-grid">
      <router-link v-for="p in list" :key="p.id" :to="`/pages/supply/detail?id=${p.id}`" class="mp-card sup-card">
        <div class="sup-pic-wrap">
          <img :src="p.cover || '/static/prod/food.jpg'" class="sup-pic" :alt="p.name" />
          <span class="sup-cat">{{ p.category }}</span>
          <span v-if="p.stock <= 0" class="sup-soldout">已售罄</span>
        </div>
        <div class="sup-body">
          <div class="sup-name">{{ p.name }}</div>
          <div class="sup-shelter">📍 {{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }}</div>
          <div class="sup-row">
            <span class="sup-price num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
            <span class="muted num" style="font-size:10px">已售 {{ p.sales || 0 }}</span>
          </div>
          <div class="sup-row" style="margin-top:6px">
            <span class="muted num" style="font-size:10px">库存 {{ p.stock }}</span>
            <span class="sup-buy" :class="{ disabled: p.stock <= 0 }">{{ p.stock > 0 ? '立即购买' : '已售罄' }}</span>
          </div>
        </div>
      </router-link>
    </div>
    <div v-else-if="!loading" class="empty">暂无在售宠物用品</div>

    <div v-if="list.length < total" class="load-more">
      <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(false)">
        {{ loading ? '加载中...' : `加载更多（${list.length}/${total}）` }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import http from '@/utils/request'
import { currentCity } from '@/utils/city'

const cats = ref(['全部', '宠物粮', '驱虫药', '保暖窝', '其他'])
const cat = ref('全部')
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const cityFallback = ref(false)

async function fetchPage(p, withCity) {
  const params = {
    page: p,
    size: 12,
    category: cat.value === '全部' ? undefined : cat.value,
    keyword: keyword.value.trim() || undefined,
  }
  if (withCity) params.city = currentCity.value
  return http.get('/api/mall/supplies', { params })
}

async function load(reset = true) {
  if (loading.value) return
  loading.value = true
  try {
    const p = reset ? 1 : page.value + 1
    const useCity = reset ? true : !cityFallback.value
    let res = await fetchPage(p, useCity)
    if (reset) {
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
    list.value = reset ? (res.list || []) : list.value.concat(res.list || [])
  } finally {
    loading.value = false
  }
}

watch(currentCity, () => load(true))
onMounted(async () => {
  try {
    const dynamicCats = await http.get('/api/mall/supplies/categories')
    if (Array.isArray(dynamicCats) && dynamicCats.length) {
      cats.value = ['全部', ...dynamicCats]
    }
  } catch { /* ignore */ }
  load(true)
})
</script>

<style scoped>
.sup-banner {
  padding: 16px; border-radius: 18px; margin-bottom: 12px;
  background: linear-gradient(125deg, #FCE9D7 0%, #FFF4E8 100%);
  border: 1px solid #f4d6b8;
}
.sb-title { font-size: 18px; font-weight: 800; color: var(--color-brand-green); }
.sb-title span { color: var(--color-primary); margin-left: 2px; }
.sb-sub { font-size: 12px; color: var(--color-text-secondary); margin: 5px 0 10px; }
.sb-foot { display: flex; align-items: center; gap: 6px; }
.sb-chip { font-size: 10px; padding: 2px 8px; border-radius: 999px; background: #fff; color: var(--color-brand-green); font-weight: 600; border: 1px solid #dbe9df; }
.sb-orders { margin-left: auto; font-size: 12px; color: var(--color-primary-active); font-weight: 600; }
.sup-search { display: flex; gap: 8px; margin-bottom: 10px; }
.sup-search .mp-input { flex: 1; }
.sup-search-btn {
  padding: 0 16px; border-radius: 12px; border: none; background: var(--color-primary);
  color: #fff; font-size: 13px; font-weight: 600; flex-shrink: 0;
}
.cat-row { display: flex; gap: 6px; margin-bottom: 12px; flex-wrap: wrap; }
.cat-pill {
  padding: 5px 12px; border-radius: 999px; border: 1px solid var(--color-border-default);
  background: #fff; font-size: 12px; color: var(--color-text-secondary); cursor: pointer;
}
.cat-pill.active { background: var(--color-brand-green); color: #fff; border-color: var(--color-brand-green); font-weight: 600; }
.city-tip {
  font-size: 11px; color: #A66524; background: #FFF8EE; border: 1px solid #f4d9b8;
  border-radius: 10px; padding: 7px 10px; margin-bottom: 10px;
}
.sup-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; align-items: stretch; }
.sup-card { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
.sup-pic-wrap { position: relative; height: 124px; }
.sup-pic { width: 100%; height: 100%; object-fit: cover; display: block; }
.sup-cat {
  position: absolute; top: 8px; left: 8px; padding: 2px 7px; border-radius: 999px;
  background: rgba(255, 255, 255, 0.92); color: var(--color-brand-green); font-size: 10px; font-weight: 600;
}
.sup-soldout {
  position: absolute; inset: 0; background: rgba(30, 30, 30, 0.45); color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 13px; font-weight: 700;
}
.sup-body { padding: 10px; display: flex; flex-direction: column; flex: 1; }
.sup-name {
  font-size: 13px; font-weight: 700; line-height: 1.4;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.sup-shelter {
  font-size: 10px; color: var(--color-text-muted); margin: 4px 0 6px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.sup-row { display: flex; align-items: center; justify-content: space-between; margin-top: auto; }
.sup-price { font-size: 16px; font-weight: 800; color: var(--color-primary); }
.sup-buy {
  padding: 4px 10px; border-radius: 999px; background: var(--color-primary);
  color: #fff; font-size: 11px; font-weight: 600;
}
.sup-buy.disabled { background: #D8D5CF; }
.load-more { display: flex; justify-content: center; margin-top: 14px; }
</style>
