<template>
  <div v-if="p" class="sd-wrap">
    <img :src="p.cover || '/static/prod/food.jpg'" class="hero-img" :alt="p.name" />

    <!-- 价格横条 -->
    <div class="price-strip">
      <div>
        <div style="display:flex;align-items:baseline;gap:8px">
          <span class="ps-price num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
          <span class="ps-tag">普通售卖</span>
        </div>
        <div style="font-size:11px;opacity:0.9;margin-top:2px">已售 {{ p.sales || 0 }} 件 · 库存 {{ p.stock }} 件</div>
      </div>
      <div style="text-align:right;font-size:11px;opacity:0.92">
        <div>{{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }}</div>
        <div style="margin-top:2px">🚚 救助站直发</div>
      </div>
    </div>

    <div class="mp-page">
      <div class="mp-card">
        <div style="display:flex;align-items:center;gap:6px;margin-bottom:6px">
          <span class="mp-tag green">{{ p.category }}</span>
          <strong style="font-size:16px">{{ p.name }}</strong>
        </div>
        <div class="muted" style="font-size:12px;margin-bottom:8px">
          {{ p.shelterName || '公益救助站' }} · 售出所得将用于流浪动物救助
        </div>
        <div class="trust-row">
          <span>✓ 正品保障</span><span>✓ 救助站直发</span><span>✓ 支持公益</span><span>✓ 售后无忧</span>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:14px;display:block;margin-bottom:8px">商品详情</strong>
        <div class="detail-text">{{ p.detail || '由公益救助站精选的宠物日常用品，品质可靠，让毛孩子吃得更安心、过冬更温暖。' }}</div>
      </div>

      <div class="mp-card">
        <div class="row-between" style="margin-bottom:10px">
          <strong style="font-size:14px">购买数量</strong>
          <div class="stepper">
            <button :disabled="qty <= 1" @click="qty > 1 && qty--">−</button>
            <span class="num">{{ qty }}</span>
            <button :disabled="qty >= maxQty" @click="qty < maxQty && qty++">＋</button>
          </div>
        </div>
        <div class="muted" style="font-size:12px">
          小计：<span class="num" style="color:var(--color-primary);font-weight:700">¥{{ total.toFixed(2) }}</span>
          <span v-if="maxQty < 99">（最多可购 {{ maxQty }} 件）</span>
        </div>
      </div>

      <div class="mp-card addr-card" @click="openSelectAddress">
        <template v-if="selectedAddr">
          <div class="addr-top">
            <span>📍</span>
            <strong>{{ selectedAddr.receiver }}</strong>
            <span class="muted num">{{ selectedAddr.receiverPhone }}</span>
            <span v-if="selectedAddr.isDefault === 1" class="mp-tag green">默认</span>
            <span v-if="selectedAddr.tag" class="mp-tag orange">{{ selectedAddr.tag }}</span>
            <span class="addr-switch">切换 ›</span>
          </div>
          <div class="addr-detail">{{ selectedAddr.address }}</div>
        </template>
        <template v-else>
          <div class="addr-empty">
            <span>📍 {{ hasLogin ? '暂未选择配送地址，点击添加' : '登录后自动加载默认地址' }}</span>
            <span class="addr-switch">{{ hasLogin ? '去选择 ›' : '去登录 ›' }}</span>
          </div>
        </template>
      </div>
    </div>

    <div class="bottom-bar">
      <router-link to="/pages/supply/orders" class="b-ic"><span>📋</span><small>用品订单</small></router-link>
      <button class="mp-btn mp-btn-primary" style="flex:1" :disabled="loading || p.stock <= 0" @click="onBuyClick">
        {{ p.stock <= 0 ? '已售罄' : loading ? '提交中...' : `立即购买 ¥${total.toFixed(2)}` }}
      </button>
    </div>

    <AddressSheet
      v-model="sheetOpen"
      :addresses="addresses"
      :selected-id="selectedAddrId"
      :mode="sheetMode"
      confirm-text="确认地址并提交订单"
      :submitting="loading"
      :summary="{ title: p.name, subtitle: `数量：${qty} 件`, priceText: `¥${total.toFixed(2)}` }"
      @select="(a) => (selectedAddrId = a.id)"
      @confirm="doBuy"
      @refresh="loadAddresses"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'
import AddressSheet from '@/components/AddressSheet.vue'

const route = useRoute()
const router = useRouter()
const p = ref(null)
const loading = ref(false)
const qty = ref(1)
const addresses = ref([])
const selectedAddrId = ref(null)
const sheetOpen = ref(false)
const sheetMode = ref('confirm')
const hasLogin = computed(() => Boolean(getToken()))
const selectedAddr = computed(() => addresses.value.find((a) => a.id === selectedAddrId.value) || null)

const maxQty = computed(() => Math.min(99, Math.max(1, p.value?.stock ?? 1)))
const total = computed(() => Number(p.value?.price || 0) * qty.value)

async function loadAddresses() {
  if (!getToken()) { addresses.value = []; selectedAddrId.value = null; return }
  try {
    addresses.value = (await http.get('/api/addresses')) || []
    if (!selectedAddrId.value || !addresses.value.some((a) => a.id === selectedAddrId.value)) {
      const def = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
      selectedAddrId.value = def ? def.id : null
    }
  } catch { /* ignore */ }
}

onMounted(async () => {
  p.value = await http.get(`/api/mall/supplies/${route.query.id}`)
  await loadAddresses()
})

function openSelectAddress() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  sheetMode.value = 'select'
  sheetOpen.value = true
}

async function onBuyClick() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (p.value.stock <= 0) { toast('商品已售罄'); return }
  if (!addresses.value.length) await loadAddresses()
  sheetMode.value = 'confirm'
  sheetOpen.value = true
}

async function doBuy(addr) {
  if (!addr) return toast('请选择配送地址')
  selectedAddrId.value = addr.id
  loading.value = true
  try {
    const order = await http.post(`/api/mall/supplies/${p.value.id}/orders`, {
      quantity: qty.value,
      receiver: addr.receiver,
      receiverPhone: addr.receiverPhone,
      address: addr.address,
    })
    sheetOpen.value = false
    toast(order?.status === 0 ? '下单成功，请尽快完成支付' : '下单成功，等待救助站发货')
    router.replace('/pages/supply/orders')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.sd-wrap { padding-bottom: 68px; }
.hero-img { width: 100%; height: 250px; object-fit: cover; display: block; }
.price-strip {
  display: flex; align-items: center; justify-content: space-between; padding: 12px 14px;
  background: linear-gradient(90deg, #F59749 0%, #FBA85E 100%); color: #fff;
}
.ps-price { font-size: 26px; font-weight: 800; }
.ps-tag { font-size: 10px; padding: 1px 7px; border-radius: 999px; background: rgba(255,255,255,0.28); }
.trust-row { display: flex; justify-content: space-between; font-size: 11px; color: var(--color-brand-green); }
.addr-card { cursor: pointer; }
.addr-top { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; font-size: 13px; margin-bottom: 4px; }
.addr-detail { font-size: 12px; color: var(--color-text-secondary); line-height: 1.5; padding-left: 20px; }
.addr-empty { display: flex; align-items: center; justify-content: space-between; font-size: 13px; color: var(--color-text-secondary); }
.addr-switch { margin-left: auto; font-size: 12px; color: var(--color-primary); font-weight: 600; }
.detail-text { font-size: 13px; line-height: 1.7; color: var(--color-text-secondary); white-space: pre-wrap; word-break: break-word; }
.stepper { display: inline-flex; align-items: center; gap: 12px; }
.stepper button {
  width: 28px; height: 28px; border-radius: 8px; border: 1px solid var(--color-border-default);
  background: #fff; color: var(--color-text-primary); font-size: 16px; line-height: 1; cursor: pointer;
}
.stepper button:disabled { opacity: 0.4; }
.stepper span { min-width: 20px; text-align: center; font-weight: 700; }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 10px 14px; display: flex; align-items: center; gap: 14px;
}
.b-ic { display: flex; flex-direction: column; align-items: center; font-size: 11px; color: var(--color-text-secondary); min-width: 48px; }
.b-ic span { font-size: 18px; }
</style>
