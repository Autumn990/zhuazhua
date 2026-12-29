<template>
  <div v-if="act" class="fd-wrap">
    <img :src="act.cover || '/static/prod/food.jpg'" class="hero-img" :alt="act.title" />

    <!-- M09 橙色补贴价横条 -->
    <div class="price-strip">
      <div>
        <div class="ps-tag">公益补贴价</div>
        <div style="display:flex;align-items:baseline;gap:8px">
          <span class="ps-price num">¥{{ Number(act.flashPrice || 0).toFixed(2) }}</span>
          <span class="ps-orig num">原价 ¥{{ Number(act.originalPrice || 0).toFixed(2) }}</span>
        </div>
      </div>
      <div style="text-align:right">
        <div style="font-size:11px;opacity:0.9">剩余 {{ act.remainStock }} / {{ act.totalStock }} 份</div>
        <div class="ps-prog"><div class="ps-fill" :style="{ width: pct + '%' }"></div></div>
      </div>
    </div>

    <div class="mp-page">
      <div class="mp-card">
        <div style="display:flex;align-items:center;gap:6px;margin-bottom:6px">
          <span class="mp-tag green">爱心定制</span>
          <strong style="font-size:16px">{{ act.title }}</strong>
        </div>
        <div class="muted" style="font-size:12px;margin-bottom:10px">{{ act.productName }} · 公益补贴全额用于流浪动物救助</div>
        <div class="warn-strip">⚠️ 每人限购 {{ act.limitPerUser }} 份 · 抢购成功后将自动生成订单</div>
        <div class="trust-row">
          <span>✓ 公益保障</span><span>✓ 流浪救助</span><span>✓ 正品直供</span><span>✓ 透明公示</span>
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
      <router-link to="/pages/order/list" class="b-ic"><span>📋</span><small>公益订单</small></router-link>
      <button class="mp-btn mp-btn-primary" style="flex:1" :disabled="loading || !canGrab" @click="onGrabClick">
        {{ loading ? '抢购中...' : (canGrab ? `立即抢购 ¥${Number(act.flashPrice || 0).toFixed(2)}` : grabUnavailableText) }}
      </button>
    </div>

    <AddressSheet
      v-model="sheetOpen"
      :addresses="addresses"
      :selected-id="selectedAddrId"
      :mode="sheetMode"
      confirm-text="确认地址并立即抢购"
      :submitting="loading"
      :summary="{ title: act.title, subtitle: `每人限购 ${act.limitPerUser} 份`, priceText: `¥${Number(act.flashPrice || 0).toFixed(2)}` }"
      @select="(a) => (selectedAddrId = a.id)"
      @confirm="doGrab"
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
const act = ref(null)
const loading = ref(false)
const addresses = ref([])
const selectedAddrId = ref(null)
const sheetOpen = ref(false)
const sheetMode = ref('confirm')
const hasLogin = computed(() => Boolean(getToken()))
const selectedAddr = computed(() => addresses.value.find((a) => a.id === selectedAddrId.value) || null)
const canGrab = computed(() => act.value?.phase === 'ONGOING' && Number(act.value?.remainStock) > 0)
const grabUnavailableText = computed(() => act.value?.phase === 'NOT_WARMED' ? '活动暂不可抢，请联系管理员' : (act.value?.phase === 'NOT_STARTED' ? '活动尚未开始' : '当前不可抢购'))
const pct = computed(() => (!act.value?.totalStock ? 0 : Math.min(100, Math.round(((act.value.totalStock - act.value.remainStock) / act.value.totalStock) * 100))))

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
  act.value = await http.get(`/api/mall/activities/${route.query.id}`)
  await loadAddresses()
})

function openSelectAddress() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  sheetMode.value = 'select'
  sheetOpen.value = true
}

async function onGrabClick() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (!addresses.value.length) await loadAddresses()
  sheetMode.value = 'confirm'
  sheetOpen.value = true
}

async function doGrab(addr) {
  if (!addr) return toast('请选择配送地址')
  selectedAddrId.value = addr.id
  loading.value = true
  try {
    const res = await http.post(`/api/mall/flash/${route.query.id}/grab`, {
      receiver: addr.receiver,
      receiverPhone: addr.receiverPhone,
      address: addr.address,
    })
    sheetOpen.value = false
    router.replace({
      path: '/pages/flash/result',
      query: { state: res.state, orderNo: res.orderNo || '', msg: res.message || '', title: act.value?.title || '', price: act.value?.flashPrice ?? 0 },
    })
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.fd-wrap { padding-bottom: 68px; }
.hero-img { width: 100%; height: 260px; object-fit: cover; display: block; }
.price-strip {
  display: flex; align-items: center; justify-content: space-between; padding: 12px 14px;
  background: linear-gradient(90deg, #F59749 0%, #FBA85E 100%); color: #fff;
}
.ps-tag { display: inline-block; font-size: 10px; padding: 1px 7px; border-radius: 999px; background: rgba(255,255,255,0.28); margin-bottom: 3px; }
.ps-price { font-size: 26px; font-weight: 800; }
.ps-orig { font-size: 12px; text-decoration: line-through; opacity: 0.85; }
.ps-prog { width: 100px; height: 6px; border-radius: 999px; background: rgba(255,255,255,0.35); overflow: hidden; margin-top: 5px; }
.ps-fill { height: 100%; background: #fff; }
.warn-strip {
  padding: 8px 10px; border-radius: 8px; background: #FFF8EE; border: 1px solid #f4d9b8;
  font-size: 12px; color: #A66524; margin-bottom: 10px;
}
.trust-row { display: flex; justify-content: space-between; font-size: 11px; color: var(--color-brand-green); }
.addr-card { cursor: pointer; }
.addr-top { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; font-size: 13px; margin-bottom: 4px; }
.addr-detail { font-size: 12px; color: var(--color-text-secondary); line-height: 1.5; padding-left: 20px; }
.addr-empty { display: flex; align-items: center; justify-content: space-between; font-size: 13px; color: var(--color-text-secondary); }
.addr-switch { margin-left: auto; font-size: 12px; color: var(--color-primary); font-weight: 600; }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 10px 14px; display: flex; align-items: center; gap: 14px;
}
.b-ic { display: flex; flex-direction: column; align-items: center; font-size: 11px; color: var(--color-text-secondary); min-width: 48px; }
.b-ic span { font-size: 18px; }
</style>
