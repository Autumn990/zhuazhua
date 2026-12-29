<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button v-for="t in [{ v: undefined, l: '全部' }, { v: 5, l: '待支付' }, { v: 1, l: '待发货' }, { v: 2, l: '已发货' }, { v: 3, l: '已完成' }, { v: 6, l: '已取消' }]"
              :key="String(t.v)" class="utab" :class="{ active: status === t.v }" @click="status = t.v; load(1)">
        {{ t.l }}
      </button>
    </div>

    <div v-if="list.length">
      <div v-for="o in list" :key="o.orderNo" class="mp-card">
        <div class="row-between" style="padding-bottom:8px;border-bottom:1px solid var(--color-border-default);margin-bottom:10px">
          <span style="font-size:12px">订单号：{{ o.orderNo }}</span>
          <span class="mp-tag" :class="o.statusName === 'DONE' || o.statusName === 'SHIPPED' ? 'green' : o.statusName === 'FAILED' ? 'red' : o.statusName === 'CANCELLED' ? '' : 'orange'">
            {{ stMap[o.statusName] || o.statusText || o.statusName }}
          </span>
        </div>
        <div style="display:flex;gap:10px;align-items:center">
          <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" loading="lazy" />
          <div style="flex:1">
            <strong style="font-size:14px">{{ o.productName || '公益物资' }}</strong>
            <div class="muted" style="font-size:11px;margin:3px 0">数量：1 · 每人限购 1 份</div>
            <div class="num" style="color:var(--color-primary);font-weight:700">实付 ¥{{ Number(o.order?.amount || 0).toFixed(2) }}</div>
          </div>
        </div>
        <div v-if="o.order?.logisticsNo" class="log-strip">
          🚚 物流信息：{{ o.order.logisticsCompany }} {{ o.order.logisticsNo }}
        </div>
        <div class="row-between" style="margin-top:10px;gap:8px;flex-wrap:wrap">
          <span class="muted" style="font-size:11px">{{ fmt(o.order?.createTime) }}</span>
          <div style="display:flex;gap:6px">
            <button v-if="o.statusName === 'WAIT_PAY'" class="mp-btn mp-btn-primary mp-btn-sm" :disabled="actingNo === o.orderNo" @click="pay(o.orderNo)">
              {{ actingNo === o.orderNo ? '处理中...' : '立即支付' }}
            </button>
            <button v-if="o.statusName === 'WAIT_PAY' || o.statusName === 'PENDING_SHIP'" class="mp-btn mp-btn-outline mp-btn-sm" :disabled="actingNo === o.orderNo" @click="cancel(o.orderNo)">
              取消
            </button>
            <button v-if="o.statusName === 'SHIPPED'" class="mp-btn mp-btn-green mp-btn-sm" :disabled="actingNo === o.orderNo" @click="confirm(o.orderNo)">
              确认收货
            </button>
          </div>
        </div>
      </div>
      <div v-if="hasMore" style="text-align:center;margin:10px 0 4px">
        <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(page + 1)">
          {{ loading ? '加载中...' : '加载更多' }}
        </button>
      </div>
    </div>
    <div v-else class="empty">{{ loading ? '加载中...' : '暂无公益订单' }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http, { toast } from '@/utils/request'

const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 15
const loading = ref(false)
const actingNo = ref('')
const status = ref(undefined)
const stMap = { CREATING: '订单生成中', WAIT_PAY: '待支付', PENDING_SHIP: '待发货', SHIPPED: '已发货', DONE: '已完成', CANCELLED: '已取消', FAILED: '失败' }
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')
const hasMore = computed(() => list.value.length < total.value)

async function load(p = 1) {
  loading.value = true
  try {
    const res = await http.get('/api/orders/mine', { params: { status: status.value, page: p, size } })
    const rows = res.list || []
    total.value = res.total || 0
    page.value = p
    list.value = p === 1 ? rows : [...list.value, ...rows]
  } finally {
    loading.value = false
  }
}

async function pay(no) {
  if (actingNo.value) return
  actingNo.value = no
  try {
    await http.post(`/api/orders/${no}/pay`)
    toast('支付成功，等待救助站发货')
    await load(1)
  } finally {
    actingNo.value = ''
  }
}

async function cancel(no) {
  if (actingNo.value) return
  if (!window.confirm('确认取消该公益订单吗？取消后将自动退回库存。')) return
  actingNo.value = no
  try {
    await http.post(`/api/orders/${no}/cancel`)
    toast('订单已取消')
    await load(1)
  } finally {
    actingNo.value = ''
  }
}

async function confirm(no) {
  if (actingNo.value) return
  actingNo.value = no
  try {
    await http.post(`/api/orders/${no}/confirm`)
    toast('已确认收货')
    await load(1)
  } finally {
    actingNo.value = ''
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.tab-underline {
  display: flex; justify-content: space-between; border-bottom: 1px solid var(--color-border-default);
  margin: -12px -14px 12px; padding: 0 6px; background: var(--color-bg-page); overflow-x: auto; gap: 4px;
}
.utab { border: none; background: transparent; padding: 10px 4px; font-size: 12px; color: var(--color-text-secondary); cursor: pointer; border-bottom: 2.5px solid transparent; white-space: nowrap; }
.utab.active { color: var(--color-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.o-pic { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.log-strip { margin-top: 10px; padding: 6px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; }
</style>
