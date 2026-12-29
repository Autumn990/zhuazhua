<template>
  <div class="container">
    <div style="margin-bottom:14px"><router-link to="/supplies" class="muted">← 返回宠物用品商城</router-link></div>

    <div v-if="loading" class="empty-box">正在加载商品详情...</div>
    <div v-else-if="loadError" class="empty-box">
      <div style="margin-bottom:10px">{{ loadError }}</div>
      <button class="btn btn-primary btn-sm" @click="loadDetail">重新加载</button>
    </div>
    <div v-else-if="p" class="detail-grid">
      <div class="card pic-box">
        <img :src="activeImg" :alt="p.name" class="sup-img" @error="onImgErr" />
        <div v-if="gallery.length > 1" class="thumb-row">
          <img
            v-for="(img, i) in gallery"
            :key="img + i"
            :src="img"
            class="thumb-img"
            :class="{ active: i === activeIdx }"
            :alt="`${p.name}-${i + 1}`"
            loading="lazy"
            @click="activeIdx = i"
            @error="onImgErr"
          />
        </div>
      </div>
      <div class="card info-box">
        <span class="tag tag-green">{{ p.category }}</span>
        <span class="tag tag-orange" style="margin-left:6px">普通售卖</span>
        <h1 style="margin:10px 0 6px">{{ p.name }}</h1>
        <div class="muted" style="font-size:13px">
          📍 {{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }} 直发
        </div>

        <div class="price-bar">
          <span class="fp num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
          <span class="muted" style="font-size:13px">已售 {{ p.sales || 0 }} 件 · 库存 {{ p.stock }} 件</span>
        </div>

        <div class="detail-text">{{ p.detail || '由公益救助站精选的宠物日常用品，品质可靠，让毛孩子吃得更安心、过冬更温暖。' }}</div>

        <div class="qty-row">
          <span style="font-size:13px;font-weight:600">购买数量</span>
          <div class="stepper">
            <button :disabled="qty <= 1" @click="qty > 1 && qty--">−</button>
            <span class="num">{{ qty }}</span>
            <button :disabled="qty >= maxQty" @click="qty < maxQty && qty++">＋</button>
          </div>
          <span class="muted" style="font-size:12px">小计 <strong class="num" style="color:var(--color-primary)">¥{{ total.toFixed(2) }}</strong></span>
        </div>

        <div class="addr-card" @click="openSelectAddress">
          <template v-if="selectedAddr">
            <div class="addr-card-top">
              <span class="addr-pin">📍</span>
              <strong>{{ selectedAddr.receiver }}</strong>
              <span class="muted num">{{ selectedAddr.receiverPhone }}</span>
              <span v-if="selectedAddr.isDefault === 1" class="tag tag-green">默认</span>
              <span v-if="selectedAddr.tag" class="tag tag-orange">{{ selectedAddr.tag }}</span>
              <span class="addr-switch">切换地址 ›</span>
            </div>
            <div class="addr-card-detail">{{ selectedAddr.address }}</div>
          </template>
          <template v-else>
            <div class="addr-card-empty">
              <span>📍 {{ userStore.isLoggedIn ? '暂未选择配送地址，点击添加 / 选择' : '登录后自动加载您的默认收货地址' }}</span>
              <span class="addr-switch">{{ userStore.isLoggedIn ? '去选择 ›' : '去登录 ›' }}</span>
            </div>
          </template>
        </div>

        <button class="btn btn-primary" style="width:100%;margin-top:14px" :disabled="buying || p.stock <= 0" @click="onBuyClick">
          {{ p.stock <= 0 ? '已售罄' : buying ? '正在提交...' : `🛍️ 立即购买 ¥${total.toFixed(2)}` }}
        </button>

        <AddressPickerModal
          v-model="pickerOpen"
          :addresses="addresses"
          :selected-id="selectedAddrId"
          :mode="pickerMode"
          confirm-text="确认地址并提交订单"
          :submitting="buying"
          :summary="{ title: p.name, subtitle: `数量：${qty} 件`, priceText: `¥${total.toFixed(2)}` }"
          @select="onSelectAddr"
          @confirm="doBuy"
          @refresh="loadAddresses"
        />
        <div class="muted" style="font-size:12px;margin-top:10px;text-align:center">
          下单后由救助站发货，可在 <router-link to="/supplies/orders" style="color:var(--color-primary)">我的用品订单</router-link> 查看物流
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import AddressPickerModal from '@/components/AddressPickerModal.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const p = ref(null)
const loading = ref(false)
const loadError = ref('')
const activeIdx = ref(0)
const buying = ref(false)
const qty = ref(1)
const addresses = ref([])
const selectedAddrId = ref(null)
const pickerOpen = ref(false)
const pickerMode = ref('confirm')

const gallery = computed(() => {
  const list = []
  if (p.value?.cover) list.push(p.value.cover)
  try {
    const raw = p.value?.images || p.value?.imagesJson
    const arr = Array.isArray(raw) ? raw : (raw ? JSON.parse(raw) : [])
    arr.forEach((u) => { if (u && !list.includes(u)) list.push(u) })
  } catch { /* ignore */ }
  return list.length ? list : ['/static/prod/food.jpg']
})
const activeImg = computed(() => gallery.value[activeIdx.value] || gallery.value[0])

function onImgErr(e) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = '/static/prod/food.jpg'
  }
}

const selectedAddr = computed(() => addresses.value.find((a) => a.id === selectedAddrId.value) || null)
const maxQty = computed(() => Math.min(99, Math.max(1, p.value?.stock ?? 1)))
const total = computed(() => Number(p.value?.price || 0) * qty.value)

async function loadAddresses() {
  if (!userStore.isLoggedIn) {
    addresses.value = []
    selectedAddrId.value = null
    return
  }
  try {
    addresses.value = (await http.get('/api/addresses')) || []
    if (!selectedAddrId.value || !addresses.value.some((a) => a.id === selectedAddrId.value)) {
      const def = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
      selectedAddrId.value = def ? def.id : null
    }
  } catch { /* ignore */ }
}

async function loadDetail() {
  loading.value = true
  loadError.value = ''
  try {
    p.value = await http.get(`/api/mall/supplies/${route.params.id}`)
    activeIdx.value = 0
  } catch (err) {
    p.value = null
    loadError.value = err?.message || '商品加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadDetail(), loadAddresses()])
})

function openSelectAddress() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后选择收货地址')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  pickerMode.value = 'select'
  pickerOpen.value = true
}

function onSelectAddr(addr) {
  selectedAddrId.value = addr.id
}

async function onBuyClick() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后购买')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  if (p.value.stock <= 0) { toast('商品已售罄'); return }
  if (!addresses.value.length) await loadAddresses()
  pickerMode.value = 'confirm'
  pickerOpen.value = true
}

async function doBuy(addr) {
  if (!addr) return toast('请选择配送地址')
  selectedAddrId.value = addr.id
  buying.value = true
  try {
    const order = await http.post(`/api/mall/supplies/${p.value.id}/orders`, {
      quantity: qty.value,
      receiver: addr.receiver,
      receiverPhone: addr.receiverPhone,
      address: addr.address,
    })
    pickerOpen.value = false
    toast(order?.status === 0 ? '下单成功，请尽快完成支付' : '下单成功，等待救助站发货')
    router.push('/supplies/orders')
  } finally {
    buying.value = false
  }
}
</script>

<style scoped>
.detail-grid { display: grid; grid-template-columns: 1fr 1.2fr; gap: 22px; }
.pic-box { min-height: 380px; overflow: hidden; }
.sup-img { width: 100%; height: 100%; min-height: 380px; object-fit: cover; display: block; }
.thumb-row { display: flex; gap: 8px; padding: 10px; overflow-x: auto; }
.thumb-img { width: 60px; height: 60px; border-radius: 8px; object-fit: cover; cursor: pointer; border: 2px solid transparent; opacity: 0.72; flex-shrink: 0; }
.thumb-img.active { border-color: var(--color-primary); opacity: 1; }
.info-box { padding: 28px; }
.price-bar {
  display: flex; align-items: baseline; gap: 12px; margin: 16px 0;
  padding: 12px 16px; border-radius: var(--radius-md); background: var(--color-primary-soft);
}
.fp { font-size: 30px; font-weight: 800; color: var(--color-primary); }
.detail-text {
  font-size: 14px; line-height: 1.7; color: var(--color-text-secondary);
  white-space: pre-wrap; word-break: break-word; margin-bottom: 16px;
}
.qty-row { display: flex; align-items: center; gap: 14px; margin-bottom: 14px; }
.stepper { display: inline-flex; align-items: center; gap: 10px; }
.stepper button {
  width: 28px; height: 28px; border-radius: 8px; border: 1px solid var(--color-border-default);
  background: #fff; color: var(--color-text-primary); font-size: 16px; line-height: 1; cursor: pointer;
}
.stepper button:disabled { opacity: 0.4; cursor: not-allowed; }
.stepper span { min-width: 20px; text-align: center; font-weight: 700; }
.addr-card {
  padding: 12px 14px; border-radius: var(--radius-md); border: 1.5px solid var(--color-border-default);
  background: var(--color-bg-subtle); cursor: pointer; transition: border-color var(--transition-fast), background var(--transition-fast);
}
.addr-card:hover { border-color: var(--color-primary); background: #FFF9F2; }
.addr-card-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 14px; margin-bottom: 4px; }
.addr-pin { font-size: 14px; }
.addr-card-detail { font-size: 13px; color: var(--color-text-secondary); line-height: 1.5; padding-left: 22px; }
.addr-card-empty { display: flex; align-items: center; justify-content: space-between; font-size: 13px; color: var(--color-text-secondary); }
.addr-switch { margin-left: auto; font-size: 12px; color: var(--color-primary); font-weight: 600; white-space: nowrap; }
@media (max-width: 820px) { .detail-grid { grid-template-columns: 1fr; } }
</style>
