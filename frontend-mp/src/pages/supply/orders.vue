<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button
        v-for="t in [{ v: undefined, l: '全部' }, { v: 0, l: '待支付' }, { v: 1, l: '待发货' }, { v: 2, l: '已发货' }, { v: 3, l: '已完成' }, { v: 4, l: '已取消' }]"
        :key="String(t.v)"
        class="utab"
        :class="{ active: status === t.v }"
        @click="status = t.v; load()"
      >{{ t.l }}</button>
    </div>

    <div v-if="list.length">
      <div v-for="o in list" :key="o.orderNo" class="mp-card">
        <div class="row-between" style="padding-bottom:8px;border-bottom:1px solid var(--color-border-default);margin-bottom:10px">
          <span style="font-size:12px">订单号：{{ o.orderNo }}</span>
          <span class="mp-tag" :class="o.status === 3 || o.status === 2 ? 'green' : o.status === 4 ? '' : 'orange'">{{ o.statusName }}</span>
        </div>
        <router-link :to="`/pages/supply/detail?id=${o.productId}`" style="display:flex;gap:10px;align-items:center">
          <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" />
          <div style="flex:1;min-width:0">
            <strong style="font-size:14px">{{ o.productName }}</strong>
            <div class="muted" style="font-size:11px;margin:3px 0">
              {{ o.shelterName || '公益救助站' }} · 数量 ×{{ o.quantity }}
            </div>
            <div class="num" style="color:var(--color-primary);font-weight:700">实付 ¥{{ Number(o.amount || 0).toFixed(2) }}</div>
          </div>
        </router-link>
        <div class="addr-strip">
          <div>收货人：{{ o.receiver }} {{ o.receiverPhone }}</div>
          <div style="margin-top:2px">{{ o.address }}</div>
        </div>
        <div v-if="o.logisticsNo" class="log-strip">
          🚚 {{ o.logisticsCompany }} {{ o.logisticsNo }}
        </div>
        <div class="row-between" style="margin-top:10px;gap:6px">
          <span class="muted" style="font-size:11px">{{ fmt(o.createTime) }}</span>
          <div style="display:flex;gap:6px">
            <button v-if="o.status === 0" class="mp-btn mp-btn-primary mp-btn-sm" :disabled="actingNo === o.orderNo" @click="pay(o.orderNo)">
              {{ actingNo === o.orderNo ? '处理中' : '支付' }}
            </button>
            <button v-if="o.status === 0 || o.status === 1" class="mp-btn mp-btn-outline mp-btn-sm" :disabled="actingNo === o.orderNo" @click="cancel(o.orderNo)">取消</button>
            <button v-if="o.status === 2" class="mp-btn mp-btn-green mp-btn-sm" :disabled="actingNo === o.orderNo" @click="confirm(o.orderNo)">确认收货</button>
          </div>
        </div>
      </div>
    </div>
    <div v-else class="empty">暂无用品订单</div>

    <div v-if="list.length < total" class="load-more">
      <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(false)">
        {{ loading ? '加载中...' : `加载更多（${list.length}/${total}）` }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http, { getToken, toast } from '@/utils/request'
import { useRouter } from 'vue-router'

const router = useRouter()
const list = ref([])
const total = ref(0)
const page = ref(1)
const status = ref(undefined)
const loading = ref(false)
const actingNo = ref('')
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

async function load(reset = true) {
  if (!getToken()) { router.push('/pages/user/login'); return }
  if (loading.value) return
  loading.value = true
  try {
    const p = reset ? 1 : page.value + 1
    const res = await http.get('/api/mall/supplies/orders/mine', { params: { status: status.value, page: p, size: 10 } })
    page.value = p
    total.value = res.total || 0
    list.value = reset ? (res.list || []) : list.value.concat(res.list || [])
  } finally {
    loading.value = false
  }
}

async function pay(no) {
  if (actingNo.value) return
  actingNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/pay`)
    toast('支付成功')
    await load(true)
  } finally {
    actingNo.value = ''
  }
}

async function cancel(no) {
  if (actingNo.value) return
  if (!window.confirm('确认取消该订单吗？')) return
  actingNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/cancel`)
    toast('已取消')
    await load(true)
  } finally {
    actingNo.value = ''
  }
}

async function confirm(no) {
  if (actingNo.value) return
  actingNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/confirm`)
    toast('已确认收货')
    await load(true)
  } finally {
    actingNo.value = ''
  }
}

onMounted(() => load(true))
</script>

<style scoped>
.tab-underline {
  display: flex; justify-content: space-around; border-bottom: 1px solid var(--color-border-default);
  margin: -12px -14px 12px; padding: 0 8px; background: var(--color-bg-page);
}
.utab { border: none; background: transparent; padding: 10px 4px; font-size: 13px; color: var(--color-text-secondary); cursor: pointer; border-bottom: 2.5px solid transparent; }
.utab.active { color: var(--color-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.o-pic { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.addr-strip {
  margin-top: 10px; padding: 7px 10px; border-radius: 8px; background: var(--color-bg-subtle);
  font-size: 11px; color: var(--color-text-secondary); line-height: 1.5; word-break: break-word;
}
.log-strip { margin-top: 8px; padding: 6px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; }
.load-more { display: flex; justify-content: center; margin-top: 14px; }
</style>
